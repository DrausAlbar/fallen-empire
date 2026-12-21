package com.microgames.fallenempire.battle.mechanics.tracking;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.combat.CombatCatalog;
import com.microgames.fallenempire.battle.combat.CombatContext;
import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.combat.CombatLinks;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.missions.common.FireControl;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.combat.TrackingFormulas;
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.TrackingChannel;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.missions.MissionRegistry;
import com.microgames.fallenempire.battle.mechanics.engagement.Engagement;
import com.microgames.fallenempire.battle.mechanics.engagement.HitModel;

/** Fase 2 del combate: la computadora de tiro de cada grupo (pool de pistas) y la fijación propia de misiles y torpedos. */
public final class TrackingPhase {

    private TrackingPhase() {
    }

    /**
     * Cada grupo tiene una computadora de tiro (ShipClass.trackTypes y trackAcquisition) con un pool de pistas
     * (ranura 0): los tipos que da su computadora, sin límite, entre principal, prioritaria, oportunidad y objetivo
     * (TrackingChannel.POOL). Las armas no rastrean: disparan a una pista cuya barra llega a su umbral. Los misiles y
     * torpedos (Weapon.lockTicks) además fijan su blanco a partir de la pista, y esa fijación se gasta al disparar. Las
     * reglas y constantes están en TrackingFormulas; cada paso es un método propio:
     *  1. keepPool: las pistas cuyo blanco no se puede rastrear (ninguna de sus armas tiene la inteligencia que pide
     *     sobre él o le alcanza) pierden barra poco a poco y se sueltan al quedar casi vacías.
     *  1b. chooseObjective: la pista Objetivo sigue solo al blanco objetivo de la misión (BattleStack.missionTargetId),
     *     y las demás ya no lo eligen. Es una pista más: las armas eligen entre las listas por daño esperado.
     *  2. choosePriority: el blanco que elige el jugador (BattleStack.priorityTargetId) o, si no, el que más vale para
     *     el grupo (daño esperado de todas sus armas); solo cambia si el nuevo vale un 25 % más.
     *  3. choosePrincipal: vacía, adopta la prioritaria con su barra (y la prioritaria busca otro) o el que más vale. La prioritaria pasa a principal
     *     (y la principal a prioritaria, sin perder ninguna barra) cuando su barra ya es tan alta y su blanco vale un
     *     50 % más (el del jugador, sin margen), o cuando el blanco de la principal no se puede rastrear.
     *  4. chooseOpportunity: lo que vale × lo rápido que se rastrea, mejor cerca; cambia si otro es un 25 % mejor o si
     *     su blanco ya no se puede rastrear (la oportunidad pasó).
     *  5. Sube la barra de cada pista (la de oportunidad, más deprisa).
     *  6. updateWeaponLock: cada misil o torpedo elige su blanco entre las pistas listas para él y sube su fijación
     *     según la pista de ese blanco.
     */
    public static void run(CombatContext ctx) {
        CombatState st = ctx.st();
        CombatCatalog cat = ctx.cat();
        StatResolver stats = ctx.stats();
        CombatLinks links = ctx.links();
        for (BattleStack shooter : st.allStacks()) {
            // Rastrea quien puede entrar en combate (canEngage). El reconocimiento en misión sigue rastreando con las
            // armas bloqueadas, para poder devolver el fuego.
            boolean tracks = Engagement.canEngage(shooter, st.turn())
                    || (shooter.getShipCount() > 0 && FireControl.keepsTracking(shooter));
            if (!tracks) {
                continue;
            }
            List<ShipClassWeapon> weapons = cat.loadout(shooter.getShipClass().getId()).stream()
                    .filter(s -> !s.getWeapon().isPassive()).toList();
            if (weapons.isEmpty()) {
                continue;
            }
            updateTracks(st, cat, stats, links, shooter, weapons);
            for (ShipClassWeapon slot : weapons) {
                if (TrackingFormulas.needsWeaponLock(slot.getWeapon().getLockTicks())) {
                    updateWeaponLock(st, cat, stats, links, shooter, slot);
                }
            }
        }
    }

