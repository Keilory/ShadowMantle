package com.keilory.shadowmantle.chocolatefactory;

import com.keilory.shadowmantle.chocolatefactory.ChocolateFactoryRabbitParser.Rabbit;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ChocolateFactoryRabbitParserTest {

    @Test
    void parsesBracketedRabbitLevel() {
        assertEquals(28, ChocolateFactoryRabbitParser.parseLevel(List.of("Rabbit Bro", "[28]")));
    }

    @Test
    void readsBracketedLevelFromRabbitDisplayNameBeforeTooltipValues() {
        assertEquals(28, ChocolateFactoryRabbitParser.parseLevel(
                "Rabbit Bro [28]", List.of("Cost", "[1,250] Chocolate")));
    }

    @Test
    void parsesUnbracketedCostFromActualChocolateFactoryTooltip() {
        assertEquals(188_496.0, ChocolateFactoryRabbitParser.parseCost(List.of(
                "Employee",
                "Rabbit Bro is an Assistant to the regional manager. They are now able to produce +106 Chocolate per second!",
                "PROMOTE -> [107] Assistant",
                "+107 per second",
                "",
                "Cost",
                "188,496 Chocolate",
                "Click to promote!"
        )));
    }

    @Test
    void parsesBracketedCostIfTheServerUsesThatVariant() {
        assertEquals(1_250.0,
                ChocolateFactoryRabbitParser.parseCost(List.of("Cost", "[1,250] Chocolate")));
    }

    @Test
    void parsesAbbreviatedCost() {
        assertEquals(1_250_000.0,
                ChocolateFactoryRabbitParser.parseCost(List.of("Cost", "1.25m Chocolate")));
    }

    @Test
    void ranksByCheapestUpgradeWhenEveryPromotionAddsOneChocolatePerSecond() {
        Rabbit bro = new Rabbit(28, 1, "Rabbit Bro", 106, 188_496.0);
        Rabbit cousin = new Rabbit(29, 2, "Rabbit Cousin", 80, 200_000.0);
        Rabbit sis = new Rabbit(30, 3, "Rabbit Sis", 60, 250_000.0);

        Rabbit best = ChocolateFactoryRabbitParser.bestRabbit(List.of(bro, cousin, sis), Set.of());

        assertEquals(bro, best);
    }

    @Test
    void ignoresItemsWithoutAParsedCost() {
        Rabbit noCost = new Rabbit(28, 1, "Rabbit Bro", 20, null);

        assertNull(ChocolateFactoryRabbitParser.bestRabbit(List.of(noCost), Set.of()));
    }

    @Test
    void skipsSlotsThatDidNotRespondToAnUpgradeAttempt() {
        Rabbit bro = new Rabbit(28, 1, "Rabbit Bro", 20, 120.0);
        Rabbit cousin = new Rabbit(29, 2, "Rabbit Cousin", 18, 180.0);

        assertEquals(cousin, ChocolateFactoryRabbitParser.bestRabbit(List.of(bro, cousin), Set.of(28)));
    }
}
