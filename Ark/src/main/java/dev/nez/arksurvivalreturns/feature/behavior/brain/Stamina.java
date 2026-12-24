package dev.nez.arksurvivalreturns.feature.behavior.brain;

/**
 * A sprint's reserve, from 1 (fresh) to 0 (spent): about 25 s of sprinting for a hunter and 35 s for a grazer,
 * back in about 40 s. The body calls {@link #tick} every decision and hands {@link #value} to the mind.
 */
public final class Stamina {
    private final int sprint;
    private double value = 1;

    public Stamina(boolean hunter) { sprint = hunter ? BrainTuning.HUNTER_SPRINT : BrainTuning.GRAZER_SPRINT; }

    public void tick(boolean sprinting, int ticks) {
        value = Curves.clamp(value + (sprinting ? -ticks / (double) sprint : ticks / (double) BrainTuning.STAMINA_RECOVERY));
        if (value < 1.0E-9) value = 0;
    }

    public double value() { return value; }
    public boolean spent() { return value == 0; }

    /** A spent hunter lets its prey go unless it is all but caught. */
    public static boolean givesUp(double stamina, double preyDistance) {
        return stamina <= 0 && preyDistance > BrainTuning.CLOSE_PREY;
    }
}
