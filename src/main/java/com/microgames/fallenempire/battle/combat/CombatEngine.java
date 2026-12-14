package com.microgames.fallenempire.battle.combat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleEndReason;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.rules.BattleRules;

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
 * Los grupos en misión encubierta (reconocimiento) no inician ataques: si el enemigo les fija la posición devuelven
 * el fuego y el informe los marca como misión fracasada (el servicio los repliega tras el combate).
 */
@Component
public class CombatEngine {

    public TurnReport resolve(CombatState st, CombatCatalog cat, RandomGenerator rng) {
        StatResolver stats = new StatResolver(st.modifiers(), st.turn());
        Links links = new Links(st);

        updateVisibility(st, cat, stats, links);
        Set<Long> compromised = compromisedCovertStacks(st, links);
        updateAcquisition(st, cat, stats, links);

        Map<Long, Double> hullBefore = hullBySide(st);
        List<Volley> volleys = fire(st, cat, stats, links, compromised, rng);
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
                    side.getCommandPoints(), shipsOf(st, side)));
        }
        // Las misiones encubiertas detectadas fracasan; los grupos destruidos ya no cuentan.
        List<Long> failed = new ArrayList<>();
        for (BattleStack s : st.allStacks()) {
            if (compromised.contains(s.getId())) {
                failed.add(s.getId());
            }
        }
        return new TurnReport(st.turn(), volleyReports, losses, destroyedIds, failed, statuses,
                outcome.reason(), outcome.winner());
    }

    // ---------- Misiones encubiertas ----------

    /** Grupo en ida o en destino con una orden encubierta (reconocimiento). */
    static boolean onCovertMission(BattleStack s) {
        OrderType order = s.getMissionOrder();
        return order != null && order.isCovert()
                && (s.getMissionPhase() == MissionPhase.OUTBOUND || s.getMissionPhase() == MissionPhase.ON_STATION);
    }

    /** Encubiertos a los que el enemigo ya les ha fijado la posición (nivel 1 o más): devuelven el fuego y fracasan. */
    private Set<Long> compromisedCovertStacks(CombatState st, Links links) {
        Set<Long> result = new HashSet<>();
        for (BattleStack s : st.allStacks()) {
            if (onCovertMission(s) && links.level(st.enemyOf(s.getSide()), s) >= 1) {
                result.add(s.getId());
            }
        }
        return result;
    }

    /** Factor de sigilo de la misión en curso: multiplica la información que gana el enemigo sobre el grupo. */
    private static double detectionFactor(BattleStack s) {
        OrderType order = s.getMissionOrder();
        return order == null ? 1.0 : Math.max(0, order.getDetectionFactor());
    }

    // ---------- 1. Visibilidad ----------

    /**
     * Información de cada bando sobre cada grupo enemigo (ver InfoFormulas):
     * pasiva = el mejor de sus grupos activos (sensores, firma del objetivo y distancia);
     * reconocimiento = suma de los grupos en destino con una orden que lo genera (su zona y la siguiente).
     */
    private void updateVisibility(CombatState st, CombatCatalog cat, StatResolver stats, Links links) {
        for (BattleSide observer : st.sides()) {
            List<BattleStack> observers = new ArrayList<>();
            for (BattleStack s : st.stacksOf(observer)) {
                if (!isInactive(s)) {
                    observers.add(s);
                }
            }
            for (BattleStack target : st.stacksOf(st.enemyOf(observer))) {
                double signature = effectiveSignature(stats, target);
                double passive = 0;
                double recon = 0;
                for (BattleStack o : observers) {
                    int distance = Math.abs(o.getZoneIndex() - target.getZoneIndex());
                    double sensors = stats.apply(ModifierStat.SENSORS, o, o.getShipClass().getSensors());
                    passive = Math.max(passive, InfoFormulas.passiveGain(sensors, signature, distance));
                    recon += reconGain(o, target, signature);
                }
                double stealth = detectionFactor(target);
                passive *= cat.detectionModifier(target.getZoneIndex()) * stealth;
                recon *= stealth;

                BattleVisibility row = links.visibility(observer, target);
                double info;
                if (row.getInfo() <= 0) {
                    info = InfoFormulas.initialInfo(passive, recon);   // primer cálculo: lo visto durante la aproximación
                } else {
                    info = row.getInfo();
                    if (row.getLastZone() != null) {
                        SideRole role = target.getSide().getSideRole();
                        int retreated = BattleRules.depth(role, row.getLastZone())
                                - BattleRules.depth(role, target.getZoneIndex());
                        info = InfoFormulas.afterRetreat(info, target.getShipClass().getSize(), retreated);
                    }
                    info = InfoFormulas.nextInfo(info, passive + recon);
                }
                if (row.getRevealedUntilTurn() > 0 && row.getRevealedUntilTurn() >= st.turn()) {
                    info = Math.max(info, InfoFormulas.REVEAL_INFO);   // disparó hace poco: queda identificado
                }
                row.setInfo(info);
                row.setLastZone(target.getZoneIndex());
                row.setVisibilityLevel(InfoFormulas.level(info));
            }
        }
    }

    /** Reconocimiento: en destino, todo lo de su zona y, según la firma, lo de la zona siguiente hacia el enemigo. */
    private static double reconGain(BattleStack observer, BattleStack target, double targetSignature) {
        OrderType order = observer.getMissionOrder();
        if (observer.getMissionPhase() != MissionPhase.ON_STATION || order == null) {
            return 0;
        }
        if (target.getZoneIndex() == observer.getZoneIndex()) {
            return Math.max(0, order.getReconZoneInfo());
        }
        int next = BattleRules.destinationZone(observer.getSide().getSideRole(), observer.getZoneIndex(), 1);
        if (target.getZoneIndex() == next) {
            return InfoFormulas.reconNextZoneGain(order.getReconNextZoneInfo(), targetSignature);
        }
        return 0;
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
                        row.setProgress(0);    // solo queda el contacto: pierde la fijación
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
                              Set<Long> compromised, RandomGenerator rng) {
        List<Volley> volleys = new ArrayList<>();
        Map<String, Double> interceptPool = new HashMap<>();

        for (BattleStack shooter : st.allStacks()) {
            if (isInactive(shooter)) {
                continue;
            }
            // En misión encubierta no se inicia el ataque: solo devuelve el fuego si ha sido detectado.
            if (onCovertMission(shooter) && !compromised.contains(shooter.getId())) {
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

                double chance = CombatFormulas.hitChance(
                        stats.apply(ModifierStat.ACCURACY, shooter, w.getAccuracy()),
                        effectiveSignature(stats, target), effectiveEvasion(stats, target),
                        w.getTracking());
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
            double suppliesGain = 0;

            for (BattleStack s : st.stacksOf(side)) {
                ShipClass c = s.getShipClass();
                if (c.getShield() > 0 && c.getShieldRegen() > 0) {
                    double regen = stats.apply(ModifierStat.SHIELD_REGEN, s, c.getShieldRegen()) * s.getShipCount();
                    s.setShieldPool(Math.min((double) s.getShipCount() * c.getShield(),
                            s.getShieldPool() + Math.max(0, regen)));
                }
                // Las naves de carga en Reserva aportan suministros.
                if (!isInactive(s) && cat.reachPenalty(s.getZoneIndex()) > 0) {
                    suppliesGain += (double) c.getSupplyPerTurn() * s.getShipCount();
                }
            }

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
