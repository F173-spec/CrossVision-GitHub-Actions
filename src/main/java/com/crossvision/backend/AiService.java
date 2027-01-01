package com.crossvision.backend;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class AiService {
    private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(5)).build();
    private final String baseUrl;
    private final SnapshotRepository repository;

    public AiService(@Value("${ai.service.url}") String baseUrl, SnapshotRepository repository) {
        this.baseUrl = baseUrl.replaceAll("/$", "");
        this.repository = repository;
    }

    public HttpResponse<byte[]> exchange(String path, String method, String contentType, InputStream input)
            throws IOException, InterruptedException {
        var body = method.equals("GET") ? HttpRequest.BodyPublishers.noBody()
                                       : HttpRequest.BodyPublishers.ofInputStream(() -> input);
        var request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(path.equals("/api/videos") && method.equals("POST") ? 300 : 20))
                .header("Content-Type", contentType == null ? "application/json" : contentType)
                .method(method, body).build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() == 201 && method.equals("GET") &&
                (path.equals("/api/metrics") || path.equals("/api/alerts") || path.equals("/api/sessions"))) {
            repository.save(path.substring(5), response.body());
        }
        return response;
    }
}
