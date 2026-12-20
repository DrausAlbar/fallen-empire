package com.microgames.fallenempire.battle.services;

import java.util.Locale;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;

/**
 * Iconos de las clases de nave (SVG en static/images/ships). Se pintan como máscara con el color del bando.
 * - insignia-<clase>: marco según el tamaño (círculo pequeño, rombo mediano, cuadrado grande) y una marca por clase.
 * - contacto-<tamaño>: solo el marco, discontinuo: lo que se ve de un grupo enemigo con solo contacto.
 * - silueta-<clase>: vista cenital, para la ventana de órdenes.
 * El nombre sale del código de la clase (LIGHT_FIGHTER → light-fighter).
 */
public final class ShipIcons {

    private ShipIcons() {
    }

    public static String insignia(ShipClass c) {
        return "insignia-" + slug(c);
    }

    public static String silhouette(ShipClass c) {
        return "silueta-" + slug(c);
    }

    /** Contacto del que aún no se sabe el tamaño. */
    public static final String UNKNOWN_CONTACT = "contacto-medium";

    public static String contact(ShipClass c) {
        ShipSize size = c.getSize() == null ? ShipSize.MEDIUM : c.getSize();
        return "contacto-" + size.name().toLowerCase(Locale.ROOT);
    }

    static String slug(ShipClass c) {
        return c.getCode() == null ? "unknown" : c.getCode().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
