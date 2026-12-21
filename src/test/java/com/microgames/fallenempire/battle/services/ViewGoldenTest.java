package com.microgames.fallenempire.battle.services;

import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.combat.GoldenBattle;
import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.MovementMode;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderCategory;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.mechanics.service.Resupply;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import com.microgames.fallenempire.battle.orders.OrderValidator;
import com.microgames.fallenempire.battle.repository.BattleAcquisitionRepository;
import com.microgames.fallenempire.battle.repository.BattleActiveModifierRepository;
import com.microgames.fallenempire.battle.repository.BattleContactRepository;
import com.microgames.fallenempire.battle.repository.BattleCooldownRepository;
import com.microgames.fallenempire.battle.repository.BattleGhostRepository;
import com.microgames.fallenempire.battle.repository.BattleOrderRepository;
import com.microgames.fallenempire.battle.repository.BattleRepository;
import com.microgames.fallenempire.battle.repository.BattleSideRepository;
import com.microgames.fallenempire.battle.repository.BattleStackRepository;
import com.microgames.fallenempire.battle.repository.BattleTurnLogRepository;
import com.microgames.fallenempire.battle.repository.BattleVisibilityRepository;
import com.microgames.fallenempire.battle.repository.BattleZoneRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.StrategyTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.StrategyTypeRepository;
import com.microgames.fallenempire.battle.repository.TacticRepository;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.player.PlayerStatsRepository;
import com.microgames.fallenempire.player.PlayerStatsService;
import com.microgames.fallenempire.player.PlayerTag;
import com.microgames.fallenempire.player.PlayerTagService;
import com.microgames.fallenempire.testsupport.FakeRepository;
import com.microgames.fallenempire.testsupport.GoldenFiles;

/**
 * Huella de la vista de batalla (reestructuración, paso 7.0): la batalla de GoldenBattle vista en varios ticks por el
 * atacante, el defensor y un espectador, con BattleViewService y los servicios reales que usa (órdenes, tácticas,
 * estrategias, tarjeta del grupo) sobre repositorios en memoria (FakeRepository). Solo se sustituyen el plazo de
 * órdenes (depende de la hora) y las fichas de los jugadores (leen tablas de la web).
 *
 * Mientras dure la reestructuración la huella no se regenera: si cambia, algo se ha roto. Regenerar (solo tras un
 * cambio de comportamiento a propósito): ./mvnw test -Dtest=ViewGoldenTest -Dgolden.update=true
 */
class ViewGoldenTest {

    private static final long GAME_ID = 7L;
    private static final long ATTACKER_USER = 101L;
    private static final long DEFENDER_USER = 202L;
    private static final long STAFF_USER = 999L;
    /** Ticks en los que se toma la vista (tras resolverlos: la vista es la del tick siguiente). */
    private static final Set<Integer> VIEW_TICKS = Set.of(1, 30);

    @Test
    void laVistaDeLaBatallaNoCambia() {
        StringBuilder out = new StringBuilder();
        new GoldenBattle().run(t -> {
            if (VIEW_TICKS.contains(t.turn()) || t.report().finished()) {
                new Views(t).dump(out);
            }
        });
        GoldenFiles.check("view", out.toString());
    }

    /** La batalla de un tick montada sobre repositorios en memoria. */
    private static final class Views {

        private final GoldenBattle.Tick tick;
        private final Game game = new Game();
        private final Battle battle = new Battle();
        private final List<BattleSide> sides;
        private final List<BattleStack> alive;
        private final List<BattleVisibility> visibilities;
        private final List<OrderType> orderTypes = orderCatalog();
        private final List<BattleZone> zones = zones();
        private final List<BattleOrder> given = new ArrayList<>();

