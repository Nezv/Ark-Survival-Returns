package dev.nez.arksurvivalreturns.feature.behavior;

import dev.nez.arksurvivalreturns.feature.behavior.brain.HerdMind;
import dev.nez.arksurvivalreturns.feature.behavior.brain.Personality;
import dev.nez.arksurvivalreturns.feature.behavior.brain.Stamina;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * A flat world without Minecraft: 400 x 400 blocks with ponds, grass and tree cover, six herds of plant eaters
 * and four hunters living three days by the decisions of the real {@link WildlifeMind}. The sandbox stands in
 * for the goal adapter: senses, walking and the kill. It measures how long animals stick to what they do.
 */
class EcosystemSandboxTest {
    static final int SIZE = 400, DAYS = 3, HERDS = 6, PER_HERD = 6, HUNTERS = 4;
    private static final int NIGHT_START = 13000, NIGHT_END = 23000, TRANSITION = 600, CALM = 200;
    private static final double DAY_SLEEP = 0.5;

    /** Math.hypot is several times slower, and this runs millions of times. */
    private static double length(double dx, double dz) { return Math.sqrt(dx * dx + dz * dz); }

    private record Spot(double x, double z, double radius) {
        boolean holds(double px, double pz) { return length(px - x, pz - z) <= radius; }
    }

    private static final class Animal {
        WildlifeMind mind;
        boolean hunter, timid;
        int herd;
        long own;
        double x, z, homeX, homeZ, lastX, lastZ, heading;
        int watched, stateTicks, struck, wounds, biteCooldown, alarmTicks, level;
        Animal focus;
        java.util.UUID id;
        Stamina stamina;
        BehaviorState state = BehaviorState.ROAM, previous;
        int previousTicks;
        final boolean[] ate = new boolean[DAYS], drank = new boolean[DAYS], slept = new boolean[DAYS];
        SplittableRandom random;
    }

    private static final class Result {
        final List<Integer> durations = new ArrayList<>();
        int changes, quick, flickers, urgent, kills;
        long daylight, feeding, awake, idle;
        int missedMeals, missedDrinks, missedSleeps;
        double median, quickShare, flickerShare, feedShare, idleShare;
        final java.util.EnumMap<BehaviorState, Long> grazerTime = new java.util.EnumMap<>(BehaviorState.class),
                hunterTime = new java.util.EnumMap<>(BehaviorState.class);
    }

    private final List<Spot> ponds = new ArrayList<>(), grass = new ArrayList<>(), trees = new ArrayList<>();
    private final List<Animal> animals = new ArrayList<>();

    private final List<HerdMind> herds = new ArrayList<>();
    private final List<HerdMind.Plan> plans = new ArrayList<>();

    private void build(long seed) {
        for (int herd = 0; herd < HERDS; herd++) herds.add(new HerdMind(false));
        var random = new SplittableRandom(seed);
        for (int i = 0; i < 16; i++)
            ponds.add(new Spot(50 + 100 * (i % 4) + random.nextInt(-25, 26), 50 + 100 * (i / 4) + random.nextInt(-25, 26), 7));
        for (int i = 0; i < 64; i++)
            grass.add(new Spot(25 + 50 * (i % 8) + random.nextInt(-12, 13), 25 + 50 * (i / 8) + random.nextInt(-12, 13), 17));
        for (int i = 0; i < 36; i++)
            trees.add(new Spot(33 + 66 * (i % 6) + random.nextInt(-15, 16), 33 + 66 * (i / 6) + random.nextInt(-15, 16), 6));
        for (int herd = 0; herd < HERDS; herd++) {
            double x = 70 + 130 * (herd % 3), z = 100 + 200 * (herd / 3);
            for (int i = 0; i < PER_HERD; i++) add(random, false, herd % 3 == 2, herd, x + random.nextInt(-8, 9), z + random.nextInt(-8, 9));
        }
        for (int i = 0; i < HUNTERS; i++) add(random, true, false, HERDS + i, 130 + 140 * (i % 2), 130 + 140 * (i / 2));
    }

    private void add(SplittableRandom random, boolean hunter, boolean timid, int herd, double x, double z) {
        var a = new Animal();
        a.hunter = hunter; a.timid = timid; a.herd = herd; a.own = random.nextLong();
        a.x = a.homeX = x; a.z = a.homeZ = z;
        a.random = random.split();
        a.id = new java.util.UUID(random.nextLong(), a.own);
        a.level = random.nextInt(1, 30);
        a.stamina = new Stamina(hunter);
        a.mind = new WildlifeMind(hunter, timid, false, Personality.of(a.own));
        a.mind.restoreNeeds(0.3 + random.nextDouble() * 0.3, 0.15 + random.nextDouble() * 0.4, random.nextDouble() * 0.3);
        a.heading = random.nextDouble() * Math.PI * 2;
        animals.add(a);
    }

