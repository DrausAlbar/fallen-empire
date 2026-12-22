package com.microgames.fallenempire.warfare.rules;

/**
 * Un arma de una clase para el combate automático (docs/plan-colonias.md 7.2), con todas sus monturas:
 * {@code shotsPerTick} son los disparos sostenidos por tick de la nave con esa arma. {@code preferredSize} es el tamaño
 * de blanco que prefiere (SMALL, MEDIUM, LARGE) o null.
 */
public record CombatGun(String name, double damage, double penetration, double resolution, double minSignature,
                        double tracking, double projectileSpeed, boolean missile, double shotsPerTick,
                        String preferredSize) {
}
