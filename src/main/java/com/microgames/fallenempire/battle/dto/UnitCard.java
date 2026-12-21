package com.microgames.fallenempire.battle.dto;

import java.util.List;

/**
 * Rectángulo de un grupo en el gráfico.
 * Propio: stackId, naves, casco y escudo (%), estado y misión; info = -1.
 * Enemigo: título (clase si está identificado, si no "Grupo pequeño/mediano/grande"), statusLabel = lo que se
 * sabe, detail = número de naves (aproximado o exacto; null si aún no se conoce), naves = 0, porcentajes = -1
 * salvo con información completa, e info = información acumulada (0-100).
 * name: nombre corto del grupo ("CL-3"; en enemigos, un indicativo que no revela nada, "K07").
 * weapons: estado de las dos armas (solo en los propios; vacío en enemigos).
 */
public record UnitCard(Long stackId, String name, String title, int ships, int hullPercent, int shieldPercent,
                       String statusLabel, String detail, boolean enemy, boolean identified, boolean hasOrder,
                       int info, String statusKind,   // statusKind: color del estado (null en enemigos)
                       List<WeaponView> weapons,
                       Exposure exposure,     // propios: lo que el enemigo sabe de él; enemigos: lo que sabes tú
                       String icon,           // insignia (/images/ships/<icon>.svg): la clase o, con solo contacto, el tamaño
                       Integer position) {    // posición en el eje (0-3000); solo en los propios

    /** Sin posición (enemigos, contactos perdidos). */
    public UnitCard(Long stackId, String name, String title, int ships, int hullPercent, int shieldPercent,
                    String statusLabel, String detail, boolean enemy, boolean identified, boolean hasOrder,
                    int info, String statusKind, List<WeaponView> weapons, Exposure exposure, String icon) {
        this(stackId, name, title, ships, hullPercent, shieldPercent, statusLabel, detail, enemy, identified,
                hasOrder, info, statusKind, weapons, exposure, icon, null);
    }
}
