package com.microgames.fallenempire.battle.maneuvers;

import com.microgames.fallenempire.battle.rules.ZoneGeometry;
import com.microgames.fallenempire.battle.missions.common.MissionOutcome;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import com.microgames.fallenempire.battle.missions.common.Retreat;
import com.microgames.fallenempire.battle.mechanics.propulsion.Afterburners;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import com.microgames.fallenempire.battle.orders.SplitMerge;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import static com.microgames.fallenempire.testsupport.GoldenFiles.num;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.MovementMode;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderSource;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.orders.OrderContext;
import com.microgames.fallenempire.battle.orders.OrderRejection;
import com.microgames.fallenempire.battle.orders.OrderResolver;
import com.microgames.fallenempire.battle.orders.OrderValidator;
import com.microgames.fallenempire.battle.orders.ResolvedOrder;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.testsupport.GoldenFiles;
import com.microgames.fallenempire.battle.mechanics.service.Resupply;

/**
 * Huella de maniobras y órdenes (reestructuración, paso 0.2), sin BD. Dos partes:
 *
 *  1. Validación y resolución: cada situación de un grupo (bando, zona, clase, en posición, visto, sin combustible,
 *     con enfriamiento, recibiendo refuerzo, en cada fase de misión, replegándose, cancelado) contra cada orden del
 *     menú (con sus variantes de marcha, zona, objetivo y porcentaje): lo que dicen OrderValidator y OrderResolver, y
 *     las zonas que se ofrecen (destinos, repliegue).
 *  2. Trayectorias: cada orden y misión se lanza como OrderExecutionService.applyOrders (lo puro: MissionLifecycle) y
 *     avanza tick a tick como BattleTurnService (burnFuel y advance), con los sucesos de las misiones (cancelación,
 *     fracaso, detección, postquemadores) en ticks fijos. Se vuelca el estado del grupo cada tick. Al final, dividir y
 *     unir grupos.
 *
 * Se compara con src/test/resources/golden/maneuvers.txt (GoldenFiles: uso y regeneración).
 */
class ManeuversGoldenTest {

    private static final int CURRENT_TURN = 10;
    private static final int COOLDOWN_UNTIL = 20;
    private static final int MAX_TRAJECTORY_TICKS = 90;
    private static final double EXPOSED = 50;
    private static final double LOW_FUEL = 10;
    private static final double KNOWN_TARGET_INTEL = 80;
    private static final double UNKNOWN_TARGET_INTEL = 30;

    @Test
    void maneuversAndOrdersLeaveTheSameFootprint() {
        GoldenFiles.check("maneuvers", new Footprint().run());
    }

    @Test
    void theFootprintIsDeterministic() {
        assertEquals(new Footprint().run(), new Footprint().run());
    }

    private static final class Footprint {

        private final ZoneGeometry geometry = ZoneGeometry.STANDARD;
        private final OrderValidator validator = new OrderValidator();
        private final OrderResolver resolver = new OrderResolver(validator);
        private final BattleSide attacker = side(1L, SideRole.ATTACKER);
        private final BattleSide defender = side(2L, SideRole.DEFENDER);

        private final ShipClass light = shipClass(1L, "LIGHT_FIGHTER", 150, 300, 3, true);
        private final ShipClass heavy = shipClass(2L, "HEAVY_FIGHTER", 120, 220, 5, true);
        private final ShipClass cruiser = shipClass(4L, "CRUISER", 60, 0, 0, false);

