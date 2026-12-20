package com.microgames.fallenempire.battle.services;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.maneuvers.ZoneGeometry;

/**
 * Regla de distancias del mapa de la batalla: para cada zona, dónde empieza, su centro y dónde acaba, medidos desde la
 * reserva propia (el borde izquierdo del mapa de quien mira), y la distancia de su centro a los de sus vecinas. El
 * mapa dibuja las zonas con el mismo ancho, así que la regla va por zonas: sus marcas se reparten dentro de cada una
 * según su ancho real. Pura, sin BD.
 */
public final class ZoneRulers {

    /** Cada cuántas unidades del eje hay una marca corta. */
    public static final int MINOR_STEP = 50;
    /** Cada cuántas unidades del eje hay una marca larga. */
    public static final int MAJOR_STEP = 250;

    private ZoneRulers() {
    }

    /** Regla de la zona axisIndex (índice absoluto del eje) tal como la ve el bando viewer. */
    public static BattleView.ZoneRuler of(ZoneGeometry geometry, int axisIndex, SideRole viewer) {
        int last = geometry.zoneCount() - 1;
        boolean mirrored = viewer == SideRole.DEFENDER;   // el defensor ve el eje al revés: su reserva es la zona 8
        int length = geometry.end(last);
        int start = mirrored ? mirror(geometry.end(axisIndex), length) : geometry.start(axisIndex);
        int end = mirrored ? mirror(geometry.start(axisIndex), length) : geometry.end(axisIndex);
        int center = mirrored ? mirror(geometry.center(axisIndex), length) : geometry.center(axisIndex);
        int rear = mirrored ? axisIndex + 1 : axisIndex - 1;    // zona de atrás (a la izquierda en el mapa)
        int front = mirrored ? axisIndex - 1 : axisIndex + 1;   // zona de delante (a la derecha)
        Integer toRear = rear >= 0 && rear <= last ? geometry.distance(axisIndex, rear) : null;
        Integer toFront = front >= 0 && front <= last ? geometry.distance(axisIndex, front) : null;
        boolean lastOnMap = mirrored ? axisIndex == 0 : axisIndex == last;
        return new BattleView.ZoneRuler(start, center, end, end - start, toRear, toFront, ticks(start, end), lastOnMap);
    }

    /** Posición vista desde la otra punta de un eje de esa longitud. */
    static int mirror(int position, int length) {
        return length - position;
    }

    /** Marcas de la regla entre start y end (los extremos no: los pone la frontera), en % del ancho de la zona. */
    static List<BattleView.RulerTick> ticks(int start, int end) {
        List<BattleView.RulerTick> result = new ArrayList<>();
        int width = end - start;
        if (width <= 0) {
            return result;
        }
        for (int p = (start / MINOR_STEP + 1) * MINOR_STEP; p < end; p += MINOR_STEP) {
            result.add(new BattleView.RulerTick(100.0 * (p - start) / width, p % MAJOR_STEP == 0));
        }
        return result;
    }
}
