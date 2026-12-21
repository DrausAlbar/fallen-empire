package com.microgames.fallenempire.battle.missions.reconnaissance;

import static com.microgames.fallenempire.battle.core.doc.DocText.num;
import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;

/**
 * Ficha de la pestaña Mecánicas: la misión de reconocimiento.
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class ReconnaissanceDoc {

    private ReconnaissanceDoc() {
    }

    public static DocSection doc() {
        return section("reconocimiento", "fa-binoculars", "Misión: Reconocimiento (caza ligero)",
                "Va sin dejarse ver a una zona, escucha allí y vuelve. Reglas en Reconnaissance; las armas, en "
                        + "FireControl.",
                List.of(
                        rule("Requisitos", "exposición por debajo de " + Reconnaissance.EXPOSED_LEVEL.display()
                                + " · combustible ≥ " + num(Reconnaissance.MIN_FUEL) + " %", "Además, en espera de "
                                + "órdenes: en posición, sin misión, sin recibir "
                                + "refuerzos y sin el enfriamiento."),
                        rule("Zona objetivo", "la suya o delante, hasta el primer contacto", "Contactos con al menos "
                                + Reconnaissance.CONTACT_LEVEL.display() + ", recordados y fantasmas; sin contactos "
                                + "delante, hasta el final del campo."),
                        rule("Duración", Reconnaissance.STATION_TICKS + " ticks en destino", "Enfriamiento "
                                + Reconnaissance.COOLDOWN_TICKS + " ticks desde que termina la misión, acabe como acabe."),
                        rule("Controles", "marcha " + Reconnaissance.MISSION_THROTTLE + " % · sensores "
                                + Reconnaissance.TRAVEL_SENSOR_MODE.getLabel() + " a potencia "
                                + Reconnaissance.SENSOR_POWER.getLabel() + " · armas bloqueadas", "En destino, el modo que "
                                + "eligió al dar la orden: " + Reconnaissance.DEFAULT_STATION_MODE.getShortLabel()
                                + " (por defecto: solo escucha) o Activo (radar a esa potencia y "
                                + Reconnaissance.ACTIVE_STATION_SWEEP.getLabel() + ": ve más, pero emite). "
                                + "Postquemadores y maniobras apagados; el jugador no los cambia."),
                        rule("Cancelación", "el enemigo llega a " + Reconnaissance.CANCEL_LEVEL.display(),
                                "En la ida o en destino: misión cancelada, vuelve a su origen."),
                        rule("Fracaso", "le disparan (también misiles) en misión o cancelada", "En misión responde "
                                + "ese tick; después, retirada."),
                        rule("Misión cumplida", "empieza la vuelta a la marcha de la misión, en pasivo", "Los "
                                + "controles quedan libres. Si le disparan, enciende postquemadores y maniobras de "
                                + "emergencia, sin retirarse.")),
                null);
    }
}
