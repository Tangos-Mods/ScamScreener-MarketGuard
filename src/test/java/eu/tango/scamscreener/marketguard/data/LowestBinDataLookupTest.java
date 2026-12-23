package eu.tango.scamscreener.marketguard.data;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import eu.tango.scamscreener.marketguard.compat.ScamScreenerBlacklistCompat;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

class LowestBinDataLookupTest {

    @AfterEach
    void resetState() {
        LowestBinData.resetForTests();
    }

    @Test
    void returnsFreshCachedValue() throws Exception {
        JsonObject snapshot = new JsonObject();
        snapshot.add("FANCY_LEGGINGS", product(123.0, 150.0, 175.0, "57ad19ca639f412daee5765f87874e35"));

        LowestBinData.cache().setSnapshotForTests(snapshot, System.currentTimeMillis() + 60_000L);
        LowestBinData.cache().setLastRefreshAttemptAtMsForTests(System.currentTimeMillis());

        LowestBinData.LookupResult result;
        try (MockedStatic<ScamScreenerBlacklistCompat> blacklist = mockStatic(ScamScreenerBlacklistCompat.class)) {
            blacklist.when(() -> ScamScreenerBlacklistCompat.findBlacklistedPlayerName("57ad19ca639f412daee5765f87874e35"))
                    .thenReturn(null);
            result = LowestBinData.lookupLowestBin("FANCY_LEGGINGS");
        }

        assertTrue(result.hasValue());
        assertEquals(123.0, result.value());
        assertEquals(1, result.lowestBinCount());
        assertEquals(150.0, result.average7d());
        assertEquals(175.0, result.average30d());
        assertFalse(result.stale());
        assertFalse(result.loading());
        assertFalse(result.refreshFailed());
    }

    @Test
    void readsTheStackSizeOfTheCheapestListingWhenTheApiSendsIt() throws Exception {
        JsonObject snapshot = new JsonObject();
        JsonObject product = product(4_687.5, 11_694.0, 9_956.0, "57ad19ca639f412daee5765f87874e35");
        product.addProperty("count", 64);
        snapshot.add("SHINY_ORB", product);

        LowestBinData.cache().setSnapshotForTests(snapshot, System.currentTimeMillis() + 60_000L);
        LowestBinData.cache().setLastRefreshAttemptAtMsForTests(System.currentTimeMillis());

        LowestBinData.LookupResult result = LowestBinData.lookupPriceData("SHINY_ORB");

        assertEquals(4_687.5, result.value());
        assertEquals(64, result.lowestBinCount());
    }

    @Test
    void findsItemsWithAVariantUnderTheNameOfTheApi() {
        JsonObject snapshot = new JsonObject();
        snapshot.add("WOOL-14", product(99.0, null, "57ad19ca639f412daee5765f87874e35"));
        LowestBinData.cache().setSnapshotForTests(snapshot, System.currentTimeMillis() + 60_000L);

        assertEquals(99.0, LowestBinData.lookupPriceData("WOOL:14").value());
    }

    @Test
    void readsAveragesSentAsNullLikeMissingOnes() {
        JsonObject snapshot = new JsonObject();
        JsonObject product = product(800_000_000.0, null, "57ad19ca639f412daee5765f87874e35");
        product.add("avg7d", JsonNull.INSTANCE);
        product.add("avg30d", JsonNull.INSTANCE);
        snapshot.add("PHOENIX", product);
        LowestBinData.cache().setSnapshotForTests(snapshot, System.currentTimeMillis() + 60_000L);

        LowestBinData.LookupResult result = LowestBinData.lookupPriceData("PHOENIX");

        assertEquals(800_000_000.0, result.value());
        assertNull(result.average7d());
        assertNull(result.average30d());
    }

    @Test
    void returnsStaleValueAfterFailedRefresh() throws Exception {
        JsonObject snapshot = new JsonObject();
        snapshot.add("FANCY_LEGGINGS", product(123.0, null, "57ad19ca639f412daee5765f87874e35"));

        LowestBinData.cache().setSnapshotForTests(snapshot, 0L);
        LowestBinData.cache().setLastRefreshAttemptFailedForTests(true);
        LowestBinData.cache().setLastRefreshAttemptAtMsForTests(System.currentTimeMillis());

        LowestBinData.LookupResult result;
        try (MockedStatic<ScamScreenerBlacklistCompat> blacklist = mockStatic(ScamScreenerBlacklistCompat.class)) {
            blacklist.when(() -> ScamScreenerBlacklistCompat.findBlacklistedPlayerName("57ad19ca639f412daee5765f87874e35"))
                    .thenReturn(null);
            result = LowestBinData.lookupLowestBin("FANCY_LEGGINGS");
        }

        assertTrue(result.hasValue());
        assertEquals(123.0, result.value());
        assertTrue(result.stale());
        assertFalse(result.loading());
        assertTrue(result.refreshFailed());
    }