        private final OrderType hold = order(1L, "HOLD", OrderBehavior.HOLD, MovementMode.TRANSIT, 1, 0, 0, true);
        private final OrderType advance = order(2L, "ADVANCE", OrderBehavior.STANDARD, MovementMode.ADVANCE, 0, 0, 1,
                false);
        private final OrderType fallBack = order(3L, "FALL_BACK", OrderBehavior.FALL_BACK, MovementMode.TRANSIT, 1, 0,
                -1, false);
        private final OrderType withdraw = order(4L, "WITHDRAW", OrderBehavior.WITHDRAW, MovementMode.TRANSIT, 0, 0,
                -1, false);
        private final OrderType reinforce = order(5L, "REINFORCE", OrderBehavior.REINFORCE, MovementMode.TRANSIT, 1, 0,
                0, false);
        private final OrderType patrol = order(6L, "PATROL", OrderBehavior.STANDARD, MovementMode.ADVANCE, 12, 0, 0,
                false);
        private final OrderType resupply = order(7L, Resupply.RESUPPLY_ORDER_CODE, OrderBehavior.STANDARD,
                MovementMode.ADVANCE, 12, 0, 0, false);
        private final OrderType recon = order(8L, Reconnaissance.ORDER_CODE, OrderBehavior.RECONNAISSANCE,
                MovementMode.TRANSIT, Reconnaissance.STATION_TICKS, Reconnaissance.COOLDOWN_TICKS, 0, true);
        private final OrderType bombing = order(9L, Bombing.ORDER_CODE, OrderBehavior.BOMBING, MovementMode.TRANSIT,
                Bombing.STRIKE_TICKS, Bombing.COOLDOWN_TICKS, 0, true);
        private final List<OrderType> allOrders = List.of(hold, advance, fallBack, withdraw, reinforce, patrol,
                resupply, recon, bombing);

        private final StringBuilder out = new StringBuilder();

        Footprint() {
            advance.setSpeedChoice(true);
            recon.setMaxZoneOffset(BattleRules.LAST_ZONE);
            recon.setThrottle(Reconnaissance.MISSION_THROTTLE);
            recon.getAllowedClasses().add(light);
            bombing.setThrottle(Bombing.MISSION_THROTTLE);
            bombing.getAllowedClasses().add(heavy);
        }

        String run() {
            validation();
            trajectories();
            splitAndMerge();
            return out.toString();
        }

        // ---------- 1. Validación y resolución ----------

        private record Situation(String label, double exposure, boolean cooldown, boolean reinforced,
                                 Consumer<BattleStack> setUp) {
        }

        private record Variant(String label, OrderType type, int percent, String target, Integer zone,
                               Integer throttle) {
        }

        private List<Situation> situations() {
            return List.of(
                    new Situation("libre", 0, false, false, s -> { }),
                    new Situation("visto", EXPOSED, false, false, s -> { }),
                    new Situation("sin-combustible", 0, false, false, s -> s.setFuel(LOW_FUEL)),
                    new Situation("enfriamiento", 0, true, false, s -> { }),
                    new Situation("recibe-refuerzo", 0, false, true, s -> { }),
                    new Situation("pq-a-mano", 0, false, false, s -> s.setAfterburners(true)),
                    new Situation("reconocimiento-ida", 0, false, false, s -> launchAt(s, recon, 2, 5)),
                    new Situation("reconocimiento-destino", 0, false, false, s -> launchAt(s, recon, 0, 5)),
                    new Situation("reconocimiento-vuelta", 0, false, false, s -> {
                        launchAt(s, recon, 1, 1);
                        for (int t = 2; t < 200 && s.getMissionPhase() != MissionPhase.RETURNING; t++) {
                            MissionLifecycle.advance(s, t, geometry);
                        }
                    }),
                    new Situation("bombardeo-ida", 0, false, false, s -> launchAt(s, bombing, 2, 5)),
                    new Situation("replegandose", 0, false, false,
                            s -> Retreat.retreat(s, Retreat.defaultRetreatZone(s), 5, geometry)),
                    new Situation("cancelado", 0, false, false, s -> {
                        launchAt(s, recon, 2, 5);
                        MissionLifecycle.cancelToOrigin(s, 6, geometry);
                    }));
        }

