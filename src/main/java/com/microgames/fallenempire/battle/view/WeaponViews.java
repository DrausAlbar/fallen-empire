package com.microgames.fallenempire.battle.view;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.mechanics.ammo.Ammo;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.combat.TrackingFormulas;
import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.entities.TrackingChannel;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Armas propias en la tarjeta del grupo: estado de cada arma (recargando, disparando, apuntando...), munición, las
 * pistas de la computadora de tiro con lo que les falta y los blancos que puede elegir cada arma. Las armas de una
 * clase se leen con slotsOfClass.
 */
public final class WeaponViews {

    private final java.util.function.Function<Long, List<ShipClassWeapon>> slotsOfClass;

    /** slotsOfClass: armas de una clase (ShipClassWeaponRepository.findByShipClassId). */
    public WeaponViews(java.util.function.Function<Long, List<ShipClassWeapon>> slotsOfClass) {
        this.slotsOfClass = slotsOfClass;
    }

    /**
     * Lo que hace falta para mostrar la puntería de los grupos propios: los enemigos, lo que se sabe de cada uno, los
     * modificadores (adquisición y exposición) y las zonas (para la distancia).
     */
    public record Aiming(int turn, List<BattleStack> enemies, Map<Long, Double> info, StatResolver stats,
                          List<BattleZone> zones, java.util.function.Function<Long, String> names) {
        /** Distancia entre dos grupos en unidades del eje (como Engagement.distance). */
        int distance(BattleStack shooter, BattleStack target) {
            return Math.abs(Movement.positionAt(shooter, turn) - Movement.positionAt(target, turn));
        }

        /** Lo que sube por tick la pista del grupo sobre el blanco (como TrackingPhase.trackRate). */
        double rate(BattleStack shooter, BattleStack target, boolean opportunity) {
            return TrackingFormulas.trackRate(
                    stats.apply(ModifierStat.ACQUISITION, shooter, shooter.getShipClass().getTrackAcquisition()),
                    stats.apply(ModifierStat.TRACKABILITY, target, 1.0), info.getOrDefault(target.getId(), 0.0),
                    opportunity, shooter.getShipClass().getTrackOpportunityBonus());
        }

        /** El arma puede seguir al blanco: la inteligencia que pide y a su alcance. */
        boolean reachable(BattleStack shooter, Weapon w, BattleStack target) {
            return target.getShipCount() > 0 && !w.isPassive()
                    && TrackingFormulas.intelEnough(info.getOrDefault(target.getId(), 0.0), w.getMinIntel())
                    && distance(shooter, target) <= w.getRangeUnits();
        }

        /** Clase del blanco si está Escaneado; si no, su tamaño (Posicionando) o "Contacto". */
        String label(BattleStack target) {
            double i = info.getOrDefault(target.getId(), 0.0);
            if (IntelLevel.reached(i, IntelLevel.SCANNING)) {
                return target.getShipClass().getName();
            }
            if (!IntelLevel.reached(i, IntelLevel.POSITIONING)) {
                return "Contacto";
            }
            return target.getShipClass().getSize() == null ? "?" : "Grupo " + target.getShipClass().getSize().getLabel();
        }
    }

    /** Ticks que le faltan a una barra para llegar a 'goal': "fijado", "1 UT", "3 UT" o "—" si no sube. */
    private static String eta(double progress, double goal, double rate) {
        int ticks = TrackingFormulas.ticksTo(progress, goal, rate);
        if (ticks == 0) {
            return "fijado";
        }
        return ticks < 0 ? "—" : BattleRules.ut(ticks);
    }

