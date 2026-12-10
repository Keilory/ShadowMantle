package com.keilory.shadowmantle.bazaar;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DungeonChestCalculatorTest {
    @Test
    void calculatesProfitWhenEveryCostIsKnown() {
        assertEquals(75.0, DungeonChestCalculator.calculateNetProfit(
                150.0, 50.0, 25.0, true, false, false));
    }

    @Test
    void doesNotAssumeAnUnknownChestIsFree() {
        assertTrue(Double.isNaN(DungeonChestCalculator.calculateNetProfit(
                150.0, Double.NaN, 0.0, false, false, false)));
    }

    @Test
    void doesNotAssumeAnUnknownKeyIsFree() {
        assertTrue(Double.isNaN(DungeonChestCalculator.calculateNetProfit(
                150.0, 50.0, 0.0, true, true, false)));
    }

    @Test
    void doesNotRankAChestWhenAnyRewardHasNoSellPrice() {
        assertTrue(Double.isNaN(DungeonChestCalculator.calculateNetProfit(
                150.0, 50.0, 0.0, false, false, true)));
    }

    @Test
    void treatsZeroSellPriceAsAValidBazaarPrice() {
        BazaarPrice price = new BazaarPrice(
                "TEST_ITEM", "Test Item", 10.0, 0.0, 1L, BazaarPriceSource.BAZAAR);

        assertEquals(0.0, DungeonChestCalculator.resolveBazaarPrice(price, true));
    }

    @Test
    void reportsMissingOnlyWhenTheItemHasNoBazaarDatabaseEntry() {
        BazaarPrice knownItemWithoutSellValue = new BazaarPrice(
                "TEST_ITEM", "Test Item", 10.0, null, 1L, BazaarPriceSource.BAZAAR);

        assertEquals(0.0, DungeonChestCalculator.resolveBazaarPrice(knownItemWithoutSellValue, true));
        org.junit.jupiter.api.Assertions.assertNull(
                DungeonChestCalculator.resolveBazaarPrice(null, true));
    }

    @Test
    void calculatesProfitWhenKnownRewardsHaveZeroSellValue() {
        assertEquals(-50.0, DungeonChestCalculator.calculateNetProfit(
                0.0, 50.0, 0.0, false, false, false));
    }

    @Test
    void acceptsAZeroBazaarBuyPriceForDungeonChestKeys() {
        BazaarPrice key = new BazaarPrice(
                "DUNGEON_CHEST_KEY", "Dungeon Chest Key", 0.0, 5.0, 1L, BazaarPriceSource.BAZAAR);

        assertEquals(0.0, DungeonChestCalculator.resolveBazaarPrice(key, false));
        assertEquals(50.0, DungeonChestCalculator.calculateNetProfit(
                100.0, 50.0, 0.0, true, false, false));
    }
}
