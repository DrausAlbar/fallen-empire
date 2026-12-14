package com.microgames.fallenempire.battle.combat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleEndReason;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.entities.Weapon;

/**
 * Resuelve el combate de un turno: visibilidad, adquisición, disparo simultáneo, daño y recursos del bando.
 * No toca la BD: trabaja sobre las entidades de CombatState (el servicio las guarda después).
 * El azar sale solo del RandomGenerator recibido, así que misma semilla + mismo estado = mismo resultado.
 *
 * Modelo: cada andanada se calcula con valores esperados (disparos x probabilidad de impacto x daño), con una
 * variación aleatoria de ±10 % por andanada. Es lo natural en un modelo de grupos con "bolsas" de casco y escudo,
 * y evita simular disparo a disparo.
 *
 * Qué NO hace todavía: regenerar casco en Retaguardia, bufos de mando de la clase Capital, estrategias,
 * ni retiradas por moral (StackStatus.RETREATING). Los grupos en tránsito o retirándose no disparan ni detectan.
 */
@Component
public class CombatEngine {

    public TurnReport resolve(CombatState st, CombatCatalog cat, RandomGenerator rng) {
        StatResolver stats = new StatResolver(st.modifiers(), st.turn());
        Links links = new Links(st);

        updateVisibility(st, cat, stats, links);
        updateAcquisition(st, cat, stats, links);

        Map<Long, Double> hullBefore = hullBySide(st);
        List<Volley> volleys = fire(st, cat, stats, links, rng);
        List<TurnReport.StackLoss> losses = applyDamage(st, volleys);
        Map<Long, Double> hullAfter = hullBySide(st);

        postTurn(st, cat, stats, hullBefore, hullAfter);
        Outcome outcome = checkEnd(st, cat);

        List<TurnReport.VolleyReport> volleyReports = new ArrayList<>();
        for (Volley v : volleys) {
            volleyReports.add(new TurnReport.VolleyReport(v.shooter().getId(), v.target().getId(),
                    v.weapon().getCode(), v.shots(), v.intercepted(), v.hits(), v.rawDamage()));
        }
        List<Long> destroyedIds = new ArrayList<>();
        for (BattleStack d : st.destroyedStacks()) {
            destroyedIds.add(d.getId());
        }
        List<TurnReport.SideStatus> statuses = new ArrayList<>();
        for (BattleSide side : List.of(st.attacker(), st.defender())) {
            statuses.add(new TurnReport.SideStatus(side.getSideRole(), side.getMorale(), side.getSupplies(),
                    side.getIntelligence(), side.getCommandPoints(), shipsOf(st, side)));
        }
        return new TurnReport(st.turn(), volleyReports, losses, destroyedIds, statuses,
                outcome.reason(), outcome.winner());
    }

    // ---------- 1. Visibilidad ----------

    private void updateVisibility(CombatState st, CombatCatalog cat, StatResolver stats, Links links) {
        for (BattleSide observer : st.sides()) {
            double sensorRating = 0;
            for (BattleStack s : st.stacksOf(observer)) {
                if (!isInactive(s)) {
                    sensorRating = Math.max(sensorRating,
                            stats.apply(ModifierStat.SENSORS, s, s.getShipClass().getSensors()));
                }
            }
            for (BattleStack target : st.stacksOf(st.enemyOf(observer))) {
                double rating = sensorRating * cat.detectionModifier(target.getZoneIndex());
                int level = CombatFormulas.visibilityLevel(rating, effectiveSignature(stats, target));
                BattleVisibility row = links.visibility(observer, target);
                if (row.getRevealedUntilTurn() > 0 && row.getRevealedUntilTurn() >= st.turn()) {
                    level = Math.max(level, 2);   // disparó hace poco: queda identificado
                }
                row.setVisibilityLevel(level);
            }
        }
    }

    // ---------- 2. Adquisición de objetivo ----------

