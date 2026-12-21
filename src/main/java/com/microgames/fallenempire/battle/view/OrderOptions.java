package com.microgames.fallenempire.battle.view;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import com.microgames.fallenempire.battle.mechanics.signature.EmissionFormulas;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.missions.common.Retreat;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import com.microgames.fallenempire.battle.orders.OrderContext;
import com.microgames.fallenempire.battle.orders.OrderRejection;
import com.microgames.fallenempire.battle.orders.OrderValidator;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.rules.ZoneGeometry;
import com.microgames.fallenempire.battle.rules.ZoneNames;

/**
 * Menú de órdenes de un grupo propio: qué órdenes ve (y cuáles desactivadas, con el motivo), qué hará cada una, las
 * marchas que se pueden elegir y los objetivos de cada orden (grupos a reforzar, objetivos de bombardeo, zonas de
 * repliegue y destinos). La validez la decide OrderValidator; aquí solo se presenta.
 */
public final class OrderOptions {

    /** Nombre de la retirada para un bombardeo en curso: lo cancela y vuelve sin castigo (OrderExecutionService). */
    public static final String CANCEL_BOMBING_LABEL = "Cancelar bombardeo";

    /** Tipo de objetivo del bombardeo: un grupo enemigo con inteligencia suficiente (Bombing.validTarget). */
    public static final String STRIKE_TARGET_KIND = "STRIKE";

    /** Motivos por los que una orden no aparece en el menú: no la puede ejecutar ese grupo o desde esa zona. */
    private static final Set<OrderRejection> HIDDEN = EnumSet.of(OrderRejection.STACK_BUSY,
            OrderRejection.CLASS_NOT_ALLOWED, OrderRejection.ORIGIN_DEPTH, OrderRejection.INVALID_DESTINATION,
            OrderRejection.RETREAT_ZONE_INVALID, OrderRejection.NOT_SELECTABLE, OrderRejection.NOTHING_TO_CANCEL);

    private final OrderValidator validator;
    private final Function<OrderType, List<BattleView.Fact>> factsOf;

    /** factsOf da la ficha de cada orden (BattleViewService.orderFacts, que lee sus modificadores). */
    public OrderOptions(OrderValidator validator, Function<OrderType, List<BattleView.Fact>> factsOf) {
        this.validator = validator;
        this.factsOf = factsOf;
    }

    /** Grupos propios a los que este grupo podría sumarse con REINFORCE: misma clase y zona, en posición y sin órdenes. */
    public static List<BattleStack> reinforceCandidates(BattleStack stack, List<BattleStack> own, OrderContext ctx) {
        return own.stream()
                .filter(c -> !c.getId().equals(stack.getId()))
                .filter(c -> c.getShipClass().getId().equals(stack.getShipClass().getId()))
                .filter(c -> c.getZoneIndex() == stack.getZoneIndex())
                .filter(c -> c.getStatus() == StackStatus.IN_POSITION)
                .filter(c -> !ctx.reinforcingStackIds().contains(c.getId()))
                .filter(c -> !ctx.committedStackIds().contains(c.getId()))
                .toList();
    }

    /** Grupos enemigos que el bombardeo puede tomar como objetivo: vivos y con «Analizando» o más; por id. */
    public static List<BattleStack> strikeCandidates(BattleStack stack, List<BattleStack> enemies, OrderContext ctx) {
        return enemies.stream()
                .filter(e -> !e.getSide().getId().equals(stack.getSide().getId()))
                .filter(e -> Bombing.validTarget(e, ctx.enemyIntel().getOrDefault(e.getId(), 0.0)))
                .sorted(Comparator.comparing(BattleStack::getId))
                .toList();
    }

    /** Botón de un objetivo de bombardeo: "nombre · zona · nivel de inteligencia". */
    public static BattleView.TargetOption strikeTarget(BattleStack e, int turn, OrderContext ctx,
                                                        Function<Long, String> enemyName,
                                                        Map<Integer, String> zoneNames) {
        int zone = Movement.zoneAt(e, turn);
        IntelLevel level = IntelLevel.of(ctx.enemyIntel().getOrDefault(e.getId(), 0.0));
        return new BattleView.TargetOption(e.getId(), enemyName.apply(e.getId()) + " · "
                + ZoneNames.shortName(zoneNames.getOrDefault(zone, "Zona " + zone)) + ", " + level.label(), STRIKE_TARGET_KIND);
    }

