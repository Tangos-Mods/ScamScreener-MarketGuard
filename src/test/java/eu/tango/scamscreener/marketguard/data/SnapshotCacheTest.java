package eu.tango.scamscreener.marketguard.data;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnapshotCacheTest {
    @Test
    void retriesAfterADownloadThatNeverFinishes() throws Exception {
        SnapshotCache cache = new SnapshotCache(60_000, 0, 50);
        CountDownLatch failed = new CountDownLatch(1);

        cache.refreshAsyncIfNeeded("Test", CompletableFuture::new, null, cause -> failed.countDown());

        assertTrue(failed.await(5, TimeUnit.SECONDS), "the stalled refresh was never given up");
        assertFalse(cache.view().loading());
        assertTrue(cache.view().refreshFailed());

        JsonObject snapshot = new JsonObject();
        cache.refreshAsyncIfNeeded("Test", () -> CompletableFuture.completedFuture(snapshot), null, null);
        assertSame(snapshot, cache.cachedSnapshot());
    }
}
