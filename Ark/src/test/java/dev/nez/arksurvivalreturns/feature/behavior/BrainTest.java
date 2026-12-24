package dev.nez.arksurvivalreturns.feature.behavior;

import dev.nez.arksurvivalreturns.feature.behavior.brain.HerdMind;
import dev.nez.arksurvivalreturns.feature.behavior.brain.Personality;
import dev.nez.arksurvivalreturns.feature.behavior.brain.Stamina;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BrainTest {
    @Test void aSprintRunsOutAndComesBack() {
        var hunter = new Stamina(true);
        var grazer = new Stamina(false);
        for (int t = 0; t < 500; t += 10) { hunter.tick(true, 10); grazer.tick(true, 10); }
        assertTrue(hunter.spent(), "a hunter lasts 25 s");
        assertFalse(grazer.spent(), "a grazer lasts 35 s");
        assertTrue(Stamina.givesUp(hunter.value(), 7));
        assertFalse(Stamina.givesUp(hunter.value(), 6));
        for (int t = 0; t < 800; t += 10) hunter.tick(false, 10);
        assertEquals(1, hunter.value(), 1e-9);
    }

    @Test void aSpentHunterLetsDistantPreyGo() {
        var mind = new WildlifeMind(true, false, false);
        mind.restoreNeeds(0.9, 0.1, 0.1);
        for (int i = 0; i < 8; i++) mind.step(prey(1, 20), 10);
        assertEquals(BehaviorState.HUNT, mind.state());
        assertEquals(BehaviorState.HUNT, mind.step(prey(0, 4), 10), "all but caught");
        assertEquals(BehaviorState.RETURN_HOME, mind.step(prey(0, 20), 10));
        for (int i = 0; i < 40; i++) assertNotEquals(BehaviorState.HUNT, mind.step(prey(0.1, 20), 10));
    }

    private static WildlifeMind.Observation prey(double stamina, double distance) {
        return new WildlifeMind.Observation(1, true, true, false, false, false, false, false, false, false, 1, false,
                0.5, 0, stamina, false, distance);
    }

    @Test void aPlayerIsWorthHuntingSoonerAndACarcassIsEaten() {
        var noon = new WildlifeMind.Routine(true, false, false, true, false, false, false, 200, 2);
        for (boolean player : new boolean[]{false, true}) {
            var mind = new WildlifeMind(true, false, false);
            mind.restoreNeeds(0.3, 0.1, 0.1);
            var seen = new WildlifeMind.Observation(1, true, true, false, false, false, false, false, false, false, 1, false,
                    0.5, 0, 1, player, 20);
            for (int i = 0; i < 8; i++) mind.step(seen, 10, noon);
            assertEquals(player, mind.state() == BehaviorState.HUNT);
        }
        var mind = new WildlifeMind(true, false, false);
        mind.restoreNeeds(0.6, 0.1, 0.1);
        var carcass = new WildlifeMind.Observation(0, false, false, false, false, false, false, false, false, false, 1, false,
                0.5, 1, 1, false, Double.MAX_VALUE);
        assertEquals(BehaviorState.FEED, mind.step(carcass, 10, noon));
        for (int i = 0; i < 30; i++) mind.step(carcass, 10, noon);
        assertTrue(mind.hunger() < 0.15, "eaten: " + mind.hunger());
    }

    @Test void aHerdHasOnePlanALeaderAndSentinels() {
        var members = IntStream.range(0, 10).mapToObj(i -> new HerdMind.Member(new UUID(0, i), i < 2 ? 9 : 3, 0.5, 0.2, 0.1)).toList();
        var herd = new HerdMind(false);
        var plan = herd.plan(members, DailySchedule.Activity.FEED, 0);
        assertEquals(HerdMind.Activity.GRAZE, plan.activity());
        assertEquals(new UUID(0, 0), plan.leader(), "highest level, ties by UUID");
        assertEquals(2, plan.sentinels().size());
        assertEquals(plan.sentinels(), herd.plan(members, DailySchedule.Activity.FEED, 390).sentinels());
        assertNotEquals(plan.sentinels(), herd.plan(members, DailySchedule.Activity.FEED, 400).sentinels());
        assertEquals(HerdMind.Activity.GRAZE, herd.plan(members, DailySchedule.Activity.SLEEP, 590).activity(), "held for 30 s");
        assertEquals(HerdMind.Activity.SLEEP, herd.plan(members, DailySchedule.Activity.SLEEP, 600).activity());
        assertEquals(HerdMind.Activity.ROAM, new HerdMind(false).plan(List.of(), DailySchedule.Activity.FEED, 0).activity());
        var sentinel = new WildlifeMind(false, false, false);
        var grass = new WildlifeMind.Observation(0, false, false, false, false, false, false, false, true, false, 1);
        var noon = new WildlifeMind.Routine(true, false, false, true, false, false, false, 0, 1, false, DailySchedule.Activity.FEED);
        var first = plan.sentinels().iterator().next();
        assertEquals(BehaviorState.ALERT, sentinel.step(grass, 10, noon, plan, first));
        assertEquals(WildlifeMind.Reason.SENTINEL, sentinel.reason());
    }

    @Test void personalitiesAreStableAndModest() {
        for (long seed = -200; seed < 200; seed++) {
            var who = Personality.of(seed);
            assertEquals(who, Personality.of(seed));
            for (double trait : new double[]{who.boldness(), who.appetite(), who.sociability()}) assertTrue(trait >= 0.85 && trait <= 1.15);
        }
    }

    @Test void theHourFavoursTheNightButNeverForbidsTheDay() {
        assertEquals(1, DailySchedule.huntFactor(18000, 13000, 23000));
        assertEquals(0.9, DailySchedule.huntFactor(23100, 13000, 23000));
        assertEquals(0.9, DailySchedule.huntFactor(12500, 13000, 23000));
        assertEquals(0.6, DailySchedule.huntFactor(6000, 13000, 23000));
    }
}