    /**
     * Pistas de la computadora de tiro del grupo para la tarjeta: blanco, barra (0-100 % de la pista completa), lo que
     * le falta para el umbral más bajo de sus armas y si es el blanco prioritario.
     */
    public List<BattleView.TrackView> trackViews(BattleStack s, List<BattleAcquisition> aims, Aiming aiming) {
        List<BattleAcquisition> pool = aims.stream().filter(a -> a.getSlot() == BattleAcquisition.POOL_SLOT).toList();
        double lowest = slotsOfClass.apply(s.getShipClass().getId()).stream()
                .filter(w -> !w.getWeapon().isPassive())
                .mapToDouble(w -> TrackingFormulas.threshold(w.getWeapon().getLockThreshold())).min().orElse(1.0);
        List<BattleView.TrackView> result = new ArrayList<>();
        for (TrackingChannel ch : s.getShipClass().getTrackTypes()) {   // las de su computadora de tiro
            BattleAcquisition a = poolRow(pool, ch);
            if (a == null) {
                result.add(new BattleView.TrackView(ch.getLabel(), null, null, 0, "", false));
                continue;
            }
            BattleStack t = a.getTargetStack();
            String left = a.getProgress() >= lowest ? ""
                    : eta(a.getProgress(), lowest, aiming.rate(s, t, ch == TrackingChannel.OPPORTUNITY));
            result.add(new BattleView.TrackView(ch.getLabel(), aiming.names().apply(t.getId()), aiming.label(t),
                    percentOf(a.getProgress(), 1.0), left, t.getId().equals(s.getPriorityTargetId())));
        }
        return result;
    }

    /** Barra respecto a una meta, en % (como mucho 100). */
    private static int percentOf(double progress, double goal) {
        return (int) Math.min(100, Math.round(100 * progress / goal));
    }

    /** Pista de la computadora de tiro del grupo con ese papel, o null si está libre. */
    private static BattleAcquisition poolRow(List<BattleAcquisition> pool, TrackingChannel ch) {
        return pool.stream().filter(x -> x.getChannel() == ch).findFirst().orElse(null);
    }

    /**
     * Lo que ve un arma de la computadora de tiro del grupo: cada pista, con su barra respecto al umbral del arma y lo
     * que le falta; y, si es un misil o torpedo, su fijación propia.
     */
    private static List<BattleView.ChannelView> channelViews(BattleStack s, ShipClassWeapon slot,
                                                             List<BattleAcquisition> pool,
                                                             List<BattleAcquisition> ownLocks, Aiming aiming) {
        Weapon w = slot.getWeapon();
        if (w.isService()) {
            return List.of();
        }
        double threshold = TrackingFormulas.threshold(w.getLockThreshold());
        List<BattleView.ChannelView> result = new ArrayList<>();
        for (TrackingChannel ch : s.getShipClass().getTrackTypes()) {   // las de su computadora de tiro
            BattleAcquisition a = poolRow(pool, ch);
            if (a == null) {
                result.add(new BattleView.ChannelView(ch.getLabel(), null, null, null, 0, null));
                continue;
            }
            BattleStack t = a.getTargetStack();
            result.add(new BattleView.ChannelView(ch.getLabel(), t.getId(), aiming.names().apply(t.getId()),
                    aiming.label(t), percentOf(a.getProgress(), threshold),
                    eta(a.getProgress(), threshold, aiming.rate(s, t, ch == TrackingChannel.OPPORTUNITY))));
        }
        if (TrackingFormulas.needsWeaponLock(w.getLockTicks())) {
            BattleAcquisition lock = ownLocks.isEmpty() ? null : ownLocks.get(0);
            if (lock == null) {
                result.add(new BattleView.ChannelView(TrackingChannel.WEAPON.getLabel(), null, null, null, 0, null));
            } else {
                BattleStack t = lock.getTargetStack();
                BattleAcquisition track = pool.stream().filter(x -> x.getTargetStack() == t).findFirst().orElse(null);
                double rate = TrackingFormulas.weaponLockRate(track == null ? 0 : track.getProgress(), w.getLockTicks());
                result.add(new BattleView.ChannelView(TrackingChannel.WEAPON.getLabel(), t.getId(),
                        aiming.names().apply(t.getId()), aiming.label(t), percentOf(lock.getProgress(), 1.0),
                        eta(lock.getProgress(), 1.0, rate)));
            }
        }
        return result;
    }