    /** Sección del menú de la orden: la de su categoría (movimientos, misiones). */
    public static String groupLabel(OrderType t) {
        return t.getCategory() == null ? "Otras" : t.getCategory().getLabel();
    }

    /**
     * Menú de órdenes del grupo: solo las que esa clase puede ejecutar desde su zona. Las que no se pueden dar ahora
     * (enfriamiento, tope de grupos...) aparecen desactivadas con el motivo. Un grupo ocupado solo ve la retirada,
     * si su misión aún se puede cancelar; replegándose, en retirada o de vuelta, nada.
     */
    public List<BattleView.OrderOption> optionsFor(BattleStack stack, BattleOrder given, List<OrderType> types,
                                                    OrderContext ctx, List<BattleStack> candidates,
                                                    List<BattleStack> strikes, ZoneGeometry geometry, Map<Integer, String> zoneNames) {
        // Una orden dada para este turno aún no se ha ejecutado: se puede cambiar por cualquier otra (sale marcada).
        // Lo que está en ejecución (misión) solo se cancela con la retirada.
        boolean busy = stack.getStatus() != StackStatus.IN_POSITION;
        List<BattleView.OrderOption> result = new ArrayList<>();
        for (OrderType type : types) {
            boolean fallBack = type.getBehavior() == OrderBehavior.FALL_BACK;
            boolean withdraw = type.getBehavior() == OrderBehavior.WITHDRAW;
            // En misión solo cabe la retirada.
            if (busy && !withdraw) {
                continue;
            }
            boolean reinforce = type.getBehavior() == OrderBehavior.REINFORCE;
            boolean bombing = Bombing.is(type);
            String targetKind = reinforce ? "ALLY" : bombing ? STRIKE_TARGET_KIND : fallBack ? "ZONE"
                    : MissionLifecycle.hasDestinationChoice(type) ? destinationKind(type) : null;
            boolean hold = type.getBehavior() == OrderBehavior.HOLD;
            // las órdenes van con el grupo entero (para una parte, antes se divide)
            List<Integer> percents = List.of(BattleRules.WHOLE_GROUP_PERCENT);
            int percent = BattleRules.WHOLE_GROUP_PERCENT;
            List<BattleStack> pool = reinforce ? candidates : bombing ? strikes : List.of();
            BattleStack target = pool.isEmpty() ? null : pool.get(0);

            Optional<OrderRejection> rejection = validator.validate(stack, type, percent, target, ctx);
            if (rejection.isPresent() && (HIDDEN.contains(rejection.get()) || !reachable(stack, type))) {
                continue;
            }
            String hint = orderHint(stack, type, ctx.currentTurn(), geometry, zoneNames);
            String name = withdraw && Bombing.inMission(stack) ? CANCEL_BOMBING_LABEL : type.getName();
            List<String> scale = List.of();
            if (rejection.isEmpty()) {
                result.add(new BattleView.OrderOption(type.getId(), name, true, null, hint, targetKind,
                        percents, given != null ? type.getId().equals(given.getOrderType().getId()) : hold, scale,
                        factsOf.apply(type), groupLabel(type),
                        speedOptions(stack, type, geometry)));
                continue;
            }
            String reason = rejection.get().getMessage();
            if (rejection.get() == OrderRejection.ON_COOLDOWN) {
                int from = ctx.availableFromTurn(stack.getId(), type.getId());
                int left = from - ctx.currentTurn();
                reason = from == MissionLifecycle.COOLDOWN_AFTER_MISSION
                        ? "En enfriamiento: empieza a contar cuando el grupo termine de retirarse."
                        : "En enfriamiento: disponible en " + BattleRules.ut(left) + ".";
            } else if (reinforce && target == null) {
                reason = "No hay otro grupo de la misma clase en esta zona, en posición y sin órdenes.";
            } else if (bombing && target == null) {
                reason = "Ningún grupo enemigo con «" + Bombing.TARGET_MIN_LEVEL.label() + "» o más: no hay objetivo.";
            } else if (rejection.get() == OrderRejection.LOW_FUEL) {
                reason = "Combustible: necesita " + Math.round(bombing ? Bombing.MIN_FUEL : Reconnaissance.MIN_FUEL) + " % y le queda "
                        + Math.round(stack.getFuel()) + " %.";
            }
            result.add(new BattleView.OrderOption(type.getId(), name, false, reason, hint, targetKind,
                    percents, false, scale, factsOf.apply(type), groupLabel(type),
                    speedOptions(stack, type, geometry)));
        }
        return result;
    }

