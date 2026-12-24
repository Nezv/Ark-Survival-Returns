package dev.nez.arksurvivalreturns.feature.behavior.brain;

import dev.nez.arksurvivalreturns.feature.behavior.DailySchedule;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * One plan for a herd or pack, from its members' needs and the hour: what they are about, who leads and who keeps
 * watch. Keep one instance per group and call {@link #plan} at each decision; the activity holds for at least 30 s.
 * Hand the plan to {@code WildlifeMind.step(observation, ticks, routine, plan, ownUuid)}, which pulls the member's
 * matching option up, so members drift to water or grass together without being ordered.
 */
public final class HerdMind {
    public enum Activity { GRAZE, DRINK, REST, SLEEP, ROAM, HUNT }

    public record Member(UUID id, int level, double hunger, double thirst, double fatigue) {}

    /**
     * @param strength  how much the herd wants it, 0 to 1
     * @param leader    the highest level, ties by UUID; null for an empty group
     * @param sentinels the members keeping watch while the others graze
     */
    public record Plan(Activity activity, double strength, UUID leader, Set<UUID> sentinels) {
        public boolean sentinel(UUID id) { return sentinels.contains(id); }
    }

    private final boolean hunters;
    private Activity activity;
    private double strength;
    private long since;

    public HerdMind(boolean hunters) { this.hunters = hunters; }

    public Plan plan(List<Member> members, DailySchedule.Activity hour, long gameTime) {
        if (members.isEmpty()) return new Plan(Activity.ROAM, 0, null, Set.of());
        if (activity == null || gameTime - since >= BrainTuning.PLAN_TICKS || gameTime < since) choose(members, hour, gameTime);
        var leader = members.stream().min(Comparator.comparingInt((Member m) -> -m.level()).thenComparing(Member::id)).get().id();
        return new Plan(activity, strength, leader, sentinels(members, gameTime));
    }

    private void choose(List<Member> members, DailySchedule.Activity hour, long gameTime) {
        double hunger = members.stream().mapToDouble(Member::hunger).average().orElse(0);
        double thirst = members.stream().mapToDouble(Member::thirst).average().orElse(0);
        double fatigue = members.stream().mapToDouble(Member::fatigue).average().orElse(0);
        activity = Activity.ROAM;
        strength = BrainTuning.LOAF;
        consider(Activity.SLEEP, hour == DailySchedule.Activity.SLEEP ? 0.9 : 0);
        consider(Activity.DRINK, 0.7 * thirst + (hour == DailySchedule.Activity.DRINK ? 0.35 : 0));
        consider(Activity.REST, 0.7 * fatigue + (hour == DailySchedule.Activity.REST ? 0.45 : 0));
        if (hunters) consider(Activity.HUNT, 0.9 * hunger + (hour == DailySchedule.Activity.HUNT ? 0.2 : 0));
        else consider(Activity.GRAZE, 0.3 * hunger + (hour == DailySchedule.Activity.FEED ? 0.5 : 0));
        since = gameTime;
    }

    private void consider(Activity option, double score) {
        if (score > strength) { activity = option; strength = Curves.clamp(score); }
    }

    /** About one in seven of a grazing herd, a different few every 20 s. A herd of fewer than four posts none. */
    private Set<UUID> sentinels(List<Member> members, long gameTime) {
        if (hunters || activity != Activity.GRAZE || members.size() < 4) return Set.of();
        int count = Math.max(1, (int) Math.round(members.size() * BrainTuning.SENTINEL_SHARE));
        var order = new ArrayList<>(members.stream().map(Member::id).sorted().toList());
        int first = (int) Math.floorMod(Math.floorDiv(gameTime, (long) BrainTuning.SENTINEL_TICKS) * count, (long) order.size());
        return java.util.stream.IntStream.range(0, count).mapToObj(i -> order.get((first + i) % order.size())).collect(Collectors.toSet());
    }
}
