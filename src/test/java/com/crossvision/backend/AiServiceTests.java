package com.crossvision.backend;

import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayInputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class AiServiceTests {
    @TempDir Path directory;

    @Test void forwardsJsonAndPersistsSuccessfulMetrics() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        byte[] payload = "{\"vehicles\":7,\"sessionId\":\"test\"}".getBytes(StandardCharsets.UTF_8);
        server.createContext("/api/metrics", exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, payload.length);
            exchange.getResponseBody().write(payload);
            exchange.close();
        });
        server.start();
        try {
            var service = new AiService("http://127.0.0.1:" + server.getAddress().getPort(), new SnapshotRepository(directory.toString()));
            var response = service.exchange("/api/metrics", "GET", null, new ByteArrayInputStream(new byte[0]));
            assertEquals(200, response.statusCode());
            assertArrayEquals(payload, response.body());
            assertArrayEquals(payload, Files.readAllBytes(directory.resolve("metrics.json")));
        } finally { server.stop(0); }
    }

    @Test void preservesUpstreamErrorsWithoutSavingThem() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/metrics", exchange -> {
            exchange.sendResponseHeaders(503, -1);
            exchange.close();
        });
        server.start();
        try {
            var service = new AiService("http://127.0.0.1:" + server.getAddress().getPort(), new SnapshotRepository(directory.toString()));
            assertEquals(503, service.exchange("/api/metrics", "GET", null, new ByteArrayInputStream(new byte[0])).statusCode());
            assertFalse(Files.exists(directory.resolve("metrics.json")));
        } finally { server.stop(0); }
    }
}