    /** Lo que hace falta para elegir las pistas de un grupo en un tick. */
    private record TrackContext(CombatState st, CombatCatalog cat, StatResolver stats, CombatLinks links,
                                BattleStack shooter, List<ShipClassWeapon> weapons, List<BattleStack> candidates,
                                Map<TrackingChannel, BattleAcquisition> pool, Map<Long, Double> values) {
        boolean has(TrackingChannel ch) {
            return shooter.getShipClass().hasTrack(ch);   // los tipos de pista de su computadora de tiro
        }

        boolean trackable(BattleStack t) {
            return candidates.contains(t);
        }

        /** El blanco ya lo sigue otra pista distinta de 'ch'. */
        boolean takenByOther(TrackingChannel ch, BattleStack t) {
            return pool.entrySet().stream().anyMatch(e -> e.getKey() != ch && e.getValue().getTargetStack() == t);
        }
    }

    private static void updateTracks(CombatState st, CombatCatalog cat, StatResolver stats, CombatLinks links, BattleStack shooter,
                              List<ShipClassWeapon> weapons) {
        List<BattleStack> candidates = new ArrayList<>();
        for (BattleStack t : st.stacksOf(st.enemyOf(shooter.getSide()))) {
            if (weapons.stream().anyMatch(s -> Engagement.trackable(st, cat, stats, links, shooter, s.getWeapon(), t))) {
                candidates.add(t);
            }
        }
        TrackContext ctx = new TrackContext(st, cat, stats, links, shooter, weapons, candidates,
                new java.util.EnumMap<>(TrackingChannel.class),
                new HashMap<>());
        keepPool(ctx);
        if (ctx.has(TrackingChannel.OBJECTIVE)) {
            chooseObjective(ctx);   // primero: las demás pistas no siguen al objetivo de la misión
        }
        if (ctx.has(TrackingChannel.PRIORITY)) {
            choosePriority(ctx);
        }
        if (ctx.has(TrackingChannel.PRINCIPAL)) {
            choosePrincipal(ctx);
        }
        if (ctx.has(TrackingChannel.OPPORTUNITY)) {
            chooseOpportunity(ctx);
        }
        for (BattleAcquisition a : ctx.pool().values()) {
            BattleStack t = a.getTargetStack();
            if (ctx.trackable(t)) {
                a.setProgress(TrackingFormulas.grown(a.getProgress(),
                        trackRate(stats, links, shooter, t, a.getChannel() == TrackingChannel.OPPORTUNITY)));
            }
        }
    }

    /** 1. Las pistas que ya tenía: las que no se pueden rastrear pierden barra; sin barra (o sin pista libre), se sueltan. */
    private static void keepPool(TrackContext ctx) {
        for (BattleAcquisition a : ctx.links().rowsOf(ctx.shooter(), BattleAcquisition.POOL_SLOT)) {
            TrackingChannel ch = a.getChannel();
            if (ch == null || !ch.isPool() || !ctx.has(ch) || ctx.pool().containsKey(ch)
                    || a.getTargetStack().getShipCount() <= 0) {
                ctx.links().drop(a);
                continue;
            }
            if (!ctx.trackable(a.getTargetStack())) {
                a.setProgress(TrackingFormulas.decayed(a.getProgress(), ctx.shooter().getShipClass().getTrackRetention()));
                if (TrackingFormulas.lost(a.getProgress())) {
                    ctx.links().drop(a);
                    continue;
                }
            }
            ctx.pool().put(ch, a);
        }
    }

    /**
     * 1b. Pista Objetivo: solo sigue al blanco objetivo de la misión del grupo (BattleStack.missionTargetId). Si otra
     * pista ya lo seguía, se cambian los papeles (con su barra). Sin objetivo, la pista se suelta; si el objetivo no se
     * puede rastrear ahora, conserva la pista (pierde barra en keepPool) o espera.
     */
    private static void chooseObjective(TrackContext ctx) {
        BattleAcquisition current = ctx.pool().get(TrackingChannel.OBJECTIVE);
        BattleStack target = missionTarget(ctx.st(), ctx.shooter());
        if (target == null) {
            if (current != null) {
                ctx.links().drop(current);
                ctx.pool().remove(TrackingChannel.OBJECTIVE);
            }
            return;
        }
        if (current != null && current.getTargetStack() == target) {
            return;
        }
        if (ctx.trackable(target)) {
            assign(ctx, TrackingChannel.OBJECTIVE, target);
        } else if (current != null) {
            ctx.links().drop(current);   // seguía a otro: el objetivo ha cambiado
            ctx.pool().remove(TrackingChannel.OBJECTIVE);
        }
    }

