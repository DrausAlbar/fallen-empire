package com.microgames.fallenempire.battle.services;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.combat.CombatEngine;
import com.microgames.fallenempire.battle.combat.GoldenBattle;
import com.microgames.fallenempire.battle.combat.GoldenOrders;
import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import com.microgames.fallenempire.battle.entities.BattleContact;
import com.microgames.fallenempire.battle.entities.BattleCooldown;
import com.microgames.fallenempire.battle.entities.BattleGhost;
import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleStatus;
import com.microgames.fallenempire.battle.entities.BattleTurnLog;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.maneuvers.OrderExecutionService;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import com.microgames.fallenempire.battle.orders.OrderResolver;
import com.microgames.fallenempire.battle.orders.OrderValidator;
import com.microgames.fallenempire.battle.orders.execution.OrderCooldowns;
import com.microgames.fallenempire.battle.orders.execution.StackStateTransfer;
import com.microgames.fallenempire.battle.report.RoundReportWriter;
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
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.StrategyTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.StrategyTypeRepository;
import com.microgames.fallenempire.battle.repository.TacticRepository;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.turn.CombatPersistence;
import com.microgames.fallenempire.battle.turn.ClockStep;
import com.microgames.fallenempire.battle.turn.CombatStep;
import com.microgames.fallenempire.battle.turn.ExecutionStep;
import com.microgames.fallenempire.battle.turn.MissionAftermathStep;
import com.microgames.fallenempire.battle.turn.OrderStep;
import com.microgames.fallenempire.battle.turn.PersistStep;
import com.microgames.fallenempire.battle.turn.ReportStep;
import com.microgames.fallenempire.battle.turn.StrategyStep;
import com.microgames.fallenempire.battle.turn.TacticAndSpeedStep;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.testsupport.FakeRepository;
import com.microgames.fallenempire.testsupport.GoldenFiles;

/**
 * Huella del turno (reestructuración, paso 6.0): BattleTurnService.resolveDueTurns real, con sus etapas reales
 * (órdenes, ejecución, combate, guardado, misiones, informe), sobre una base de datos en memoria (FakeRepository con
 * tablas). Las flotas son las de GoldenBattle; las misiones salen con órdenes de jugador, y en algunos ticks se
 * divide, refuerza, avanza, repliega y retira. Cada tick vuelca las filas que han cambiado en cualquier tabla (nuevas,
 * modificadas y borradas) y, al cerrar cada ronda, su informe. No cubre el arranque de Spring ni la BD real.
 *
 * Mientras dure la reestructuración la huella no se regenera: si cambia, algo se ha roto. Regenerar (solo tras un
 * cambio de comportamiento a propósito): ./mvnw test -Dtest=TurnGoldenTest -Dgolden.update=true
 */
class TurnGoldenTest {

    private static final long GAME_ID = 7L;
    private static final int MAX_TICKS = 300;

    @Test
    void elTurnoNoCambia() {
        GoldenFiles.check("turn", new Run().run());
    }

    /** Una tabla en memoria: filas por identidad, ids nuevos al guardar. */
    static final class Table<T> {
        final String name;
        final List<T> rows = new ArrayList<>();
        private long nextId;

        Table(String name, long firstId) {
            this.name = name;
            this.nextId = firstId;
        }

        T save(T e) {
            if (ReflectionTestUtils.getField(e, "id") == null) {
                ReflectionTestUtils.setField(e, "id", nextId++);
            }
            if (rows.stream().noneMatch(r -> r == e)) {
                rows.add(e);
            }
            return e;
        }

        List<T> where(Predicate<T> p) {
            return new ArrayList<>(rows.stream().filter(p).toList());
        }

        void delete(Object e) {
            rows.removeIf(r -> r == e);
        }

