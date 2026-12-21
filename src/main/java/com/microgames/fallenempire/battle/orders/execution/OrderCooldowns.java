package com.microgames.fallenempire.battle.orders.execution;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.entities.BattleCooldown;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.missions.common.Retreat;
import com.microgames.fallenempire.battle.repository.BattleCooldownRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;

/**
 * Enfriamientos de las órdenes de un grupo (fe_battle_cooldown): el que empieza al terminar una misión, el pendiente
 * de una misión cancelada o fracasada, el castigo de la retirada de emergencia (Retreat.WITHDRAW_ORDER_PENALTY_TURNS)
 * y su herencia al dividir y al unir grupos.
 */
@Component
public class OrderCooldowns {

    private final BattleCooldownRepository cooldowns;
    private final OrderTypeRepository orderTypes;

    public OrderCooldowns(BattleCooldownRepository cooldowns, OrderTypeRepository orderTypes) {
        this.cooldowns = cooldowns;
        this.orderTypes = orderTypes;
    }

    /** El cooldown empieza al terminar la misión: el grupo vuelve a poder usarla en nextTurn + cooldownTurns. */
    public void start(BattleStack stack, OrderType order, int nextTurn) {
        if (order == null || order.getCooldownTurns() <= 0) {
            return;   // misión cancelada (order == null) o orden sin cooldown
        }
        BattleCooldown cd = cooldownFor(stack, order);
        cd.setAvailableFromTurn(nextTurn + order.getCooldownTurns());
        cooldowns.save(cd);
    }

    /**
     * Misión u orden cancelada (retirada o fracaso): su enfriamiento queda pendiente hasta que el grupo termine de
     * retirarse (withdrawPenalty lo empieza entonces). Hasta ese momento la orden no se puede volver a dar.
     */
    public void pending(BattleStack stack, OrderType order) {
        if (order == null || order.getCooldownTurns() <= 0) {
            return;
        }
        BattleCooldown cd = cooldownFor(stack, order);
        cd.setAvailableFromTurn(MissionLifecycle.COOLDOWN_AFTER_MISSION);
        cooldowns.save(cd);
    }

    /** La retirada terminó en el sitio (ya estaba en la zona de retirada): la penalización cuenta desde el turno siguiente. */
    public void withdrawPenaltyIfStopped(BattleStack stack, int currentTurn) {
        if (stack.getMissionPhase() == null || stack.getMissionPhase() == MissionPhase.NONE) {
            withdrawPenalty(stack, currentTurn + 1);
        }
    }

    /**
     * Retirada de emergencia terminada: todas las órdenes del grupo, salvo mantener posición y el repliegue, suman
     * WITHDRAW_ORDER_PENALTY_TURNS de enfriamiento, encima del que ya tuvieran (desde nextTurn, el primer turno libre).
     */
    public void withdrawPenalty(BattleStack stack, int nextTurn) {
        Map<Long, BattleCooldown> existing = new HashMap<>();
        for (BattleCooldown c : cooldowns.findByStackId(stack.getId())) {
            // La orden cancelada empieza ahora su enfriamiento (y luego suma la penalización, como las demás).
            if (c.getAvailableFromTurn() == MissionLifecycle.COOLDOWN_AFTER_MISSION) {
                c.setAvailableFromTurn(nextTurn + c.getOrderType().getCooldownTurns());
                cooldowns.save(c);
            }
            existing.put(c.getOrderType().getId(), c);
        }
        for (OrderType type : orderTypes.findAll()) {
            OrderBehavior b = type.getBehavior();
            if (b == OrderBehavior.HOLD || b == OrderBehavior.FALL_BACK || b == OrderBehavior.WITHDRAW) {
                continue;
            }
            BattleCooldown cd = existing.get(type.getId());
            if (cd == null) {
                cd = new BattleCooldown();
                cd.setStack(stack);
                cd.setOrderType(type);
                cd.setAvailableFromTurn(nextTurn);
            }
            cd.setAvailableFromTurn(Math.max(cd.getAvailableFromTurn(), nextTurn)
                    + Retreat.WITHDRAW_ORDER_PENALTY_TURNS);
            cooldowns.save(cd);
        }
    }

    /** El hijo hereda los cooldowns del padre: dividir no sirve para esquivarlos. */
    public void copy(BattleStack parent, BattleStack child) {
        for (BattleCooldown c : cooldowns.findByStackId(parent.getId())) {
            BattleCooldown copy = new BattleCooldown();
            copy.setStack(child);
            copy.setOrderType(c.getOrderType());
            copy.setAvailableFromTurn(c.getAvailableFromTurn());
            cooldowns.save(copy);
        }
    }

    /** Al unir, el receptor conserva el MAYOR cooldown de cada orden. Los del aportante se eliminan. */
    public void merge(BattleStack contributor, BattleStack receptor) {
        List<BattleCooldown> from = cooldowns.findByStackId(contributor.getId());
        Map<Long, BattleCooldown> receptorByOrder = new HashMap<>();
        for (BattleCooldown c : cooldowns.findByStackId(receptor.getId())) {
            receptorByOrder.put(c.getOrderType().getId(), c);
        }
        for (BattleCooldown c : from) {
            BattleCooldown existing = receptorByOrder.get(c.getOrderType().getId());
            if (existing != null) {
                existing.setAvailableFromTurn(Math.max(existing.getAvailableFromTurn(), c.getAvailableFromTurn()));
                cooldowns.save(existing);
            } else {
                BattleCooldown copy = new BattleCooldown();
                copy.setStack(receptor);
                copy.setOrderType(c.getOrderType());
                copy.setAvailableFromTurn(c.getAvailableFromTurn());
                cooldowns.save(copy);
            }
        }
        cooldowns.deleteAll(from);
    }

    /** El enfriamiento del grupo para la orden, o uno nuevo (sin guardar) si aún no tiene. */
    private BattleCooldown cooldownFor(BattleStack stack, OrderType order) {
        return cooldowns.findByStackId(stack.getId()).stream()
                .filter(c -> c.getOrderType().getId().equals(order.getId()))
                .findFirst()
                .orElseGet(() -> {
                    BattleCooldown created = new BattleCooldown();
                    created.setStack(stack);
                    created.setOrderType(order);
                    return created;
                });
    }
}
