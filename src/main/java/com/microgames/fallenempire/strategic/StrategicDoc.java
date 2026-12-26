package com.microgames.fallenempire.strategic;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.Arrays;
import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.game.engine.PulseStage;
import com.microgames.fallenempire.game.rules.ColonyRules;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.strategic.rules.PulseSchedule;

/**
 * Ficha de la pestaña Mecánicas (modo colonias): el tiempo y el motor estratégico. Lee sus constantes en vivo; al
 * cambiar el motor, cambiar aquí su texto.
 */
public final class StrategicDoc {

    private StrategicDoc() {
    }

    public static DocSection doc() {
        return section("col-tiempo", "fa-hourglass-half", "Tiempo y motor estratégico",
                "Todo se guarda en segundos de juego; el jugador ve el calendario imperial. En cada tic, los eventos "
                        + "(fin de una construcción, llegada de una flota…) y los turnos se ejecutan intercalados por "
                        + "instante: antes de cada turno de trabajo, los eventos hasta su instante.",
                List.of(
                        rule("Jornada", ImperialCalendar.JORNADA_SECONDS + " s de juego", "A velocidad x1, una hora "
                                + "real."),
                        rule("Ciclo", ImperialCalendar.JORNADAS_PER_CYCLE + " jornadas", "A x1, un día real. Una "
                                + "partida estándar dura " + ColonyRules.STANDARD_DURATION_CYCLES + " ciclos."),
                        rule("Turno de trabajo", ColonyRules.STANDARD_PULSE_SECONDS + " s de juego", "Lo continuo (producción, "
                                + "población, mercados…). El turno de trabajo n ocurre en n × intervalo."),
                        rule("Recuperación", PulseSchedule.MAX_PULSES_PER_TICK + " turnos por tic", "Si la partida va "
                                + "atrasada, el resto se recupera en los tics siguientes."),
                        rule("Eventos por tic", EventDispatcher.MAX_EVENTS_PER_TICK + "", "En orden de instante y, a "
                                + "igual instante, de id."),
                        rule("Azar del turno de trabajo", "Random(semilla × 1000003 + turno)", "Uno por turno, "
                                + "compartido por "
                                + "sus etapas en su orden.")),
                Arrays.stream(PulseStage.values()).map(PulseStage::getLabel).toList());
    }
}