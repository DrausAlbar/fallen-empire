package com.microgames.fallenempire.battle.mechanics.service;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;

/**
 * Ficha de la pestaña Mecánicas: el servicio: reparación y reabastecimiento.
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class ServiceDoc {

    private ServiceDoc() {
    }

    public static DocSection doc() {
        return section("reparacion", "fa-screwdriver-wrench", "Servicio: reparación y reabastecimiento",
                "Las bahías de servicio (nave de apoyo y capital) atienden, tras la regeneración de escudos, a los "
                        + "grupos propios sin combate activo a su alcance (él incluido). Cada tick, un grupo con bahías "
                        + "repara o reabastece, no las dos cosas: su táctica decide qué hace primero.",
                List.of(
                        rule("Reparación", "bahías × naves × reparación del arma", "Casco al de menor porcentaje y lo "
                                + "que sobra al siguiente; el escudo igual. No revive naves."),
                        rule("Reabastecimiento", "bahías × naves × suministros de la bahía",
                                "Primero a los grupos con la misión Reabastecimiento y luego al de menos munición. El "
                                        + "coste de cada munición se descuenta de ese presupuesto y de los suministros "
                                        + "del bando; se llena primero el arma más cara y lo que sobra pasa a la siguiente. "
                                        + "Las bahías no gastan munición."),
                        rule("Gasto", "sin munición: cada bahía espera su cadencia", "Lo que limita el servicio son los suministros del bando y el presupuesto de cada bahía.")),
                null);
    }
}
