package com.microgames.fallenempire.strategic;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.microgames.fallenempire.game.engine.GameEvent;
import com.microgames.fallenempire.game.engine.GameEventHandler;
import com.microgames.fallenempire.game.engine.GameEventRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.strategic.rules.EventOrder;

/**
 * Ejecuta los eventos vencidos de una partida (docs/plan-colonias.md 3.1), en orden de instante e id, con el manejador
 * de su tipo. Cada evento se borra antes de manejarlo; los que programe un manejador para un instante ya vencido se
 * ejecutan en la misma pasada. Un tope por tic evita que un manejador que se reprograma sin fin bloquee la partida.
 */
@Component
public class EventDispatcher {

    private static final Logger log = LoggerFactory.getLogger(EventDispatcher.class);

    /** Eventos que se ejecutan como mucho en un tic (el resto, en el siguiente). */
    public static final int MAX_EVENTS_PER_TICK = 2000;

    private final GameEventRepository events;
    private final Map<String, GameEventHandler> byType = new HashMap<>();

    public EventDispatcher(GameEventRepository events, List<GameEventHandler> handlers) {
        this.events = events;
        for (GameEventHandler h : handlers) {
            if (byType.put(h.type(), h) != null) {
                throw new IllegalStateException("Dos manejadores para el tipo de evento " + h.type());
            }
        }
    }

    /** Ejecuta los vencidos hasta el instante {@code until}. Devuelve cuántos ha ejecutado. */
    public int dispatchDue(Game game, long until, int budget) {
        int done = 0;
        while (done < budget) {
            List<GameEvent> due = EventOrder.sorted(
                    events.findByGameIdAndAtGameSecondsLessThanEqual(game.getId(), until),
                    GameEvent::getAtGameSeconds, GameEvent::getId);
            if (due.isEmpty()) {
                break;
            }
            for (GameEvent e : due) {
                if (done >= budget) {
                    break;
                }
                events.delete(e);
                GameEventHandler h = byType.get(e.getType());
                if (h == null) {
                    log.warn("Partida {}: evento {} de tipo desconocido {}, descartado", game.getId(), e.getId(),
                            e.getType());
                } else {
                    h.handle(game, e);
                }
                done++;
            }
        }
        return done;
    }
}