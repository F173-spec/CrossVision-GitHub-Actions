package com.crossvision.backend;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/geo/locations")
public class GeoController {
    private final Path directory;
    public GeoController(@Value("${crossvision.data-dir:data}") String directory) {
        this.directory = Path.of(directory).resolve("geo-locations");
    }
    public record Location(String name, Double latitude, Double longitude) {}

    private boolean valid(Location l) {
        return l != null && l.name() != null && !l.name().isBlank()
            && l.name().length() <= 160 && l.latitude() != null && l.longitude() != null
            && Double.isFinite(l.latitude()) && Double.isFinite(l.longitude())
            && l.latitude() >= -90 && l.latitude() <= 90
            && l.longitude() >= -180 && l.longitude() <= 180;
    }
    @GetMapping
    public synchronized Map<String, Location> list() throws IOException {
        Files.createDirectories(directory);
        Map<String, Location> result = new LinkedHashMap<>();
        try (var files = Files.newDirectoryStream(directory, "*.properties")) {
            for (Path file : files) {
                String filename = file.getFileName().toString();
                try {
                    String id = UUID.fromString(filename.substring(0, filename.length()-11)).toString();
                    Properties p = new Properties();
                    try (var in = Files.newInputStream(file)) { p.load(in); }
                    Location l = new Location(p.getProperty("name"), Double.valueOf(p.getProperty("latitude")), Double.valueOf(p.getProperty("longitude")));
                    if (!valid(l)) throw new IllegalArgumentException("Invalid location");
                    result.put(id, l);
                } catch (IllegalArgumentException | NullPointerException e) {
                    throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Localisation enregistrée illisible", e);
                }
            }
        }
        return result;
    }
    @PutMapping("/{sessionId}")
    public synchronized Location save(@PathVariable("sessionId") UUID sessionId, @RequestBody Location location) throws IOException {
        if (!valid(location)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nom et coordonnées géographiques valides requis");
        Location clean = new Location(location.name().trim(), location.latitude(), location.longitude());
        Files.createDirectories(directory);
        Path temp = Files.createTempFile(directory, "location-", ".tmp");
        try {
            Properties p = new Properties();
            p.setProperty("name", clean.name());
            p.setProperty("latitude", clean.latitude().toString());
            p.setProperty("longitude", clean.longitude().toString());
            try (var out = Files.newOutputStream(temp)) { p.store(out, "CrossVision session location"); }
            Path dest = directory.resolve(sessionId.toString()+".properties");
            try { Files.move(temp, dest, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temp, dest, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
        return clean;
    }
    @DeleteMapping("/{sessionId}")
    public synchronized void delete(@PathVariable("sessionId") UUID sessionId) throws IOException {
        Files.deleteIfExists(directory.resolve(sessionId.toString()+".properties"));
    }
}
