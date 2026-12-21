package com.microgames.fallenempire.battle.combat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.TrackingChannel;

/**
 * Búsqueda de filas de visibilidad (inteligencia de cada bando sobre cada grupo) y de adquisición (blancos que sigue
 * la computadora de tiro de cada arma) durante un tick; crea las que faltan y las añade al estado.
 */
public final class CombatLinks {
    private final CombatState st;
    private final Map<String, BattleVisibility> visibility = new HashMap<>();
    private final Map<String, BattleAcquisition> acquisition = new HashMap<>();
    private final Map<String, BattleAcquisition> released = new HashMap<>();   // soltadas este turno

    public CombatLinks(CombatState st) {
        this.st = st;
        for (BattleVisibility v : st.visibilities()) {
            visibility.put(key(v.getObserverSide().getId(), v.getTargetStack().getId()), v);
        }
        for (BattleAcquisition a : st.acquisitions()) {
            acquisition.put(lockKey(a.getAttackerStack().getId(), a.getSlot(), a.getTargetStack().getId()), a);
        }
    }

    private static String key(Long a, Long b) {
        return a + ":" + b;
    }

    public BattleVisibility visibility(BattleSide observer, BattleStack target) {
        return visibility.computeIfAbsent(key(observer.getId(), target.getId()), k -> {
            BattleVisibility v = new BattleVisibility();
            v.setObserverSide(observer);
            v.setTargetStack(target);
            st.visibilities().add(v);
            return v;
        });
    }

    public double intel(BattleSide observer, BattleStack target) {
        BattleVisibility v = visibility.get(key(observer.getId(), target.getId()));
        return v == null ? 0 : v.getIntel();
    }

    private static String lockKey(Long shooter, int slot, Long target) {
        return shooter + ":" + slot + ":" + target;
    }

    public BattleAcquisition acquisitionOrNull(BattleStack shooter, int slot, BattleStack target) {
        return acquisition.get(lockKey(shooter.getId(), slot, target.getId()));
    }

    /** Blancos que siguen los canales de la computadora del arma (ranura) del grupo. */
    public List<BattleAcquisition> rowsOf(BattleStack shooter, int slot) {
        return st.acquisitions().stream()
                .filter(a -> a.getAttackerStack() == shooter && a.getSlot() == slot).toList();
    }

    /** Suelta el blanco: la fila se borra y su barra se pierde. */
    public void drop(BattleAcquisition a) {
        String k = lockKey(a.getAttackerStack().getId(), a.getSlot(), a.getTargetStack().getId());
        acquisition.remove(k);
        released.put(k, a);
        st.acquisitions().remove(a);
        st.droppedAcquisitions().add(a);
    }

    /**
     * Empieza a seguir el blanco con el canal, desde cero. Si esa misma fila se soltó este turno se reutiliza (con
     * la barra a cero), para no borrar e insertar la misma fila.
     */
    public BattleAcquisition track(BattleStack shooter, int slot, BattleStack target, TrackingChannel channel) {
        String k = lockKey(shooter.getId(), slot, target.getId());
        BattleAcquisition a = acquisition.get(k);
        if (a == null) {
            a = released.remove(k);
            if (a != null) {
                st.droppedAcquisitions().remove(a);
            } else {
                a = new BattleAcquisition();
                a.setAttackerStack(shooter);
                a.setSlot(slot);
                a.setTargetStack(target);
            }
            acquisition.put(k, a);
            st.acquisitions().add(a);
        }
        a.setChannel(channel);
        a.setProgress(0);
        return a;
    }
}
