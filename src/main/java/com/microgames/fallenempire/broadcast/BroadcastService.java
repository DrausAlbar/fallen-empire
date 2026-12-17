package com.microgames.fallenempire.broadcast;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Mensajes de la línea de emisiones: los que salen ahora y su edición en la herramienta de administración. */
@Service
public class BroadcastService {

    /** Lo que recibe la barra: texto, tipo, su nombre y su icono. */
    public record Item(String text, String kind, String label, String icon) {
    }

    /** Fila de la herramienta. */
    public record Row(Long id, String text, String kind, boolean active, int sortOrder, String startsAt, String endsAt,
                      boolean shownNow) {
    }

    private static final Comparator<Broadcast> ROTATION = Comparator
            .comparing((Broadcast b) -> b.getKind() != BroadcastKind.ALERT)
            .thenComparingInt(Broadcast::getSortOrder)
            .thenComparing(Broadcast::getId);

    private final BroadcastRepository broadcasts;

    public BroadcastService(BroadcastRepository broadcasts) {
        this.broadcasts = broadcasts;
    }

    @Transactional(readOnly = true)
    public List<Item> current() {
        LocalDateTime now = LocalDateTime.now();
        return broadcasts.findAll().stream().filter(b -> b.isShownAt(now)).sorted(ROTATION)
                .map(b -> new Item(b.getText(), b.getKind().name(), b.getKind().getLabel(), b.getKind().getIcon()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Row> rows() {
        LocalDateTime now = LocalDateTime.now();
        return broadcasts.findAll().stream().sorted(ROTATION)
                .map(b -> new Row(b.getId(), b.getText(), b.getKind().name(), b.isActive(), b.getSortOrder(),
                        b.getStartsAt() == null ? "" : b.getStartsAt().toString(),
                        b.getEndsAt() == null ? "" : b.getEndsAt().toString(), b.isShownAt(now)))
                .toList();
    }

    /** Crea (id null) o cambia un mensaje. Devuelve los errores; si hay alguno no guarda nada. */
    @Transactional
    public List<String> save(Long id, Map<String, String> form) {
        Broadcast b = id == null ? new Broadcast() : broadcasts.findById(id).orElse(null);
        if (b == null) {
            return List.of("Ese mensaje no existe.");
        }
        List<String> errors = new ArrayList<>();
        String text = form.getOrDefault("text", "").trim();
        if (text.isEmpty() || text.length() > Broadcast.MAX_TEXT) {
            errors.add("El texto debe tener entre 1 y " + Broadcast.MAX_TEXT + " caracteres.");
        }
        BroadcastKind kind = null;
        try {
            kind = BroadcastKind.valueOf(form.getOrDefault("kind", "TIP"));
        } catch (IllegalArgumentException e) {
            errors.add("Tipo de mensaje no válido.");
        }
        int order = 0;
        try {
            order = Integer.parseInt(form.getOrDefault("sortOrder", "0").trim());
        } catch (NumberFormatException e) {
            errors.add("El orden debe ser un número entero.");
        }
        LocalDateTime starts = dateTime(form.get("startsAt"), "Desde", errors);
        LocalDateTime ends = dateTime(form.get("endsAt"), "Hasta", errors);
        if (starts != null && ends != null && !ends.isAfter(starts)) {
            errors.add("\"Hasta\" debe ser posterior a \"Desde\".");
        }
        if (!errors.isEmpty()) {
            return errors;
        }
        b.setText(text);
        b.setKind(kind);
        b.setSortOrder(order);
        b.setActive(form.containsKey("active"));
        b.setStartsAt(starts);
        b.setEndsAt(ends);
        broadcasts.save(b);
        return List.of();
    }

    @Transactional
    public void delete(Long id) {
        broadcasts.deleteById(id);
    }

    private static LocalDateTime dateTime(String raw, String label, List<String> errors) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(raw.trim());
        } catch (DateTimeParseException e) {
            errors.add(label + ": fecha no válida.");
            return null;
        }
    }
}