    /**
     * Marchas del viaje que se pueden elegir (órdenes con speedChoice, el avance), con los turnos que tardaría y su efecto
     * en la firma. Marcada, la de crucero (80 %).
     */
    private static List<BattleView.SpeedOption> speedOptions(BattleStack stack, OrderType type, ZoneGeometry geometry) {
        if (!type.isSpeedChoice()) {
            return List.of();
        }
        int destination = BattleRules.destinationZone(stack.getSide().getSideRole(), stack.getZoneIndex(),
                type.getZoneOffset());
        List<BattleView.SpeedOption> result = new ArrayList<>();
        for (int choice : Throttle.SPEED_CHOICES) {
            String travel = BattleRules.isValidZone(destination) && geometry != null
                    ? " · " + ViewText.turnsLabel(geometry.travelTurnsFrom(Movement.position(stack, geometry), destination,
                            Throttle.missionSpeed(stack, type, choice)))
                    : "";
            String label = choice == Throttle.AFTERBURNER_CHOICE
                    ? "Postquemadores" + travel + " (térmica ×" + ViewText.decimal(stack.getShipClass().getAfterburnerThermal()) + ")"
                    : Throttle.throttleName(choice) + " " + choice + " %" + travel + (choice == Throttle.CRUISE_THROTTLE ? ""
                            : " (térmica ×" + ViewText.decimal(EmissionFormulas.throttleFactor(choice, Throttle.CRUISE_THROTTLE)) + ")");
            result.add(new BattleView.SpeedOption(choice, label, choice == Throttle.CRUISE_THROTTLE));
        }
        return result;
    }

    /**
     * La orden tiene sentido desde la posición del grupo, al margen del enfriamiento: clase permitida, zona de origen
     * y destino dentro del campo (o, en el repliegue, alguna zona detrás).
     */
    private static boolean reachable(BattleStack stack, OrderType type) {
        if (!type.getAllowedClasses().isEmpty() && type.getAllowedClasses().stream()
                .noneMatch(c -> c.getId().equals(stack.getShipClass().getId()))) {
            return false;
        }
        if (type.getBehavior() == OrderBehavior.FALL_BACK) {
            return !Retreat.retreatZones(stack).isEmpty();
        }
        SideRole role = stack.getSide().getSideRole();
        int depth = BattleRules.depth(role, stack.getZoneIndex());
        if (depth < type.getMinOriginDepth() || depth > type.getMaxOriginDepth()) {
            return false;
        }
        return type.getZoneOffset() == 0
                || BattleRules.isValidZone(BattleRules.destinationZone(role, stack.getZoneIndex(), type.getZoneOffset()));
    }

