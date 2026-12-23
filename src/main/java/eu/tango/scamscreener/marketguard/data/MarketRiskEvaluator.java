package eu.tango.scamscreener.marketguard.data;

public final class MarketRiskEvaluator {
    private static final double AUCTION_AVERAGE_SHIFT = 0.30;
    private static final double BAZAAR_SPREAD = 0.15;
    private static final long BAZAAR_BOOK_SIDE = 100L;
    private static final long BAZAAR_WEEKLY_TURNOVER = 500L;

    private MarketRiskEvaluator() {}

    /** The warning text, or null when the averages are missing or close to each other. */
    public static String auctionVolatility(Double average7d, Double average30d) {
        if (!positive(average7d) || !positive(average30d)) {
            return null;
        }

        double change = (average7d - average30d) / average30d;
        if (Math.abs(change) < AUCTION_AVERAGE_SHIFT) {
            return null;
        }

        String direction = change > 0.0 ? "rising" : "falling";
        return "Price trend: " + direction + " " + Math.round(Math.abs(change) * 100.0) + "% vs. last month";
    }

    public static boolean hardToResell(BazaarData.Product product) {
        if (product == null) {
            return false;
        }

        if (Double.isFinite(product.buy()) && Double.isFinite(product.sell()) && product.buy() > 0.0 && product.sell() >= 0.0
                && Math.max(0.0, product.buy() - product.sell()) / product.buy() >= BAZAAR_SPREAD) {
            return true;
        }
        if (nonNegative(product.buyVolume()) && nonNegative(product.sellVolume())
                && Math.min(product.buyVolume(), product.sellVolume()) < BAZAAR_BOOK_SIDE) {
            return true;
        }
        return nonNegative(product.buyMovingWeek()) && nonNegative(product.sellMovingWeek())
                && Math.min(product.buyMovingWeek(), product.sellMovingWeek()) < BAZAAR_WEEKLY_TURNOVER;
    }

    private static boolean positive(Double value) {
        return value != null && Double.isFinite(value) && value > 0.0;
    }

    private static boolean nonNegative(Long value) {
        return value != null && value >= 0L;
    }
}