    /** Blanco objetivo de la misión del grupo si sigue vivo en el bando enemigo; null si no hay. */
    private static BattleStack missionTarget(CombatState st, BattleStack shooter) {
        Long id = shooter.getMissionTargetId();
        if (id == null) {
            return null;
        }
        return st.stacksOf(st.enemyOf(shooter.getSide())).stream()
                .filter(s -> s.getId().equals(id) && s.getShipCount() > 0).findFirst().orElse(null);
    }

    /** 2. Pista prioritaria: la del jugador o la que más vale para el grupo. */
    private static void choosePriority(TrackContext ctx) {
        BattleStack pinned = pinnedTarget(ctx.st(), ctx.shooter());
        if (pinned != null) {
            BattleAcquisition principal = ctx.pool().get(TrackingChannel.PRINCIPAL);
            BattleAcquisition objective = ctx.pool().get(TrackingChannel.OBJECTIVE);
            // ya lo sigue la principal o la de Objetivo: la prioritaria queda para otro
            boolean alreadyPrincipal = (principal != null && principal.getTargetStack() == pinned)
                    || (objective != null && objective.getTargetStack() == pinned);
            if (ctx.trackable(pinned) && !alreadyPrincipal) {
                assign(ctx, TrackingChannel.PRIORITY, pinned);
            }
            if (!alreadyPrincipal) {
                return;   // aunque no se vea ahora, la prioritaria sigue siendo la del jugador
            }
        }
        BattleAcquisition current = ctx.pool().get(TrackingChannel.PRIORITY);
        BattleStack best = bestByValue(ctx, TrackingChannel.PRIORITY);
        if (best == null || (current != null && current.getTargetStack() == best)) {
            return;
        }
        if (current == null || !ctx.trackable(current.getTargetStack())
                || TrackingFormulas.worthSwitching(value(ctx, current.getTargetStack()), value(ctx, best),
                        TrackingFormulas.CHANNEL_SWITCH_MARGIN)) {
            assign(ctx, TrackingChannel.PRIORITY, best);
        }
    }

    /** 3. Pista principal: estable; solo la releva la prioritaria. */
    private static void choosePrincipal(TrackContext ctx) {
        BattleAcquisition principal = ctx.pool().get(TrackingChannel.PRINCIPAL);
        BattleAcquisition priority = ctx.pool().get(TrackingChannel.PRIORITY);
        if (principal == null) {
            if (priority != null) {
                swap(ctx, TrackingChannel.PRIORITY, TrackingChannel.PRINCIPAL);
                if (pinnedTarget(ctx.st(), ctx.shooter()) == null) {
                    choosePriority(ctx);   // la prioritaria queda libre: busca otro
                }
            } else {
                BattleStack best = bestByValue(ctx, TrackingChannel.PRINCIPAL);
                if (best != null) {
                    assign(ctx, TrackingChannel.PRINCIPAL, best);
                }
            }
            return;
        }
        if (priority == null || !ctx.trackable(priority.getTargetStack())
                || priority.getProgress() < principal.getProgress() - 1e-9) {
            if (priority != null && ctx.trackable(priority.getTargetStack()) && !ctx.trackable(principal.getTargetStack())
                    && priority.getProgress() > principal.getProgress()) {
                swap(ctx, TrackingChannel.PRIORITY, TrackingChannel.PRINCIPAL);   // la principal se ha perdido
            }
            return;
        }
        boolean pinned = priority.getTargetStack() == pinnedTarget(ctx.st(), ctx.shooter());
        if (pinned || !ctx.trackable(principal.getTargetStack())
                || TrackingFormulas.worthSwitching(value(ctx, principal.getTargetStack()),
                        value(ctx, priority.getTargetStack()), TrackingFormulas.PRINCIPAL_SWITCH_MARGIN)) {
            swap(ctx, TrackingChannel.PRIORITY, TrackingChannel.PRINCIPAL);
        }
    }

