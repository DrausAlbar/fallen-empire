package com.microgames.fallenempire.battle.mechanics.propulsion;

import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import com.microgames.fallenempire.battle.missions.common.Retreat;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import com.microgames.fallenempire.battle.missions.common.MissionControls;
import com.microgames.fallenempire.battle.missions.MissionRegistry;
import com.microgames.fallenempire.battle.combat.EmergencyManeuvers;
import com.microgames.fallenempire.battle.combat.Fuel;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.rules.ZoneGeometry;

/**
 * Postquemadores y maniobras de emergencia de un grupo: cuándo se piden, su velocidad, el combustible que gastan y el reajuste del viaje en curso al encenderlos o apagarlos.
 */
public final class Afterburners {

    private Afterburners() {
    }

    /**
     * Velocidad con los postquemadores (vuelta de una misión cumplida): la de la clase con ellos encendidos, por sus
     * modificadores de velocidad; nunca menos que la normal. Sin combustible, la normal (al 100 %).
     */
    public static int afterburnerSpeed(BattleStack s) {
        int normal = Math.max(1, (int) Math.floor(s.getShipClass().getSpeed() * s.getSpeedFactor()));
        if (!Fuel.hasFuel(s)) {
            return normal;
        }
        int boosted = (int) Math.floor(s.getShipClass().getAfterburnerSpeed() * s.getSpeedFactor());
        return Math.max(normal, boosted);
    }

    /**
     * Postquemadores encendidos: vuelve de una misión cumplida o escapa en una retirada de emergencia. El reconocimiento
     * vuelve sigiloso a su marcha y solo los enciende si lo detectan en la vuelta (afterburnerFromTurn). Sin combustible
     * (Fuel) no se encienden.
     */
    public static boolean afterburnersOn(BattleStack s) {
        return Fuel.hasFuel(s) && afterburnersWanted(s);
    }

    /**
     * La situación del grupo pide los postquemadores (los tenga o no encendidos por falta de combustible): el jugador los
     * encendió a mano (botón PQ) o los pide la orden en curso.
     */
    public static boolean afterburnersWanted(BattleStack s) {
        if (MissionControls.controlsLocked(s)) {
            // Controles de la misión: apagados, salvo el bombardeo detectado, que puede encenderlos a mano.
            return MissionRegistry.of(s).afterburnersAllowed(s) && s.isAfterburners();
        }
        if (s.isAfterburners()) {
            return true;   // encendidos a mano
        }
        if (Retreat.inEmergencyWithdrawal(s)) {
            return true;   // la retirada de emergencia escapa con los postquemadores
        }
        if (s.getMissionPhase() == MissionPhase.OUTBOUND && s.getMissionOrder() != null
                && Integer.valueOf(Throttle.AFTERBURNER_CHOICE).equals(s.getMissionThrottle())) {
            return true;   // avance con los postquemadores elegidos
        }
        // Vuelta de una misión cumplida con los postquemadores; las que vuelven en manos del jugador, solo si los enciende.
        return s.getMissionPhase() == MissionPhase.RETURNING && s.getMissionOrder() != null
                && !MissionLifecycle.playerControlledReturn(s.getMissionOrder());
    }

    /**
     * La situación del grupo pide las maniobras de emergencia (las tenga o no por su propulsión y su combustible:
     * combat.EmergencyManeuvers.active): el jugador las encendió, va en retirada o es la vuelta de un reconocimiento
     * al que le dispararon. Con los controles fijados por una misión, lo que elija el jugador no cuenta.
     */
    public static boolean emergencyManeuversWanted(BattleStack s) {
        if (MissionControls.controlsLocked(s)) {
            return MissionRegistry.of(s).afterburnersAllowed(s) && s.isEmergencyManeuvers();   // el bombardeo detectado, a mano
        }
        return s.isEmergencyManeuvers() || Retreat.inEmergencyWithdrawal(s);
    }

    /**
     * Reconocimiento detectado en la vuelta: enciende los postquemadores y las maniobras de emergencia (ya en manos del
     * jugador, que puede apagarlos) y recorre lo que le queda a su velocidad; no fracasa. Solo la primera vez.
     */
    public static void igniteAfterburners(BattleStack s, int currentTurn, ZoneGeometry geometry) {
        if (s.getMissionPhase() != MissionPhase.RETURNING || s.getAfterburnerFromTurn() != null) {
            return;
        }
        s.setAfterburnerFromTurn(currentTurn);
        s.setAfterburners(true);
        s.setEmergencyManeuvers(true);
        retime(s, currentTurn, geometry);
    }