        /** Guardar, borrar y leer, comunes a todos los repositorios. */
        <R> FakeRepository<R> crud(FakeRepository<R> repo) {
            return repo
                    .on("save", a -> save(cast(a[0])))
                    .on("saveAndFlush", a -> save(cast(a[0])))
                    .on("saveAll", a -> {
                        List<T> saved = new ArrayList<>();
                        ((Iterable<?>) a[0]).forEach(e -> saved.add(save(cast(e))));
                        return saved;
                    })
                    .on("delete", a -> {
                        delete(a[0]);
                        return null;
                    })
                    .on("deleteAll", a -> {
                        if (a.length == 0) {
                            rows.clear();
                        } else {
                            new ArrayList<Object>(toList(a[0])).forEach(this::delete);
                        }
                        return null;
                    })
                    .on("findAll", a -> new ArrayList<>(rows))
                    .on("findById", a -> rows.stream()
                            .filter(r -> Objects.equals(ReflectionTestUtils.getField(r, "id"), a[0])).findFirst())
                    .on("flush", a -> null);
        }

        @SuppressWarnings("unchecked")
        private T cast(Object o) {
            return (T) o;
        }

        private static List<Object> toList(Object iterable) {
            List<Object> list = new ArrayList<>();
            ((Iterable<?>) iterable).forEach(list::add);
            return list;
        }
    }

    /** La batalla entera: tablas, repositorios, servicios y guion de órdenes. */
    private static final class Run {

        private final Game game = new Game();
        private final Battle battle = new Battle();
        private final Table<Battle> battles = new Table<>("batalla", 1);
        private final Table<BattleSide> sides = new Table<>("bando", 1);
        private final Table<BattleStack> stacks = new Table<>("grupo", 100);
        private final Table<BattleOrder> orders = new Table<>("orden", 1);
        private final Table<BattleCooldown> cooldowns = new Table<>("enfriamiento", 1);
        private final Table<BattleVisibility> visibilities = new Table<>("visibilidad", 1);
        private final Table<BattleAcquisition> acquisitions = new Table<>("fijacion", 1);
        private final Table<BattleActiveModifier> modifiers = new Table<>("modificador", 1);
        private final Table<BattleContact> contacts = new Table<>("contacto", 1);
        private final Table<BattleGhost> ghosts = new Table<>("fantasma", 1);
        private final Table<BattleTurnLog> logs = new Table<>("informe", 1);
        private final List<OrderType> orderTypes = GoldenOrders.catalog();
        private final List<BattleZone> zones = zones();
        private final List<ShipClassWeapon> loadouts;
        private final BattleTurnService turns;
        private final OrderExecutionService execution;
        private final Map<String, String> lastDump = new LinkedHashMap<>();

