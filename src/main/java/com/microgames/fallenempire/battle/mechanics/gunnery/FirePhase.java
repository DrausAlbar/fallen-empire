package com.microgames.fallenempire.battle.mechanics.gunnery;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

import com.microgames.fallenempire.battle.combat.ActiveCombat;
import com.microgames.fallenempire.battle.mechanics.ammo.Ammo;
import com.microgames.fallenempire.battle.combat.CombatCatalog;
import com.microgames.fallenempire.battle.combat.CombatContext;
import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.combat.CombatLinks;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.mechanics.missiles.Countermeasures;
import com.microgames.fallenempire.battle.missions.common.FireControl;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.combat.TrackingFormulas;
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.mechanics.engagement.Engagement;
import com.microgames.fallenempire.battle.mechanics.engagement.HitModel;
import com.microgames.fallenempire.battle.mechanics.intel.FirePulse;
import com.microgames.fallenempire.battle.mechanics.missiles.MissileDefense;
import com.microgames.fallenempire.battle.mechanics.missiles.MissileDefense.MissileStop;

/**
 * Fase 3 del combate: disparan las armas listas, en su orden (fireOrder), con el estado de inicio de tick; después
 * devuelven el fuego los grupos con las armas bloqueadas a los que han disparado, y al final FirePulse aplica lo que
 * delatan los disparos. Cada disparo tira su dado; el daño lo aplica la fase siguiente con las andanadas (Volley).
 */
public final class FirePhase {

    /** Un arma lista de un grupo y cuántos blancos puede atacar (para el orden de elección). */
    private record FireTask(BattleStack shooter, ShipClassWeapon slot, double expectedDamage) {
    }

    private FirePhase() {
    }

    public static List<Volley> run(CombatContext ctx) {
        CombatState st = ctx.st();
        CombatCatalog cat = ctx.cat();
        StatResolver stats = ctx.stats();
        CombatLinks links = ctx.links();
        RandomGenerator rng = ctx.rng();
        List<Volley> volleys = new ArrayList<>();
        Map<Long, Double> interceptLeft = new HashMap<>();   // misiles que aún puede atacar cada grupo este turno
        Map<Long, Long> interceptsMade = new HashMap<>();    // intentos de intercepción: cada uno ocupa un arma antiaérea

        // 1. Disparan los grupos que pueden combatir.
        shoot(fireTasks(st, cat, stats, links, s -> Engagement.canEngage(s, st.turn())), st, cat, stats, links, rng, volleys,
                interceptLeft, interceptsMade);
        // 2. Devolver el fuego: los grupos con las armas bloqueadas que responden (FireControl.returnsFire) disparan en
        //    el mismo tick en que les han disparado. Es simultáneo: el daño se aplica después de todos los disparos.
        Set<Long> attacked = new HashSet<>();
        for (Volley v : volleys) {
            attacked.add(v.target().getId());
        }
        shoot(fireTasks(st, cat, stats, links, s -> s.getShipCount() > 0 && !Engagement.canEngage(s, st.turn())
                        && FireControl.returnsFire(s) && attacked.contains(s.getId())),
                st, cat, stats, links, rng, volleys, interceptLeft, interceptsMade);
        FirePulse.run(ctx, shotsOf(volleys));
        return volleys;
    }

    /** Lo que delata cada andanada (FirePulse), en el mismo orden. */
    private static List<FirePulse.Shot> shotsOf(List<Volley> volleys) {
        List<FirePulse.Shot> shots = new ArrayList<>(volleys.size());
        for (Volley v : volleys) {
            shots.add(new FirePulse.Shot(v.shooter(), v.weapon(), v.shots()));
        }
        return shots;
    }

