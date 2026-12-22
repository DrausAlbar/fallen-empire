package com.microgames.fallenempire.map.catalog;

/**
 * Papel de un tipo de sector. Los normales salen por la mezcla de la plantilla de galaxia; los especiales los coloca la
 * plantilla (uno por jugador, el núcleo imperial en el centro, las zonas de facción).
 */
public enum SectorRole {

    NORMAL("Normal (neutral)"),
    PLAYER_START("Inicial de jugador"),
    IMPERIAL_CORE("Núcleo imperial"),
    FACTION_ZONE("Zona de facción");

    private final String label;

    SectorRole(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
