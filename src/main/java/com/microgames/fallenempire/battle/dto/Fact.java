package com.microgames.fallenempire.battle.dto;

/** Dato de la ficha de un componente o de una orden: nombre, valor y una explicación corta (puede ser null). */
public record Fact(String label, String value, String hint) {
}
