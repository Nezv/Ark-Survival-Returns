package dev.nez.arksurvivalreturns.feature.spawn;

import dev.nez.arksurvivalreturns.feature.creature.Species;

/** Expected successful hunts, using the same prey risk and attribution as the register. */
public final class HuntOdds {
    private HuntOdds() {}

    /**
     * Expected kills per wildlife day for one loaded pack of {@code members} hunters already
     * included in {@code census} (from {@link BoundedLife#of}). Pass Config.BOUNDED_KILL.get()
     * for kill. Multiply by elapsed wildlife days once per pack, not per member. This is a rate,
     * possibly above one, not the chance per tick or per attack. Sum over all packs to recover
     * the census's expected daily prey losses before age, movement and changes in membership.
     */
    public static double perDay(BoundedLife.Census census, Species hunter, int members, double kill) {
        if (!hunter.predator || members <= 0 || census.alive(hunter) == 0) return 0;
        double hunts = 0;
        for (var prey : Species.values()) {
            int count = census.alive(prey);
            if (count == 0) continue;
            int role = BoundedLife.role(prey).ordinal();
            double share = census.weight(hunter, members, role);
            if (share <= 0 || census.hunted[role] <= 0) continue;
            double total = 0;
            for (var species : Species.values()) total += census.weight(species, census.alive(species), role);
            hunts += count * Math.min(1, kill * BoundedLife.tempo(prey) * census.hunted[role]) * share / total;
        }
        return hunts;
    }
}
