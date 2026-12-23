package eu.tango.scamscreener.marketguard.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import eu.tango.scamscreener.marketguard.MarketGuard;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;

final class SnapshotCache {
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1) // a stalled HTTP/2 connection would block all later requests
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final Object lock = new Object();
    private final long ttlMs;
    private final long retryDelayMs;
    private final long refreshTimeoutMs;

    private volatile JsonObject cachedSnapshot;
    private volatile long cacheExpiresAtMs;
    private volatile CompletableFuture<JsonObject> refreshInFlight;
    private volatile boolean lastRefreshAttemptFailed;
    private volatile long lastRefreshAttemptAtMs;
    private volatile NameIndex nameIndex;

    SnapshotCache(long ttlMs, long retryDelayMs, long refreshTimeoutMs) {
        this.ttlMs = ttlMs;
        this.retryDelayMs = retryDelayMs;
        this.refreshTimeoutMs = refreshTimeoutMs;
    }

    record View(JsonObject snapshot, boolean stale, boolean loading, boolean refreshFailed) {}

    private record NameIndex(JsonObject snapshot, Map<String, String> itemIdsByName) {}

    @FunctionalInterface
    interface AsyncFetcher {
        CompletableFuture<JsonObject> fetch();
    }

    static CompletableFuture<JsonObject> fetch(String name, String url) {
        long startedAt = System.currentTimeMillis();
        MarketGuard.debug("Fetching {} snapshot asynchronously from {}", name, url);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("User-Agent", MarketGuard.userAgent())
                .header("Accept-Encoding", "gzip")
                .timeout(Duration.ofSeconds(8))
                .GET()
                .build();

        return CLIENT.sendAsync(request, SnapshotDataUtil.gzipBodyHandler())
                .thenApply(response -> {
                    long durationMs = System.currentTimeMillis() - startedAt;
                    MarketGuard.debug(
                            "{} async response status={} durationMs={} bodyLength={}",
                            name,
                            response.statusCode(),
                            durationMs,
                            response.body().length()
                    );
                    return parseSnapshot(name, response);
                });
    }

    static JsonObject parseSnapshot(String name, HttpResponse<String> response) {
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException(name + " request failed with status " + response.statusCode());
        }

        JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
        if (!root.has("products") || !root.get("products").isJsonObject()) {
            throw new IllegalStateException(name + " response did not contain a products object");
        }

        return root.getAsJsonObject("products");
    }

    View view() {
        JsonObject snapshot = cachedSnapshot;
        long now = System.currentTimeMillis();
        boolean fresh = snapshot != null && now < cacheExpiresAtMs;
        return new View(
                snapshot,
                snapshot != null && !fresh,
                isRefreshInFlight(),
                lastRefreshAttemptFailed
        );
    }

    JsonObject cachedSnapshot() {
        return cachedSnapshot;
    }

    boolean hasFreshSnapshotNow() {
        JsonObject snapshot = cachedSnapshot;
        return snapshot != null && System.currentTimeMillis() < cacheExpiresAtMs;
    }

    CompletableFuture<JsonObject> refreshInFlight() {
        return refreshInFlight;
    }

    String findItemIdByName(String displayName, Function<JsonObject, String> itemNameReader) {
        JsonObject snapshot = cachedSnapshot;
        if (displayName == null || displayName.isBlank() || snapshot == null) {
            return null;
        }

        NameIndex index = nameIndex;
        if (index == null || index.snapshot() != snapshot) {
            index = new NameIndex(snapshot, SnapshotDataUtil.indexItemIdsByName(snapshot, itemNameReader));
            nameIndex = index;
        }

        return index.itemIdsByName().get(SnapshotDataUtil.normalizeName(displayName));
    }

    void refreshAsyncIfNeeded(
            String name,
            AsyncFetcher fetcher,
            Runnable onRefreshSuccess,
            Consumer<Throwable> onRefreshFailure
    ) {
        long now = System.currentTimeMillis();

        synchronized (lock) {
            if (cachedSnapshot != null && now < cacheExpiresAtMs) {
                return;
            }
            if (refreshInFlight != null && !refreshInFlight.isDone()) {
                return;
            }
            if (now - lastRefreshAttemptAtMs < retryDelayMs) {
                return;
            }

            lastRefreshAttemptAtMs = now;
            // HttpRequest.timeout only covers the response headers, not a download that stalls afterwards
            CompletableFuture<JsonObject> refreshFuture = fetcher.fetch().orTimeout(refreshTimeoutMs, TimeUnit.MILLISECONDS);
            refreshInFlight = refreshFuture;

            MarketGuard.debug(
                    "Started async {} refresh hasSnapshot={} stale={}",
                    name,
                    cachedSnapshot != null,
                    cachedSnapshot != null && now >= cacheExpiresAtMs
            );

            refreshFuture.whenComplete((snapshot, throwable) -> finishRefresh(name, refreshFuture, snapshot, throwable, onRefreshSuccess, onRefreshFailure));
        }
    }

    void reset() {
        synchronized (lock) {
            cachedSnapshot = null;
            cacheExpiresAtMs = 0L;
            refreshInFlight = null;
            lastRefreshAttemptFailed = false;
            lastRefreshAttemptAtMs = 0L;
            nameIndex = null;
        }
    }

    void setSnapshotForTests(JsonObject snapshot, long expiresAtMs) {
        synchronized (lock) {
            cachedSnapshot = snapshot;
            cacheExpiresAtMs = expiresAtMs;
        }
    }

    void setRefreshInFlightForTests(CompletableFuture<JsonObject> refreshFuture) {
        synchronized (lock) {
            refreshInFlight = refreshFuture;
        }
    }

    void setLastRefreshAttemptFailedForTests(boolean failed) {
        synchronized (lock) {
            lastRefreshAttemptFailed = failed;
        }
    }

    void setLastRefreshAttemptAtMsForTests(long attemptedAtMs) {
        synchronized (lock) {
            lastRefreshAttemptAtMs = attemptedAtMs;
        }
    }

    private void finishRefresh(
            String name,
            CompletableFuture<JsonObject> refreshFuture,
            JsonObject snapshot,
            Throwable throwable,
            Runnable onRefreshSuccess,
            Consumer<Throwable> onRefreshFailure
    ) {
        Throwable failureCause = null;
        boolean invokeSuccessCallback = false;
        boolean invokeFailureCallback = false;

        synchronized (lock) {
            if (throwable == null) {
                cachedSnapshot = snapshot;
                cacheExpiresAtMs = System.currentTimeMillis() + ttlMs;
                lastRefreshAttemptFailed = false;
                invokeSuccessCallback = onRefreshSuccess != null;
            } else {
                lastRefreshAttemptFailed = true;
                failureCause = SnapshotDataUtil.rootCause(throwable);
                invokeFailureCallback = onRefreshFailure != null;
            }

            if (refreshInFlight == refreshFuture) {
                refreshInFlight = null;
            }
        }

        if (throwable == null) {
            if (invokeSuccessCallback) {
                onRefreshSuccess.run();
            }
            MarketGuard.debug("Async {} refresh completed entries={} ttlMs={}", name, snapshot.size(), ttlMs);
            return;
        }

        MarketGuard.LOGGER.warn("Async {} refresh failed: {}", name, failureCause.getMessage(), failureCause);
        MarketGuard.debug("Async {} refresh failed error='{}'", name, failureCause.getMessage());
        if (invokeFailureCallback) {
            onRefreshFailure.accept(failureCause);
        }
    }

    private boolean isRefreshInFlight() {
        CompletableFuture<JsonObject> refreshFuture = refreshInFlight;
        return refreshFuture != null && !refreshFuture.isDone();
    }
}