        private List<Variant> variants() {
            return List.of(
                    new Variant("HOLD", hold, 100, null, null, null),
                    new Variant("ADVANCE", advance, 100, null, null, null),
                    new Variant("ADVANCE@50", advance, 100, null, null, 50),
                    new Variant("ADVANCE@PQ", advance, 100, null, null, Throttle.AFTERBURNER_CHOICE),
                    new Variant("ADVANCE%50", advance, 50, null, null, null),
                    new Variant("FALL_BACK", fallBack, 100, null, null, null),
                    new Variant("FALL_BACK>0", fallBack, 100, null, 0, null),
                    new Variant("FALL_BACK>8", fallBack, 100, null, 8, null),
                    new Variant("WITHDRAW", withdraw, 100, null, null, null),
                    new Variant("PATROL", patrol, 100, null, null, null),
                    new Variant("RESUPPLY", resupply, 100, null, null, null),
                    new Variant("REINFORCE>igual", reinforce, 100, "same", null, null),
                    new Variant("REINFORCE>otra", reinforce, 100, "other", null, null),
                    new Variant("RECON", recon, 100, null, null, null),
                    new Variant("RECON>5", recon, 100, null, 5, null),
                    new Variant("RECON>3", recon, 100, null, 3, null),
                    new Variant("BOMBING>visto", bombing, 100, "known", null, null),
                    new Variant("BOMBING>oculto", bombing, 100, "unknown", null, null));
        }

        private void validation() {
            out.append("== VALIDACION Y RESOLUCION (turno ").append(CURRENT_TURN).append(")\n");
            long stackId = 100;
            int caseIndex = 0;
            for (BattleSide side : List.of(attacker, defender)) {
                for (int zone : List.of(0, 4, 8)) {
                    for (ShipClass c : List.of(light, heavy, cruiser)) {
                        for (Situation sit : situations()) {
                            BattleStack s = stack(stackId++, side, c, zone, 10);
                            sit.setUp().accept(s);
                            validationCase(s, sit, caseIndex++);
                        }
                    }
                }
            }
        }

        private void validationCase(BattleStack s, Situation sit, int caseIndex) {
            BattleSide enemySide = s.getSide() == attacker ? defender : attacker;
            BattleStack same = stack(900L, s.getSide(), s.getShipClass(), s.getZoneIndex(), 4);
            BattleStack other = stack(901L, s.getSide(), s.getShipClass() == cruiser ? light : cruiser,
                    s.getZoneIndex(), 4);
            int enemyZone = s.getSide() == attacker ? 6 : 2;
            BattleStack known = stack(902L, enemySide, cruiser, enemyZone, 3);
            BattleStack unknown = stack(903L, enemySide, cruiser, enemyZone, 3);
            Map<String, BattleStack> targets = Map.of("same", same, "other", other, "known", known,
                    "unknown", unknown);

            Map<Long, Map<Long, Integer>> cooldowns = new HashMap<>();
            if (sit.cooldown()) {
                Map<Long, Integer> byOrder = new HashMap<>();
                allOrders.forEach(o -> byOrder.put(o.getId(), COOLDOWN_UNTIL));
                cooldowns.put(s.getId(), byOrder);
            }
            OrderContext ctx = new OrderContext(CURRENT_TURN, cooldowns, Set.of(), 5, hold,
                    List.of(hold, patrol, advance),
                    Map.of(known.getId(), KNOWN_TARGET_INTEL, unknown.getId(), UNKNOWN_TARGET_INTEL),
                    Set.of(), sit.reinforced() ? Set.of(s.getId()) : Set.of(),
                    Map.of(s.getId(), sit.exposure()), Set.of(enemyZone, enemyZone + (s.getSide() == attacker ? 1 : -1)));

            out.append(s.getSide().getSideRole().name().charAt(0)).append(" z").append(s.getZoneIndex()).append(' ')
                    .append(s.getShipClass().getCode()).append(' ').append(sit.label()).append(" :: ")
                    .append(state(s, CURRENT_TURN))
                    .append(" | destinosRecon=").append(OrderValidator.destinations(s, recon, ctx))
                    .append(" destinosAvance=").append(MissionLifecycle.missionDestinations(s, advance))
                    .append(" repliegue=").append(Retreat.retreatZones(s))
                    .append(" repliegueDefecto=").append(Retreat.defaultRetreatZone(s))
                    .append('\n');

            int variantIndex = 0;
            for (Variant v : variants()) {
                BattleStack target = v.target() == null ? null : targets.get(v.target());
                Optional<OrderRejection> rejection = validator.validate(s, v.type(), v.percent(), target, v.zone(),
                        ctx);
                ResolvedOrder r = resolver.resolve(s, request(s, v, target), ctx,
                        new Random(caseIndex * 100L + variantIndex++));
                out.append("    ").append(v.label()).append(" -> val=")
                        .append(rejection.map(Enum::name).orElse("OK")).append(" res=").append(resolved(r))
                        .append('\n');
            }
            // Sin orden pedida: la predeterminada (patrulla) o, sin ella, el azar entre las válidas.
            out.append("    (sin orden) -> res=")
                    .append(resolved(resolver.resolve(s, null, ctx, new Random(caseIndex * 100L + 98)))).append('\n');
            s.setDefaultOrder(patrol);
            out.append("    (predeterminada PATROL) -> res=")
                    .append(resolved(resolver.resolve(s, null, ctx, new Random(caseIndex * 100L + 99)))).append('\n');
            s.setDefaultOrder(null);
        }