    /** Armas listas de los grupos que disparan en esta pasada, ordenadas para disparar (fireOrder). */
    private static List<FireTask> fireTasks(CombatState st, CombatCatalog cat, StatResolver stats, CombatLinks links,
                                     java.util.function.Predicate<BattleStack> shooters) {
        // Las armas listas disparan de una en una (fireOrder): primero los misiles, luego las que más daño esperan hacer.
        List<FireTask> tasks = new ArrayList<>();
        for (BattleStack shooter : st.allStacks()) {
            if (!shooters.test(shooter)) {
                continue;
            }
            for (ShipClassWeapon slot : cat.loadout(shooter.getShipClass().getId())) {
                if (!weaponReady(st, shooter, slot) || FireControl.weaponLocked(shooter, slot.getWeapon())) {
                    continue;   // sin cargar, recargando o bloqueada por su situación (el torpedo del bombardeo)
                }
                double best = -1;
                for (BattleStack t : st.stacksOf(st.enemyOf(shooter.getSide()))) {
                    if (TargetSelection.canAttack(st, cat, stats, links, shooter, slot, t)) {
                        best = Math.max(best, HitModel.expectedDamage(st, cat, stats, links, shooter, slot, t));
                    }
                }
                if (best >= 0) {
                    tasks.add(new FireTask(shooter, slot, best));
                }
            }
        }
        tasks.sort(fireOrder());
        return tasks;
    }

    /** Dispara las armas de la pasada, en su orden, y añade sus andanadas a volleys. */
    private static void shoot(List<FireTask> tasks, CombatState st, CombatCatalog cat, StatResolver stats, CombatLinks links,
                       RandomGenerator rng, List<Volley> volleys, Map<Long, Double> interceptLeft,
                       Map<Long, Long> interceptsMade) {
        for (FireTask task : tasks) {
            BattleStack shooter = task.shooter();
            ShipClassWeapon slot = task.slot();
            int slotNo = slot.getSlot();
            Weapon w = slot.getWeapon();
            // Cada disparo del arma gasta 1 munición por nave; con cadencia menor que 1 dispara varias veces por turno.
            boolean firedAny = false;
            double cadence = w.getCadence();
            for (int round = 0; round < Ammo.shotsPerTurn(cadence) && Ammo.loaded(shooter, slotNo); round++) {
            BattleStack target = TargetSelection.pickTarget(st, cat, stats, links, shooter, slot);
            if (target == null) {
                break;
            }
            int distance = Engagement.distance(st, shooter, target);

            long shots = (long) slot.getMounts() * shooter.getShipCount();
            // Cada intento de intercepción de este turno ha ocupado un arma antiaérea del grupo.
            if (w.getInterceptCapacity() > 0) {
                long busy = interceptsMade.getOrDefault(shooter.getId(), 0L);
                long lost = Math.min(shots, busy);
                interceptsMade.put(shooter.getId(), busy - lost);
                shots -= lost;
                if (shots <= 0) {
                    break;   // todas sus armas antiaéreas están interceptando
                }
            }

            // Defensa contra misiles: primero los antiaéreos que cubren al blanco (los más avanzados primero), luego
            // la defensa propia del blanco. Las dos rinden más cuanto más lejos se lanzó el misil.
            List<BattleStack> escorts = w.isInterceptable() ? MissileDefense.escortsOf(st, cat, target) : List.of();
            ShipClassWeapon flares = w.isInterceptable()
                    ? Countermeasures.slotOf(cat.loadout(target.getShipClass().getId())) : null;
            double selfDefense = flares == null ? 0
                    : CombatFormulas.missileStopChance(flares.getWeapon().getSelfDefense(), distance,
                            w.getMissileSpeed());
            int shooterPosition = st.positionOf(shooter);

            double chance = HitModel.hitChance(cat, stats, links, shooter, w, target, distance);
            double damagePerHit = baseDamage(cat, stats, shooter, w, target);   // sin dado: el azar está en los impactos
            double armorFactor = armorFactor(stats, shooter, w, target);
            double penetration = stats.apply(ModifierStat.PENETRATION, shooter, w.getPenetration());

            // Cada disparo tira su dado. Una cuarta parte de las naves hace fuego focalizado (sus impactos forman el
            // paquete de esa nave); el resto, disperso. Un misil puede caer antes ante los antiaéreos o la defensa
            // propia del blanco.
            // Las armas ocupadas interceptando son las últimas (las del fuego disperso).
            int focusShips = CombatFormulas.focusShips(shooter.getShipCount(),
                    stats.apply(ModifierStat.FOCUS_FIRE, shooter, 1.0));
            int[] focusHits = new int[focusShips];
            int spreadHits = 0;
            long intercepted = 0;
            long flaredOff = 0;
            long fired = 0;
            for (int ship = 0; ship < shooter.getShipCount(); ship++) {
                for (int m = 0; m < slot.getMounts(); m++) {
                    if (fired++ >= shots) {
                        break;
                    }
                    MissileStop stop = w.isInterceptable()
                            ? MissileDefense.missileStopped(st, cat, stats, escorts, interceptLeft, interceptsMade,
                                    shooterPosition, w.getMissileSpeed(), target, flares, selfDefense, rng)
                            : MissileStop.NONE;
                    if (stop != MissileStop.NONE) {
                        intercepted++;
                        if (stop == MissileStop.FLARES) {
                            flaredOff++;
                        }
                        continue;
                    }
                    if (rng.nextDouble() < chance) {
                        if (ship < focusShips) {
                            focusHits[ship]++;
                        } else {
                            spreadHits++;
                        }
                    }
                }
            }
            int hits = spreadHits;
            for (int h : focusHits) {
                hits += h;
            }

            volleys.add(new Volley(shooter, target, w, shots, intercepted, flaredOff, hits, damagePerHit, armorFactor,
                    penetration, focusHits, spreadHits));

            Ammo.consume(shooter, slotNo, 1.0);
            spendWeaponLock(links, shooter, slot, target);
            ActiveCombat.mark(shooter, st.turn());
            ActiveCombat.mark(target, st.turn());
            firedAny = true;
            shooter.setTargetId(slotNo, target.getId());
            shooter.setFiredTurn(slotNo, st.turn());
            }
            // Con cargador, el siguiente disparo espera su cadencia; vacío, la recarga la fija Ammo.reload al final.
            if (firedAny) {
                int next = st.turn() + (Ammo.loaded(shooter, slotNo) ? Ammo.interval(cadence) : 1);
                shooter.setReadyAt(slotNo, next);
            }
        }
    }

