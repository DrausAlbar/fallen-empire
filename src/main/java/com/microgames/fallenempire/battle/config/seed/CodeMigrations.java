package com.microgames.fallenempire.battle.config.seed;

import java.util.Map;

import com.microgames.fallenempire.battle.repository.OrderTypeRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;

/**
 * Códigos de armas y órdenes renombrados.
 */
final class CodeMigrations {

    private CodeMigrations() {
    }

    /** Códigos antiguos de armas que ya no coinciden con su nombre → código normalizado. */
    static final Map<String, String> RENAMED_WEAPON_CODES = Map.of(
            "HEAVY_MISSILE", "TORPEDO",
            "DESTROYER_CANNON", "HEAVY_CANNON",
            "BATTLESHIP_CANNON", "MAIN_BATTERY",
            "CAPITAL_CANNON", "HEAVY_BATTERY");

    /** Códigos antiguos de órdenes (en español) → código normalizado en inglés, como el resto. */
    static final Map<String, String> RENAMED_ORDER_CODES = Map.of(
            "AVANCE", "ADVANCE",
            "INCURSION", "STRIKE",
            "RETIRADA", "WITHDRAW");

    /**
     * Renombra los códigos antiguos. Va antes que los demás pasos, que buscan por código: si no, crearían duplicados.
     * Las filas se referencian por id, así que las partidas existentes no se ven afectadas. Idempotente.
     */
    static void normalizeCodes(WeaponRepository weapons, OrderTypeRepository orders) {
        RENAMED_WEAPON_CODES.forEach((oldCode, newCode) -> weapons.findByCode(oldCode).ifPresent(w -> {
            if (weapons.findByCode(newCode).isEmpty()) {
                w.setCode(newCode);
                weapons.save(w);
            }
        }));
        RENAMED_ORDER_CODES.forEach((oldCode, newCode) -> orders.findByCode(oldCode).ifPresent(o -> {
            if (orders.findByCode(newCode).isEmpty()) {
                o.setCode(newCode);
                orders.save(o);
            }
        }));
    }
}
