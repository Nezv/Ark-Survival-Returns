package dev.nez.arksurvivalreturns.feature.station;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** The bench screen's cost: the direct answer against the search it replaces, and how often either one runs. */
class WorkstationAffordTest {
    private static final int SLOTS = 42;
    private record Case(int[] available, int[] cost, boolean[][] matches) {}

    /** Random bags and prices. A slot holds one kind; a requirement takes its own kind and, when broad, others too. */
    private static Case random(long seed) {
        Random random = new Random(seed);
        int requirements = 1 + random.nextInt(4), kinds = requirements + random.nextInt(4);
        boolean[] broad = new boolean[requirements];
        for (int r = 0; r < requirements; r++) broad[r] = seed % 2 == 0 && random.nextInt(3) == 0;
        boolean[][] takes = new boolean[requirements][kinds];
        for (int r = 0; r < requirements; r++) for (int k = 0; k < kinds; k++) takes[r][k] = k == r || broad[r] && random.nextBoolean();
        int[] available = new int[SLOTS], cost = new int[requirements];
        boolean[][] matches = new boolean[requirements][SLOTS];
        int fullness = random.nextInt(101), largest = random.nextBoolean() ? 64 : 4;
        for (int slot = 0; slot < SLOTS; slot++) {
            if (random.nextInt(100) >= fullness) continue;
            available[slot] = 1 + random.nextInt(largest);
            int kind = random.nextInt(kinds);
            for (int r = 0; r < requirements; r++) matches[r][slot] = takes[r][kind];
        }
        for (int r = 0; r < requirements; r++) cost[r] = 1 + random.nextInt(12);
        return new Case(available, cost, matches);
    }

    private static boolean shared(Case c) {
        for (int slot = 0; slot < SLOTS; slot++) {
            int wanted = 0;
            for (boolean[] row : c.matches) if (row[slot]) wanted++;
            if (wanted > 1) return true;
        }
        return false;
    }

    @Test void directAnswerEqualsTheFlowSearch() {
        int apart = 0, competing = 0, affordable = 0;
        for (long seed = 0; seed < 10_000; seed++) {
            Case c = random(seed);
            int expected = WorkstationPayment.maxByFlow(c.available, c.cost, c.matches);
            assertEquals(expected, WorkstationPayment.maxCrafts(c.available, c.cost, c.matches), "seed " + seed);
            if (shared(c)) competing++; else apart++;
            if (expected > 0) affordable++;
        }
        // Both branches and both outcomes must really have been exercised.
        assertTrue(apart > 5_000 && competing > 1_000, apart + " apart, " + competing + " competing");
        assertTrue(affordable > 2_000 && affordable < 9_000, affordable + " affordable");
    }

    @Test void unchangedBagsAreWorkedOutOncePerRecipe() {
        var answers = new WorkstationPayment.Answers();
        int[] bags = {5, 64, 0, 7, 12, 0};
        int[] calculations = {0};
        for (int frame = 0; frame < 600; frame++) {
            answers.look(bags.clone());
            for (int recipe = 0; recipe < 60; recipe++) {
                int expected = recipe;
                assertEquals(expected, answers.get("recipe " + recipe, () -> { calculations[0]++; return expected; }));
            }
        }
        assertEquals(60, calculations[0]);
        bags[1] = 63;
        assertTrue(answers.look(bags));
        answers.get("recipe 0", () -> ++calculations[0]);
        assertEquals(61, calculations[0]);
        answers.clear();
        assertTrue(answers.look(bags), "After a clear the same bags count as new");
    }

    /** Printed, not asserted. Only the search and the lookups: stack copies and tag tests need the game. */
    @Test void timeAFrame() {
        // Sixty recipes of one to four requirements on 42 full stacks of eight kinds.
        Case[] recipes = new Case[60];
        for (int i = 0; i < recipes.length; i++) {
            Random random = new Random(i);
            int requirements = 1 + i % 4;
            int[] available = new int[SLOTS], cost = new int[requirements];
            boolean[][] matches = new boolean[requirements][SLOTS];
            for (int slot = 0; slot < SLOTS; slot++) {
                available[slot] = 64;
                if (slot % 8 < requirements) matches[slot % 8][slot] = true;
            }
            for (int r = 0; r < requirements; r++) cost[r] = 1 + random.nextInt(12);
            recipes[i] = new Case(available, cost, matches);
        }
        // The view asks by the recipe's cost map and by item id, so look up by keys of the same shape.
        Map<?, ?>[] keys = new Map<?, ?>[recipes.length];
        for (int i = 0; i < keys.length; i++) {
            var cost = new LinkedHashMap<String, Integer>();
            for (int r = 0; r < recipes[i].cost.length; r++) cost.put("minecraft:item_" + i + "_" + r, recipes[i].cost[r]);
            keys[i] = cost;
        }
        var answers = new WorkstationPayment.Answers();
        int[] bags = new int[SLOTS * 3];
        for (int i = 0; i < bags.length; i++) bags[i] = i;
        long sink = 0, before = 0, changed = 0, idle = 0;
        for (int round = 0; round < 40; round++) {
            long start = System.nanoTime();
            for (Case c : recipes) sink += WorkstationPayment.maxByFlow(c.available, c.cost, c.matches);
            long middle = System.nanoTime();
            answers.clear(); answers.look(bags);
            for (int i = 0; i < keys.length; i++) {
                Case c = recipes[i];
                sink += answers.get(keys[i], () -> WorkstationPayment.maxCrafts(c.available, c.cost, c.matches));
            }
            long end = System.nanoTime();
            for (int frame = 0; frame < 100; frame++) {
                answers.look(bags);
                for (var key : keys) sink += answers.get(key, () -> 0);
            }
            long last = System.nanoTime();
            if (round >= 20) { before += middle - start; changed += end - middle; idle += last - end; }
        }
        System.out.printf("Bench frame, 60 recipes, full bags: before %.3f ms; after %.4f ms when the bags change, %.4f ms otherwise (%d)%n",
                before / 20e6, changed / 20e6, idle / 2000e6, sink % 10);
    }
}