    private static Spot nearest(List<Spot> spots, double x, double z) {
        Spot best = null;
        double d = Double.MAX_VALUE;
        for (var s : spots) {
            double here = length(s.x - x, s.z - z) - s.radius;
            if (here < d) { d = here; best = s; }
        }
        return best;
    }

    private static boolean in(List<Spot> spots, double x, double z) {
        for (var s : spots) if (s.holds(x, z)) return true;
        return false;
    }

    private static double gap(Animal a, Animal b) { return length(a.x - b.x, a.z - b.z); }

    private static void toward(Animal a, double x, double z, double step) {
        double dx = x - a.x, dz = z - a.z, d = length(dx, dz);
        if (d < 1.0E-6) return;
        double move = Math.min(step, d);
        a.x = Math.clamp(a.x + dx / d * move, 0, SIZE);
        a.z = Math.clamp(a.z + dz / d * move, 0, SIZE);
    }

    private static void wander(Animal a, double step) {
        a.heading += (a.random.nextDouble() - 0.5) * 0.8;
        if (length(a.x - a.homeX, a.z - a.homeZ) > 40) toward(a, a.homeX, a.homeZ, step);
        else toward(a, a.x + Math.cos(a.heading) * 4, a.z + Math.sin(a.heading) * 4, step);
    }

    private Result run(long seed) {
        build(seed);
        var result = new Result();
        for (int tick = 0; tick < DAYS * 24000; tick += 10) {
            long clock = NIGHT_END + tick;
            int day = tick / 24000;
            plans.clear();
            for (int herd = 0; herd < HERDS; herd++) {
                int own = herd;
                var members = animals.stream().filter(a -> a.herd == own)
                        .map(a -> new HerdMind.Member(a.id, a.level, a.mind.hunger(), a.mind.thirst(), a.mind.fatigue())).toList();
                var hour = DailySchedule.activity(clock, 0, false, NIGHT_START, NIGHT_END, TRANSITION, DAY_SLEEP);
                plans.add(herds.get(herd).plan(members, hour, tick));
            }
            for (var a : animals) decide(a, clock, day, result);
        }
        for (var a : animals) for (int day = 0; day < DAYS; day++) {
            if (!a.ate[day]) result.missedMeals++;
            if (!a.drank[day]) result.missedDrinks++;
            if (!a.slept[day]) result.missedSleeps++;
        }
        var sorted = result.durations.stream().sorted().toList();
        result.median = sorted.get(sorted.size() / 2) / 20.0;
        result.quickShare = result.quick / (double) sorted.size();
        result.flickerShare = result.flickers / (double) Math.max(1, result.changes);
        result.feedShare = result.feeding / (double) result.daylight;
        result.idleShare = result.idle / (double) result.awake;
        return result;
    }

