package dev.nez.arksurvivalreturns.feature.behavior.brain;

/** Every number of the decision model. Scores are 0 to 1; times are ticks (20 per second). */
public final class BrainTuning {
    public static final double PERSONALITY = 0.15;

    // Commitment.
    public static final double BONUS = 0.15, MARGIN = 0.08;
    public static final double URGENT_THIRST = 0.95;

    // Answers to a stimulus. Their conditions decide whether they are on the table; the score orders them.
    public static final double CORNERED = 0.99, ESCAPE = 0.97, NIGHT_HERD = 0.96, PROVOKED = 0.95, GO_HOME = 0.92,
            LOST_FLEE = 0.90, INTRUDER = 0.85, HUNT = 0.75, HUNT_WISH = 0.20, WARN = 0.74, INVESTIGATE = 0.72,
            NOTICE = 0.70, MEAL = 0.68, REGROUP = 0.66, WARY = 0.64, LINGER = 0.62;

    // The calm day.
    public static final double SENTINEL = 0.80, SLEEP = 0.75, LOAF = 0.20;
    public static final double DRINK = 0.55, SEEK_WATER = 0.50, THIRST_PULL = 0.30, THIRST_MIDDLE = 0.6, THIRST_STEEPNESS = 10;
    public static final double GRAZE = 0.45, GRAZE_HUNGER = 0.25;
    public static final double REST = 0.45, REST_FATIGUE = 0.20, REST_WISH = 0.25;
    public static final double CARCASS = 0.50, CARCASS_HUNGER = 0.30;
    public static final double PATROL = 0.30, PATROL_WISH = 0.50;

    // Needs with two thresholds: start high, stop low.
    public static final double GRAZE_START = 0.4, GRAZE_STOP = 0.1, DRINK_START = 0.6, DRINK_STOP = 0.1,
            REST_START = 0.7, REST_STOP = 0.05, PATROL_START = 0.22, PATROL_STOP = 0.12,
            CARCASS_START = 0.25, CARCASS_STOP = 0.1;

    // Hunting.
    public static final double NIGHT_FACTOR = 1, TWILIGHT_FACTOR = 0.9, DAY_FACTOR = 0.6;
    /** Hunger times the hour (times the prey's worth and the animal's own drive) at which a hunt is worth it. */
    public static final double HUNT_WISH_START = 0.36, HUNT_HUNGER_STOP = 0.15;
    /** From here a hunter hunts at any hour and does not sleep it off. */
    public static final double STARVING = 0.8;
    public static final double PLAYER_HUNGER = 0.25;
    /** Fatigue under which a starving hunter stays up: falling asleep takes more than staying asleep. */
    public static final double WAKE_FATIGUE = 0.5, DOZE_FATIGUE = 0.7;
    public static final double WORTHLESS_PREY = 0.05;

    // Ticks of warning before a hunt and before a charge at an intruder.
    public static final int HUNT_WARNING = 40, INTRUDER_WARNING = 60;
    /** Combat that gets nowhere is given up; with stamina reported, the sprint runs out first. */
    public static final int CHASE_LIMIT = 300, STAMINA_CHASE_LIMIT = 600;

    /** Ticks a kill is eaten: the hunter stays on it instead of walking off at once. */
    public static final int MEAL_TICKS = 400;

    // Stamina.
    public static final int HUNTER_SPRINT = 500, GRAZER_SPRINT = 700, STAMINA_RECOVERY = 800;
    public static final double HUNT_STAMINA = 0.3, CLOSE_PREY = 6;

    // Herds.
    public static final int PLAN_TICKS = 600, SENTINEL_TICKS = 400;
    public static final double SENTINEL_SHARE = 0.15, HERD_PULL = 0.25;

    private BrainTuning() {}
}
