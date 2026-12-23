package eu.tango.scamscreener.marketguard.data;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarketRiskEvaluatorTest {

    @Test
    void warnsWhenShortAndLongAuctionAveragesDiverge() {
        assertEquals("Price trend: rising 30% vs. last month", MarketRiskEvaluator.auctionVolatility(1_300_000.0, 1_000_000.0));
        assertEquals("Price trend: falling 35% vs. last month", MarketRiskEvaluator.auctionVolatility(650_000.0, 1_000_000.0));
    }

    @Test
    void ignoresStableOrIncompleteAuctionAverages() {
        assertNull(MarketRiskEvaluator.auctionVolatility(1_200_000.0, 1_000_000.0));
        assertNull(MarketRiskEvaluator.auctionVolatility(1_000_000.0, null));
    }

    @Test
    void warnsAboutAWideSpreadAThinBookOrALowWeeklyTurnover() {
        assertTrue(MarketRiskEvaluator.hardToResell(new BazaarData.Product("Wide", 100.0, 80.0, 50_000L, 60_000L, 500_000L, 600_000L)));
        assertTrue(MarketRiskEvaluator.hardToResell(new BazaarData.Product("Thin", 100.0, 99.0, 99L, 60_000L, 500_000L, 600_000L)));
        assertTrue(MarketRiskEvaluator.hardToResell(new BazaarData.Product("Slow", 100.0, 99.0, 50_000L, 60_000L, 499L, 600_000L)));
    }

    @Test
    void ignoresLiquidBazaarProductAndMissingDepth() {
        assertFalse(MarketRiskEvaluator.hardToResell(new BazaarData.Product("Liquid", 100.0, 92.0, 400L, 60_000L, 3_000L, 600_000L)));
        assertFalse(MarketRiskEvaluator.hardToResell(new BazaarData.Product("Legacy Item", 100.0, 99.0)));
        assertFalse(MarketRiskEvaluator.hardToResell(null));
    }
}