    private void decide(Animal a, long clock, int day, Result result) {
        var phase = DailySchedule.phase(clock, a.own, a.hunter, NIGHT_START, NIGHT_END, TRANSITION, DAY_SLEEP);
        var activity = DailySchedule.activity(clock, a.own, a.hunter, NIGHT_START, NIGHT_END, TRANSITION, DAY_SLEEP);
        boolean night = NighttimeCycle.individualNight(clock, a.own, NIGHT_START, NIGHT_END, TRANSITION);
        boolean sleepTime = phase == DailySchedule.Phase.SLEEP;
        // Senses: the nearest animal of the other kind. As in the goal adapter, a hunter due to sleep that is not starving ignores prey.
        Animal seen = null;
        double distance = Double.MAX_VALUE;
        for (var other : animals) {
            if (other.hunter == a.hunter) continue;
            double range = a.hunter ? (sleepTime && a.mind.hunger() < 0.8 ? -1 : 48) : other.state.sleeping() ? 8 : 28;
            double d = gap(a, other);
            // What it already has its eye on is not lost at the first step past the edge of sight.
            if (d <= (a.focus == other ? range * 1.25 : range) && d < distance) { distance = d; seen = other; }
        }
        a.focus = seen;
        boolean attacked = a.struck > 0;
        a.struck = Math.max(0, a.struck - 10);
        boolean pressing = attacked || seen != null && (distance < 14 || !a.hunter && seen.state == BehaviorState.HUNT && distance < 24);
        // Habituation, as the goal adapter does it: a threat that keeps its distance is let be.
        if (!a.hunter && seen != null && !pressing) {
            a.watched += 10;
            if (a.watched > 200) { if (a.watched == 210) a.mind.loseInterest(); seen = null; }
        } else if (seen != null || a.watched > 0) a.watched = seen == null ? Math.max(0, a.watched - 1) : 0;
        boolean alarm = a.alarmTicks > 0;
        a.alarmTicks = Math.max(0, a.alarmTicks - 10);
        boolean visible = seen != null;
        if (visible) { a.lastX = seen.x; a.lastZ = seen.z; }
        double signal = visible ? 1 : alarm ? 0.65 : 0;
        boolean water = in(ponds, a.x, a.z), forage = !a.hunter && in(grass, a.x, a.z), cover = !a.hunter || in(trees, a.x, a.z);
        boolean far = length(a.x - a.homeX, a.z - a.homeZ) > 90 && a.state != BehaviorState.SEEK_WATER && a.state != BehaviorState.DRINK;
        boolean danger = attacked || alarm || !a.hunter && night && visible && distance < 8;
        var observation = new WildlifeMind.Observation(signal, visible, visible && a.hunter, visible && !a.hunter && distance < 6,
                attacked, false, far, water, forage, night, 1, pressing, 0.5, 0, a.stamina.value(), false,
                visible ? distance : Double.MAX_VALUE);
        var routine = new WildlifeMind.Routine(true, night, sleepTime, cover, danger, false, false, CALM, 2, false, activity,
                DailySchedule.huntFactor(clock, NIGHT_START, NIGHT_END));
        if (a.mind.recovery() > 0 && length(a.x - a.homeX, a.z - a.homeZ) < 4) a.mind.arrivedHome();
        var before = a.mind.state();
        var state = a.hunter ? a.mind.step(observation, 10, routine) : a.mind.step(observation, 10, routine, plans.get(a.herd), a.id);
        // The first to run warns its herd, once.
        if (!a.hunter && state == BehaviorState.FLEE && before != BehaviorState.FLEE && visible)
            for (var mate : animals) if (mate != a && mate.herd == a.herd && gap(a, mate) < 24) mate.alarmTicks = 60;
        a.stamina.tick(state == BehaviorState.FLEE || state == BehaviorState.HUNT, 10);
        boolean urgent = attacked || pressing || danger || state == BehaviorState.FLEE || state == BehaviorState.DEFEND
                || state == BehaviorState.HUNT || before == BehaviorState.HUNT
                // The end of a flight or a fight belongs to the reaction.
                || before == BehaviorState.FLEE || before == BehaviorState.DEFEND;
        act(a, seen, distance, sleepTime, activity, result, day);
        state = a.mind.state();
        record(a, state, urgent, result);
        if (state == BehaviorState.FORAGE) a.ate[day] = true;
        if (state == BehaviorState.DRINK) a.drank[day] = true;
        if (state == BehaviorState.SLEEP) a.slept[day] = true;
        (a.hunter ? result.hunterTime : result.grazerTime).merge(state, 10L, Long::sum);
        if (!a.hunter && !night) { result.daylight += 10; if (state == BehaviorState.FORAGE) result.feeding += 10; }
        if (a.hunter && state != BehaviorState.SLEEP) {
            result.awake += 10;
            if (state == BehaviorState.ROAM || state == BehaviorState.REST || state == BehaviorState.ALERT) result.idle += 10;
        }
    }

    private void act(Animal a, Animal seen, double distance, boolean sleepTime, DailySchedule.Activity activity, Result result, int day) {
        double walk = 0.8, run = a.stamina.spent() ? 1.6 : a.hunter ? 4.4 : 3.2;
        switch (a.mind.state()) {
            case ROAM -> {
                if (a.hunter && sleepTime) { var tree = nearest(trees, a.homeX, a.homeZ); toward(a, tree.x, tree.z, walk); }
                else if (!a.hunter && activity == DailySchedule.Activity.FEED) { var patch = nearest(grass, a.x, a.z); toward(a, patch.x, patch.z, walk); }
                else wander(a, walk * 0.6);
            }
            case SEARCH -> {
                // As the goal adapter does: a hunter due to sleep looks for cover before anything else.
                if (sleepTime && a.mind.hunger() < 0.8) { var tree = nearest(trees, a.homeX, a.homeZ); toward(a, tree.x, tree.z, walk); break; }
                Animal quarry = null;
                // Its rounds keep to its own range.
                for (var other : animals) if (!other.hunter && length(other.x - a.homeX, other.z - a.homeZ) < 75
                        && (quarry == null || gap(a, other) < gap(a, quarry))) quarry = other;
                if (quarry == null) wander(a, walk); else toward(a, quarry.x, quarry.z, walk);
            }
            case SEEK_WATER -> { var pond = nearest(ponds, a.x, a.z); toward(a, pond.x, pond.z, walk * 1.4); }
            case RETURN_HOME -> toward(a, a.homeX, a.homeZ, walk * 1.4);
            case INVESTIGATE -> toward(a, a.lastX, a.lastZ, walk);
            case FLEE -> toward(a, a.x * 2 - a.lastX, a.z * 2 - a.lastZ, run);
            case REGROUP -> toward(a, a.homeX, a.homeZ, walk * 1.4);
            case HUNT, DEFEND -> {
                if (seen == null) break;
                toward(a, seen.x, seen.z, run);
                a.biteCooldown -= 10;
                // Prey takes a few bites to bring down, so most animals that are caught get away or fight.
                if (a.hunter && a.mind.state() == BehaviorState.HUNT && gap(a, seen) <= 2) {
                    a.mind.closedIn();
                    if (a.biteCooldown > 0) break;
                    a.biteCooldown = 30;
                    seen.struck = 10;
                    if (++seen.wounds < 4) break;
                    seen.wounds = 0;
                    a.mind.ate();
                    a.ate[day] = true;
                    result.kills++;
                    // The herd closes over the loss: the same animal stands in again, back on its home ground.
                    seen.x = seen.homeX; seen.z = seen.homeZ;
                } else if (a.hunter && gap(a, seen) <= 2) seen.struck = 10;
                else a.mind.closedIn();
            }
            default -> {}
        }
    }

