package com.microgames.fallenempire.battle.view;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.microgames.fallenempire.battle.mechanics.intel.ContactMemory;
import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleContact;
import com.microgames.fallenempire.battle.entities.BattleGhost;
import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import com.microgames.fallenempire.battle.rules.GroupNames;
import com.microgames.fallenempire.battle.rules.ZoneGeometry;

/** Mapa de zonas: en cada zona, las tarjetas propias y las enemigas (visibles y últimos contactos), agrupadas. */
public final class ZoneMap {

    private ZoneMap() {
    }

    /** Las zonas en el orden de quien mira: el defensor ve el eje al revés. */
    public static List<BattleView.ZoneView> zones(ViewScene sc, EnemyCards cards, WeaponViews weapons) {
        List<BattleStack> ownStacks = sc.ownStacks();
        List<BattleStack> enemyStacks = sc.enemyStacks();
        Set<Long> enemyIds = sc.enemyIds();
        Map<Long, BattleOrder> given = sc.given();
        Map<Long, String> reinforcedBy = sc.reinforcedBy();
        Map<Long, Double> infoByStack = sc.infoByStack();
        Map<Long, Double> enemyInfoByStack = sc.enemyInfoByStack();
        Map<Long, BattleContact> contactByStack = sc.contactByStack();
        Map<Long, List<BattleAcquisition>> aimsByStack = sc.aimsByStack();
        List<BattleGhost> ghostList = sc.ghostList();
        Map<Integer, String> zoneNames = sc.zoneNames();
        Function<Long, String> enemyName = sc.enemyName();
        EnemyCards.EnemyContext enemyCtx = sc.enemyCtx();
        Battle battle = sc.battle();
        BattleSide ownSide = sc.ownSide();
        int turn = sc.turn();
        int lastResolved = sc.lastResolved();
        ZoneGeometry geometry = ZoneGeometry.STANDARD;
        List<BattleZone> zoneList = sc.zoneList();
        List<BattleView.ZoneView> zoneViews = new ArrayList<>();
        for (BattleZone z : zoneList) {
            List<BattleView.UnitCard> ownCards = new ArrayList<>();
            Map<CardGroups.GroupKey, List<BattleView.UnitCard>> ownGroups = new HashMap<>();
            for (BattleStack s : ownStacks) {
                if (Movement.zoneAt(s, turn) == z.getAxisIndex()) {   // en viaje: la zona por la que pasa
                    ownCards.add(new BattleView.UnitCard(s.getId(), GroupNames.own(s), s.getShipClass().getName(),
                            s.getShipCount(), Gauges.hullPercent(s), Gauges.shieldPercent(s),
                            StatusLabels.shownStatusLabel(s, given.get(s.getId()), reinforcedBy.get(s.getId())), StatusLabels.missionLabel(s),
                            false, true, given.containsKey(s.getId()), -1,
                            StatusLabels.shownStatusKind(s, given.get(s.getId()), reinforcedBy.get(s.getId())),
                            weapons.weaponsOf(s, turn, aimsByStack.getOrDefault(s.getId(), List.of()), enemyName, null),
                            Gauges.exposure(enemyInfoByStack.get(s.getId())),
                            ShipIcons.insignia(s.getShipClass()),
                            Movement.positionAt(s, turn)));
                    ownGroups.computeIfAbsent(CardGroups.classKey(s.getShipClass()), k -> new ArrayList<>())
                            .add(ownCards.get(ownCards.size() - 1));
                }
            }
            List<BattleView.UnitCard> enemyCards = new ArrayList<>();
            Map<CardGroups.GroupKey, List<BattleView.UnitCard>> enemyGroups = new HashMap<>();
            for (BattleStack e : enemyStacks) {
                Double info = infoByStack.get(e.getId());
                // bajo el umbral de furtivo no sale en el mapa
                if (Movement.zoneAt(e, turn) == z.getAxisIndex() && info != null && ContactMemory.visible(info)) {
                    enemyCards.add(cards.enemyCard(e, enemyName.apply(e.getId()), info,
                            IntelFormulas.stableOffset(battle.getSeed(), ownSide.getId(), e.getId()), turn,
                            contactByStack.get(e.getId()), lastResolved, enemyCtx));
                    // con la clase sabida va con los de su clase; con el tamaño, con los de su tamaño; si no, contactos
                    BattleContact known = contactByStack.get(e.getId());
                    boolean classKnown = IntelLevel.reached(info, IntelLevel.SCANNING)
                            || (known != null && known.getKnownClass() != null);
                    boolean sizeKnown = IntelLevel.reached(info, IntelLevel.POSITIONING)
                            || (known != null && known.getSize() != null);
                    CardGroups.GroupKey key = classKnown ? CardGroups.classKey(e.getShipClass())
                            : sizeKnown ? CardGroups.sizeKey(e.getShipClass().getSize()) : CardGroups.CONTACT_KEY;
                    enemyGroups.computeIfAbsent(key, k -> new ArrayList<>()).add(enemyCards.get(enemyCards.size() - 1));
                }
            }
            // Últimos contactos: grupos que se han vuelto furtivos (o que ya no están), donde se les vio por última vez.
            for (BattleContact c : contactByStack.values().stream()
                    .sorted(Comparator.comparing(BattleContact::getTargetStackId)).toList()) {
                Double info = infoByStack.get(c.getTargetStackId());
                boolean visibleNow = enemyIds.contains(c.getTargetStackId()) && info != null && ContactMemory.visible(info);
                if (c.getLastSeenZone() == z.getAxisIndex() && ContactMemory.showsGhost(c, visibleNow, lastResolved)) {
                    enemyCards.add(cards.ghostCard(c.getKnownClass(), c.getSize(), c.getLastSeenTurn(), c.getCountSeen(),
                            c.getCountInfo(), c.getCountTurn(),
                            GroupNames.enemy(battle.getSeed(), ownSide.getId(), c.getTargetStackId(), c.getAlias()),
                            IntelFormulas.stableOffset(battle.getSeed(), ownSide.getId(), c.getTargetStackId()),
                            lastResolved));
                    enemyGroups.computeIfAbsent(CardGroups.GHOST_KEY, k -> new ArrayList<>()).add(enemyCards.get(enemyCards.size() - 1));
                }
            }
            // y los que dejaron grupos que han reaparecido con otro indicativo
            for (BattleGhost g : ghostList) {
                if (g.getLastSeenZone() == z.getAxisIndex() && ContactMemory.ghostAlive(g.getLastSeenTurn(), lastResolved)) {
                    enemyCards.add(cards.ghostCard(g.getKnownClass(), g.getSize(), g.getLastSeenTurn(), g.getCountSeen(),
                            g.getCountInfo(), g.getCountTurn(),
                            GroupNames.enemy(battle.getSeed(), ownSide.getId(), g.getTargetStackId(), g.getAlias()),
                            IntelFormulas.stableOffset(battle.getSeed(), ownSide.getId(), g.getTargetStackId()),
                            lastResolved));
                    enemyGroups.computeIfAbsent(CardGroups.GHOST_KEY, k -> new ArrayList<>()).add(enemyCards.get(enemyCards.size() - 1));
                }
            }
            zoneViews.add(new BattleView.ZoneView(zoneNames.get(z.getAxisIndex()), ownCards, enemyCards,
                    CardGroups.cardGroups(ownGroups, true), CardGroups.cardGroups(enemyGroups, false),
                    ZoneRulers.of(geometry, z.getAxisIndex(), ownSide.getSideRole())));
        }
        // El eje es absoluto: el defensor lo ve de su reserva a la enemiga, es decir, al revés.
        if (ownSide.getSideRole() == SideRole.DEFENDER) {
            Collections.reverse(zoneViews);
        }
        return zoneViews;
    }
}