        Views(GoldenBattle.Tick tick) {
            this.tick = tick;
            ReflectionTestUtils.setField(game, "id", GAME_ID);
            game.setName("Huella");
            ReflectionTestUtils.setField(battle, "id", 1L);
            battle.setGame(game);
            battle.setName("Batalla de la huella");
            battle.setSeed(GoldenBattle.SEED);
            battle.setTurnNumber(tick.turn());
            if (tick.report().finished()) {
                battle.setStatus(com.microgames.fallenempire.battle.entities.BattleStatus.FINISHED);
                battle.setEndReason(tick.report().endReason());
                battle.setWinnerRole(tick.report().winner());
            }
            this.alive = tick.stacks().stream().filter(s -> s.getShipCount() > 0).toList();
            this.sides = tick.stacks().stream().map(BattleStack::getSide).distinct()
                    .sorted(java.util.Comparator.comparing(BattleSide::getId)).toList();
            for (BattleSide s : sides) {
                s.setBattle(battle);
                s.setUserId(s.getSideRole() == SideRole.ATTACKER ? ATTACKER_USER : DEFENDER_USER);
            }
            this.visibilities = tick.visibilities().stream().filter(v -> alive.contains(v.getTargetStack())).toList();
            // Una orden dada por el atacante para el tick siguiente: su primer grupo avanza.
            alive.stream().filter(s -> s.getSide().getSideRole() == SideRole.ATTACKER
                            && s.getMissionOrder() == null).findFirst()
                    .ifPresent(s -> given.add(order(s, byCode("ADVANCE"), tick.turn() + 1)));
        }

        void dump(StringBuilder out) {
            BattleViewService service = service();
            out.append("==== T").append(tick.turn()).append(" atacante\n");
            out.append(format(service.getView(GAME_ID, ATTACKER_USER, false, null)));
            out.append("==== T").append(tick.turn()).append(" defensor\n");
            out.append(format(service.getView(GAME_ID, DEFENDER_USER, false, null)));
            out.append("==== T").append(tick.turn()).append(" espectador (defensor)\n");
            out.append(format(service.getView(GAME_ID, STAFF_USER, true, SideRole.DEFENDER)));
        }

        // ---------- Servicios sobre repositorios en memoria ----------