        Run() {
            GoldenBattle.Fleet fleet = GoldenBattle.fleet();
            ReflectionTestUtils.setField(game, "id", GAME_ID);
            battle.setGame(game);
            battle.setName("Batalla de la huella del turno");
            battle.setSeed(GoldenBattle.SEED);
            battle.setNextTurnAtGameSeconds(0);
            battles.save(battle);
            for (BattleSide s : List.of(fleet.attacker(), fleet.defender())) {
                s.setBattle(battle);
                s.setUserId(s.getSideRole() == SideRole.ATTACKER ? 101L : 202L);
                sides.rows.add(s);
            }
            fleet.stacks().forEach(stacks.rows::add);
            this.loadouts = fleet.loadouts();

            GameRepository games = FakeRepository.of(GameRepository.class)
                    .on("findById", a -> Optional.of(game)).build();
            BattleRepository battleRepo = battles.crud(FakeRepository.of(BattleRepository.class))
                    .on("findByGameIdAndStatus", a -> battles.where(b -> b.getStatus() == a[1]))
                    .build();
            BattleSideRepository sideRepo = sides.crud(FakeRepository.of(BattleSideRepository.class))
                    .on("findByBattleId", a -> sides.where(s -> true))
                    .build();
            BattleStackRepository stackRepo = stacks.crud(FakeRepository.of(BattleStackRepository.class))
                    .on("findBySideBattleId", a -> stacks.where(s -> true))
                    .on("findBySideId", a -> stacks.where(s -> s.getSide().getId().equals(a[0])))
                    .on("delete", a -> {
                        deleteStack((BattleStack) a[0]);
                        return null;
                    })
                    .on("deleteAll", a -> {
                        new ArrayList<Object>(Table.toList(a[0])).forEach(s -> deleteStack((BattleStack) s));
                        return null;
                    })
                    .build();
            BattleOrderRepository orderRepo = orders.crud(FakeRepository.of(BattleOrderRepository.class))
                    .on("findByStackSideBattleIdAndTurnNumber", a -> orders.where(o -> o.getTurnNumber() == (int) a[1]))
                    .build();
            BattleCooldownRepository cooldownRepo = cooldowns.crud(FakeRepository.of(BattleCooldownRepository.class))
                    .on("findByStackId", a -> cooldowns.where(c -> c.getStack().getId().equals(a[0])))
                    .on("findByStackIdIn", a -> cooldowns.where(c -> ((Collection<?>) a[0]).contains(c.getStack().getId())))
                    .build();
            BattleVisibilityRepository visibilityRepo = visibilities.crud(
                            FakeRepository.of(BattleVisibilityRepository.class))
                    .on("findByObserverSideBattleId", a -> visibilities.where(v -> true))
                    .on("findByObserverSideId", a -> visibilities.where(v -> v.getObserverSide().getId().equals(a[0])))
                    .on("findByTargetStackId", a -> visibilities.where(v -> v.getTargetStack().getId().equals(a[0])))
                    .build();
            BattleAcquisitionRepository acquisitionRepo = acquisitions.crud(
                            FakeRepository.of(BattleAcquisitionRepository.class))
                    .on("findByAttackerStackSideBattleId", a -> acquisitions.where(x -> true))
                    .on("findByAttackerStackId", a -> acquisitions.where(x -> x.getAttackerStack().getId().equals(a[0])))
                    .on("findByTargetStackId", a -> acquisitions.where(x -> x.getTargetStack().getId().equals(a[0])))
                    .build();
            BattleActiveModifierRepository modifierRepo = modifiers.crud(
                            FakeRepository.of(BattleActiveModifierRepository.class))
                    .on("findBySideBattleId", a -> modifiers.where(m -> true))
                    .on("findBySideId", a -> modifiers.where(m -> m.getSide().getId().equals(a[0])))
                    .on("deleteBySideIdAndModifierSource", a -> {
                        modifiers.rows.removeIf(m -> m.getSide().getId().equals(a[0]) && m.getModifierSource() == a[1]);
                        return null;
                    })
                    .on("deleteByStackIdAndModifierSource", a -> {
                        modifiers.rows.removeIf(m -> m.getStack() != null && m.getStack().getId().equals(a[0])
                                && m.getModifierSource() == a[1]);
                        return null;
                    })
                    .on("deleteBySideBattleIdAndExpiresAtTurnLessThan", a -> {
                        modifiers.rows.removeIf(m -> m.getExpiresAtTurn() < (int) a[1]);
                        return null;
                    })
                    .build();
            BattleContactRepository contactRepo = contacts.crud(FakeRepository.of(BattleContactRepository.class))
                    .on("findByObserverSideBattleId", a -> contacts.where(c -> true))
                    .on("findByObserverSideId", a -> contacts.where(c -> c.getObserverSide().getId().equals(a[0])))
                    .on("findByTargetStackId", a -> contacts.where(c -> c.getTargetStackId().equals(a[0])))
                    .build();
            BattleGhostRepository ghostRepo = ghosts.crud(FakeRepository.of(BattleGhostRepository.class))
                    .on("findByObserverSideBattleId", a -> ghosts.where(g -> true))
                    .on("findByObserverSideId", a -> ghosts.where(g -> g.getObserverSide().getId().equals(a[0])))
                    .build();
            BattleTurnLogRepository logRepo = logs.crud(FakeRepository.of(BattleTurnLogRepository.class))
                    .on("findByBattleIdAndTurnNumber",
                            a -> logs.rows.stream().filter(l -> l.getTurnNumber() == (int) a[1]).findFirst())
                    .build();
            BattleZoneRepository zoneRepo = FakeRepository.of(BattleZoneRepository.class)
                    .on("findAllByOrderByAxisIndex", a -> zones).build();
            ShipClassWeaponRepository loadoutRepo = FakeRepository.of(ShipClassWeaponRepository.class)
                    .on("findAll", a -> new ArrayList<>(loadouts))
                    .on("findByShipClassId", a -> loadouts.stream()
                            .filter(w -> w.getShipClass().getId().equals(a[0])).toList())
                    .build();
            OrderTypeRepository orderTypeRepo = FakeRepository.of(OrderTypeRepository.class)
                    .on("findAll", a -> new ArrayList<>(orderTypes))
                    .on("findByCode", a -> Optional.ofNullable(type((String) a[0])))
                    .on("findByInRandomPoolTrue", a -> orderTypes.stream().filter(OrderType::isInRandomPool).toList())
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

            OrderValidator validator = new OrderValidator();
            BattleTacticService tacticService = new BattleTacticService(tactics, stackRepo);
            BattleStrategyService strategies = new BattleStrategyService(games, sideRepo, strategyTypes,
                    FakeRepository.empty(StrategyTypeModifierRepository.class), modifierRepo);
            OrderCooldowns orderCooldowns = new OrderCooldowns(cooldownRepo, orderTypeRepo);
            this.execution = new OrderExecutionService(stackRepo, orderModifiers, modifierRepo, acquisitionRepo,
                    orderRepo, loadoutRepo, orderCooldowns,
                    new StackStateTransfer(orderCooldowns, visibilityRepo, contactRepo, acquisitionRepo));
            CombatPersistence combatPersistence = new CombatPersistence(stackRepo, cooldownRepo, visibilityRepo,
                    acquisitionRepo, contactRepo, ghostRepo);
            this.turns = new BattleTurnService(battleRepo, sideRepo, zoneRepo,
                    new StrategyStep(strategies),
                    new TacticAndSpeedStep(stackRepo, modifierRepo, tacticService),
                    new OrderStep(orderRepo, cooldownRepo, orderTypeRepo, visibilityRepo, contactRepo, ghostRepo,
                            new OrderResolver(validator)),
                    new ExecutionStep(execution, stackRepo),
                    new CombatStep(loadoutRepo, visibilityRepo, acquisitionRepo, modifierRepo, tacticService,
                            new CombatEngine(), combatPersistence),
                    new PersistStep(combatPersistence),
                    new MissionAftermathStep(execution, modifierRepo),
                    new ClockStep(battleRepo),
                    new ReportStep(new RoundReportWriter(logRepo, orderTypeRepo)));
        }