    /**
     * Blancos que el arma puede seguir (la inteligencia que pide y a su alcance), del más cercano al más lejano, con la
     * pista que ya los sigue, su barra respecto al umbral del arma y lo que tardaría como prioritario; requested: es el
     * blanco prioritario que eligió el jugador.
     */
    private static List<BattleView.TargetChoice> targetChoices(BattleStack s, ShipClassWeapon slot,
                                                               List<BattleAcquisition> pool, Aiming aiming) {
        Weapon w = slot.getWeapon();
        if (w.isPassive() || s.getShipClass().getTrackChannels() <= 0) {
            return List.of();
        }
        double threshold = TrackingFormulas.threshold(w.getLockThreshold());
        List<BattleStack> options = aiming.enemies().stream()
                .filter(t -> aiming.reachable(s, w, t))
                .sorted(Comparator.comparingInt((BattleStack t) -> aiming.distance(s, t)).thenComparing(BattleStack::getId))
                .toList();
        List<BattleView.TargetChoice> result = new ArrayList<>();
        for (BattleStack t : options) {
            BattleAcquisition a = pool.stream().filter(x -> x.getTargetStack().getId().equals(t.getId()))
                    .findFirst().orElse(null);
            double progress = a == null ? 0 : a.getProgress();
            int d = aiming.distance(s, t);
            result.add(new BattleView.TargetChoice(t.getId(), aiming.names().apply(t.getId()), aiming.label(t),
                    "a " + d + " u",
                    a == null || a.getChannel() == null ? null : a.getChannel().getLabel(),
                    percentOf(progress, threshold), eta(progress, threshold, aiming.rate(s, t, false)),
                    t.getId().equals(s.getPriorityTargetId())));
        }
        return result;
    }

    /** Munición que le queda a un arma (cargador y reserva por nave) respecto a lo que lleva llena, en %. */
    private static int ammoPercent(BattleStack s, ShipClassWeapon slot) {
        Weapon w = slot.getWeapon();
        double magazine = Ammo.magazine(s, slot.getSlot());
        double reserve = Ammo.reserve(s, slot.getSlot());
        if (magazine < 0 || reserve < 0) {
            return 100;
        }
        double full = Math.max(1, w.getMagazineSize()) + Math.max(0, w.getAmmoCapacity());
        return (int) Math.max(0, Math.min(100, Math.round(100 * (magazine + reserve) / full)));
    }

    /** Munición de un arma del grupo, por nave: "cargador/tamaño · reserva" (sin contar todavía, llena). */
    private static String ammoLabel(BattleStack s, ShipClassWeapon slot) {
        Weapon w = slot.getWeapon();
        double magazine = Ammo.magazine(s, slot.getSlot());
        double reserve = Ammo.reserve(s, slot.getSlot());
        if (magazine < 0 || reserve < 0) {
            magazine = Math.max(1, w.getMagazineSize());
            reserve = w.getAmmoCapacity();
        }
        return (int) Math.floor(magazine + 1e-9) + "/" + Math.max(1, w.getMagazineSize()) + " · "
                + (int) Math.floor(reserve + 1e-9);
    }