        private BattleViewService service() {
            GameRepository games = FakeRepository.of(GameRepository.class)
                    .on("findById", a -> Optional.of(game)).build();
            BattleSideRepository sideRepo = FakeRepository.of(BattleSideRepository.class)
                    .on("findFirstByBattleGameIdAndUserIdOrderByBattleIdDesc",
                            a -> sides.stream().filter(s -> s.getUserId().equals(a[1])).findFirst())
                    .on("findByBattleId", a -> sides)
                    .build();
            BattleStackRepository stackRepo = FakeRepository.of(BattleStackRepository.class)
                    .on("findBySideBattleId", a -> new ArrayList<>(alive))
                    .on("findBySideId", a -> alive.stream().filter(s -> s.getSide().getId().equals(a[0])).toList())
                    .build();
            BattleOrderRepository orderRepo = FakeRepository.of(BattleOrderRepository.class)
                    .on("findByStackSideBattleIdAndTurnNumber",
                            a -> given.stream().filter(o -> o.getTurnNumber() == (int) a[1]).toList())
                    .build();
            BattleVisibilityRepository visibilityRepo = FakeRepository.of(BattleVisibilityRepository.class)
                    .on("findByObserverSideId",
                            a -> visibilities.stream().filter(v -> v.getObserverSide().getId().equals(a[0])).toList())
                    .on("findByObserverSideBattleId", a -> visibilities)
                    .build();
            BattleContactRepository contacts = FakeRepository.of(BattleContactRepository.class)
                    .on("findByObserverSideId", a -> List.of())
                    .on("findByObserverSideBattleId", a -> List.of())
                    .build();
            BattleGhostRepository ghosts = FakeRepository.of(BattleGhostRepository.class)
                    .on("findByObserverSideId", a -> List.of())
                    .on("findByObserverSideBattleId", a -> List.of())
                    .build();
            BattleZoneRepository zoneRepo = FakeRepository.of(BattleZoneRepository.class)
                    .on("findAllByOrderByAxisIndex", a -> zones).build();
            OrderTypeRepository orderTypeRepo = FakeRepository.of(OrderTypeRepository.class)
                    .on("findAll", a -> orderTypes)
                    .on("findByCode", a -> Optional.ofNullable(byCode((String) a[0])))
                    .on("findByInRandomPoolTrue", a -> orderTypes.stream().filter(OrderType::isInRandomPool).toList())
                    .build();
            BattleTurnLogRepository logs = FakeRepository.of(BattleTurnLogRepository.class)
                    .on("findTop10ByBattleIdOrderByTurnNumberDesc", a -> List.of()).build();
            ShipClassWeaponRepository loadouts = FakeRepository.of(ShipClassWeaponRepository.class)
                    .on("findByShipClassId", a -> loadoutsOf((Long) a[0]))
                    .on("findAll", a -> tick.loadouts())
                    .build();
            BattleAcquisitionRepository acquisitions = FakeRepository.of(BattleAcquisitionRepository.class)
                    .on("findByAttackerStackSideBattleId", a -> tick.acquisitions())
                    .on("findByAttackerStackId", a -> acquisitionsOf((Long) a[0]))
                    .build();
            BattleCooldownRepository cooldowns = FakeRepository.of(BattleCooldownRepository.class)
                    .on("findByStackIdIn", a -> List.of())
                    .on("findByStackId", a -> List.of())
                    .build();
            BattleActiveModifierRepository activeModifiers = FakeRepository.of(BattleActiveModifierRepository.class)
                    .on("findBySideBattleId", a -> List.of())
                    .on("findBySideId", a -> List.of())
                    .build();
            OrderTypeModifierRepository orderModifiers = FakeRepository.of(OrderTypeModifierRepository.class)
                    .on("findByOrderTypeId", a -> List.of()).build();
            TacticRepository tactics = FakeRepository.of(TacticRepository.class)
                    .on("findAll", a -> List.of())
                    .on("findByShipClassId", a -> List.of())
                    .on("findByShipClassIdAndDefaultTacticTrue", a -> Optional.empty())
                    .build();
            StrategyTypeRepository strategyTypes = FakeRepository.of(StrategyTypeRepository.class)
                    .on("findAll", a -> List.of()).build();
            ShipClassEquipmentRepository equipment = FakeRepository.of(ShipClassEquipmentRepository.class)
                    .on("findByShipClassId", a -> List.of()).build();
            PlayerStatsRepository playerStatsRepo = FakeRepository.of(PlayerStatsRepository.class)
                    .on("findById", a -> Optional.empty()).build();

            OrderValidator validator = new OrderValidator();
            BattleTacticService tacticService = new BattleTacticService(tactics, stackRepo);
            BattleOrderService orderService = new BattleOrderService(games, sideRepo, stackRepo, orderRepo, cooldowns,
                    orderTypeRepo, validator, visibilityRepo, null, tacticService, tactics, contacts, ghosts) {
                @Override
                public long secondsToDeadline(Game g, Battle b, Instant now) {
                    return 3;   // la cuenta atrás depende de la hora: fija
                }

                @Override
                public long orderWindowSeconds(Game g, Battle b) {
                    return 5;
                }
            };
            PlayerTagService playerTags = new PlayerTagService(null, null) {
                @Override
                public PlayerTag tag(Long userId) {
                    return new PlayerTag("Jugador " + userId, "icono-" + userId);
                }
            };
            BattleStrategyService strategies = new BattleStrategyService(games, sideRepo, strategyTypes,
                    FakeRepository.empty(StrategyTypeModifierRepository.class), activeModifiers);
            BattleRepository battles = FakeRepository.of(BattleRepository.class)
                    .on("findFirstByGameIdOrderByIdDesc", a -> Optional.of(battle)).build();
            return new BattleViewService(games, sideRepo, stackRepo, orderRepo, visibilityRepo, contacts, zoneRepo,
                    orderTypeRepo, logs, orderService, validator, loadouts, acquisitions, playerTags,
                    new PlayerStatsService(playerStatsRepo), battles, strategies, activeModifiers, orderModifiers,
                    tactics, tacticService, new GroupPanelBuilder(loadouts, equipment), ghosts);
        }

