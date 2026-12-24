package dev.nez.arksurvivalreturns.feature.behavior.brain;

import java.util.SplittableRandom;

/**
 * What makes one animal of a species differ from the next, each about 1 and at most {@link BrainTuning#PERSONALITY}
 * either way. The seed is anything stable for the animal (its UUID bits), so it is the same after a reload.
 *
 * @param boldness    shorter warnings, readier to hunt
 * @param appetite    feels hunger more: grazes and hunts sooner
 * @param sociability follows the herd's plan more
 */
public record Personality(double boldness, double appetite, double sociability) {
    public static final Personality NEUTRAL = new Personality(1, 1, 1);

    public static Personality of(long seed) {
        var random = new SplittableRandom(seed);
        return new Personality(trait(random), trait(random), trait(random));
    }

    private static double trait(SplittableRandom random) {
        return 1 + (random.nextDouble() * 2 - 1) * BrainTuning.PERSONALITY;
    }
}