        /** Como ON DELETE CASCADE: lo que cuelga del grupo se va con él. */
        private void deleteStack(BattleStack s) {
            stacks.delete(s);
            orders.rows.removeIf(o -> o.getStack() == s || o.getTargetStack() == s);
            cooldowns.rows.removeIf(c -> c.getStack() == s);
            visibilities.rows.removeIf(v -> v.getTargetStack() == s);
            acquisitions.rows.removeIf(a -> a.getAttackerStack() == s || a.getTargetStack() == s);
        }

        String run() {
            StringBuilder out = new StringBuilder();
            for (int tick = 1; tick <= MAX_TICKS && battle.getStatus() == BattleStatus.ACTIVE; tick++) {
                script(tick);
                turns.resolveDueTurns(GAME_ID, battle.getNextTurnAtGameSeconds());
                out.append("==== T").append(battle.getTurnNumber()).append('\n');
                dumpChanges(out);
                if (battle.getStatus() != BattleStatus.ACTIVE || BattleRules.roundOfTick(tick + 1)
                        != BattleRules.roundOfTick(tick)) {
                    dumpRoundReport(out, BattleRules.roundOfTick(tick));
                }
            }
            return out.toString();
        }

        // ---------- Guion: lo que piden los jugadores antes de cada tick ----------