        private static BattleOrder request(BattleStack s, Variant v, BattleStack target) {
            BattleOrder o = new BattleOrder();
            o.setStack(s);
            o.setOrderType(v.type());
            o.setCommitmentPercent(v.percent());
            o.setTargetStack(target);
            o.setTargetZone(v.zone());
            o.setThrottle(v.throttle());
            o.setOrderSource(OrderSource.PLAYER);
            return o;
        }

        private static String resolved(ResolvedOrder r) {
            return (r.continuesMission() ? "CONTINUA" : r.orderType().getCode()) + ' ' + r.source()
                    + " rej=" + (r.rejected() == null ? "-" : r.rejected().name())
                    + " pct=" + r.percent()
                    + " zona=" + (r.targetZone() == null ? "-" : r.targetZone())
                    + " marcha=" + (r.throttle() == null ? "-" : r.throttle())
                    + " obj=" + (r.targetStack() == null ? "-" : r.targetStack().getId());
        }

        /** Lanza la misión desde la zona del grupo hacia 'offset' zonas hacia el enemigo (si cabe), en el turno dado. */
        private void launchAt(BattleStack s, OrderType type, int offset, int turn) {
            int destination = BattleRules.destinationZone(s.getSide().getSideRole(), s.getZoneIndex(), offset);
            if (!BattleRules.isValidZone(destination)) {
                destination = s.getZoneIndex();
            }
            launch(s, type, destination, null, turn);
        }

        // ---------- 2. Trayectorias ----------

        /** Un suceso de la misión: se aplica una vez, en el primer tick en que se cumple la condición. */
        private record Event(String label, Predicate<Tick> when, Consumer<Tick> action) {
        }

        private record Tick(BattleStack stack, int turn) {
        }