    /**
     * El resto del viaje en curso sale de donde está ahora, a la velocidad que lleva (travelSpeed), si con ella llega
     * antes.
     */
    public static void retime(BattleStack s, int currentTurn, ZoneGeometry geometry) {
        Integer to = Movement.travelLeg(s);
        if (geometry == null || to == null) {
            return;
        }
        int pos = Movement.positionAt(s, currentTurn, geometry);
        int left = geometry.travelTurnsFrom(pos, to, Throttle.travelSpeed(s));
        if (currentTurn + 1 + left < s.getArrivesAtTurn()) {
            s.setZoneIndex(geometry.zoneOf(pos));
            s.setPosition(pos);
            s.setMissionTravelTurns(1 + left);
            s.setArrivesAtTurn(currentTurn + 1 + left);
        }
    }

    /**
     * Gasta el combustible del tick: el de los postquemadores encendidos (Fuel.BURN_PER_TICK) más el de las maniobras
     * de emergencia (EmergencyManeuvers.FUEL_PER_TICK). Si se acaba, las maniobras se apagan y, a mitad de viaje con
     * postquemadores, recorre lo que le queda a su velocidad normal desde el tick siguiente.
     */
    public static void burnFuel(BattleStack s, int currentTurn, ZoneGeometry geometry) {
        boolean afterburners = afterburnersOn(s);
        double amount = (afterburners ? Fuel.BURN_PER_TICK : 0) + EmergencyManeuvers.fuelThisTick(s);
        if (!Fuel.burn(s, amount)) {
            return;
        }
        s.setEmergencyManeuvers(false);
        s.setAfterburners(false);
        if (afterburners) {
            afterburnersOut(s, currentTurn, geometry);
        }
    }

    /** Postquemadores apagados por falta de combustible: el resto del viaje sale de donde está, a la velocidad normal. */
    public static void afterburnersOut(BattleStack s, int currentTurn, ZoneGeometry geometry) {
        Integer to = Movement.travelLeg(s);
        if (geometry == null || to == null) {
            return;
        }
        int pos = Movement.positionAt(s, currentTurn, geometry);
        int left = geometry.travelTurnsFrom(pos, to, Throttle.speed(s));
        if (left <= 0) {
            return;
        }
        s.setZoneIndex(geometry.zoneOf(pos));
        s.setPosition(pos);
        s.setMissionTravelTurns(1 + left);
        s.setArrivesAtTurn(currentTurn + 1 + left);
    }

    /**
     * Enciende o apaga a mano los postquemadores (botón PQ) entre dos ticks; currentTurn es el último resuelto. A mitad
     * de viaje, si con eso cambia la velocidad, el resto del trayecto sale de donde está a la velocidad nueva: llega
     * antes al encenderlos y más tarde al apagarlos (nunca al revés por el redondeo).
     */
    public static void setAfterburners(BattleStack s, boolean on, int currentTurn, ZoneGeometry geometry) {
        boolean before = afterburnersOn(s);
        s.setAfterburners(on);
        boolean now = afterburnersOn(s);
        Integer to = Movement.travelLeg(s);
        if (before == now || geometry == null || to == null) {
            return;
        }
        int pos = Movement.positionAt(s, currentTurn, geometry);
        int left = geometry.travelTurnsFrom(pos, to, Throttle.travelSpeed(s));
        int arrives = currentTurn + 1 + left;
        if (left <= 0 || (now ? arrives >= s.getArrivesAtTurn() : arrives <= s.getArrivesAtTurn())) {
            return;
        }
        s.setZoneIndex(geometry.zoneOf(pos));
        s.setPosition(pos);
        s.setMissionTravelTurns(1 + left);
        s.setArrivesAtTurn(arrives);
    }

    /** Postquemadores encendidos a mano (botón PQ) y con combustible para ir con ellos. */
    public static boolean manualAfterburners(BattleStack s) {
        return s.isAfterburners() && Fuel.hasFuel(s);
    }

}
