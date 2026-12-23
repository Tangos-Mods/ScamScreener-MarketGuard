package eu.tango.scamscreener.marketguard.data;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpServer;
import eu.tango.scamscreener.marketguard.MarketGuard;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    // every request would share one HTTP/2 connection, so a dead one would block all later downloads
    @Test
    void doesNotOfferHttp2() throws Exception {
        CompletableFuture<Boolean> offersUpgrade = new CompletableFuture<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            offersUpgrade.complete(exchange.getRequestHeaders().containsKey("Upgrade"));
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });
        server.start();
        try (MockedStatic<MarketGuard> marketGuard = Mockito.mockStatic(MarketGuard.class)) {
            marketGuard.when(MarketGuard::userAgent).thenReturn("test");
            SnapshotCache.fetch("Test", "http://127.0.0.1:" + server.getAddress().getPort() + "/");
            assertEquals(false, offersUpgrade.get(5, TimeUnit.SECONDS));
        } finally {
            server.stop(0);
        }
    }
}