    private void updateAcquisition(CombatState st, CombatCatalog cat, StatResolver stats, Links links) {
        for (BattleStack shooter : st.allStacks()) {
            if (isInactive(shooter)) {
                continue;
            }
            List<ShipClassWeapon> loadout = cat.loadout(shooter.getShipClass().getId());
            for (BattleStack target : st.stacksOf(st.enemyOf(shooter.getSide()))) {
                int level = links.level(shooter.getSide(), target);
                BattleAcquisition row = links.acquisitionOrNull(shooter, target);
                if (level == 0) {
                    if (row != null) {
                        row.setProgress(0);    // lo perdió de vista
                    }
                    continue;
                }
                if (!anyWeaponReaches(shooter, target, loadout, cat, level)) {
                    continue;
                }
                if (row == null) {
                    row = links.newAcquisition(shooter, target);
                }
                double rate = stats.apply(ModifierStat.ACQUISITION, shooter, shooter.getShipClass().getAcquisition())
                        * stats.apply(ModifierStat.EXPOSURE, target, 1.0);
                row.setProgress(Math.min(1.0, row.getProgress() + Math.max(0, rate)));
            }
        }
    }

    private boolean anyWeaponReaches(BattleStack shooter, BattleStack target, List<ShipClassWeapon> loadout,
                                     CombatCatalog cat, int visibilityLevel) {
        int distance = CombatFormulas.effectiveDistance(shooter.getZoneIndex(), target.getZoneIndex(),
                cat.reachPenalty(target.getZoneIndex()));
        for (ShipClassWeapon slot : loadout) {
            Weapon w = slot.getWeapon();
            if (w.getMinVisibility() <= visibilityLevel && distance <= w.getRangeZones()) {
                return true;
            }
        }
        return false;
    }

    // ---------- 3. Disparo (se calcula todo con el estado de inicio de turno) ----------

    private List<Volley> fire(CombatState st, CombatCatalog cat, StatResolver stats, Links links,
                              RandomGenerator rng) {
        List<Volley> volleys = new ArrayList<>();
        Map<String, Double> interceptPool = new HashMap<>();

        for (BattleStack shooter : st.allStacks()) {
            if (isInactive(shooter)) {
                continue;
            }
            BattleSide side = shooter.getSide();
            for (ShipClassWeapon slot : cat.loadout(shooter.getShipClass().getId())) {
                int slotNo = slot.getSlot();
                int readyAt = slotNo == 1 ? shooter.getSlot1ReadyAtTurn() : shooter.getSlot2ReadyAtTurn();
                if (readyAt > st.turn()) {
                    continue;
                }
                Weapon w = slot.getWeapon();
                BattleStack target = pickTarget(st, cat, links, shooter, w);
                if (target == null) {
                    continue;
                }

                long shots = (long) slot.getMounts() * shooter.getShipCount();
                double supplyCost = w.getSupplyPerShot() * shots;
                if (supplyCost > 0) {
                    if (side.getSupplies() < supplyCost) {
                        continue;   // sin suministros para esta andanada
                    }
                    side.setSupplies(side.getSupplies() - supplyCost);
                }

                long intercepted = 0;
                if (w.isInterceptable()) {
                    BattleSide targetSide = target.getSide();
                    int zone = target.getZoneIndex();
                    double remaining = interceptPool.computeIfAbsent(targetSide.getId() + ":" + zone,
                            k -> interceptCapacity(st, cat, stats, targetSide, zone));
                    intercepted = (long) Math.min(shots, Math.floor(remaining));
                    interceptPool.put(targetSide.getId() + ":" + zone, remaining - intercepted);
                }

                double intelligenceRatio = side.getIntelligenceMax() > 0
                        ? side.getIntelligence() / side.getIntelligenceMax() : 0;
                double chance = CombatFormulas.hitChance(
                        stats.apply(ModifierStat.ACCURACY, shooter, w.getAccuracy()),
                        effectiveSignature(stats, target), effectiveEvasion(stats, target),
                        w.getTracking(), intelligenceRatio);
                double hits = (shots - intercepted) * chance;

                double damagePerHit = stats.apply(ModifierStat.DAMAGE, shooter, w.getDamage())
                        * cat.multiplier(shooter.getShipClass().getId(), target.getShipClass().getId())
                        * CombatFormulas.variance(rng.nextDouble());
                double armorFactor = CombatFormulas.armorFactor(
                        stats.apply(ModifierStat.PENETRATION, shooter, w.getPenetration()),
                        target.getShipClass().getArmor());

                volleys.add(new Volley(shooter, target, w, shots, intercepted, hits, hits * damagePerHit, armorFactor));

                if (slotNo == 1) {
                    shooter.setSlot1ReadyAtTurn(st.turn() + w.getCooldownTurns() + 1);
                } else {
                    shooter.setSlot2ReadyAtTurn(st.turn() + w.getCooldownTurns() + 1);
                }
                // Disparar delata al grupo: el bando enemigo lo ve identificado hasta el turno siguiente.
                links.visibility(target.getSide(), shooter).setRevealedUntilTurn(st.turn() + 1);
            }
        }
        return volleys;
    }

