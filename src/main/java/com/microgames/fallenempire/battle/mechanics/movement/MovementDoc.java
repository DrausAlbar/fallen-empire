package com.microgames.fallenempire.battle.mechanics.movement;

import static com.microgames.fallenempire.battle.core.doc.DocText.num;
import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.battle.mechanics.propulsion.EmergencyManeuvers;
import com.microgames.fallenempire.battle.mechanics.propulsion.Fuel;
import com.microgames.fallenempire.battle.mechanics.signature.EmissionFormulas;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Ficha de la pestaña Mecánicas: zonas, movimiento, propulsión y combustible.
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class MovementDoc {

    private MovementDoc() {
    }

    public static DocSection doc() {
        return section("movimiento", "fa-route", "Zonas y movimiento",
                "El campo es un eje continuo partido en 9 zonas; cada grupo tiene su posición exacta. Armas y sensores "
                        + "cuentan la distancia en zonas.",
                List.of(
                        rule("Eje", BattleRules.AXIS_LENGTH + " unidades", "Anchos de zona: "
                                + java.util.Arrays.toString(BattleRules.ZONE_WIDTHS) + " (Tierra de nadie y las "
                                + "retaguardias, más anchas)."),
                        rule("Avance por tick", "velocidad × " + num(BattleRules.TRAVEL_SPEED_FACTOR) + " unidades",
                                "Cada flota empieza en el centro de su retaguardia; los viajes van en línea recta al "
                                        + "centro de la zona de destino."),
                        rule("Marcha", Throttle.THROTTLE_CHOICES + " %", "Velocidad × marcha / 100, agilidad × "
                                + "marcha / " + Throttle.CRUISE_THROTTLE + " y emisión térmica × marcha / "
                                + Throttle.CRUISE_THROTTLE + " (mínimo ×" + num(EmissionFormulas.THROTTLE_THERMAL_FLOOR)
                                + "; crucero = " + Throttle.CRUISE_THROTTLE
                                + " %)."),
                        rule("Postquemadores", "empuje × postquemador, emisión térmica × postquemador",
                                "El jugador los enciende y apaga a mano (botón PQ): en posición dan más evasión y "
                                        + "más calor; en viaje, el "
                                        + "resto del trayecto se recalcula con la velocidad nueva. También los encienden "
                                        + "las órdenes: el avance con postquemadores, la vuelta de una misión cumplida y "
                                        + "la retirada. La marcha no cuenta. Se apagan solos sin combustible."),
                        rule("Combustible", "−" + num(Fuel.BURN_PER_TICK) + " % por tick con postquemadores (0-"
                                        + num(Fuel.FULL) + " %)",
                                "A 0 no se encienden: el grupo viaja a su velocidad normal (si se acaba a mitad de "
                                        + "viaje, sigue a esa velocidad). Lo recargan las bahías de servicio a quien "
                                        + "reparan o reabastecen y, si no tienen nada que hacer, a quien le falte."),
                        rule("Depósito lleno", "empuje total × " + num(Fuel.COST_PER_THRUST)
                                        + " suministros por nave",
                                "Nº de propulsores × empuje / 100: caza ligero 3, acorazado 20. Se paga con el "
                                        + "presupuesto de las bahías que sobre y los suministros del bando."),
                        rule("Maniobras de emergencia", "maniobrabilidad ×"
                                        + num(EmergencyManeuvers.MANEUVERABILITY_FACTOR) + ", −"
                                        + num(EmergencyManeuvers.FUEL_PER_TICK) + " % de combustible por tick",
                                "Las enciende el jugador en grupos con propulsores que las permiten (ligeros y "
                                        + "medios). Se suman al gasto de los postquemadores y se apagan solas sin "
                                        + "combustible."),
                        rule("Zona de un grupo en viaje", "pasa a la siguiente a mitad del tramo",
                                "Los grupos en viaje cuentan en la zona por la que pasan: reciben fuego de paso."),
                        rule("Distancia de disparo", "zonas + 1 por cada Reserva implicada",
                                "Dentro de la misma zona es 0.")),
                null);
    }
}