        private List<ShipClassWeapon> loadoutsOf(Long classId) {
            return tick.loadouts().stream().filter(w -> w.getShipClass().getId().equals(classId)).toList();
        }

        private List<BattleAcquisition> acquisitionsOf(Long stackId) {
            return tick.acquisitions().stream().filter(a -> a.getAttackerStack().getId().equals(stackId)).toList();
        }

        private OrderType byCode(String code) {
            return orderTypes.stream().filter(o -> o.getCode().equals(code)).findFirst().orElse(null);
        }

        // ---------- Datos fijos: zonas y órdenes ----------

        private static List<BattleZone> zones() {
            List<BattleZone> list = new ArrayList<>();
            for (int i = 0; i <= BattleRules.LAST_ZONE; i++) {
                BattleZone z = new BattleZone();
                ReflectionTestUtils.setField(z, "id", (long) (i + 1));
                ReflectionTestUtils.setField(z, "axisIndex", i);
                ReflectionTestUtils.setField(z, "code", "Z" + i);
                ReflectionTestUtils.setField(z, "name", "Zona " + i);
                list.add(z);
            }
            return list;
        }

        /** Las órdenes del menú, como en el catálogo (SeederBattleCatalog), con las constantes de cada misión. */
        private static List<OrderType> orderCatalog() {
            return List.of(
                    order(1L, "HOLD", "Mantener posición", OrderCategory.MOVEMENT, 1, OrderBehavior.HOLD,
                            MovementMode.TRANSIT, 1, 0, 0, 0, true, true, 0),
                    order(2L, "ADVANCE", "Avanzar", OrderCategory.MOVEMENT, 2, OrderBehavior.STANDARD,
                            MovementMode.ADVANCE, 0, 0, 1, BattleRules.LAST_ZONE, false, false, 0),
                    order(3L, "FALL_BACK", "Repliegue", OrderCategory.MOVEMENT, 3, OrderBehavior.FALL_BACK,
                            MovementMode.TRANSIT, 1, 0, -1, 0, false, false, 0),
                    order(4L, "WITHDRAW", "Retirada", OrderCategory.MOVEMENT, 4, OrderBehavior.WITHDRAW,
                            MovementMode.TRANSIT, 0, 0, 0, 0, false, false, 0),
                    order(5L, "PATROL", "Patrulla", OrderCategory.MISSION, 1, OrderBehavior.STANDARD,
                            MovementMode.ADVANCE, 12, 0, 0, 0, false, false, 0),
                    order(6L, Resupply.RESUPPLY_ORDER_CODE, "Reabastecimiento", OrderCategory.MISSION, 2,
                            OrderBehavior.STANDARD, MovementMode.ADVANCE, 12, 0, 0, 0, false, false, 0),
                    order(7L, Reconnaissance.ORDER_CODE, "Reconocimiento", OrderCategory.MISSION, 3,
                            OrderBehavior.RECONNAISSANCE, MovementMode.TRANSIT, Reconnaissance.STATION_TICKS,
                            Reconnaissance.COOLDOWN_TICKS, 0, BattleRules.LAST_ZONE, true, false,
                            Reconnaissance.MISSION_THROTTLE),
                    order(8L, Bombing.ORDER_CODE, "Bombardeo", OrderCategory.MISSION, 4, OrderBehavior.BOMBING,
                            MovementMode.TRANSIT, Bombing.STRIKE_TICKS, Bombing.COOLDOWN_TICKS, 0, 0, true, false,
                            Bombing.MISSION_THROTTLE),
                    order(9L, "REINFORCE", "Reforzar", OrderCategory.GROUPS, 1, OrderBehavior.REINFORCE,
                            MovementMode.TRANSIT, 1, 0, 0, 0, false, false, 0));
        }

