package eu.tango.scamscreener.marketguard.data;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SnapshotDataUtilTest {
    @Test
    void readsPlainAndGzipCompressedBodies() throws Exception {
        String json = "{\"products\":{\"FANCY_LEGGINGS\":{\"item_name\":\"✪ Fancy Leggings\"}}}";
        byte[] plain = json.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(compressed)) {
            gzip.write(plain);
        }

        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            boolean gzip = exchange.getRequestURI().getPath().equals("/gzip");
            if (gzip) {
                exchange.getResponseHeaders().add("Content-Encoding", "gzip");
            }
            byte[] body = gzip ? compressed.toByteArray() : plain;
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try (HttpClient client = HttpClient.newHttpClient()) {
            for (String path : new String[]{"/plain", "/gzip"}) {
                URI uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + path);
                assertEquals(json, client.send(HttpRequest.newBuilder(uri).build(), SnapshotDataUtil.gzipBodyHandler()).body());
            }
        } finally {
            server.stop(0);
        }
    }
}
