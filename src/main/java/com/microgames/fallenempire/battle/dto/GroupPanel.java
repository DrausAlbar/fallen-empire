package com.microgames.fallenempire.battle.dto;

import java.util.List;
import java.util.stream.IntStream;

import com.microgames.fallenempire.battle.combat.IntelLevel;

/**
 * Tarjeta grande del grupo, la que se abre al pulsar un grupo en la batalla (GroupPanelBuilder; muestras en AdminCardSamples): la
 * cabecera (insignia, nombre corto, clase y naves), el escudo y el casco con sus valores, y la sección de los
 * propulsores (marcha, postquemadores y maniobras de emergencia, con el combustible). statusKind da el color de su
 * situación (borde): position (en espera), combat (en combate activo: ActiveCombat.inCombat, el mismo que corta la
 * munición y las bahías de servicio), mission, retreat o transit (en movimiento); la cabecera y los botones activos
 * siguen el tema del jugador.
 */
public record GroupPanel(String name, String className, int ships, String icon,
                         String statusKind, String statusLabel,
                         long shield, long shieldMax, long hull, long hullMax,
                         Integer position,              // posición en el eje (0-3000): Movement.positionAt; null en las muestras sin ella
                         Exposure exposure,             // lo que el enemigo sabe de este grupo (IntelLevel)
                         boolean activeCombat,          // en combate activo (ActiveCombat.inCombat): el indicador rojo que parpadea
                         String engineName,
                         int throttle,                  // marcha actual: 50, 75 o 100
                         int speed,                     // velocidad actual (marcha o postquemadores): MissionLifecycle
                         boolean afterburnerAvailable,  // su propulsión tiene postquemadores
                         boolean afterburnerOn,
                         boolean emergencyAvailable,    // su propulsión permite las maniobras de emergencia
                         boolean emergencyOn,
                         int fuelPercent,
                         SensorPanel sensors,
                         FireControlPanel fireControl,
                         List<PanelWeapon> weapons,
                         OrderPanel orders,             // tácticas, movimientos y misiones (columna derecha)
                         Long stackId) {                // el grupo (para enviar sus órdenes); null en las muestras

    /** El arma de esa ranura dispara a la pista de ese nombre (botones 1-2-3 de las pistas). */
    public boolean assignedTo(int slot, String channel) {
        return weapons != null && weapons.stream()
                .anyMatch(w -> w.slot() == slot && channel != null && channel.equals(w.track()));
    }

    /** Marchas que se pueden elegir. */
    public static final List<Integer> THROTTLES = List.of(50, 75, 100);
    /** Con este % de combustible o menos, los botones de postquemadores y maniobras avisan en rojo parpadeante. */
    public static final int FUEL_LOW_PERCENT = 10;
    /** Barra de combustible: verde desde este % (66-100). */
    public static final int FUEL_GREEN_FROM = 66;
    /** Barra de combustible: amarilla desde este % (33-65); por debajo, roja (0-32). */
    public static final int FUEL_YELLOW_FROM = 33;

    /** Color de la barra de combustible: ok (verde), mid (amarillo), low (rojo) o empty (vacío, rojo). */
    public String fuelLevel() {
        return fuelPercent <= 0 ? "empty"
                : fuelPercent < FUEL_YELLOW_FROM ? "low"
                : fuelPercent < FUEL_GREEN_FROM ? "mid" : "ok";
    }

    /** Está gastando combustible ahora: postquemadores o maniobras encendidos y le queda (rayas en la barra). */
    public boolean fuelBurning() {
        return fuelPercent > 0 && (afterburnerAvailable && afterburnerOn || emergencyAvailable && emergencyOn);
    }

    /** Las marcas de la barra, donde cambia de color. */
    public List<Integer> fuelMarks() {
        return List.of(FUEL_YELLOW_FROM, FUEL_GREEN_FROM);
    }

    /** Marcas del indicador de exposición: una por nivel de IntelLevel por encima de furtivo (1 … maxRank). */
    public List<Integer> exposureMarks() {
        return IntStream.rangeClosed(1, IntelLevel.maxRank()).boxed().toList();
    }

    /** THROTTLES, para la plantilla. */
    public List<Integer> throttles() {
        return THROTTLES;
    }

    public int shieldPercent() {
        return percent(shield, shieldMax);
    }

    public int hullPercent() {
        return percent(hull, hullMax);
    }

    /** Color del casco según lo que le queda: ok, mid o low. */
    public String hullLevel() {
        int p = hullPercent();
        return p < 30 ? "low" : p < 60 ? "mid" : "ok";
    }

    /** Estado del botón de los postquemadores (fuelState). */
    public String afterburnerState() {
        return fuelState(afterburnerAvailable, afterburnerOn, fuelPercent);
    }

    /** Estado del botón de las maniobras de emergencia (fuelState). */
    public String emergencyState() {
        return fuelState(emergencyAvailable, emergencyOn, fuelPercent);
    }

    /**
     * Estado de un botón que gasta combustible: off (su propulsión no lo tiene), empty (sin combustible: rojo
     * fijo), low (FUEL_LOW_PERCENT o menos: rojo parpadeante), on (encendido: amarillo parpadeante) o ready
     * (apagado y con combustible: verde).
     */
    public static String fuelState(boolean available, boolean on, int fuelPercent) {
        if (!available) {
            return "off";
        }
        if (fuelPercent <= 0) {
            return "empty";
        }
        if (fuelPercent <= FUEL_LOW_PERCENT) {
            return "low";
        }
        return on ? "on" : "ready";
    }

    private static int percent(long value, long max) {
        return max <= 0 ? 0 : (int) Math.round(100.0 * Math.max(0, Math.min(value, max)) / max);
    }
}