    @Test
    void returnsStaleCachedValueWhileRefreshIsStillPending() throws Exception {
        JsonObject snapshot = new JsonObject();
        snapshot.add("FANCY_LEGGINGS", product(123.0, null, "57ad19ca639f412daee5765f87874e35"));

        LowestBinData.cache().setSnapshotForTests(snapshot, 0L);
        LowestBinData.cache().setRefreshInFlightForTests(new CompletableFuture<JsonObject>());
        LowestBinData.cache().setLastRefreshAttemptFailedForTests(false);
        LowestBinData.cache().setLastRefreshAttemptAtMsForTests(System.currentTimeMillis());

        LowestBinData.LookupResult result;
        try (MockedStatic<ScamScreenerBlacklistCompat> blacklist = mockStatic(ScamScreenerBlacklistCompat.class)) {
            blacklist.when(() -> ScamScreenerBlacklistCompat.findBlacklistedPlayerName("57ad19ca639f412daee5765f87874e35"))
                    .thenReturn(null);
            result = LowestBinData.lookupLowestBin("FANCY_LEGGINGS");
        }

        assertTrue(result.hasValue());
        assertTrue(result.stale());
        assertTrue(result.loading());
        assertFalse(result.refreshFailed());
    }

    @Test
    void reportsFailedRefreshWithoutCache() throws Exception {
        LowestBinData.cache().setLastRefreshAttemptFailedForTests(true);
        LowestBinData.cache().setLastRefreshAttemptAtMsForTests(System.currentTimeMillis());

        LowestBinData.LookupResult result = LowestBinData.lookupLowestBin("FANCY_LEGGINGS");

        assertFalse(result.hasValue());
        assertFalse(result.stale());
        assertFalse(result.loading());
        assertTrue(result.refreshFailed());
    }

    @Test
    void stillReturnsLowestBinWhenAuctioneerIsBlacklisted() throws Exception {
        JsonObject snapshot = new JsonObject();
        snapshot.add("FANCY_LEGGINGS", product(123.0, null, "57ad19ca639f412daee5765f87874e35"));

        LowestBinData.cache().setSnapshotForTests(snapshot, System.currentTimeMillis() + 60_000L);
        LowestBinData.cache().setLastRefreshAttemptAtMsForTests(System.currentTimeMillis());

        LowestBinData.LookupResult result;
        try (MockedStatic<ScamScreenerBlacklistCompat> blacklist = mockStatic(ScamScreenerBlacklistCompat.class)) {
            blacklist.when(() -> ScamScreenerBlacklistCompat.findBlacklistedPlayerName("57ad19ca639f412daee5765f87874e35"))
                    .thenReturn("Scammer");
            result = LowestBinData.lookupLowestBin("FANCY_LEGGINGS");
        }

        assertTrue(result.hasValue());
        assertEquals(123.0, result.value());
        assertFalse(result.stale());
        assertFalse(result.loading());
        assertFalse(result.refreshFailed());
    }

    @Test
    void priceDataLookupDoesNotTreatVisibleGearAsTheViewedAuctioneer() {
        JsonObject snapshot = new JsonObject();
        snapshot.add("FANCY_LEGGINGS", product(123.0, 125.0, "57ad19ca639f412daee5765f87874e35"));
        LowestBinData.cache().setSnapshotForTests(snapshot, System.currentTimeMillis() + 60_000L);

        try (MockedStatic<ScamScreenerBlacklistCompat> blacklist = mockStatic(ScamScreenerBlacklistCompat.class)) {
            LowestBinData.LookupResult result = LowestBinData.lookupPriceData("FANCY_LEGGINGS");

            assertEquals(123.0, result.value());
            blacklist.verifyNoInteractions();
        }
    }

    private static JsonObject product(double price, Double average7d, String auctioneerUuid) {
        return product(price, average7d, null, auctioneerUuid);
    }

    private static JsonObject product(double price, Double average7d, Double average30d, String auctioneerUuid) {
        JsonObject product = new JsonObject();
        product.addProperty("price", price);
        if (average7d != null) {
            product.addProperty("avg7d", average7d);
        }
        if (average30d != null) {
            product.addProperty("avg30d", average30d);
        }
        product.addProperty("auctioneerUuid", auctioneerUuid);
        return product;
    }
}
