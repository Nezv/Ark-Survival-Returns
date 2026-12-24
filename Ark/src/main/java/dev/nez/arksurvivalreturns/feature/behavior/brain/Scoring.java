package dev.nez.arksurvivalreturns.feature.behavior.brain;

import static dev.nez.arksurvivalreturns.feature.behavior.brain.BrainTuning.*;

/** How much each need is worth acting on right now. Pure functions of needs, hour and personality. */
public final class Scoring {
    /**
     * The wish to hunt: hunger times the hour, scaled by the prey's worth (0.5 is ordinary) and the animal's
     * appetite and boldness. Never zero for a hungry hunter, whatever the hour.
     */
    public static double huntWish(double hunger, double hourFactor, double preyValue, Personality who) {
        return Curves.clamp(hunger * hourFactor * (0.7 + 0.6 * preyValue) * who.appetite() * who.boldness());
    }

    /** Whether to take up, or keep up, a hunt of the prey in sight. */
    public static boolean wantsHunt(double hunger, double wish, double preyValue, boolean player, boolean running) {
        if (preyValue <= WORTHLESS_PREY) return false;
        if (running) return hunger > HUNT_HUNGER_STOP;
        if (player) return hunger >= PLAYER_HUNGER;
        return hunger >= STARVING || wish >= HUNT_WISH_START;
    }

    public static double hunt(double wish) { return HUNT + HUNT_WISH * wish; }
    /** Searching is calm-day business: never worth more than an answer to something sensed. */
    public static double patrol(double wish) { return Math.min(PATROL + PATROL_WISH * wish, LINGER - 0.01); }
    public static double drink(double thirst) { return DRINK + THIRST_PULL * Curves.logistic(thirst, THIRST_MIDDLE, THIRST_STEEPNESS); }
    public static double seekWater(double thirst) { return SEEK_WATER + THIRST_PULL * Curves.logistic(thirst, THIRST_MIDDLE, THIRST_STEEPNESS); }
    public static double graze(double hunger, Personality who) { return GRAZE + GRAZE_HUNGER * Curves.clamp(hunger * who.appetite()); }
    public static double carcass(double hunger, double carcass) { return CARCASS + CARCASS_HUNGER * Curves.clamp(hunger) * Curves.linear(carcass, 0, 1); }

    /** Lying up; a hunter with hunting on its mind lies up less readily. */
    public static double rest(double fatigue, double huntWish) {
        return REST + REST_FATIGUE * fatigue - Math.max(0, huntWish - REST_WISH);
    }

    private Scoring() {}
}
