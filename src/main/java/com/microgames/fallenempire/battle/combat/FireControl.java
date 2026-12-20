package com.microgames.fallenempire.battle.combat;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.maneuvers.Reconnaissance;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;

/**
 * Bloqueo de las armas de un grupo según su situación. No es un valor de las armas: depende de lo que hace el grupo,
 * así que lo decide una sola función (weaponsLocked) que junta los motivos. Las bengalas no son armas que disparen
 * (Weapon.isPassive): defienden siempre, también con las armas bloqueadas. Puro.
 *
 * Motivos de bloqueo:
 *  - reconocimiento en cualquiera de sus fases (Reconnaissance);
 *  - misión cancelada (MissionPhase.CANCELLED, común a todas las misiones);
 *  - retirada (StackManeuvers.inEmergencyWithdrawal).
 * Devolver el fuego (returnsFire): el reconocimiento en misión (ida o destino) dispara el mismo tick en que le
 * disparan; después fracasa y se retira. Su computadora de tiro sigue rastreando mientras tanto (sin emitir), para
 * poder responder.
 */
public final class FireControl {

    private FireControl() {
    }

    /** Las armas del grupo no pueden disparar por su situación (salvo para devolver el fuego: returnsFire). */
    public static boolean weaponsLocked(BattleStack s) {
        return Reconnaissance.controlsLocked(s) || StackManeuvers.cancelled(s)
                || StackManeuvers.inEmergencyWithdrawal(s);
    }

    /** Con las armas bloqueadas, devuelve el fuego en el mismo tick en que le disparan. */
    public static boolean returnsFire(BattleStack s) {
        return Reconnaissance.inMission(s);
    }

    /** Su computadora de tiro sigue las pistas aunque no dispare (para poder devolver el fuego). */
    public static boolean keepsTracking(BattleStack s) {
        return returnsFire(s);
    }
}
