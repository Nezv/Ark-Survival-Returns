package dev.nez.arksurvivalreturns.feature.carcass;

/** The decisions about a carcass that need no world: its food, the share of loot left on it and its age. */
public final class CarcassRules {
    /** The share of the loot left that a hand without a knife or an axe gets out of a carcass. */
    public static final double BARE_SHARE = 0.5;
    public static final int TICKS_PER_MINUTE = 1200;

    /** Food units in a fresh carcass: the species' base health. */
    public static double startFood(double baseHealth) { return Math.max(0, baseHealth); }

    /** The units really eaten of a bite of this size: never more than is left, never less than nothing. */
    public static double eaten(double food, double units) {
        return Double.isNaN(units) ? 0 : Math.max(0, Math.min(food, units));
    }

    /** The share of the carcass still on it, 0 to 1. */
    public static double share(double food, double start) {
        return start <= 0 ? 0 : Math.clamp(food / start, 0, 1);
    }

    /** How many of a stack of the normal drops a player gets: what is left, halved without a knife or an axe, rounded. */
    public static int lootCount(int count, double share, boolean bladed) {
        return (int) Math.round(count * share * (bladed ? 1 : BARE_SHARE));
    }

    /** Whether the carcass has rotted away. Times are game ticks. */
    public static boolean rotted(long now, long diedAt, int lifetimeMinutes) {
        return now - diedAt >= (long) lifetimeMinutes * TICKS_PER_MINUTE;
    }

    private CarcassRules() {}
}
