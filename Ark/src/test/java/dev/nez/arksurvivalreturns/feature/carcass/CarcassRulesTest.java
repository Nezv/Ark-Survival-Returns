package dev.nez.arksurvivalreturns.feature.carcass;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CarcassRulesTest {
    @Test void aBiteNeverTakesMoreThanIsLeft() {
        double start = CarcassRules.startFood(40);
        assertEquals(40, start);
        assertEquals(15, CarcassRules.eaten(start, 15));
        assertEquals(40, CarcassRules.eaten(start, 1000));
        assertEquals(0, CarcassRules.eaten(start, -5));
        assertEquals(0, CarcassRules.eaten(start, Double.NaN));
        assertEquals(0, CarcassRules.eaten(0, 5));
    }

    @Test void lootFollowsTheFoodLeftAndTheHand() {
        assertEquals(1, CarcassRules.share(40, 40));
        assertEquals(0.5, CarcassRules.share(20, 40));
        assertEquals(0, CarcassRules.share(5, 0));
        assertEquals(8, CarcassRules.lootCount(8, 1, true));
        assertEquals(4, CarcassRules.lootCount(8, 0.5, true));
        assertEquals(4, CarcassRules.lootCount(8, 1, false));
        assertEquals(2, CarcassRules.lootCount(8, 0.5, false));
        assertEquals(1, CarcassRules.lootCount(1, 1, false), "A half rounds up");
        assertEquals(0, CarcassRules.lootCount(3, 0.1, true));
    }

    @Test void itRotsAtTheEndOfItsLifetime() {
        assertFalse(CarcassRules.rotted(100 + 11999, 100, 10));
        assertTrue(CarcassRules.rotted(100 + 12000, 100, 10));
    }
}
