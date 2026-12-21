package com.microgames.fallenempire.battle.orders;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.missions.common.Retreat;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Ficha de la pestaña Mecánicas: las órdenes y las tácticas.
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class OrdersDoc {

    private OrdersDoc() {
    }

    public static DocSection doc() {
        return section("ordenes", "fa-flag", "Órdenes y tácticas",
                "Movimientos, misiones, grupos y tácticas. Las órdenes van con el grupo entero: para mandar solo "
                        + "una parte, antes se divide el grupo.",
                List.of(
                        rule("Movimientos", "Mantener posición · Avanzar · Repliegue · Retirada",
                                "El repliegue va a la retaguardia que se elija a velocidad normal; la retirada cancela "
                                        + "la misión y vuelve con postquemadores, en tránsito. Ninguno se cancela."),
                        rule("Misiones", "Patrullar · Reabastecimiento · Reconocimiento · Bombardeo", "Patrullar: el grupo se "
                                + "queda donde está, en misión y combatiendo; se cancela con la Retirada. "
                                + "Reconocimiento y Bombardeo: ver sus secciones. Al terminar una misión, cumplida o "
                                + "fracasada, los controles quedan libres (la retirada por fracaso no los da: va sola)."),
                        rule("Misión cancelada", "vuelve a su origen al " + MissionLifecycle.CANCELLED_THROTTLE
                                + " % de marcha", "Estado común a todas las misiones: todo bloqueado (solo las "
                                + "bengalas); si le disparan, fracasa y se retira. Al llegar empieza el enfriamiento. El bombardeo cancelado no: "
                                + "vuelve con los controles libres y sin enfriamiento."),
                        rule("Retirada", "zona anterior a su origen, con postquemadores y maniobras de emergencia",
                                "En tránsito y con las armas bloqueadas (solo las bengalas); lo mismo al fracasar una "
                                        + "misión."),
                        rule("Tácticas", "Combate estándar", "Bonificaciones constantes del grupo; al cambiarla tarda "
                                + "sus ticks de activación."),
                        rule("Enfriamiento", "empieza al terminar la orden", "Tras una retirada de emergencia, +"
                                + Retreat.WITHDRAW_ORDER_PENALTY_TURNS + " tick a las demás órdenes."),
                        rule("Dividir", "de 1 nave a todas menos una", "Al momento, en posición y sin orden en curso: "
                                + "las naves elegidas pasan a un grupo nuevo en la misma zona, con la táctica, la "
                                + "munición, el combustible y los enfriamientos del original, y reciben sus propias "
                                + "órdenes en la misma UT (SplitRules)."),
                        rule("Reforzar", "a otro grupo de su clase y zona", "El otro debe estar en posición y sin "
                                + "más orden que mantener posición; se suman naves, casco y escudo."),
                        rule("Grupos", "hasta " + BattleRules.MAX_GROUPS_PER_SIDE + " por bando", "Dividir no se "
                                + "puede con el tope alcanzado.")),
                null);
    }
}
