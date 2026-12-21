package com.microgames.fallenempire.battle.mechanics.tracking;

import static com.microgames.fallenempire.battle.core.doc.DocText.num;
import static com.microgames.fallenempire.battle.core.doc.DocText.pct;
import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.combat.TrackingFormulas;
import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.battle.entities.TrackingChannel;

/**
 * Ficha de la pestaña Mecánicas: el rastreo y la fijación (computadora de tiro).
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class TrackingDoc {

    private TrackingDoc() {
    }

    public static DocSection doc() {
        return section("fijacion", "fa-crosshairs", "Rastreo y fijación (computadora de tiro)",
                "Cada grupo tiene una computadora de tiro con un pool de pistas: cada pista sigue un blanco distinto y "
                        + "su barra sube cada tick. Las armas no rastrean: cada una dispara a una pista cuya barra llega "
                        + "a su umbral. Los misiles y torpedos, además, fijan su blanco antes de cada lanzamiento.",
                List.of(
                        rule("Tipos de pista", TrackingChannel.labels(List.of(TrackingChannel.POOL)),
                                "Los tipos que tiene cada grupo (sin límite de número) los da su computadora de tiro. "
                                        + "Cada blanco lo sigue una sola pista. Solo se rastrea desde "
                                        + IntelLevel.of(TrackingFormulas.TRACK_MIN_INTEL).display()
                                        + " y si alguna arma del grupo puede seguir al blanco."),
                        rule("Objetivo", "solo el blanco objetivo de la misión",
                                "Se elige antes que las demás: si otra pista ya lo seguía, se cambian los papeles con "
                                        + "su barra. Sin objetivo de misión, queda libre. Es una pista más: las armas "
                                        + "disparan a la pista lista de más daño esperado."),
                        rule("Valor de un blanco", "suma del daño esperado de las armas que le alcanzan",
                                "El tamaño preferido de cada arma pesa ×"
                                        + num(CombatFormulas.PREFERRED_TARGET_WEIGHT) + "."),
                        rule("Prioritaria", "la que elige el jugador o la que más vale",
                                "Sin elección del jugador, cambia si otro vale ×"
                                        + num(TrackingFormulas.CHANNEL_SWITCH_MARGIN) + " más."),
                        rule("Principal", "estable",
                                "Solo la releva la prioritaria: cuando su barra la alcanza y su blanco vale ×"
                                        + num(TrackingFormulas.PRINCIPAL_SWITCH_MARGIN) + " más (la del jugador, "
                                        + "sin margen). Se cambian los papeles sin perder ninguna barra."),
                        rule("Oportunidad", "valor × subida / (1 + distancia)",
                                "Lo que se puede aprovechar ahora; cambia si otro es ×"
                                        + num(TrackingFormulas.CHANNEL_SWITCH_MARGIN) + " mejor. Su barra sube con"
                                        + " la bonificación de oportunidad de la computadora (por defecto ×"
                                        + num(TrackingFormulas.DEFAULT_OPPORTUNITY_BONUS) + ")."),
                        rule("Subida por tick", "adquisición × " + num(TrackingFormulas.TRACK_RATE_SCALE)
                                        + " × facilidad de fijación (TRACKABILITY) × F_inteligencia",
                                "F_inteligencia lineal: ×" + num(CombatFormulas.MIN_INTEL_LOCK) + " con 0 a ×"
                                        + num(CombatFormulas.MAX_INTEL_LOCK) + " con Completado."),
                        rule("Pérdida", "conserva la retención de la computadora por tick (por defecto "
                                        + pct(TrackingFormulas.DEFAULT_RETENTION) + ")",
                                "Si ya no se puede rastrear (inteligencia o alcance). Por debajo de "
                                        + pct(TrackingFormulas.TRACK_DROP_BELOW) + " se suelta. Disparar no la gasta."),
                        rule("Umbral de pista del arma", "0-1",
                                "Dispara a la pista lista de más daño esperado. Ligeras bajo, pesadas alto."),
                        rule("Fijación propia (misiles y torpedos)", "sube pista / ticks de fijación por tick",
                                "Con la pista completa tarda sus ticks; con media pista, el doble. Se gasta al "
                                        + "disparar. Cambia de blanco solo si otro vale ×"
                                        + num(TrackingFormulas.WEAPON_SWITCH_MARGIN) + " más. Corre a la vez que "
                                        + "la cadencia: manda la más lenta.")),
                null);
    }
}
