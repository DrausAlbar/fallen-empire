package com.microgames.fallenempire.broadcast;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import jakarta.servlet.http.HttpServletRequest;

/** Datos de la barra fija de arriba: los mensajes de la línea de emisiones y las pistas de música. */
@RestController
public class BarController {


    private final BroadcastService broadcasts;
    private volatile List<Map<String, String>> tracks;

    public BarController(BroadcastService broadcasts) {
        this.broadcasts = broadcasts;
    }

    @GetMapping("/broadcast")
    public List<BroadcastService.Item> broadcast() {
        return broadcasts.current();
    }

    /** Las pistas de static/music (se leen una vez: para añadir una hay que reiniciar). */
    @GetMapping("/music/tracks")
    public List<Map<String, String>> tracks(HttpServletRequest request) {
        if (tracks == null) {
            tracks = scan();
        }
        String base = request.getContextPath() + "/music/";
        return tracks.stream().map(t -> Map.of("title", t.get("title"),
                "url", base + UriUtils.encodePathSegment(t.get("file"), StandardCharsets.UTF_8))).toList();
    }

    private static List<Map<String, String>> scan() {
        Resource[] found;
        try {
            // las extensiones se filtran a mano: el patrón con llaves no lo admite el resolvedor
            found = new PathMatchingResourcePatternResolver().getResources("classpath:/static/music/*");
        } catch (IOException e) {
            return List.of();
        }
        return Arrays.stream(found).map(Resource::getFilename).filter(Objects::nonNull)
                .filter(f -> f.matches("(?i).+\\.(mp3|ogg|m4a|wav)"))
                .sorted(Comparator.naturalOrder())
                .map(f -> Map.of("file", f, "title", f.replaceFirst("\\.[^.]+$", "")))
                .toList();
    }
}