    /** 4. Pista de oportunidad: lo que se puede aprovechar ahora. */
    private static void chooseOpportunity(TrackContext ctx) {
        BattleAcquisition current = ctx.pool().get(TrackingChannel.OPPORTUNITY);
        BattleStack best = null;
        double bestScore = -1;
        int bestDistance = Integer.MAX_VALUE;
        for (BattleStack t : ctx.candidates()) {
            if (ctx.takenByOther(TrackingChannel.OPPORTUNITY, t)) {
                continue;
            }
            double score = opportunityScore(ctx, t);
            int d = Engagement.distance(ctx.st(), ctx.shooter(), t);
            if (score > bestScore + 1e-12 || (Math.abs(score - bestScore) <= 1e-12 && d < bestDistance)) {
                best = t;
                bestScore = score;
                bestDistance = d;
            }
        }
        if (best == null || (current != null && current.getTargetStack() == best)) {
            return;
        }
        if (current == null || !ctx.trackable(current.getTargetStack())
                || TrackingFormulas.worthSwitching(opportunityScore(ctx, current.getTargetStack()), bestScore,
                        TrackingFormulas.CHANNEL_SWITCH_MARGIN)) {
            assign(ctx, TrackingChannel.OPPORTUNITY, best);
        }
    }

    private static double opportunityScore(TrackContext ctx, BattleStack t) {
        return TrackingFormulas.opportunityScore(value(ctx, t),
                trackRate(ctx.stats(), ctx.links(), ctx.shooter(), t, true),
                CombatFormulas.distanceSteps(Engagement.distance(ctx.st(), ctx.shooter(), t)));
    }

    /** El que más vale para el grupo entre los que puede elegir y no sigue otra pista. Empate: el más cercano. */
    private static BattleStack bestByValue(TrackContext ctx, TrackingChannel ch) {
        BattleStack best = null;
        double bestValue = -1;
        int bestDistance = Integer.MAX_VALUE;
        for (BattleStack t : ctx.candidates()) {
            if (ctx.takenByOther(ch, t)) {
                continue;
            }
            double v = value(ctx, t);
            int d = Engagement.distance(ctx.st(), ctx.shooter(), t);
            if (v > bestValue + 1e-12 || (Math.abs(v - bestValue) <= 1e-12 && d < bestDistance)) {
                best = t;
                bestValue = v;
                bestDistance = d;
            }
        }
        return best;
    }

    /** Lo que vale un blanco para el grupo: el daño esperado de todas sus armas que le alcanzan (calculado una vez). */
    private static double value(TrackContext ctx, BattleStack t) {
        return ctx.values().computeIfAbsent(t.getId(), k -> {
            double total = 0;
            for (ShipClassWeapon slot : ctx.weapons()) {
                if (Engagement.trackable(ctx.st(), ctx.cat(), ctx.stats(), ctx.links(), ctx.shooter(), slot.getWeapon(), t)) {
                    total += HitModel.expectedDamage(ctx.st(), ctx.cat(), ctx.stats(), ctx.links(), ctx.shooter(), slot, t);
                }
            }
            return total;
        });
    }

    /**
     * Pone el blanco en esa pista. Si otra pista ya lo seguía, se cambian los papeles (ninguna pierde su barra); si no,
     * la pista suelta lo suyo y empieza de cero.
     */
    private static void assign(TrackContext ctx, TrackingChannel ch, BattleStack target) {
        BattleAcquisition current = ctx.pool().get(ch);
        if (current != null && current.getTargetStack() == target) {
            return;
        }
        TrackingChannel holder = ctx.pool().entrySet().stream().filter(e -> e.getValue().getTargetStack() == target)
                .map(Map.Entry::getKey).findFirst().orElse(null);
        if (holder != null) {
            swap(ctx, holder, ch);
            return;
        }
        if (current != null) {
            ctx.links().drop(current);
        }
        ctx.pool().put(ch, ctx.links().track(ctx.shooter(), BattleAcquisition.POOL_SLOT, target, ch));
    }

    /** Cambia los papeles de dos pistas (o mueve una a la otra si esta está vacía), con sus barras. */
    private static void swap(TrackContext ctx, TrackingChannel a, TrackingChannel b) {
        BattleAcquisition ra = ctx.pool().remove(a);
        BattleAcquisition rb = ctx.pool().remove(b);
        if (ra != null) {
            ra.setChannel(b);
            ctx.pool().put(b, ra);
        }
        if (rb != null) {
            rb.setChannel(a);
            ctx.pool().put(a, rb);
        }
    }

