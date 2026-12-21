package com.microgames.fallenempire.battle.orders.execution;

import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.mechanics.intel.ContactMemory;
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleContact;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.repository.BattleAcquisitionRepository;
import com.microgames.fallenempire.battle.repository.BattleContactRepository;
import com.microgames.fallenempire.battle.repository.BattleVisibilityRepository;

/**
 * Lo que hereda un grupo al dividirse o al unirse con otro, además de sus naves (orders.SplitMerge): enfriamientos
 * (OrderCooldowns), lo que el enemigo sabe de él (visibilidad y contactos) y las fijaciones de blanco, propias y
 * enemigas. Dividir o unir nunca sirve para esquivar un enfriamiento ni para que el enemigo pierda lo que sabía.
 */
@Component
public class StackStateTransfer {

    private final OrderCooldowns cooldowns;
    private final BattleVisibilityRepository visibilities;
    private final BattleContactRepository contacts;
    private final BattleAcquisitionRepository acquisitions;

    public StackStateTransfer(OrderCooldowns cooldowns, BattleVisibilityRepository visibilities,
                              BattleContactRepository contacts, BattleAcquisitionRepository acquisitions) {
        this.cooldowns = cooldowns;
        this.visibilities = visibilities;
        this.contacts = contacts;
        this.acquisitions = acquisitions;
    }

    /** Grupo nuevo separado de parent: nace con sus enfriamientos y con lo que el enemigo sabía de él. */
    public void onSplit(BattleStack parent, BattleStack child) {
        cooldowns.copy(parent, child);
        copyVisibility(parent, child);
    }

    /** contributor se une a receptor (antes de juntar las naves y borrar contributor). */
    public void onMerge(BattleStack contributor, BattleStack receptor) {
        cooldowns.merge(contributor, receptor);
        mergeVisibility(contributor, receptor);
        mergeAcquisitions(contributor, receptor);
    }

    /** El hijo nace con la misma visibilidad que el padre; el paso de visibilidad del turno la recalcula. */
    private void copyVisibility(BattleStack parent, BattleStack child) {
        for (BattleVisibility v : visibilities.findByTargetStackId(parent.getId())) {
            BattleVisibility copy = new BattleVisibility();
            copy.setObserverSide(v.getObserverSide());
            copy.setTargetStack(child);
            copy.setIntel(v.getIntel());
            copy.setRevealedUntilTurn(v.getRevealedUntilTurn());
            visibilities.save(copy);
        }
        // y hereda lo que el enemigo recordaba del padre (herencia de información)
        for (BattleContact c : contacts.findByTargetStackId(parent.getId())) {
            BattleContact copy = new BattleContact();
            copy.setObserverSide(c.getObserverSide());
            copy.setTargetStackId(child.getId());
            ContactMemory.copy(c, copy);
            contacts.save(copy);
        }
    }

    /**
     * Al unir, el enemigo conserva lo que mejor conocía de los dos grupos: la mayor inteligencia y el revelado más
     * largo (el grupo unido es más grande, no más difícil de ver).
     */
    private void mergeVisibility(BattleStack contributor, BattleStack receptor) {
        Map<Long, BattleVisibility> receptorBySide = new HashMap<>();
        for (BattleVisibility v : visibilities.findByTargetStackId(receptor.getId())) {
            receptorBySide.put(v.getObserverSide().getId(), v);
        }
        for (BattleVisibility c : visibilities.findByTargetStackId(contributor.getId())) {
            BattleVisibility r = receptorBySide.get(c.getObserverSide().getId());
            if (r == null) {
                r = new BattleVisibility();
                r.setObserverSide(c.getObserverSide());
                r.setTargetStack(receptor);
            }
            r.setIntel(Math.max(r.getIntel(), c.getIntel()));
            r.setRevealedUntilTurn(Math.max(r.getRevealedUntilTurn(), c.getRevealedUntilTurn()));
            visibilities.save(r);
        }
    }

    /**
     * Fijaciones de blanco (por arma): el grupo unido conserva sus canales con la menor de las dos fijaciones sobre
     * cada enemigo, y cada computadora enemiga que seguía a cualquiera de los dos sigue al grupo unido con la mejor
     * (fusionar no sirve para que el enemigo pierda la fijación).
     */
    private void mergeAcquisitions(BattleStack contributor, BattleStack receptor) {
        // Fijaciones propias: el grupo unido se queda con la MENOR de las dos (si uno no tenía fijado el blanco, la
        // pierde), para no sumar fijaciones ya hechas reforzando.
        Map<String, Double> contributorByTarget = new HashMap<>();
        for (BattleAcquisition c : acquisitions.findByAttackerStackId(contributor.getId())) {
            contributorByTarget.put(c.getSlot() + ":" + c.getTargetStack().getId(), c.getProgress());
        }
        for (BattleAcquisition r : acquisitions.findByAttackerStackId(receptor.getId())) {
            double merged = mergedOwnLock(r.getProgress(),
                    contributorByTarget.get(r.getSlot() + ":" + r.getTargetStack().getId()));
            if (merged != r.getProgress()) {
                r.setProgress(merged);
                acquisitions.save(r);
            }
        }

        Map<String, BattleAcquisition> enemyByAttacker = new HashMap<>();
        for (BattleAcquisition a : acquisitions.findByTargetStackId(receptor.getId())) {
            enemyByAttacker.put(a.getAttackerStack().getId() + ":" + a.getSlot(), a);
        }
        for (BattleAcquisition c : acquisitions.findByTargetStackId(contributor.getId())) {
            BattleAcquisition r = enemyByAttacker.get(c.getAttackerStack().getId() + ":" + c.getSlot());
            if (r == null) {
                // el canal que seguía al que se une pasa a seguir al grupo unido
                r = new BattleAcquisition();
                r.setAttackerStack(c.getAttackerStack());
                r.setSlot(c.getSlot());
                r.setChannel(c.getChannel());
                r.setTargetStack(receptor);
            }
            r.setProgress(Math.max(r.getProgress(), c.getProgress()));
            acquisitions.save(r);
        }
    }

    /** Fijación propia del grupo unido: la menor de las dos; sin fijación en uno de ellos (null), ninguna. */
    static double mergedOwnLock(double receptorProgress, Double contributorProgress) {
        return contributorProgress == null ? 0 : Math.min(receptorProgress, contributorProgress);
    }
}