    /** Qué hará la orden: destino y duración. */
    private static String orderHint(BattleStack stack, OrderType type, int turn, ZoneGeometry geometry,
                                    Map<Integer, String> zoneNames) {
        if (type.getBehavior() == OrderBehavior.HOLD) {
            return "Se queda en su zona y combate.";
        }
        if ("PATROL".equals(type.getCode())) {
            return "Misión de relleno, sin modificaciones: patrulla donde está durante " + type.getDurationTurns()
                    + " UT y combate con normalidad. Se cancela con la Retirada.";
        }
        if (type.getBehavior() == OrderBehavior.REINFORCE) {
            return "Se une a otro grupo de su clase en esta zona: suman naves, casco y escudo.";
        }
        if (type.getBehavior() == OrderBehavior.FALL_BACK) {
            return "Retrocede a la zona elegida a velocidad normal, combatiendo. No se puede cancelar.";
        }
        if (type.getBehavior() == OrderBehavior.WITHDRAW) {
            if (Bombing.inMission(stack)) {
                return "Cancela el bombardeo sin castigo: vuelve a su zona de origen y la misión no entra en enfriamiento.";
            }
            int zone = Retreat.defaultRetreatZone(stack);
            int travel = Retreat.retreatTurns(stack, zone, turn, geometry);
            return "Cancela la misión y vuelve a " + ZoneNames.shortName(zoneNames.getOrDefault(zone, "Zona " + zone))
                    + " (" + ViewText.turnsLabel(travel) + "), con los postquemadores (más rápido y más firma), sin disparar y con más evasión. No se puede cancelar.";
        }
        if (Bombing.is(type)) {
            return "Espera a tener el torpedo listo y vuela sin dejarse ver (marcha " + Bombing.MISSION_THROTTLE
                    + " %, sensores en pasivo, armas bloqueadas) a la zona anterior a la del objetivo. Allí lanza el"
                    + " torpedo al objetivo (o a otro blanco) y vuelve al " + Bombing.RETURN_THROTTLE + " % con"
                    + " postquemadores y maniobras, combatiendo. Si lo detectan, acelera y solo queda bloqueado el torpedo.";
        }
        if (Reconnaissance.is(type)) {
            return "Vuela sin dejarse ver a la zona objetivo (marcha " + type.getThrottle() + " %, sensores en pasivo,"
                    + " armas bloqueadas), escucha allí " + ViewText.turnsLabel(type.getDurationTurns()) + " y vuelve. Si el"
                    + " enemigo llega a «" + Reconnaissance.CANCEL_LEVEL.label() + "» sobre él, cancela y vuelve; si le"
                    + " disparan, responde esa UT y se retira.";
        }
        if (type.getZoneOffset() == 0) {
            return null;
        }
        if (MissionLifecycle.hasDestinationChoice(type)) {
            StringBuilder hint = new StringBuilder("Destino a elegir: de ").append(type.getZoneOffset())
                    .append(" a ").append(type.getMaxZoneOffset()).append(" zonas adelante");
            if (type.getDurationTurns() > 0) {
                hint.append(", ").append(ViewText.turnsLabel(type.getDurationTurns())).append(" allí");
            }
            hint.append(type.isAutoReturn() ? ", vuelve al origen." : ".");
            return hint.toString();
        }
        int destination = BattleRules.destinationZone(stack.getSide().getSideRole(), stack.getZoneIndex(),
                type.getZoneOffset());
        if (!BattleRules.isValidZone(destination)) {
            return null;
        }
        int travel = geometry.travelTurnsFrom(Movement.position(stack, geometry), destination, Throttle.missionSpeed(stack, type));
        StringBuilder hint = new StringBuilder("Destino: ")
                .append(ZoneNames.shortName(zoneNames.getOrDefault(destination, "Zona " + destination)))
                .append(" (").append(ViewText.turnsLabel(travel)).append(" de viaje");
        if (type.getDurationTurns() > 0) {
            hint.append(", ").append(ViewText.turnsLabel(type.getDurationTurns())).append(" allí");
        }
        hint.append(type.isAutoReturn() ? ", vuelve al origen)." : ").");
        return hint.toString();
    }

    /** Zonas a las que puede replegarse el grupo, con lo que tarda en llegar a cada una. */
    public static List<BattleView.TargetOption> retreatTargets(BattleStack stack, int turn, ZoneGeometry geometry,
                                                                Map<Integer, String> zoneNames) {
        List<BattleView.TargetOption> result = new ArrayList<>();
        for (int zone : Retreat.retreatZones(stack)) {
            int travel = Retreat.controlledRetreatTurns(stack, zone, geometry);
            String label = ZoneNames.shortName(zoneNames.getOrDefault(zone, "Zona " + zone)) + " · " + ViewText.turnsLabel(travel);
            result.add(new BattleView.TargetOption((long) zone, label, "ZONE"));
        }
        return result;
    }

    /** Tipo de objetivo de una orden con destino a elegir: uno por orden, porque cada una tiene sus zonas. */
    private static String destinationKind(OrderType type) {
        return "AHEAD-" + type.getId();
    }

    /** Destinos que puede elegir el grupo para la orden, con lo que tarda en llegar a cada uno. */
    public static List<BattleView.TargetOption> destinationTargets(BattleStack stack, OrderType type,
                                                                    OrderContext ctx, ZoneGeometry geometry,
                                                                    Map<Integer, String> zoneNames) {
        List<BattleView.TargetOption> result = new ArrayList<>();
        List<Integer> zones = OrderValidator.destinations(stack, type, ctx);   // el reconocimiento, hasta el 1.er contacto
        for (int zone : zones) {
            String name = ZoneNames.shortName(zoneNames.getOrDefault(zone, "Zona " + zone));
            String label;
            if (zone == stack.getZoneIndex()) {
                label = name + " · su zona, sin viaje";
            } else {
                int travel = geometry.travelTurnsFrom(Movement.position(stack, geometry), zone, Throttle.missionSpeed(stack, type));
                label = name + " · " + ViewText.turnsLabel(travel) + " de viaje";
            }
            result.add(new BattleView.TargetOption((long) zone, label, destinationKind(type), false));
        }
        return result;
    }
}