    private void record(Animal a, BehaviorState state, boolean urgent, Result result) {
        if (state == a.state) { a.stateTicks += 10; return; }
        result.durations.add(a.stateTicks);
        result.changes++;
        if (urgent) result.urgent++;
        else {
            if (a.stateTicks < 60) result.quick++;
            if (state == a.previous && a.stateTicks < 200) result.flickers++;
        }
        a.previous = a.state;
        a.previousTicks = a.stateTicks;
        a.state = state;
        a.stateTicks = 10;
    }

    /** A hunter with hunger 0.6 sees prey at noon, 20 blocks off, for as long as it takes: ticks until it hunts. */
    private static int ticksToHunt() {
        var mind = new WildlifeMind(true, false, false);
        mind.restoreNeeds(0.6, 0.1, 0.1);
        var prey = new WildlifeMind.Observation(1, true, true, false, false, false, false, false, false, false, 1, false);
        var noon = new WildlifeMind.Routine(true, false, false, true, false, false, false, CALM, 2, false, DailySchedule.Activity.REST);
        for (int ticks = 10; ticks <= 12000; ticks += 10) if (mind.step(prey, 10, noon) == BehaviorState.HUNT) return ticks;
        return Integer.MAX_VALUE;
    }

    @Test void animalsLiveThreeDaysAsIfTheyMeantIt() {
        long started = System.nanoTime();
        var runs = new ArrayList<Result>();
        var report = new StringBuilder();
        for (long seed : new long[]{1, 7, 42}) {
            animals.clear(); herds.clear(); ponds.clear(); grass.clear(); trees.clear();
            var r = run(seed);
            runs.add(r);
            report.append(String.format(java.util.Locale.ROOT,
                    "seed %d: median %.1f s, under 3 s %.1f%%, back-and-forth %.1f%%, urgent changes %d of %d, grazers feed %.0f%% of daylight, "
                    + "hunters idle %.0f%%, kills %d, missed meals %d drinks %d sleeps %d%n  grazers %s%n  hunters %s%n",
                    seed, r.median, r.quickShare * 100, r.flickerShare * 100, r.urgent, r.changes, r.feedShare * 100,
                    r.idleShare * 100, r.kills, r.missedMeals, r.missedDrinks, r.missedSleeps, r.grazerTime, r.hunterTime));
        }
        int waited = ticksToHunt();
        report.append("hungry hunter, prey in sight at noon: hunts after ").append(waited == Integer.MAX_VALUE ? "never" : waited / 20.0 + " s")
                .append(String.format(java.util.Locale.ROOT, "%nrun time %.1f s%n", (System.nanoTime() - started) / 1e9));
        System.out.println(report);
        try {
            var out = java.nio.file.Path.of("build", "ecosystem.txt");
            java.nio.file.Files.createDirectories(out.getParent());
            java.nio.file.Files.writeString(out, report);
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        for (var r : runs) {
            assertTrue(r.median >= 8, "median state\n" + report);
            assertTrue(r.quickShare < 0.05, "states under 3 s\n" + report);
            assertTrue(r.flickerShare < 0.02, "back-and-forth\n" + report);
            assertEquals(0, r.missedMeals + r.missedDrinks + r.missedSleeps, "an animal missed a meal, a drink or a sleep\n" + report);
            assertTrue(r.feedShare >= 0.40 && r.feedShare <= 0.65, "feeding share\n" + report);
            assertTrue(r.idleShare < 0.40, "idle hunters\n" + report);
        }
        assertTrue(waited <= 1200, "hungry hunter by day\n" + report);
    }
}
