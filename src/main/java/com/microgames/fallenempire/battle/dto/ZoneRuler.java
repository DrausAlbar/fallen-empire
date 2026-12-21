package com.microgames.fallenempire.battle.dto;

import java.util.List;

/**
 * Regla de una zona del mapa, en unidades del eje medidas desde la reserva propia (el borde izquierdo del mapa):
 * dónde empieza, su centro y dónde acaba, su ancho, la distancia de su centro al de la zona de atrás (toRear) y al
 * de la de delante (toFront; null en los extremos) y las marcas de la regla (ticks, en % del ancho de la zona).
 * last: la última zona, que también rotula su final.
 */
public record ZoneRuler(int start, int center, int end, int width, Integer toRear, Integer toFront,
                        List<RulerTick> ticks, boolean last) {
}
