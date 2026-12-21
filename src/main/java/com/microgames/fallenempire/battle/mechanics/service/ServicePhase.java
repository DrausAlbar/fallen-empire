package com.microgames.fallenempire.battle.mechanics.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.combat.ActiveCombat;
import com.microgames.fallenempire.battle.mechanics.ammo.Ammo;
import com.microgames.fallenempire.battle.combat.CombatCatalog;
import com.microgames.fallenempire.battle.combat.CombatContext;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.mechanics.propulsion.Fuel;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.combat.TurnReport;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ServicePriority;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.entities.Tactic;
import com.microgames.fallenempire.battle.entities.Weapon;

/** Fase 5 del combate: las bahías de servicio reparan o reabastecen a los grupos propios a su alcance y les reponen combustible. */
public final class ServicePhase {

    /** Lo que da el servicio a cada grupo: { casco, escudo, suministros en munición, % de combustible, suministros en él }. */
    static final int SERVICE_FIELDS = 5;

    private ServicePhase() {
    }

    /**
     * Tras el combate, cada grupo con bahías de servicio (no de viaje) atiende a los grupos propios a su alcance (el de
     * la bahía, en unidades) que no estén en combate activo (ActiveCombat): en cada tick repara o reabastece, no las
     * dos cosas. Su táctica decide qué intenta primero (ServicePriority; por defecto, reparar); si no hay nada que
     * hacer, pasa a lo otro. A los que atiende les recarga además el combustible (Fuel) con el presupuesto que sobre; si
     * no tiene nada que reparar ni reabastecer, reposta a los grupos a su alcance a los que les falte. Cada vez que
     * trabaja, cada bahía espera su cadencia; no gasta munición.
     */
    public static List<TurnReport.RepairReport> run(CombatContext ctx) {
        CombatState st = ctx.st();
        CombatCatalog cat = ctx.cat();
        StatResolver stats = ctx.stats();
        List<TurnReport.RepairReport> reports = new ArrayList<>();
        for (BattleStack support : st.allStacks()) {
            if (support.getShipCount() <= 0 || isInactive(support)) {
                continue;
            }
            Bays bays = readyBays(st, cat, stats, support);
            if (bays.slots().isEmpty()) {
                continue;
            }
            List<BattleStack> reach = serviceTargets(st, support, bays.range());
            boolean resupplyFirst = servicePriority(support) == ServicePriority.RESUPPLY;
            Map<Long, double[]> given = resupplyFirst ? Resupply.give(st, cat, support, reach, bays.budget())
                    : Repair.repairAllies(reach, bays.hull(), bays.shield());
            if (given.isEmpty()) {
                given = resupplyFirst ? Repair.repairAllies(reach, bays.hull(), bays.shield())
                        : Resupply.give(st, cat, support, reach, bays.budget());
            }
            refuel(st, support, reach, given, bays.budget());
            given.forEach((id, v) -> reports.add(new TurnReport.RepairReport(support.getId(), id, v[0], v[1], v[2],
                    v[3], v[4])));
            if (!given.isEmpty()) {
                spendBays(st, support, bays);
            }
        }
        return reports;
    }

    /**
     * Combustible de las bahías: a los grupos que han atendido, con el presupuesto que no gastaron en munición; si no
     * han atendido a nadie, a los de su alcance a los que les falte, primero al que menos tenga. Paga con el
     * presupuesto de las bahías y los suministros del bando (Fuel.refill).
     */
    private static void refuel(CombatState st, BattleStack support, List<BattleStack> reach,
                               Map<Long, double[]> given, double budget) {
        double left = budget - given.values().stream().mapToDouble(v -> v[2]).sum();
        List<BattleStack> targets = given.isEmpty()
                ? reach.stream().filter(a -> Fuel.missing(a) > Fuel.EPS)
                        .sorted(Comparator.comparingDouble(BattleStack::getFuel).thenComparing(BattleStack::getId))
                        .toList()
                : reach.stream().filter(a -> given.containsKey(a.getId())).toList();
        for (BattleStack a : targets) {
            double[] r = Fuel.refill(a, support.getSide(), left);
            if (r[0] <= Fuel.EPS) {
                continue;
            }
            left -= r[1];
            double[] v = given.computeIfAbsent(a.getId(), k -> new double[SERVICE_FIELDS]);
            v[3] += r[0];
            v[4] += r[1];
        }
    }

    /** Bahías listas de un grupo, con su capacidad de este tick y su alcance. */
    private record Bays(List<ShipClassWeapon> slots, double hull, double shield,
                        double budget, int range) {
    }

    private static Bays readyBays(CombatState st, CombatCatalog cat, StatResolver stats, BattleStack support) {
        List<ShipClassWeapon> slots = new ArrayList<>();
        double hull = 0;
        double shield = 0;
        double budget = 0;
        int range = 0;
        for (ShipClassWeapon slot : cat.loadout(support.getShipClass().getId())) {
            Weapon w = slot.getWeapon();
            int readyAt = support.readyAt(slot.getSlot());
            if (!w.isService() || readyAt > st.turn()) {
                continue;   // no es bahía, o esperando su cadencia
            }
            // Con cadencia < 1 trabaja varias veces por tick. No gasta munición.
            int times = Ammo.shotsPerTurn(w.getCadence());
            slots.add(slot);
            double perBay = (double) slot.getMounts() * support.getShipCount() * times;
            hull += w.getRepairHull() * perBay;
            shield += w.getRepairShield() * perBay;
            budget += w.getResupplyBudget() * perBay;
            range = Math.max(range, w.getRangeUnits());
        }
        return new Bays(slots, hull, shield, budget, range);
    }

    /** Grupos propios vivos a su alcance (él incluido) que no están en combate activo. */
    private static List<BattleStack> serviceTargets(CombatState st, BattleStack support, int range) {
        int position = st.positionOf(support);
        List<BattleStack> result = new ArrayList<>();
        for (BattleStack a : st.stacksOf(support.getSide())) {
            if (a.getShipCount() > 0 && Math.abs(st.positionOf(a) - position) <= range
                    && !ActiveCombat.inCombat(a, st.turn())) {
                result.add(a);
            }
        }
        return result;
    }

    /** Lo que hacen primero sus bahías, según su táctica activa (sin táctica que diga otra cosa: reparar). */
    public static ServicePriority servicePriority(BattleStack s) {
        Tactic t = s.getActiveTactic();
        return t != null && t.getServicePriority() != null ? t.getServicePriority() : ServicePriority.REPAIR;
    }

    /**
     * Las bahías que han trabajado esperan su cadencia. No gastan munición: lo que limita el servicio son los
     * suministros del bando (reabastecer y repostar los pagan) y el presupuesto de cada bahía.
     */
    private static void spendBays(CombatState st, BattleStack support, Bays bays) {
        for (ShipClassWeapon bay : bays.slots()) {
            support.setReadyAt(bay.getSlot(), st.turn() + Ammo.interval(bay.getWeapon()));
        }
    }

    /** De viaje no atiende. */
    private static boolean isInactive(BattleStack s) {
        return s.getStatus() == StackStatus.IN_TRANSIT;
    }
}
