package com.microgames.fallenempire.battle.missions.common;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.missions.MissionRegistry;
import com.microgames.fallenempire.battle.missions.common.MissionRules;

/**
 * Bloqueo de las armas de un grupo según su situación. No es un valor de las armas: depende de lo que hace el grupo,
 * así que lo deciden dos funciones que juntan los motivos: weaponsLocked (todas) y weaponLocked (una sola). Las bengalas
 * no son armas que disparen (Weapon.isPassive): defienden siempre, también con las armas bloqueadas. Puro.
 *
 * Motivos de bloqueo de todas las armas:
 *  - reconocimiento en cualquiera de sus fases (Reconnaissance);
 *  - bombardeo en la ida sin detectar (Bombing.allWeaponsLocked);
 *  - misión cancelada (MissionPhase.CANCELLED, común a todas las misiones);
 *  - retirada (Retreat.inEmergencyWithdrawal).
 * Motivos de bloqueo de una sola arma: el torpedo del bombardeo en la ida detectada (Bombing.weaponLocked).
 * Devolver el fuego (returnsFire): el reconocimiento en misión (ida o destino) dispara el mismo tick en que le
 * disparan; después fracasa y se retira. Su computadora de tiro sigue rastreando mientras tanto (sin emitir), para
 * poder responder. El bombardeo en la ida también rastrea (keepsTracking), para atacar nada más llegar.
 * Cada misión dice lo suyo (Mission, por MissionRegistry); aquí se juntan con las reglas comunes.
 */
public final class FireControl {

    private FireControl() {
    }

    /** Las armas del grupo no pueden disparar por su situación (salvo para devolver el fuego: returnsFire). */
    public static boolean weaponsLocked(BattleStack s) {
        return MissionRegistry.of(s).weaponsLocked(s)
                || MissionRules.cancelledPenalized(s)
                || Retreat.inEmergencyWithdrawal(s);
    }

    /** Esta arma no puede disparar aunque el grupo sí combata (el torpedo del bombardeo detectado en la ida). */
    public static boolean weaponLocked(BattleStack s, Weapon w) {
        return MissionRegistry.of(s).weaponLocked(s, w);
    }

    /** Con las armas bloqueadas, devuelve el fuego en el mismo tick en que le disparan. */
    public static boolean returnsFire(BattleStack s) {
        return MissionRegistry.of(s).returnsFire(s);
    }

    /** Su computadora de tiro sigue las pistas aunque no dispare: para devolver el fuego o para atacar al llegar. */
    public static boolean keepsTracking(BattleStack s) {
        return MissionRegistry.of(s).keepsTracking(s);
    }
}