        private void script(int tick) {
            switch (tick) {
                case 1 -> {
                    give(15L, Reconnaissance.ORDER_CODE, tick, 6, null);
                    give(11L, Bombing.ORDER_CODE, tick, null, 23L);
                    give(12L, "ADVANCE", tick, null, null);
                    give(21L, "ADVANCE", tick, null, null);
                }
                case 4 -> {
                    BattleStack light = stack(10L);
                    if (light != null) {
                        execution.splitShips(light, light.getShipCount() / 2);   // dividir: hereda estado
                    }
                }
                case 8 -> {
                    BattleStack child = stacks.rows.stream().filter(s -> s.getId() >= 100).findFirst().orElse(null);
                    if (child != null) {
                        give(child.getId(), "REINFORCE", tick, null, 10L);
                    }
                }
                case 20 -> {
                    give(10L, "ADVANCE", tick, null, null);
                    give(13L, "ADVANCE", tick, null, null);
                    give(20L, "ADVANCE", tick, null, null);
                    give(22L, "WITHDRAW", tick, null, null);   // se rechaza: no tiene misión que cancelar
                }
                case 21 -> give(20L, "WITHDRAW", tick, null, null);   // cancela su avance: castigo de la retirada
                case 15 -> give(11L, Bombing.ORDER_CODE, tick, null, 23L);   // en el 1 se rechaza: sin inteligencia
                case 35 -> give(13L, "FALL_BACK", tick, 0, null);
                case 60, 90, 120, 150 -> stacks.where(s -> s.getMissionOrder() == null)
                        .forEach(s -> give(s.getId(), "ADVANCE", tick, null, null));
                case 40 -> {
                    give(12L, "ADVANCE", tick, null, null);
                    give(14L, "ADVANCE", tick, null, null);
                    give(24L, "ADVANCE", tick, null, null);
                }
                default -> {
                }
            }
        }

        private void give(long stackId, String code, int tick, Integer zone, Long targetId) {
            BattleStack s = stack(stackId);
            if (s == null) {
                return;
            }
            BattleOrder o = new BattleOrder();
            o.setStack(s);
            o.setOrderType(type(code));
            o.setTurnNumber(tick);
            o.setCommitmentPercent(BattleRules.WHOLE_GROUP_PERCENT);
            o.setTargetZone(zone);
            o.setTargetStack(targetId == null ? null : stack(targetId));
            orders.save(o);
        }

        private BattleStack stack(long id) {
            return stacks.rows.stream().filter(s -> s.getId() == id).findFirst().orElse(null);
        }

        private OrderType type(String code) {
            return orderTypes.stream().filter(o -> o.getCode().equals(code)).findFirst().orElse(null);
        }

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

        // ---------- Volcado: filas cambiadas de cada tabla ----------

        private void dumpChanges(StringBuilder out) {
            Map<String, String> now = new LinkedHashMap<>();
            for (Table<?> t : List.of(battles, sides, stacks, orders, cooldowns, visibilities, acquisitions, modifiers,
                    contacts, ghosts)) {
                t.rows.stream()
                        .sorted(Comparator.comparing(r -> (Long) ReflectionTestUtils.getField(r, "id")))
                        .forEach(r -> now.put(t.name + "#" + ReflectionTestUtils.getField(r, "id"), row(r)));
            }
            for (Map.Entry<String, String> e : now.entrySet()) {
                String before = lastDump.get(e.getKey());
                if (before == null) {
                    out.append("  + ").append(e.getKey()).append(' ').append(e.getValue()).append('\n');
                } else if (!before.equals(e.getValue())) {
                    out.append("  ~ ").append(e.getKey()).append(' ').append(changedFields(before, e.getValue()))
                            .append('\n');
                }
            }
            for (String key : lastDump.keySet()) {
                if (!now.containsKey(key)) {
                    out.append("  - ").append(key).append('\n');
                }
            }
            lastDump.clear();
            lastDump.putAll(now);
        }

