package com.microgames.fallenempire.battle.mechanics.engagement;

import com.microgames.fallenempire.battle.combat.CombatCatalog;
import com.microgames.fallenempire.battle.combat.CombatLinks;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.missions.common.FireControl;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.combat.TrackingFormulas;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.Weapon;

/**
 * Quién puede combatir y contra quién: si un grupo entra en combate este tick, la distancia entre dos grupos y si un
 * arma puede seguir a un blanco (inteligencia mínima y alcance). Lo usan el rastreo y el disparo.
 */
public final class Engagement {

    /** Distancia sin límite para REACH: multiplicada por 0 deja las armas solo para su propia zona. */
    public static final double NO_REACH_LIMIT = 99;

    private Engagement() {
    }

    /**
     * Puede entrar en combate (rastrear y disparar) este tick. De viaje también, salvo con las armas bloqueadas
     * (FireControl: reconocimiento, misión cancelada o retirada).
     */
    public static boolean canEngage(BattleStack s, int turn) {
        if (s.getShipCount() <= 0) {
            return false;
        }
        return !FireControl.weaponsLocked(s);   // bloqueadas: solo las bengalas (y devolver el fuego: fire)
    }

    /** El arma puede seguir al blanco: tiene sobre él la inteligencia mínima del arma y le alcanza. */
    public static boolean trackable(CombatState st, CombatCatalog cat, StatResolver stats, CombatLinks links,
                                    BattleStack shooter, Weapon w, BattleStack t) {
        if (!TrackingFormulas.intelEnough(links.intel(shooter.getSide(), t), w.getMinIntel())) {
            return false;
        }
        int zones = Math.abs(st.zoneOf(shooter) - st.zoneOf(t));
        if (zones > stats.apply(ModifierStat.REACH, shooter, NO_REACH_LIMIT) + 1e-9) {
            return false;   // REACH limita a cuántas zonas disparan sus armas
        }
        return cat.reaches(w, distance(st, shooter, t));
    }

    /** Distancia entre dos grupos: unidades del eje entre sus posiciones (también a mitad de viaje). */
    public static int distance(CombatState st, BattleStack shooter, BattleStack target) {
        return Math.abs(st.positionOf(shooter) - st.positionOf(target));
    }
}
