package com.microgames.fallenempire.battle.missions.bombing;

import static com.microgames.fallenempire.battle.core.doc.DocText.num;
import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;

/**
 * Ficha de la pestaña Mecánicas: la misión de bombardeo.
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class BombingDoc {

    private BombingDoc() {
    }

    public static DocSection doc() {
        return section("bombardeo", "fa-bomb", "Misión: Bombardeo (caza pesado)",
                "Espera al torpedo, va sin dejarse ver hasta la zona anterior a la de un grupo enemigo, lo ataca y "
                        + "vuelve. Reglas en Bombing; las armas, en FireControl; la pista Objetivo, en TrackingPhase.",
                List.of(
                        rule("Requisitos", "exposición por debajo de " + Bombing.EXPOSED_LEVEL.display()
                                + " · combustible ≥ " + num(Bombing.MIN_FUEL) + " %", "Además, en espera de órdenes, "
                                + "sin el enfriamiento."),
                        rule("Objetivo", "grupo enemigo vivo con " + Bombing.TARGET_MIN_LEVEL.display() + " o más",
                                "Se guarda en BattleStack.missionTargetId y lo sigue la pista Objetivo."),
                        rule("Salida", "torpedo (" + Bombing.STRIKE_WEAPON_CODE + ") recargado y con munición",
                                "Mientras no lo está, la orden pasa al tick siguiente; sin munición se anula. Sale en el "
                                        + "mismo tick en que está listo."),
                        rule("Destino", "zona anterior a la del objetivo", "Fijada al salir. Si el objetivo está en "
                                + "su zona o detrás, ataca desde la suya."),
                        rule("Ida", "marcha " + Bombing.MISSION_THROTTLE + " % · sensores "
                                + Bombing.SENSOR_MODE.getLabel() + " a potencia " + Bombing.SENSOR_POWER.getLabel()
                                + " · armas bloqueadas", "En tránsito; solo las bengalas. La computadora sigue las "
                                + "pistas y fija el torpedo para atacar al llegar."),
                        rule("Detectada", "el enemigo llega a " + Bombing.DETECTED_LEVEL.display()
                                + " o le disparan", "Marcha " + Bombing.DETECTED_THROTTLE + " %, combate, puede "
                                + "encender postquemadores y maniobras; solo el torpedo sigue bloqueado. No cancela."),
                        rule("Ataque", Bombing.STRIKE_TICKS + " tick en destino", "Armas libres; las armas prefieren "
                                + "el objetivo si su pista está lista. Cumplida si lanza el torpedo al objetivo, "
                                + "aunque lo intercepten; si no, vuelve igual sin cumplirla."),
                        rule("Vuelta", "marcha " + Bombing.RETURN_THROTTLE + " % con postquemadores y maniobras",
                                "Combatiendo y con los controles libres."),
                        rule("Cancelar", "con la Retirada, en la ida", "Sin castigo: vuelve a su origen combatiendo, "
                                + "con los controles libres y sin enfriamiento."),
                        rule("Enfriamiento", Bombing.COOLDOWN_TICKS + " ticks desde que termina", null)),
                null);
    }
}
