package com.microgames.fallenempire.battle.turn;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.mechanics.intel.ContactMemory;
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleContact;
import com.microgames.fallenempire.battle.entities.BattleGhost;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import com.microgames.fallenempire.battle.repository.BattleAcquisitionRepository;
import com.microgames.fallenempire.battle.repository.BattleContactRepository;
import com.microgames.fallenempire.battle.repository.BattleCooldownRepository;
import com.microgames.fallenempire.battle.repository.BattleGhostRepository;
import com.microgames.fallenempire.battle.repository.BattleStackRepository;
import com.microgames.fallenempire.battle.repository.BattleVisibilityRepository;

/**
 * Lo que el turno guarda tras el combate (CombatEngine es puro y solo cambia el CombatState en memoria): la memoria
 * de contactos y los fantasmas de cada bando (recordContacts) y las filas de visibilidad y fijación, con el borrado
 * de los grupos destruidos y de lo que cuelga de ellos (persist).
 */
@Component
public class CombatPersistence {

    private final BattleStackRepository stacks;
    private final BattleCooldownRepository cooldowns;
    private final BattleVisibilityRepository visibilities;
    private final BattleAcquisitionRepository acquisitions;
    private final BattleContactRepository contacts;
    private final BattleGhostRepository ghosts;

    public CombatPersistence(BattleStackRepository stacks, BattleCooldownRepository cooldowns,
                             BattleVisibilityRepository visibilities, BattleAcquisitionRepository acquisitions,
                             BattleContactRepository contacts, BattleGhostRepository ghosts) {
        this.stacks = stacks;
        this.cooldowns = cooldowns;
        this.visibilities = visibilities;
        this.acquisitions = acquisitions;
        this.contacts = contacts;
        this.ghosts = ghosts;
    }

    /** Clave de un contacto en el mapa de alias que devuelve recordContacts. */
    public static String contactKey(Long observerSideId, Long targetStackId) {
        return observerSideId + ":" + targetStackId;
    }

    /**
     * Herencia de información: cada bando apunta lo que sabe ahora de cada grupo enemigo que no es furtivo
     * (ContactMemory). Si un grupo reaparece tras ser furtivo, su último contacto pasa a fantasma y él sale con otro
     * indicativo y sin memoria. Los últimos datos caducados se borran y los fantasmas viejos también. Los grupos
     * destruidos dejan de tener contacto y fantasmas: su destrucción se ve. Devuelve el alias de cada contacto
     * (contactKey) para los indicativos del registro.
     */
    public Map<String, Integer> recordContacts(Long battleId, CombatState state, int turn) {
        Set<Long> deadIds = new HashSet<>();
        state.destroyedStacks().forEach(s -> deadIds.add(s.getId()));
        Map<String, BattleContact> byKey = new HashMap<>();
        List<BattleContact> all = contacts.findByObserverSideBattleId(battleId);
        for (BattleContact c : all) {
            byKey.put(contactKey(c.getObserverSide().getId(), c.getTargetStackId()), c);
        }
        List<BattleContact> changed = new ArrayList<>();
        List<BattleGhost> newGhosts = new ArrayList<>();
        for (BattleVisibility v : state.visibilities()) {
            BattleStack target = v.getTargetStack();
            if (deadIds.contains(target.getId()) || !ContactMemory.visible(v.getIntel())) {
                continue;
            }
            String key = contactKey(v.getObserverSide().getId(), target.getId());
            BattleContact c = byKey.get(key);
            if (c == null) {
                c = new BattleContact();
                c.setObserverSide(v.getObserverSide());
                c.setTargetStackId(target.getId());
                byKey.put(key, c);
            } else if (ContactMemory.reappears(c, turn)) {
                if (ContactMemory.ghostAlive(c.getLastSeenTurn(), turn)) {
                    newGhosts.add(ContactMemory.toGhost(c));
                }
                ContactMemory.forget(c);
            }
            ContactMemory.record(c, target, v.getIntel(), Movement.zoneAt(target, turn), turn);
            changed.add(c);
        }
        for (BattleContact c : all) {
            if (ContactMemory.expire(c, turn) && !changed.contains(c)) {
                changed.add(c);
            }
        }
        contacts.saveAll(changed);
        if (!deadIds.isEmpty()) {
            contacts.deleteAll(all.stream().filter(c -> deadIds.contains(c.getTargetStackId())).toList());
        }
        updateGhosts(battleId, newGhosts, deadIds, turn);
        Map<String, Integer> aliases = new HashMap<>();
        byKey.forEach((key, c) -> aliases.put(key, c.getAlias()));
        return aliases;
    }

    /** Guarda los fantasmas nuevos y borra los que ya no salen en el mapa o cuyo grupo ha sido destruido. */
    private void updateGhosts(Long battleId, List<BattleGhost> newGhosts, Set<Long> deadIds, int turn) {
        List<BattleGhost> gone = ghosts.findByObserverSideBattleId(battleId).stream()
                .filter(g -> deadIds.contains(g.getTargetStackId()) || !ContactMemory.ghostAlive(g.getLastSeenTurn(), turn))
                .toList();
        ghosts.deleteAll(gone);
        ghosts.saveAll(newGhosts.stream().filter(g -> !deadIds.contains(g.getTargetStackId())).toList());
    }

    /** Guarda filas nuevas, borra lo que cuelga de los grupos destruidos y elimina los grupos. Devuelve sus ids. */
    public Set<Long> persist(CombatState state) {
        Set<Long> deadIds = new HashSet<>();
        for (BattleStack s : state.destroyedStacks()) {
            deadIds.add(s.getId());
        }

        if (!deadIds.isEmpty()) {
            List<BattleVisibility> deadVisibility = state.visibilities().stream()
                    .filter(v -> deadIds.contains(v.getTargetStack().getId())).toList();
            visibilities.deleteAll(deadVisibility.stream().filter(v -> v.getId() != null).toList());
            state.visibilities().removeAll(deadVisibility);

            List<BattleAcquisition> deadAcquisition = state.acquisitions().stream()
                    .filter(a -> deadIds.contains(a.getAttackerStack().getId())
                            || deadIds.contains(a.getTargetStack().getId())).toList();
            acquisitions.deleteAll(deadAcquisition.stream().filter(a -> a.getId() != null).toList());
            state.acquisitions().removeAll(deadAcquisition);

            cooldowns.deleteAll(cooldowns.findByStackIdIn(deadIds));
        }

        // blancos que han dejado de seguir los canales: su fijación se pierde
        acquisitions.deleteAll(state.droppedAcquisitions().stream().filter(a -> a.getId() != null).toList());
        visibilities.saveAll(state.visibilities());
        acquisitions.saveAll(state.acquisitions());
        stacks.deleteAll(state.destroyedStacks());
        return deadIds;
    }
}