        private void trajectories() {
            out.append("== TRAYECTORIAS\n");
            trajectory("avance A z2 caza ligero, marcha de la orden", stack(1L, attacker, light, 2, 6),
                    t -> order(t, advance, null, null, null), List.of());
            trajectory("avance A z2 caza ligero, marcha 50", stack(2L, attacker, light, 2, 6),
                    t -> order(t, advance, null, 50, null), List.of());
            trajectory("avance A z2 caza ligero, postquemadores", stack(3L, attacker, light, 2, 6),
                    t -> order(t, advance, null, Throttle.AFTERBURNER_CHOICE, null), List.of());
            trajectory("avance D z6 crucero, marcha 100", stack(4L, defender, cruiser, 6, 3),
                    t -> order(t, advance, null, 100, null), List.of());
            trajectory("repliegue A z4 crucero, zona por defecto", stack(5L, attacker, cruiser, 4, 3),
                    t -> order(t, fallBack, null, null, null), List.of());
            trajectory("repliegue A z4 caza pesado a z1", stack(6L, attacker, heavy, 4, 6),
                    t -> order(t, fallBack, 1, null, null), List.of());
            trajectory("repliegue D z5 caza ligero a z8, maniobras de emergencia", stack(7L, defender, light, 5, 6),
                    t -> {
                        t.stack().setEmergencyManeuvers(true);
                        order(t, fallBack, 8, null, null);
                    }, List.of());
            trajectory("patrulla A z3 crucero", stack(8L, attacker, cruiser, 3, 3),
                    t -> order(t, patrol, null, null, null), List.of());
            trajectory("reabastecimiento A z1 crucero", stack(9L, attacker, cruiser, 1, 3),
                    t -> order(t, resupply, null, null, null), List.of());
            trajectory("reconocimiento A z2 a z6, completo", stack(10L, attacker, light, 2, 2),
                    t -> order(t, recon, 6, null, null), List.of());
            trajectory("reconocimiento A z2 a z6, cancelado en la ida (t4)", stack(11L, attacker, light, 2, 2),
                    t -> order(t, recon, 6, null, null),
                    List.of(new Event("cancelado", t -> t.turn() == 4,
                            t -> MissionLifecycle.cancelToOrigin(t.stack(), t.turn(), geometry))));
            trajectory("reconocimiento A z2 a z6, atacado en destino", stack(12L, attacker, light, 2, 2),
                    t -> order(t, recon, 6, null, null),
                    List.of(new Event("fracasa", t -> t.stack().getMissionPhase() == MissionPhase.ON_STATION,
                            t -> Retreat.cancelMission(t.stack(), t.turn(), geometry))));
            trajectory("reconocimiento D z6 a z3, detectado en la vuelta", stack(13L, defender, light, 6, 2),
                    t -> order(t, recon, 3, null, null),
                    List.of(new Event("postquemadores", t -> t.stack().getMissionPhase() == MissionPhase.RETURNING,
                            t -> Afterburners.igniteAfterburners(t.stack(), t.turn(), geometry))));
            BattleStack bombTarget = stack(50L, defender, cruiser, 7, 3);
            trajectory("bombardeo A z1 contra z7, detectado en t3 y PQ a mano en t5", stack(14L, attacker, heavy, 1, 4),
                    t -> order(t, bombing, null, null, bombTarget),
                    List.of(new Event("detectado", t -> t.turn() == 3,
                                    t -> Bombing.onDetected(t.stack(), t.turn(), geometry)),
                            new Event("PQ a mano", t -> t.turn() == 5,
                                    t -> Afterburners.setAfterburners(t.stack(), true, t.turn(), geometry))));
            trajectory("bombardeo A z1 contra z7, retirada en la ida (t2)", stack(15L, attacker, heavy, 1, 4),
                    t -> order(t, bombing, null, null, bombTarget),
                    List.of(new Event("retirada", t -> t.turn() == 2,
                            t -> order(t, withdraw, null, null, null))));
            trajectory("avance A z1 crucero, retirada en la ida (t2)", stack(16L, attacker, cruiser, 1, 3),
                    t -> order(t, advance, null, 50, null),
                    List.of(new Event("retirada", t -> t.turn() == 2,
                            t -> order(t, withdraw, null, null, null))));
            trajectory("PQ a mano en posición y avance en t3 hasta agotar el combustible",
                    stack(17L, attacker, light, 1, 6),
                    t -> Afterburners.setAfterburners(t.stack(), true, t.turn(), geometry),
                    List.of(new Event("avance", t -> t.turn() == 3, t -> order(t, advance, null, null, null)),
                            new Event("avance", t -> t.turn() == 20, t -> order(t, advance, null, null, null))));
        }

