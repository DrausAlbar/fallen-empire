package com.microgames.fallenempire.battle.mechanics.ammo;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.combat.ActiveCombat;
import com.microgames.fallenempire.battle.core.doc.DocSection;

/**
 * Ficha de la pestaña Mecánicas: la munición y los suministros.
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class AmmoDoc {

    private AmmoDoc() {
    }

    public static DocSection doc() {
        return section("municion", "fa-box-open", "Munición y suministros",
                "Cada arma tiene cargador, cadencia, recarga y reserva por nave. El daño sostenido de la herramienta "
                        + "usa el ciclo completo.",
                List.of(
                        rule("Cadencia", "ticks entre disparos", "Menor que 1: varios disparos por tick, redondeando "
                                + "hacia abajo (0,5 = 2; 0,4 = 2). Mayor que 1, se redondea hacia arriba."),
                        rule("Ciclo", "cargador / (vaciarlo + recarga + 1)", "Al vaciarse el cargador se llena desde la "
                                + "reserva y el arma pasa su recarga sin disparar."),
                        rule("Gasto", "1 por nave y disparo", "La recarga sale de la reserva de la nave; sin cargador ni "
                                + "reserva no dispara ni intercepta. Los misiles además gastan su fijación."),
                        rule("Combate activo", ActiveCombat.ACTIVE_COMBAT_TICKS + " ticks",
                                "Desde que el grupo disparó o le dispararon por última vez: mientras dura no recibe "
                                        + "munición ni reparaciones.")),
                null);
    }
}