    /** Objetivo más cercano visible, adquirido (progreso 1) y al alcance del arma; a igual distancia, el de menor id. */
    private BattleStack pickTarget(CombatState st, CombatCatalog cat, Links links, BattleStack shooter, Weapon w) {
        BattleStack best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (BattleStack t : st.stacksOf(st.enemyOf(shooter.getSide()))) {
            if (links.level(shooter.getSide(), t) < w.getMinVisibility()) {
                continue;
            }
            BattleAcquisition row = links.acquisitionOrNull(shooter, t);
            if (row == null || row.getProgress() < 1.0 - 1e-9) {
                continue;
            }
            int distance = CombatFormulas.effectiveDistance(shooter.getZoneIndex(), t.getZoneIndex(),
                    cat.reachPenalty(t.getZoneIndex()));
            if (distance > w.getRangeZones()) {
                continue;
            }
            if (distance < bestDistance) {
                best = t;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** Disparos interceptables que pueden anular los grupos de un bando situados en esa zona. */
    private double interceptCapacity(CombatState st, CombatCatalog cat, StatResolver stats, BattleSide side, int zone) {
        double total = 0;
        for (BattleStack x : st.stacksOf(side)) {
            if (isInactive(x) || x.getZoneIndex() != zone) {
                continue;
            }
            double modifier = stats.apply(ModifierStat.INTERCEPTION, x, 1.0);
            for (ShipClassWeapon slot : cat.loadout(x.getShipClass().getId())) {
                total += slot.getWeapon().getInterceptCapacity() * (double) slot.getMounts()
                        * x.getShipCount() * modifier;
            }
        }
        return total;
    }

    // ---------- 4. Daño y bajas ----------

    /** El escudo absorbe primero; lo que pasa se reduce con el blindaje y sale del casco. */
    private List<TurnReport.StackLoss> applyDamage(CombatState st, List<Volley> volleys) {
        Map<Long, double[]> accumulated = new LinkedHashMap<>();   // stackId -> {casco, escudo}
        for (Volley v : volleys) {
            BattleStack t = v.target();
            double absorbed = Math.min(t.getShieldPool(), v.rawDamage());
            t.setShieldPool(t.getShieldPool() - absorbed);
            double hullDamage = Math.min(t.getHullPool(), (v.rawDamage() - absorbed) * v.armorFactor());
            t.setHullPool(t.getHullPool() - hullDamage);
            double[] acc = accumulated.computeIfAbsent(t.getId(), k -> new double[2]);
            acc[0] += hullDamage;
            acc[1] += absorbed;
        }

        List<TurnReport.StackLoss> losses = new ArrayList<>();
        for (BattleStack t : st.allStacks()) {
            double[] acc = accumulated.get(t.getId());
            if (acc == null) {
                continue;
            }
            int hullPerShip = t.getShipClass().getHull();
            int remaining;
            if (t.getHullPool() <= 1e-9) {
                remaining = 0;
            } else if (hullPerShip <= 0) {
                remaining = t.getShipCount();
            } else {
                remaining = Math.min(t.getShipCount(), (int) Math.ceil(t.getHullPool() / hullPerShip - 1e-9));
            }
            int lost = t.getShipCount() - remaining;
            t.setShipCount(remaining);
            if (remaining == 0) {
                t.setHullPool(0);
                t.setShieldPool(0);
                st.destroy(t);
            } else {
                t.setShieldPool(Math.min(t.getShieldPool(), (double) remaining * t.getShipClass().getShield()));
            }
            losses.add(new TurnReport.StackLoss(t.getId(), lost, acc[0], acc[1]));
        }
        return losses;
    }

    // ---------- 5. Recursos y regeneración (tras el cálculo de batalla) ----------

    private void postTurn(CombatState st, CombatCatalog cat, StatResolver stats,
                          Map<Long, Double> hullBefore, Map<Long, Double> hullAfter) {
        for (BattleSide side : st.sides()) {
            double intelligenceGain = 0;
            double suppliesGain = 0;

            for (BattleStack s : st.stacksOf(side)) {
                ShipClass c = s.getShipClass();
                if (c.getShield() > 0 && c.getShieldRegen() > 0) {
                    double regen = stats.apply(ModifierStat.SHIELD_REGEN, s, c.getShieldRegen()) * s.getShipCount();
                    s.setShieldPool(Math.min((double) s.getShipCount() * c.getShield(),
                            s.getShieldPool() + Math.max(0, regen)));
                }
                // El reconocimiento aporta inteligencia mientras el grupo está en su destino.
                if (s.getMissionPhase() == MissionPhase.ON_STATION && s.getMissionOrder() != null) {
                    intelligenceGain += s.getMissionOrder().getIntelligencePerTurn();
                }
                // Las naves de carga en Reserva aportan suministros.
                if (!isInactive(s) && cat.reachPenalty(s.getZoneIndex()) > 0) {
                    suppliesGain += (double) c.getSupplyPerTurn() * s.getShipCount();
                }
            }

            // Un solo tope para todo el bando: los reconocimientos extra no lo superan.
            side.setIntelligence(CombatFormulas.clamp(
                    side.getIntelligence() - CombatFormulas.INTELLIGENCE_DECAY_PER_TURN + intelligenceGain,
                    0, Math.max(0, side.getIntelligenceMax())));
            side.setSupplies(side.getSupplies() + suppliesGain);

            double before = hullBefore.getOrDefault(side.getId(), 0.0);
            double after = hullAfter.getOrDefault(side.getId(), 0.0);
            if (before > 0) {
                double lostFraction = CombatFormulas.clamp((before - after) / before, 0, 1);
                side.setMorale(Math.max(0, side.getMorale() - CombatFormulas.MORALE_LOSS_FACTOR * lostFraction));
            }

            if (st.turn() > 0 && st.strategyEveryTurns() > 0 && st.turn() % st.strategyEveryTurns() == 0) {
                side.setCommandPoints(side.getCommandPoints() + CombatFormulas.COMMAND_POINTS_PER_ROUND);
            }
        }
    }

    // ---------- 6. Fin de batalla ----------

    private Outcome checkEnd(CombatState st, CombatCatalog cat) {
        BattleEndReason attackerLoss = lossReason(st, cat, st.attacker());
        BattleEndReason defenderLoss = lossReason(st, cat, st.defender());
        if (attackerLoss == null && defenderLoss == null) {
            return new Outcome(null, null);
        }
        if (attackerLoss != null && defenderLoss != null) {
            return new Outcome(attackerLoss, null);                  // empate: los dos caen a la vez
        }
        if (attackerLoss != null) {
            return new Outcome(attackerLoss, SideRole.DEFENDER);
        }
        return new Outcome(defenderLoss, SideRole.ATTACKER);
    }

    /** Por qué un bando pierde (prioridad: aniquilación, moral, suministros); null si sigue en pie. */
    private BattleEndReason lossReason(CombatState st, CombatCatalog cat, BattleSide side) {
        List<BattleStack> own = st.stacksOf(side);
        if (shipsOf(st, side) == 0) {
            return BattleEndReason.ANNIHILATION;
        }
        if (side.getMorale() <= 0) {
            return BattleEndReason.MORALE;
        }
        if (side.getSupplies() <= 0 && usesSupplies(own, cat)) {
            return BattleEndReason.SUPPLIES;
        }
        return null;
    }

    /** Solo cuenta como "sin suministros" si el bando tiene armas que los consumen. */
    private boolean usesSupplies(List<BattleStack> own, CombatCatalog cat) {
        for (BattleStack s : own) {
            for (ShipClassWeapon slot : cat.loadout(s.getShipClass().getId())) {
                if (slot.getWeapon().getSupplyPerShot() > 0) {
                    return true;
                }
            }
        }
        return false;
    }

    // ---------- Ayudas ----------

    private static boolean isInactive(BattleStack s) {
        return s.getStatus() == StackStatus.IN_TRANSIT || s.getStatus() == StackStatus.RETREATING;
    }

    private static double effectiveSignature(StatResolver stats, BattleStack s) {
        double value = stats.apply(ModifierStat.SIGNATURE, s, s.getShipClass().getSignature());
        return s.getStatus() == StackStatus.IN_TRANSIT ? value * CombatFormulas.TRANSIT_SIGNATURE_MULTIPLIER : value;
    }

    private static double effectiveEvasion(StatResolver stats, BattleStack s) {
        double value = stats.apply(ModifierStat.EVASION, s, s.getShipClass().getEvasion());
        return s.getStatus() == StackStatus.IN_TRANSIT ? value * CombatFormulas.TRANSIT_EVASION_MULTIPLIER : value;
    }

    private static int shipsOf(CombatState st, BattleSide side) {
        int ships = 0;
        for (BattleStack s : st.stacksOf(side)) {
            ships += s.getShipCount();
        }
        return ships;
    }

    private static Map<Long, Double> hullBySide(CombatState st) {
        Map<Long, Double> result = new HashMap<>();
        for (BattleSide side : st.sides()) {
            double total = 0;
            for (BattleStack s : st.stacksOf(side)) {
                total += s.getHullPool();
            }
            result.put(side.getId(), total);
        }
        return result;
    }

    private record Volley(BattleStack shooter, BattleStack target, Weapon weapon, long shots, long intercepted,
                          double hits, double rawDamage, double armorFactor) {
    }

    private record Outcome(BattleEndReason reason, SideRole winner) {
    }

    /** Búsqueda de filas de visibilidad y adquisición; crea las que faltan y las añade al estado. */
    private static final class Links {
        private final CombatState st;
        private final Map<String, BattleVisibility> visibility = new HashMap<>();
        private final Map<String, BattleAcquisition> acquisition = new HashMap<>();

        Links(CombatState st) {
            this.st = st;
            for (BattleVisibility v : st.visibilities()) {
                visibility.put(key(v.getObserverSide().getId(), v.getTargetStack().getId()), v);
            }
            for (BattleAcquisition a : st.acquisitions()) {
                acquisition.put(key(a.getAttackerStack().getId(), a.getTargetStack().getId()), a);
            }
        }

        private static String key(Long a, Long b) {
            return a + ":" + b;
        }

        BattleVisibility visibility(BattleSide observer, BattleStack target) {
            return visibility.computeIfAbsent(key(observer.getId(), target.getId()), k -> {
                BattleVisibility v = new BattleVisibility();
                v.setObserverSide(observer);
                v.setTargetStack(target);
                v.setVisibilityLevel(0);
                st.visibilities().add(v);
                return v;
            });
        }

        int level(BattleSide observer, BattleStack target) {
            BattleVisibility v = visibility.get(key(observer.getId(), target.getId()));
            return v == null ? 0 : v.getVisibilityLevel();
        }

        BattleAcquisition acquisitionOrNull(BattleStack shooter, BattleStack target) {
            return acquisition.get(key(shooter.getId(), target.getId()));
        }

        BattleAcquisition newAcquisition(BattleStack shooter, BattleStack target) {
            BattleAcquisition a = new BattleAcquisition();
            a.setAttackerStack(shooter);
            a.setTargetStack(target);
            a.setProgress(0);
            acquisition.put(key(shooter.getId(), target.getId()), a);
            st.acquisitions().add(a);
            return a;
        }
    }
}
