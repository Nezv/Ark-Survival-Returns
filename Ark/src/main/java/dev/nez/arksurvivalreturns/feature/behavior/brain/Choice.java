package dev.nez.arksurvivalreturns.feature.behavior.brain;

/** Commitment: whether the best-scoring option may take over from the one that is running. */
public final class Choice {
    /**
     * @param running      the option being carried out, or null when nothing holds the animal
     * @param age          ticks it has run
     * @param possible     whether it can still be carried out: the grass, water or prey is still there
     * @param runningScore its score this step, or negative when the need behind it is met
     * @param urgent       a blow, a pressing threat, danger or a parching thirst: minimums do not count
     */
    public static boolean switches(Option running, int age, boolean possible, double runningScore,
            Option best, double bestScore, boolean urgent) {
        if (running == null || running == best || !possible || urgent) return true;
        if (running.rank() > 0 && best.rank() >= running.rank() && (running.rank() > 1 || best.rank() > 1)) return true;
        if (running == Option.SEEK_WATER && best == Option.DRINK) return true;
        // Nothing of the calm day is worth finishing past the range: the animal starts for home at once.
        if (running.rank() == 0 && best == Option.GO_HOME) return true;
        if (age < running.minimum()) return false;
        if (runningScore < 0) return true;
        double bonus = BrainTuning.BONUS * Math.max(0, 1 - age / (double) running.usual());
        return bestScore > runningScore + bonus + BrainTuning.MARGIN;
    }

    private Choice() {}
}