    /**
     * Las dos armas del grupo: cuántos turnos le faltan a cada una para volver a disparar (0 = lista) y qué hace.
     * - Recargando: disparó y aún no está lista (blanco: al que disparó).
     * - Disparando: está lista y dispara en el turno que viene (disparó el último turno o tiene un blanco fijado).
     * - Apuntando: la fijación sobre su mejor blanco aún no llega a su umbral (con el porcentaje).
     * - Sin blanco.
     * Los blancos se nombran con el indicativo enemigo (o "destruido").
     */
    public List<BattleView.WeaponView> weaponsOf(BattleStack s, int turn, List<BattleAcquisition> aims,
                                                  java.util.function.Function<Long, String> enemyName, Aiming aiming) {
        int lastTurn = turn - 1;
        List<BattleView.WeaponView> result = new ArrayList<>();
        for (ShipClassWeapon slot : slotsOfClass.apply(s.getShipClass().getId())) {
            // Las pistas del grupo (ranura 0) y la fijación propia del arma (su ranura: misiles y torpedos).
            List<BattleAcquisition> pool = aims.stream().filter(a -> a.getSlot() == BattleAcquisition.POOL_SLOT).toList();
            List<BattleAcquisition> ownLocks = aims.stream().filter(a -> a.getSlot() == slot.getSlot()).toList();
            WeaponAim bestAim = bestAim(s, slot, pool, ownLocks, aiming);
            int readyAt = s.readyAt(slot.getSlot());
            Long lastTarget = s.targetId(slot.getSlot());
            Integer firedTurn = s.firedTurn(slot.getSlot());
            int toReady = Math.max(0, readyAt - turn);

            String state;
            String kind;
            String target = null;
            int aimPercent = -1;
            if (Ammo.dry(s, slot.getSlot())) {
                state = "Sin munición";
                kind = "dry";
            } else if (slot.getWeapon().isService()) {
                // Bahía de servicio: no dispara; tras el combate repara o reabastece (no de viaje).
                boolean working = s.getStatus() != StackStatus.IN_TRANSIT;
                state = working ? "Repara y reabastece tras el combate" : "De viaje: sin servicio";
                kind = working ? "service" : "idle";
            } else if (slot.getWeapon().isCountermeasure()) {
                // Bengalas: no disparan; desvían los misiles que lanzan contra el grupo (Countermeasures).
                state = "Contra misiles: desvía " + Math.round(100 * slot.getWeapon().getSelfDefense()) + " %";
                kind = "flare";
            } else if (toReady > 0) {
                state = "Recargando";
                kind = "reload";
                target = lastTarget != null ? enemyName.apply(lastTarget) : null;
            } else if (firedTurn != null && firedTurn == lastTurn && lastTarget != null) {
                state = "Disparando";
                kind = "fire";
                target = enemyName.apply(lastTarget);
            } else if (bestAim != null) {
                target = enemyName.apply(bestAim.target().getId());
                if (bestAim.ready()) {
                    // Lista y con el blanco fijado: dispara en el turno que viene.
                    state = "Disparando";
                    kind = "fire";
                } else {
                    aimPercent = bestAim.percent();
                    state = (bestAim.locking() ? "Fijando " : "Apuntando ") + aimPercent + " %";
                    kind = "aim";
                }
            } else {
                state = "Sin blanco";
                kind = "idle";
            }
            result.add(new BattleView.WeaponView(slot.getSlot(), slot.getWeapon().getName(), slot.getMounts(),
                    slot.getWeapon().getCooldownTurns(), toReady, state, kind, target, ammoLabel(s, slot),
                    (int) Math.round(slot.getWeapon().getDamage()), (int) Math.round(slot.getWeapon().getPenetration()),
                    slot.getWeapon().isInterceptable(), slot.getWeapon().isService() ? List.of() : Facts.ranges(slot.getWeapon()),
                    Facts.withTracking(Facts.weaponFacts(slot.getWeapon(), slot.getMounts(), s.getShipCount()), s, slot),
                    slot.getWeapon().isService(), ammoPercent(s, slot), aimPercent,
                    aiming == null ? List.of() : channelViews(s, slot, pool, ownLocks, aiming),
                    aiming == null ? List.of() : targetChoices(s, slot, pool, aiming)));
        }
        result.sort(Comparator.comparingInt(BattleView.WeaponView::slot));
        return result;
    }

    /**
     * Cómo va un arma con su mejor blanco: ready = disparará en cuanto esté cargada (la pista llega a su umbral y, si
     * es un misil o torpedo, su fijación está completa); locking = la pista ya vale y está fijando el misil.
     */
    private record WeaponAim(BattleStack target, int percent, boolean ready, boolean locking) {
    }

    private static WeaponAim bestAim(BattleStack s, ShipClassWeapon slot, List<BattleAcquisition> pool,
                                     List<BattleAcquisition> ownLocks, Aiming aiming) {
        Weapon w = slot.getWeapon();
        double threshold = TrackingFormulas.threshold(w.getLockThreshold());
        boolean needsLock = TrackingFormulas.needsWeaponLock(w.getLockTicks());
        if (needsLock && !ownLocks.isEmpty()) {
            BattleAcquisition lock = ownLocks.get(0);
            return new WeaponAim(lock.getTargetStack(), percentOf(lock.getProgress(), 1.0),
                    TrackingFormulas.ready(lock.getProgress(), 1.0), true);
        }
        BattleAcquisition best = pool.stream()
                .filter(a -> a.getProgress() > 0)
                .filter(a -> aiming == null || aiming.reachable(s, w, a.getTargetStack()))
                .max(Comparator.comparingDouble(BattleAcquisition::getProgress)
                        .thenComparing(a -> -a.getTargetStack().getId()))
                .orElse(null);
        if (best == null) {
            return null;
        }
        boolean trackReady = TrackingFormulas.ready(best.getProgress(), threshold);
        return new WeaponAim(best.getTargetStack(), percentOf(best.getProgress(), threshold),
                trackReady && !needsLock, false);
    }
}
