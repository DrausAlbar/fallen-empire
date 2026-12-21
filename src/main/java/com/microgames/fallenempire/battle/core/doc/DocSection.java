package com.microgames.fallenempire.battle.core.doc;

import java.util.List;

/**
 * Ficha de una mecánica para la pestaña Mecánicas de la herramienta: id para el índice, icono, título, texto, reglas
 * y pasos (opcionales). Cada mecánica o misión la monta en su clase *Doc, junto a su código y leyendo sus constantes
 * en vivo; la herramienta (admin/MechanicsCatalog) las junta en orden.
 */
public record DocSection(String id, String icon, String title, String text, List<DocRule> rules, List<String> steps) {
}