    /** El arma puede disparar este tick: cargada y lista (ni recargando ni esperando su cadencia). */
    private static boolean weaponReady(CombatState st, BattleStack shooter, ShipClassWeapon slot) {
        int readyAt = shooter.readyAt(slot.getSlot());
        return readyAt <= st.turn() && Ammo.loaded(shooter, slot.getSlot()) && !slot.getWeapon().isPassive();
    }

    /**
     * Orden de disparo: primero los misiles (los antiaéreos que los interceptan ya no disparan con esas armas), luego
     * las armas que más daño esperan hacer a su mejor blanco; en empate, por grupo y ranura.
     */
    private static Comparator<FireTask> fireOrder() {
        return Comparator.comparing((FireTask task) -> !task.slot().getWeapon().isInterceptable())
                .thenComparing(Comparator.comparingDouble(FireTask::expectedDamage).reversed())
                .thenComparing(task -> task.shooter().getId())
                .thenComparingInt(task -> task.slot().getSlot());
    }

    /** Tras disparar, el misil o torpedo gasta su fijación: tiene que volver a fijar. */
    private static void spendWeaponLock(CombatLinks links, BattleStack shooter, ShipClassWeapon slot, BattleStack target) {
        if (!TrackingFormulas.needsWeaponLock(slot.getWeapon().getLockTicks())) {
            return;
        }
        BattleAcquisition lock = links.acquisitionOrNull(shooter, slot.getSlot(), target);
        if (lock != null) {
            lock.setProgress(0);
        }
    }

    /** Daño por impacto antes de la variación: daño del arma (con modificadores) x eficacia de clase contra clase. */
    private static double baseDamage(CombatCatalog cat, StatResolver stats, BattleStack shooter, Weapon w,
                                     BattleStack target) {
        return stats.apply(ModifierStat.DAMAGE, shooter, w.getDamage());
    }

    private static double armorFactor(StatResolver stats, BattleStack shooter, Weapon w, BattleStack target) {
        return CombatFormulas.armorFactor(stats.apply(ModifierStat.PENETRATION, shooter, w.getPenetration()),
                target.getShipClass().getArmor());
    }
}
