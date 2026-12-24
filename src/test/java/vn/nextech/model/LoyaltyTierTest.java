package vn.nextech.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LoyaltyTierTest {
    @Test
    void silverAppliesBelowTenMillion() {
        assertEquals(LoyaltyTier.SILVER, LoyaltyTier.forAnnualSpend(0));
        assertEquals(LoyaltyTier.SILVER, LoyaltyTier.forAnnualSpend(9_999_999));
        assertEquals(100, LoyaltyTier.SILVER.pointsMultiplierPercent());
    }

    @Test
    void goldStartsAtTenMillionAndEndsBeforeThirtyMillion() {
        assertEquals(LoyaltyTier.GOLD, LoyaltyTier.forAnnualSpend(10_000_000));
        assertEquals(LoyaltyTier.GOLD, LoyaltyTier.forAnnualSpend(29_999_999));
        assertEquals(120, LoyaltyTier.GOLD.pointsMultiplierPercent());
    }

    @Test
    void diamondStartsAtThirtyMillion() {
        assertEquals(LoyaltyTier.DIAMOND, LoyaltyTier.forAnnualSpend(30_000_000));
        assertEquals(LoyaltyTier.DIAMOND, LoyaltyTier.forAnnualSpend(100_000_000));
        assertEquals(150, LoyaltyTier.DIAMOND.pointsMultiplierPercent());
        assertNull(LoyaltyTier.DIAMOND.nextTier());
    }
}
