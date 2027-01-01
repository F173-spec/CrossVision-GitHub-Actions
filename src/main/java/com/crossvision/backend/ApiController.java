
package com.crossvision.backend;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class ApiController {

    private final AiService ai;

    public ApiController(AiService ai) {
        this.ai = ai;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of(
                "status", "UP",
                "service", "CrossVision backend"
        );
    }

    @GetMapping("/api/cameras")
    public Object cameras() {
        return java.util.List.of(
                Map.of(
                        "id", "cam-01",
                        "name", "Intersection Casablanca",
                        "source", "video"
                )
        );
    }

    @RequestMapping(
        value = {
            "/api/metrics",
            "/api/alerts",
            "/api/history",
            "/api/sessions",
            "/api/sessions/{session_id}/export",

            "/api/analysis",
            "/api/analysis/{action}",

            "/api/videos",
            "/api/videos/{name}/zones",
            "/api/videos/{name}/original",
            "/api/videos/{name}/reference",

            "/api/frame",
            "/api/ai-health"
        },
        method = {
            RequestMethod.GET,
            RequestMethod.POST,
            RequestMethod.PUT
        }
    )
    public ResponseEntity<?> proxy(HttpServletRequest request) {

        String path = request.getRequestURI();

        if (path.equals("/api/ai-health")) {
            path = "/health";
        }

        if (request.getQueryString() != null) {
            path += "?" + request.getQueryString();
        }

        try {

            var response = ai.exchange(
                    path,
                    request.getMethod(),
                    request.getContentType(),
                    request.getInputStream()
            );

            var builder = ResponseEntity
                    .status(response.statusCode())
                    .header(
                        "Content-Type",
                        response.headers()
                            .firstValue("content-type")
                            .orElse("application/json")
                    )
                    .header("Cache-Control", "no-store");

            response.headers()
                    .firstValue("content-disposition")
                    .ifPresent(value ->
                        builder.header("Content-Disposition", value)
                    );

            return builder.body(response.body());

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            return ResponseEntity.status(503).body(
                    Map.of("detail", "Requete interrompue")
            );

        } catch (IOException exception) {

            return ResponseEntity.status(502).body(
                    Map.of(
                        "detail", "Service IA ou stockage indisponible",
                        "error", String.valueOf(exception.getMessage())
                    )
            );
        }
    }
}
