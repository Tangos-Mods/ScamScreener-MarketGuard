package eu.tango.scamscreener.marketguard.data;

import com.google.gson.JsonObject;
import eu.tango.scamscreener.marketguard.ApiEndpoint;

import java.util.concurrent.CompletableFuture;

public final class BazaarData {
    private static final String URL = ApiEndpoint.url("/api/v1/bazaar");
    private static final SnapshotCache CACHE = new SnapshotCache(60_000, 10_000, 30_000);

    private BazaarData() {}

    public record Product(
            String itemName,
            double buy,
            double sell,
            Long buyVolume,
            Long sellVolume,
            Long buyMovingWeek,
            Long sellMovingWeek
    ) {
        public Product(String itemName, double buy, double sell) {
            this(itemName, buy, sell, null, null, null, null);
        }
    }

    public record LookupResult(Product value, boolean stale, boolean loading, boolean refreshFailed) {
        public boolean hasValue() {
            return value != null;
        }
    }

    public static LookupResult lookupProduct(String itemId) {
        SnapshotCache.View cacheView = CACHE.view();
        Product value = readProduct(cacheView.snapshot(), itemId);
        return new LookupResult(value, cacheView.stale(), cacheView.loading(), cacheView.refreshFailed());
    }

    public static String findItemIdByName(String displayName) {
        return CACHE.findItemIdByName(displayName, BazaarData::readItemName);
    }

    public static CompletableFuture<Void> refreshAsyncIfNeeded() {
        CACHE.refreshAsyncIfNeeded("Bazaar", () -> SnapshotCache.fetch("Bazaar", URL), null, null);
        CompletableFuture<JsonObject> refresh = CACHE.refreshInFlight();
        return refresh == null ? CompletableFuture.completedFuture(null) : refresh.handle((snapshot, throwable) -> null);
    }

    private static Product readProduct(JsonObject snapshot, String itemId) {
        if (snapshot == null || !snapshot.has(itemId) || !snapshot.get(itemId).isJsonObject()) {
            return null;
        }

        JsonObject product = snapshot.getAsJsonObject(itemId);
        if (isMissing(product, "buy") || isMissing(product, "sell")) {
            return null;
        }

        String itemName = readItemName(product);
        return new Product(
                itemName == null ? itemId : itemName,
                product.get("buy").getAsDouble(),
                product.get("sell").getAsDouble(),
                readNonNegativeLong(product, "buyVolume"),
                readNonNegativeLong(product, "sellVolume"),
                readNonNegativeLong(product, "buyMovingWeek"),
                readNonNegativeLong(product, "sellMovingWeek")
        );
    }

    private static Long readNonNegativeLong(JsonObject product, String field) {
        if (isMissing(product, field)) {
            return null;
        }

        try {
            long value = product.get(field).getAsLong();
            return value >= 0L ? value : null;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static String readItemName(JsonObject product) {
        return isMissing(product, "item_name") ? null : product.get("item_name").getAsString();
    }

    private static boolean isMissing(JsonObject product, String field) {
        return !product.has(field) || product.get(field).isJsonNull();
    }

    static SnapshotCache cache() {
        return CACHE;
    }

    static void resetForTests() {
        CACHE.reset();
    }
}
