package dev.nez.arksurvivalreturns.feature.spawn;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import dev.nez.arksurvivalreturns.feature.creature.Species;
import org.jspecify.annotations.Nullable;

/** Group counts, independent of bodies, chunk loading and the source of randomness. */
public final class SpeciesDraw {
    private final Map<Species, Integer> local = new EnumMap<>(Species.class);
    private final Map<Species, Integer> adjacent = new EnumMap<>(Species.class);

    public void add(Species species, boolean here) {
        (here ? local : adjacent).merge(species, 1, Integer::sum);
    }

    public int groups(Species species) { return local.getOrDefault(species, 0); }

    public int groups(WildClass kind) {
        int total = 0;
        for (var e : local.entrySet()) if (WildClass.of(e.getKey()) == kind) total += e.getValue();
        return total;
    }

    public double weight(Species species) {
        double n = 1.0 + groups(species) + adjacent.getOrDefault(species, 0);
        return species.weight / (n * n);
    }

    /** Pool is one class before temporary constraints such as space and food. */
    int limit(List<Species> pool) {
        if (pool.size() < 4) return Integer.MAX_VALUE;
        int cap = Math.max(1, 3 * (groups(WildClass.of(pool.getFirst())) + 1) / 10);
        for (Species s : pool) if (groups(s) < cap) return cap;
        // Four species with one group apiece cannot add a fifth at 30%.
        return cap + 1;
    }

    /** A unit roll in [0,1). The caller adds the group only if placement succeeds. */
    public @Nullable Species pick(List<Species> pool, Predicate<Species> fits, double roll) {
        int cap = limit(pool);
        double total = 0;
        double[] weights = new double[pool.size()];
        for (int i = 0; i < pool.size(); i++) {
            Species s = pool.get(i);
            if (groups(s) < cap && fits.test(s)) total += weights[i] = weight(s);
        }
        roll *= total;
        for (int i = 0; i < pool.size(); i++) if ((roll -= weights[i]) < 0) return pool.get(i);
        return null;
    }
}
