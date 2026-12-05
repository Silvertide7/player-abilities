package net.silvertide.player_abilities;

import net.silvertide.player_abilities.api.AbilityResourceAmount;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AbilityResourceAmountTest {
    @Test
    void fractionsResolveAgainstMaxValue() {
        assertEquals(10, AbilityResourceAmount.TENTH.resolve(100));
        assertEquals(25, AbilityResourceAmount.QUARTER.resolve(100));
        assertEquals(50, AbilityResourceAmount.HALF.resolve(100));
        assertEquals(75, AbilityResourceAmount.THREE_QUARTERS.resolve(100));
        assertEquals(100, AbilityResourceAmount.FULL.resolve(100));
    }

    @Test
    void fractionsRoundToNearestPointAndNeverBelowOne() {
        assertEquals(3, AbilityResourceAmount.QUARTER.resolve(10));
        assertEquals(2, AbilityResourceAmount.QUARTER.resolve(9));
        assertEquals(Integer.MAX_VALUE, AbilityResourceAmount.FULL.resolve(Integer.MAX_VALUE));
        assertEquals(1, AbilityResourceAmount.TENTH.resolve(4));
        assertEquals(1, AbilityResourceAmount.TENTH.resolve(1));
    }

    @Test
    void flatValuesAreCappedAtMaxValue() {
        assertEquals(20, AbilityResourceAmount.flat(20).resolve(100));
        assertEquals(10, AbilityResourceAmount.flat(20).resolve(10));
        assertEquals(0, AbilityResourceAmount.NONE.resolve(10));
    }

    @Test
    void onlyAnEmptyAmountIsNone() {
        assertTrue(AbilityResourceAmount.NONE.isNone());
        assertFalse(AbilityResourceAmount.flat(1).isNone());
        assertFalse(AbilityResourceAmount.TENTH.isNone());
    }

    @Test
    void invalidAmountsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> AbilityResourceAmount.flat(-1));
        assertThrows(IllegalArgumentException.class, () -> new AbilityResourceAmount(0, 1.5f));
        assertThrows(IllegalArgumentException.class, () -> new AbilityResourceAmount(0, -0.5f));
        assertThrows(IllegalArgumentException.class, () -> new AbilityResourceAmount(5, 0.5f));
    }
}