        private static OrderType order(long id, String code, String name, OrderCategory category, int menuOrder,
                                       OrderBehavior behavior, MovementMode mode, int duration, int cooldown,
                                       int zoneOffset, int maxZoneOffset, boolean autoReturn, boolean randomPool,
                                       int throttle) {
            OrderType o = new OrderType();
            ReflectionTestUtils.setField(o, "id", id);
            o.setCode(code);
            o.setName(name);
            o.setCategory(category);
            o.setMenuOrder(menuOrder);
            o.setBehavior(behavior);
            o.setMovementMode(mode);
            o.setDurationTurns(duration);
            o.setCooldownTurns(cooldown);
            o.setZoneOffset(zoneOffset);
            o.setMaxZoneOffset(maxZoneOffset);
            o.setAutoReturn(autoReturn);
            o.setInRandomPool(randomPool);
            o.setPlayerSelectable(true);
            o.setThrottle(throttle);
            o.setSpeedChoice(mode == MovementMode.ADVANCE && maxZoneOffset > 0);
            return o;
        }

        private static BattleOrder order(BattleStack s, OrderType type, int turn) {
            BattleOrder o = new BattleOrder();
            ReflectionTestUtils.setField(o, "id", s.getId() * 100 + turn);
            o.setStack(s);
            o.setOrderType(type);
            o.setTurnNumber(turn);
            o.setCommitmentPercent(BattleRules.WHOLE_GROUP_PERCENT);
            return o;
        }
    }


    // ---------- Volcado: un campo por línea, con sangría por nivel ----------

    /**
     * Un campo por línea. Un registro o una lista igual (equals) a otro ya escrito en la misma vista sale como
     * "= ruta" (las tarjetas de una zona van en su lista y en sus grupos; las fichas de un arma, en cada grupo de la
     * clase): la huella sigue cambiando si cambia cualquiera de los dos.
     */
    static String format(Optional<BattleView> view) {
        if (view.isEmpty()) {
            return "(sin vista)\n";
        }
        StringBuilder sb = new StringBuilder();
        write(sb, "vista", "vista", view.get(), 0, new java.util.HashMap<>());
        return sb.toString();
    }

    private static void write(StringBuilder sb, String name, String path, Object value, int depth,
                              Map<Object, String> seen) {
        String pad = "  ".repeat(depth);
        boolean composite = value instanceof Record || value instanceof Collection<?> c && !c.isEmpty()
                || value instanceof Map<?, ?> m && !m.isEmpty();
        if (composite) {
            String first = seen.putIfAbsent(value, path);
            if (first != null) {
                sb.append(pad).append(name).append(": = ").append(first).append('\n');
                return;
            }
        }
        if (value == null) {
            sb.append(pad).append(name).append(": null\n");
        } else if (value instanceof Record r) {
            sb.append(pad).append(name).append(": ").append(r.getClass().getSimpleName()).append('\n');
            for (RecordComponent c : r.getClass().getRecordComponents()) {
                try {
                    write(sb, c.getName(), path + "." + c.getName(), c.getAccessor().invoke(r), depth + 1, seen);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
        } else if (value instanceof Collection<?> list) {
            if (list.isEmpty()) {
                sb.append(pad).append(name).append(": []\n");
                return;
            }
            sb.append(pad).append(name).append(": [").append(list.size()).append("]\n");
            int i = 0;
            for (Object item : list) {
                write(sb, "#" + i, path + "[" + i + "]", item, depth + 1, seen);
                i++;
            }
        } else if (value instanceof Map<?, ?> map) {
            sb.append(pad).append(name).append(": {").append(map.size()).append("}\n");
            Map<String, Object> sorted = new TreeMap<>();
            map.forEach((k, v) -> sorted.put(String.valueOf(k), v));
            sorted.forEach((k, v) -> write(sb, k, path + "{" + k + "}", v, depth + 1, seen));
        } else if (value instanceof Double || value instanceof Float) {
            sb.append(pad).append(name).append(": ").append(GoldenFiles.num(((Number) value).doubleValue())).append('\n');
        } else {
            sb.append(pad).append(name).append(": ").append(GoldenFiles.decimals(String.valueOf(value))).append('\n');
        }
    }
}
