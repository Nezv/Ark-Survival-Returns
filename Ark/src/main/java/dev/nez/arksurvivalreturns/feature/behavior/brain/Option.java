package dev.nez.arksurvivalreturns.feature.behavior.brain;

import dev.nez.arksurvivalreturns.feature.behavior.BehaviorState;

/**
 * Everything an animal can decide to do. Each option shows as one {@link BehaviorState} ({@link #WATCH} shows as
 * ALERT, or THREATEN while it warns), lasts at least {@code minimum} ticks once chosen, and keeps a bonus that
 * fades over its {@code usual} length.
 *
 * <p>The rank orders the answers to a stimulus: 0 is the calm day, 1 is looking into something, 2 is acting on it.
 * A step up (or sideways at rank 2) never waits for a minimum: a stare turns into a charge at once.
 */
public enum Option {
    FLEE(BehaviorState.FLEE, 2, 100, 200),
    FIGHT(BehaviorState.DEFEND, 2, 0, 200),
    HUNT(BehaviorState.HUNT, 2, 200, 400),
    GO_HOME(BehaviorState.RETURN_HOME, 2, 200, 300),
    WATCH(BehaviorState.ALERT, 1, 80, 160),
    INVESTIGATE(BehaviorState.INVESTIGATE, 1, 100, 160),
    EAT_CARCASS(BehaviorState.FEED, 0, 0, 200),
    GRAZE(BehaviorState.FORAGE, 0, 160, 600),
    DRINK(BehaviorState.DRINK, 0, 160, 300),
    SEEK_WATER(BehaviorState.SEEK_WATER, 0, 0, 200),
    SLEEP(BehaviorState.SLEEP, 0, 1200, 6000),
    REST(BehaviorState.REST, 0, 600, 1800),
    REGROUP(BehaviorState.REGROUP, 0, 0, 200),
    PATROL(BehaviorState.SEARCH, 0, 120, 600),
    LOAF(BehaviorState.ROAM, 0, 120, 400);

    private final BehaviorState state;
    private final int rank, minimum, usual;

    Option(BehaviorState state, int rank, int minimum, int usual) {
        this.state = state; this.rank = rank; this.minimum = minimum; this.usual = usual;
    }

    public BehaviorState state() { return state; }
    public int rank() { return rank; }
    /** Ticks a chosen option lasts unless something urgent happens or it stops being possible. */
    public int minimum() { return minimum; }
    /** Ticks over which the commitment bonus fades. */
    public int usual() { return usual; }
}
