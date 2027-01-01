
package com.crossvision.backend;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StreamController {

    private final String aiServiceUrl;

    private final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public StreamController(
            @Value("${ai.service.url}") String aiServiceUrl
    ) {
        this.aiServiceUrl = aiServiceUrl.replaceAll("/+$", "");
    }

    @GetMapping("/api/stream")
    public void stream(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {

        String url = aiServiceUrl + "/api/stream";

        if (request.getQueryString() != null) {
            url += "?" + request.getQueryString();
        }

        try {
            HttpRequest upstreamRequest = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(20))
                    .GET()
                    .build();

            HttpResponse<InputStream> upstream = client.send(
                    upstreamRequest,
                    HttpResponse.BodyHandlers.ofInputStream()
            );

            try (InputStream input = upstream.body()) {

                response.setStatus(upstream.statusCode());

                response.setContentType(
                        upstream.headers()
                                .firstValue("Content-Type")
                                .orElse("application/octet-stream")
                );

                response.setHeader("Cache-Control", "no-store");
                response.setHeader("X-Accel-Buffering", "no");

                byte[] buffer = new byte[8192];

                var output = response.getOutputStream();

                int length;

                while ((length = input.read(buffer)) != -1) {
                    output.write(buffer, 0, length);
                    output.flush();
                }
            }

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            if (!response.isCommitted()) {
                response.sendError(503, "Stream interrupted");
            }

        } catch (IOException e) {

            if (!response.isCommitted()) {
                response.sendError(502, "AI stream unavailable");
            }
        }
    }
}
