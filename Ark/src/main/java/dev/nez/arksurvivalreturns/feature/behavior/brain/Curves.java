package dev.nez.arksurvivalreturns.feature.behavior.brain;

/** Response curves: how strongly a need or a measure is felt, from 0 to 1. */
public final class Curves {
    /** S-shaped around {@code middle}: faint below, urgent above; {@code steepness} sharpens the knee. */
    public static double logistic(double value, double middle, double steepness) {
        return 1 / (1 + Math.exp(-steepness * (value - middle)));
    }

    /** 0 at {@code from} and below, 1 at {@code to} and above, straight between. */
    public static double linear(double value, double from, double to) {
        return clamp((value - from) / (to - from));
    }

    /** 1 at {@code peak}, falling off on both sides over about {@code width}. */
    public static double bell(double value, double peak, double width) {
        double off = (value - peak) / width;
        return Math.exp(-off * off);
    }

    public static double clamp(double value) { return Double.isFinite(value) ? Math.max(0, Math.min(1, value)) : 0; }

    private Curves() {}
}
