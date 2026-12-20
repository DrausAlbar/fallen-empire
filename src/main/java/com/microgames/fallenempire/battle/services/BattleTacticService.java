package com.microgames.fallenempire.battle.services;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ModifierSource;
import com.microgames.fallenempire.battle.entities.Tactic;
import com.microgames.fallenempire.battle.entities.TacticModifier;
import com.microgames.fallenempire.battle.repository.BattleStackRepository;
import com.microgames.fallenempire.battle.repository.TacticRepository;

/**
 * Tácticas de los grupos: bonificaciones constantes de su clase mientras están activas. Cada grupo empieza con la táctica
 * por defecto de su clase; al elegir otra se cancela la activa y la nueva se activa tras sus activationTicks.
 * Sus bonificaciones no se guardan: se añaden en memoria a los modificadores al resolver (withTactics).
 */
@Service
public class BattleTacticService {

    private final TacticRepository tactics;
    private final BattleStackRepository stacks;

    public BattleTacticService(TacticRepository tactics, BattleStackRepository stacks) {
        this.tactics = tactics;
        this.stacks = stacks;
    }

    /** Táctica por defecto de cada clase (por id de clase). */
    @Transactional(readOnly = true)
    public Map<Long, Tactic> defaults() {
        Map<Long, Tactic> byClass = new HashMap<>();
        for (Tactic t : tactics.findAll()) {
            if (t.isDefaultTactic()) {
                byClass.putIfAbsent(t.getShipClass().getId(), t);
            }
        }
        return byClass;
    }

    /**
     * Al empezar el tick: activa las tácticas pendientes que ya tocan y da la de por defecto a los grupos que aún no
     * tienen ninguna (ni activa ni pendiente).
     */
    @Transactional
    public void activateDue(List<BattleStack> all, int turn) {
        Map<Long, Tactic> defaults = defaults();
        List<BattleStack> changed = new ArrayList<>();
        for (BattleStack s : all) {
            if (s.getPendingTactic() != null) {
                if (s.getTacticReadyAtTurn() == null || s.getTacticReadyAtTurn() <= turn) {
                    s.setActiveTactic(s.getPendingTactic());
                    s.setPendingTactic(null);
                    s.setTacticReadyAtTurn(null);
                    changed.add(s);
                }
            } else if (s.getActiveTactic() == null) {
                Tactic d = defaults.get(s.getShipClass().getId());
                if (d != null) {
                    s.setActiveTactic(d);
                    changed.add(s);
                }
            }
        }
        if (!changed.isEmpty()) {
            stacks.saveAll(changed);
        }
    }

    /**
     * Elige una táctica para el grupo. Si es la que se está activando, no cambia nada; si no, cancela la activa (y la
     * pendiente) y empieza a activar la nueva: lista en turn + activationTicks.
     * @return null si se aplicó; si no, el motivo
     */
    public String choose(BattleStack s, Tactic tactic, int turn) {
        if (tactic == null || !Objects.equals(tactic.getShipClass().getId(), s.getShipClass().getId())) {
            return "Esa táctica no es de este tipo de nave.";
        }
        if (s.getPendingTactic() != null && s.getPendingTactic().getId().equals(tactic.getId())) {
            return null;
        }
        if (s.getPendingTactic() == null && s.getActiveTactic() != null
                && s.getActiveTactic().getId().equals(tactic.getId())) {
            return null;   // ya está activa
        }
        s.setActiveTactic(null);
        if (tactic.getActivationTicks() <= 0) {
            s.setActiveTactic(tactic);
            s.setPendingTactic(null);
            s.setTacticReadyAtTurn(null);
        } else {
            s.setPendingTactic(tactic);
            s.setTacticReadyAtTurn(turn + tactic.getActivationTicks());
        }
        return null;
    }

    /** Los modificadores guardados más las bonificaciones de la táctica activa de cada grupo (en memoria). */
    @Transactional(readOnly = true)
    public List<BattleActiveModifier> withTactics(List<BattleActiveModifier> stored, List<BattleStack> all) {
        List<BattleActiveModifier> out = new ArrayList<>(stored);
        for (BattleStack s : all) {
            Tactic t = s.getActiveTactic();
            if (t == null) {
                continue;
            }
            for (TacticModifier m : t.getModifiers()) {
                BattleActiveModifier copy = new BattleActiveModifier();
                copy.setSide(s.getSide());
                copy.setStack(s);
                copy.setModifierSource(ModifierSource.TACTIC);
                copy.setSourceCode(t.getCode());
                copy.setShipClass(m.getShipClass());
                copy.setStat(m.getStat());
                copy.setOperation(m.getOperation());
                copy.setAmount(m.getAmount());
                copy.setStartsAtTurn(0);
                copy.setExpiresAtTurn(Integer.MAX_VALUE);
                out.add(copy);
            }
        }
        return out;
    }
}