        /**
         * Tick a tick como BattleTurnService: órdenes y sucesos al empezar el tick, y tras el combate burnFuel y advance
         * (con el regreso de las misiones en manos del jugador: startReturn).
         */
        private void trajectory(String title, BattleStack s, Consumer<Tick> firstOrder, List<Event> events) {
            out.append("-- ").append(title).append('\n');
            out.append("   inicio: ").append(state(s, 1))
                    .append(" | repliegueControlado=")
                    .append(Retreat.controlledRetreatTurns(s, Retreat.defaultRetreatZone(s), geometry))
                    .append('\n');
            List<Event> pending = new ArrayList<>(events);
            Set<Event> fired = new HashSet<>();
            for (int turn = 1; turn <= MAX_TRAJECTORY_TICKS; turn++) {
                Tick tick = new Tick(s, turn);
                StringBuilder happened = new StringBuilder();
                if (turn == 1) {
                    firstOrder.accept(tick);
                    happened.append(" [orden]");
                }
                for (Event e : pending) {
                    if (!fired.contains(e) && e.when().test(tick)) {
                        e.action().accept(tick);
                        fired.add(e);
                        happened.append(" [").append(e.label()).append(']');
                    }
                }
                Afterburners.burnFuel(s, turn, geometry);
                String outcome = "-";
                if (s.getMissionPhase() != MissionPhase.NONE) {
                    MissionOutcome o = MissionLifecycle.advance(s, turn + 1, geometry);
                    outcome = o.kind().name();
                    if (o.kind() == MissionOutcome.Kind.RETURN_STARTED) {
                        if (Reconnaissance.is(s.getMissionOrder())) {
                            Reconnaissance.startReturn(s);
                        } else if (Bombing.is(s.getMissionOrder())) {
                            Bombing.startReturn(s);
                        }
                    }
                }
                out.append("   t").append(turn).append(happened).append(" -> ").append(outcome).append(" :: ")
                        .append(state(s, turn + 1)).append('\n');
                boolean quiet = s.getMissionPhase() == MissionPhase.NONE && !Movement.traveling(s)
                        && fired.size() == pending.size() && turn > 1 && !s.isAfterburners();
                if (quiet) {
                    break;
                }
            }
        }

        /** Como OrderExecutionService.applyOrders, lo puro (sin divisiones, enfriamientos ni modificadores). */
        private void order(Tick t, OrderType type, Integer zone, Integer throttle, BattleStack target) {
            BattleStack s = t.stack();
            int turn = t.turn();
            switch (type.getBehavior()) {
                case WITHDRAW -> {
                    if (!MissionLifecycle.canCancelMission(s)) {
                        return;
                    }
                    if (Bombing.is(s.getMissionOrder())) {
                        MissionLifecycle.cancelToOrigin(s, turn, geometry);
                    } else {
                        Retreat.cancelMission(s, Retreat.defaultRetreatZone(s), turn, geometry);
                    }
                }
                case FALL_BACK -> Retreat.retreat(s, zone != null ? zone : Retreat.defaultRetreatZone(s),
                        turn, geometry);
                case BOMBING -> {
                    s.setMissionTargetId(target.getId());
                    launch(s, type, Bombing.destination(s, Movement.zoneAt(target, turn)), null, turn);
                }
                default -> launch(s, type, MissionLifecycle.missionDestination(s, type, zone),
                        Throttle.chosenThrottle(type, throttle), turn);
            }
        }

        /** Como OrderExecutionService.launch, sin los modificadores de la orden. */
        private void launch(BattleStack s, OrderType type, int destination, Integer throttle, int turn) {
            if (MissionLifecycle.locksControlsOnLaunch(type)) {
                s.setAfterburners(false);
                s.setEmergencyManeuvers(false);
            }
            int travel = destination == s.getZoneIndex()
                    && Movement.position(s, geometry) == geometry.center(destination)
                    ? 0
                    : geometry.travelTurnsFrom(Movement.position(s, geometry), destination,
                            Throttle.missionSpeed(s, type, throttle));
            MissionLifecycle.startMission(s, type, destination, travel, turn);
            s.setMissionThrottle(throttle);
        }

        // ---------- 3. Dividir y unir ----------

        private void splitAndMerge() {
            out.append("== DIVIDIR Y UNIR\n");
            BattleStack parent = stack(60L, attacker, light, 3, 10);
            parent.setHullPool(parent.getHullPool() * 0.8);
            parent.setShieldPool(parent.getShieldPool() * 0.5);
            parent.setFuel(70);
            parent.setSlot1Ammo(150);
            parent.setSlot1Magazine(0.5);
            BattleStack child = SplitMerge.split(parent, 4);
            ReflectionTestUtils.setField(child, "id", 61L);
            out.append("   padre: ").append(state(parent, 1)).append('\n');
            out.append("   hijo:  ").append(state(child, 1)).append('\n');
            child.setFuel(20);
            child.setSlot1Ammo(10);
            child.setHullPool(child.getHullPool() * 0.5);
            SplitMerge.merge(parent, child);
            out.append("   unido: ").append(state(parent, 1)).append('\n');
        }

        // ---------- Volcado y construcción ----------

