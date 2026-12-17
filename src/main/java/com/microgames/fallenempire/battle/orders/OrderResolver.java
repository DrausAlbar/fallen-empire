package com.microgames.fallenempire.battle.orders;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.OrderSource;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Decide la orden efectiva de un grupo. Nunca lanza excepciones por una orden inválida: degrada.
 *
 * Cadena: orden pedida -> orden predeterminada del grupo -> azar entre las VÁLIDAS del pool -> HOLD.
 * Un grupo en misión o en tránsito no recibe orden nueva (salvo el repliegue): sigue con su misión.
 */
@Component
public class OrderResolver {

    private final OrderValidator validator;

    public OrderResolver(OrderValidator validator) {
        this.validator = validator;
    }

    /**
     * @param requested orden que el jugador dejó para este turno (null si no dejó ninguna)
     * @param rng       generador sembrado por batalla y turno, para que el resultado sea reproducible
     */
    public ResolvedOrder resolve(BattleStack stack, BattleOrder requested, OrderContext ctx, RandomGenerator rng) {
        OrderRejection requestedRejection = null;

        if (requested != null) {
            Optional<OrderRejection> rejection = validator.validate(stack, requested.getOrderType(),
                    requested.getCommitmentPercent(), requested.getTargetStack(), requested.getTargetZone(), ctx);
            if (rejection.isEmpty()) {
                return new ResolvedOrder(requested.getOrderType(), requested.getCommitmentPercent(),
                        requested.getTargetStack(), requested.getOrderSource(), null, requested.getTargetZone(),
                        StackManeuvers.chosenThrottle(requested.getOrderType(), requested.getThrottle()));
            }
            requestedRejection = rejection.get();
        }

        // En misión o en tránsito (o retirándose): no se busca sustituta, continúa lo que hacía.
        if (stack.getStatus() != StackStatus.IN_POSITION) {
            return ResolvedOrder.continueMission(requestedRejection);
        }

        boolean degraded = requested != null;

        OrderType defaultOrder = stack.getDefaultOrder();
        if (defaultOrder != null) {
            int percent = BattleRules.largestOptionAtMost(defaultOrder.getCommitmentPercent());
            if (validator.validate(stack, defaultOrder, percent, null, ctx).isEmpty()) {
                return new ResolvedOrder(defaultOrder, percent, null,
                        degraded ? OrderSource.FALLBACK : OrderSource.DEFAULT, requestedRejection);
            }
            degraded = true;
        }

        // Se filtra ANTES de sortear: nunca se sortea y se comprueba después.
        List<OrderType> valid = new ArrayList<>();
        for (OrderType candidate : ctx.randomPool()) {
            int percent = BattleRules.largestOptionAtMost(candidate.getCommitmentPercent());
            if (validator.validate(stack, candidate, percent, null, ctx).isEmpty()) {
                valid.add(candidate);
            }
        }
        if (!valid.isEmpty()) {
            OrderType chosen = valid.get(rng.nextInt(valid.size()));
            return new ResolvedOrder(chosen, BattleRules.largestOptionAtMost(chosen.getCommitmentPercent()), null,
                    degraded ? OrderSource.FALLBACK : OrderSource.RANDOM, requestedRejection);
        }

        return new ResolvedOrder(ctx.hold(), 100, null,
                degraded ? OrderSource.FALLBACK : OrderSource.DEFAULT, requestedRejection);
    }
}
