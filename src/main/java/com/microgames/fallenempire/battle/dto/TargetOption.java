package com.microgames.fallenempire.battle.dto;

/** preferred: opción marcada por defecto en su selector (el reconocimiento, a la zona más lejana). */
public record TargetOption(Long id, String label, String kind, boolean preferred) {
    public TargetOption(Long id, String label, String kind) {
        this(id, label, kind, false);
    }
}