        private String state(BattleStack s, int turn) {
            StringBuilder b = new StringBuilder();
            b.append("n=").append(s.getShipCount())
                    .append(" hull=").append(num(s.getHullPool()))
                    .append(" sh=").append(num(s.getShieldPool()))
                    .append(" z=").append(s.getZoneIndex())
                    .append(" pos=").append(Movement.position(s, geometry))
                    .append(" zonaEn=").append(Movement.zoneAt(s, turn))
                    .append(" posEn=").append(Movement.positionAt(s, turn, geometry))
                    .append(" st=").append(s.getStatus())
                    .append(" mision=").append(s.getMissionOrder() == null ? "-" : s.getMissionOrder().getCode())
                    .append(" ph=").append(s.getMissionPhase())
                    .append(" orig=").append(s.getOriginZone())
                    .append(" dest=").append(s.getDestinationZone())
                    .append(" viaje=").append(s.getMissionTravelTurns())
                    .append(" llega=").append(s.getArrivesAtTurn())
                    .append(" vuelve=").append(s.getReturnAtTurn())
                    .append(" rumbo=").append(Movement.heading(s))
                    .append(" marcha=").append(Throttle.throttle(s))
                    .append("(").append(s.getMissionThrottle()).append(")")
                    .append(" vel=").append(Throttle.speed(s))
                    .append(" velActual=").append(num(Throttle.currentSpeed(s)))
                    .append(" fuel=").append(num(s.getFuel()))
                    .append(" pq=").append(s.isAfterburners()).append('/').append(Afterburners.afterburnersOn(s))
                    .append(" pqDesde=").append(s.getAfterburnerFromTurn())
                    .append(" me=").append(Afterburners.emergencyManeuversWanted(s))
                    .append(" cancelable=").append(MissionLifecycle.canCancelMission(s))
                    .append(" emergencia=").append(Retreat.inEmergencyWithdrawal(s))
                    .append(" cancelada=").append(MissionLifecycle.cancelled(s))
                    .append(" detectado=").append(s.getMissionDetectedAtTurn())
                    .append(" objetivo=").append(s.getMissionTargetId());
            for (int slot = 1; slot <= BattleStack.SLOTS; slot++) {
                b.append(" w").append(slot).append('=').append(num(s.magazine(slot))).append('/')
                        .append(num(s.ammo(slot)));
            }
            return b.toString();
        }

        private static BattleSide side(long id, SideRole role) {
            BattleSide s = new BattleSide();
            ReflectionTestUtils.setField(s, "id", id);
            s.setSideRole(role);
            return s;
        }

        private static ShipClass shipClass(long id, String code, int speed, int afterburnerSpeed, double tankCost,
                                           boolean emergencyManeuvers) {
            ShipClass c = new ShipClass();
            ReflectionTestUtils.setField(c, "id", id);
            c.setCode(code);
            c.setName(code);
            c.setHull(100);
            c.setShield(50);
            c.setSpeed(speed);
            c.setAfterburnerSpeed(afterburnerSpeed);
            c.setFuelTankCost(tankCost);
            c.setEmergencyManeuvers(emergencyManeuvers);
            return c;
        }

        private static BattleStack stack(long id, BattleSide side, ShipClass c, int zone, int ships) {
            BattleStack s = new BattleStack();
            ReflectionTestUtils.setField(s, "id", id);
            s.setSide(side);
            s.setShipClass(c);
            s.setZoneIndex(zone);
            s.setShipCount(ships);
            s.setHullPool((double) ships * c.getHull());
            s.setShieldPool((double) ships * c.getShield());
            return s;
        }

        private static OrderType order(long id, String code, OrderBehavior behavior, MovementMode mode, int duration,
                                       int cooldown, int zoneOffset, boolean autoReturn) {
            OrderType o = new OrderType();
            ReflectionTestUtils.setField(o, "id", id);
            o.setCode(code);
            o.setName(code);
            o.setBehavior(behavior);
            o.setMovementMode(mode);
            o.setDurationTurns(duration);
            o.setCooldownTurns(cooldown);
            o.setZoneOffset(zoneOffset);
            o.setAutoReturn(autoReturn);
            return o;
        }
    }
}
