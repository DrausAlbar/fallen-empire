package com.microgames.fallenempire.battle.dto;

import java.util.List;

/** Tarjetas de una zona del mismo tipo: label ("Crucero", "Grupo pequeño", "Últimos contactos") y cuántas naves suman (0 si no se sabe). */
public record CardGroup(String label, int ships, List<UnitCard> cards) {
}