    /** Blanco prioritario del jugador si sigue vivo en el bando enemigo; si ya no existe, se borra. */
    private static BattleStack pinnedTarget(CombatState st, BattleStack shooter) {
        Long id = shooter.getPriorityTargetId();
        if (id == null) {
            return null;
        }
        BattleStack t = st.stacksOf(st.enemyOf(shooter.getSide())).stream()
                .filter(s -> s.getId().equals(id) && s.getShipCount() > 0).findFirst().orElse(null);
        if (t == null) {
            shooter.setPriorityTargetId(null);
        }
        return t;
    }

    /**
     * 6. Fijación propia de un misil o torpedo: elige su blanco entre las pistas listas para él (el objetivo del
     * bombardeo en misión o el del jugador, si está; si no, el de más daño esperado, y solo cambia si otro vale un 50 %
     * más: perdería la fijación) y la sube
     * según la pista de ese blanco.
     */
    private static void updateWeaponLock(CombatState st, CombatCatalog cat, StatResolver stats, CombatLinks links,
                                  BattleStack shooter, ShipClassWeapon slot) {
        Weapon w = slot.getWeapon();
        List<BattleStack> ready = new ArrayList<>();
        for (BattleStack t : st.stacksOf(st.enemyOf(shooter.getSide()))) {
            if (trackReady(st, cat, stats, links, shooter, w, t)) {
                ready.add(t);
            }
        }
        BattleAcquisition lock = null;
        for (BattleAcquisition a : links.rowsOf(shooter, slot.getSlot())) {
            if (lock == null && a.getChannel() == TrackingChannel.WEAPON && ready.contains(a.getTargetStack())) {
                lock = a;
            } else {
                links.drop(a);
            }
        }
        // La misión que lo pide (el bombardeo en misión) fija a su objetivo; si no, el blanco que eligió el jugador.
        BattleStack objective = MissionRegistry.of(shooter).locksOnObjective(shooter) ? missionTarget(st, shooter) : null;
        BattleStack pinned = objective != null && ready.contains(objective) ? objective : pinnedTarget(st, shooter);
        BattleStack best = ready.contains(pinned) ? pinned : null;
        if (best == null) {
            double bestScore = -1;
            for (BattleStack t : ready) {
                double score = HitModel.expectedDamage(st, cat, stats, links, shooter, slot, t);
                if (score > bestScore + 1e-12) {
                    best = t;
                    bestScore = score;
                }
            }
        }
        if (best == null) {
            return;
        }
        if (lock == null) {
            lock = links.track(shooter, slot.getSlot(), best, TrackingChannel.WEAPON);
        } else if (lock.getTargetStack() != best && (best == pinned || TrackingFormulas.worthSwitching(
                HitModel.expectedDamage(st, cat, stats, links, shooter, slot, lock.getTargetStack()),
                HitModel.expectedDamage(st, cat, stats, links, shooter, slot, best), TrackingFormulas.WEAPON_SWITCH_MARGIN))) {
            links.drop(lock);
            lock = links.track(shooter, slot.getSlot(), best, TrackingChannel.WEAPON);
        }
        BattleAcquisition track = links.acquisitionOrNull(shooter, BattleAcquisition.POOL_SLOT, lock.getTargetStack());
        lock.setProgress(TrackingFormulas.grown(lock.getProgress(),
                TrackingFormulas.weaponLockRate(track == null ? 0 : track.getProgress(), w.getLockTicks())));
    }

    /** El arma puede seguir al blanco y la pista del grupo sobre él llega a su umbral. */
    public static boolean trackReady(CombatState st, CombatCatalog cat, StatResolver stats, CombatLinks links,
                                      BattleStack shooter, Weapon w, BattleStack t) {
        if (!Engagement.trackable(st, cat, stats, links, shooter, w, t)) {
            return false;
        }
        BattleAcquisition track = links.acquisitionOrNull(shooter, BattleAcquisition.POOL_SLOT, t);
        return track != null && TrackingFormulas.ready(track.getProgress(), w.getLockThreshold());
    }

    /** Lo que sube en un tick la pista del grupo sobre el blanco (TrackingFormulas.trackRate). */
    public static double trackRate(StatResolver stats, CombatLinks links, BattleStack shooter, BattleStack t, boolean opportunity) {
        return TrackingFormulas.trackRate(
                stats.apply(ModifierStat.ACQUISITION, shooter, shooter.getShipClass().getTrackAcquisition()),
                stats.apply(ModifierStat.TRACKABILITY, t, 1.0), links.intel(shooter.getSide(), t), opportunity,
                shooter.getShipClass().getTrackOpportunityBonus());
    }
}