        /** El informe de la ronda (los dos bandos) al cerrarla, y los datos en bruto de su último tick. */
        private void dumpRoundReport(StringBuilder out, int round) {
            logs.rows.stream().filter(l -> l.getTurnNumber() == round).findFirst().ifPresent(l -> {
                out.append("  informe ronda ").append(round).append('\n');
                out.append("    atacante ").append(GoldenFiles.decimals(l.getSummaryAttacker())).append('\n');
                out.append("    defensor ").append(GoldenFiles.decimals(l.getSummaryDefender())).append('\n');
                out.append("    bruto ").append(GoldenFiles.decimals(l.getSummary())).append('\n');
            });
        }

        /** Campos simples de la entidad; las relaciones, por su id; las colecciones, por su tamaño. */
        private static String row(Object entity) {
            StringBuilder sb = new StringBuilder();
            for (Class<?> c = entity.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (Modifier.isStatic(f.getModifiers()) || f.getName().equals("id")) {
                        continue;
                    }
                    f.setAccessible(true);
                    Object v;
                    try {
                        v = f.get(entity);
                    } catch (IllegalAccessException e) {
                        throw new IllegalStateException(e);
                    }
                    sb.append(sb.isEmpty() ? "" : " ").append(f.getName()).append('=').append(value(v));
                }
            }
            return sb.toString();
        }

        private static String value(Object v) {
            if (v == null) {
                return "null";
            }
            if (v instanceof Collection<?> c) {
                return "[" + c.size() + "]";
            }
            if (v instanceof Double d) {
                return GoldenFiles.num(d);
            }
            if (v.getClass().getPackageName().endsWith(".entities")) {
                try {
                    Field id = v.getClass().getDeclaredField("id");
                    id.setAccessible(true);
                    return v.getClass().getSimpleName() + "#" + id.get(v);
                } catch (ReflectiveOperationException e) {
                    // enum de entities u otra clase sin id
                }
            }
            if (!v.getClass().isEnum() && !v.getClass().getName().startsWith("java.") && inheritsObjectToString(v)) {
                return "{" + row(v).replaceAll(" (?=[a-zA-Z0-9]+=)", ";") + "}";   // embebido sin toString: campo a campo
            }
            return GoldenFiles.decimals(String.valueOf(v));
        }

        private static boolean inheritsObjectToString(Object v) {
            try {
                return v.getClass().getMethod("toString").getDeclaringClass() == Object.class;
            } catch (NoSuchMethodException e) {
                return true;
            }
        }

        /** Solo los campos que cambian: "campo antes→después". */
        private static String changedFields(String before, String after) {
            Map<String, String> a = fields(before);
            Map<String, String> b = fields(after);
            StringBuilder sb = new StringBuilder();
            b.forEach((k, v) -> {
                if (!Objects.equals(a.get(k), v)) {
                    sb.append(sb.isEmpty() ? "" : " ").append(k).append('=').append(a.get(k)).append('→').append(v);
                }
            });
            return sb.toString();
        }

        private static Map<String, String> fields(String row) {
            Map<String, String> map = new LinkedHashMap<>();
            for (String part : row.split(" (?=[a-zA-Z0-9]+=)")) {
                int eq = part.indexOf('=');
                map.put(part.substring(0, eq), part.substring(eq + 1));
            }
            return map;
        }
    }
}
