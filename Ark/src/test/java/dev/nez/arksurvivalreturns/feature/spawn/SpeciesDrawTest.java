package dev.nez.arksurvivalreturns.feature.spawn;

import java.util.Arrays;
import java.util.Random;
import dev.nez.arksurvivalreturns.feature.creature.Species;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SpeciesDrawTest {
    @Test void brushland() {
        var brush = new BiomeProfile("brushland", BiomeProfile.Type.SHRUBLAND, BiomeProfile.Climate.HOT,
                BiomeProfile.Moisture.DRY, false, false, BiomeProfile.TreeCover.OPEN);
        var grazers = Arrays.stream(Species.values()).filter(s -> s.weight > 0 && s.livesAt(2)
                && WildClass.of(s) == WildClass.GRAZER && SpeciesRange.lives(s, brush)).toList();
        var hunters = Arrays.stream(Species.values()).filter(s -> s.weight > 0 && s.livesAt(2)
                && WildClass.of(s) == WildClass.HUNTER && SpeciesRange.lives(s, brush)).toList();
        for (int seed : new int[]{1, 42, 12345}) {
            var random = new Random(seed);
            var draw = new SpeciesDraw();
            for (int i = 0; i < 38; i++) {
                Species next = draw.pick(i < 28 ? grazers : hunters, s -> true, random.nextDouble());
                assertNotNull(next);
                draw.add(next, true);
            }
            assertTrue(Arrays.stream(Species.values()).filter(s -> draw.groups(s) > 0).count() >= 6, grazers.toString());
            for (Species s : grazers) assertTrue(draw.groups(s) <= 0.3 * 28);
            for (Species s : hunters) assertTrue(draw.groups(s) <= 0.3 * 10);
        }
    }

    @Test void neighboursAffectWeightOnly() {
        var draw = new SpeciesDraw();
        draw.add(Species.PARASAUR, true);
        draw.add(Species.PARASAUR, false);
        assertEquals(1, draw.groups(Species.PARASAUR));
        assertEquals(Species.PARASAUR.weight / 9.0, draw.weight(Species.PARASAUR));
    }

    @Test void packsShareTheDailyPreyLoss() {
        var c = new BoundedLife.Census(false, 100, 1);
        c.add(Species.PARASAUR, 10);
        c.add(Species.VELOCIRAPTOR, 3);
        c.pressure[BoundedLife.Role.HUNTER.ordinal()] = 0.5;
        c.hunted[BoundedLife.Role.GRAZER.ordinal()] = 0.5;
        assertEquals(10 * 0.02 * BoundedLife.tempo(Species.PARASAUR) * 0.5,
                HuntOdds.perDay(c, Species.VELOCIRAPTOR, 2, 0.02)
                + HuntOdds.perDay(c, Species.VELOCIRAPTOR, 1, 0.02), 1e-10);
    }
}
