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
}
