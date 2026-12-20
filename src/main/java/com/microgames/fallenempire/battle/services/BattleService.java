package com.microgames.fallenempire.battle.services;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import com.microgames.fallenempire.game.names.PlaceNames;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.entities.BattleSettings;
import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleStatus;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.fleet.FleetTemplates;
import com.microgames.fallenempire.battle.repository.BattleSettingsRepository;
import com.microgames.fallenempire.battle.repository.BattleRepository;
import com.microgames.fallenempire.battle.repository.BattleSideRepository;
import com.microgames.fallenempire.battle.repository.BattleStackRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.rules.GroupNames;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.services.GameService;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;

/** Crea batallas: escaramuza contra el bot (defensor) o entre dos jugadores (pruebas de batalla). */
@Service
public class BattleService {

    /** Todos los grupos empiezan en su retaguardia (profundidad propia 1: 0 = tu reserva ... 3 = tu frente). */
    private static final int SPAWN_DEPTH = 1;

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final BattleRepository battles;
    private final BattleSideRepository sides;
    private final BattleStackRepository stacks;
    private final ShipClassRepository classes;
    private final OrderTypeRepository orderTypes;
    private final BattleSettingsRepository settings;

    public BattleService(GameRepository games, GamePlayerRepository players, BattleRepository battles,
                         BattleSideRepository sides, BattleStackRepository stacks, ShipClassRepository classes,
                         OrderTypeRepository orderTypes, BattleSettingsRepository settings) {
        this.settings = settings;
        this.games = games;
        this.players = players;
        this.battles = battles;
        this.sides = sides;
        this.stacks = stacks;
        this.classes = classes;
        this.orderTypes = orderTypes;
    }

    /**
     * Crea una escaramuza para un jugador de la partida. Lanza IllegalStateException con un mensaje
     * para el usuario si no se puede (partida sin empezar, no participa, ya tiene una batalla activa).
     */
    @Transactional
    public Battle createSkirmish(Long gameId, Long userId) {
        Game game = games.findByIdForUpdate(gameId)
                .orElseThrow(() -> new IllegalStateException("La partida no existe."));
        if (game.getStatus() != GameStatus.RUNNING) {
            throw new IllegalStateException("La partida todavía no está en curso.");
        }
        if (GameService.isBattleTest(game)) {
            throw new IllegalStateException("En las pruebas de batalla las batallas empiezan solas.");
        }
        if (!players.existsByGameIdAndUserId(gameId, userId)) {
            throw new IllegalStateException("No participas en esta partida.");
        }
        if (sides.existsByBattleGameIdAndBattleStatusAndUserId(gameId, BattleStatus.ACTIVE, userId)) {
            throw new IllegalStateException("Ya tienes una batalla en curso en esta partida.");
        }
        return createBattle(game, userId, null, game.currentGameSeconds(Instant.now()));   // defensor: bot
    }

    /**
     * Batalla entre dos jugadores: los dos bandos empiezan con la flota por defecto (FleetTemplates) y cada jugador
     * puede cambiarla en la pantalla previa (chooseFleet). La partida ya debe estar
     * bloqueada por quien llama (el tic). userId null = bot.
     */
    @Transactional
    public Battle createBattle(Game game, Long attackerUserId, Long defenderUserId, long nowGameSeconds) {
        Battle battle = new Battle();
        battle.setGame(game);
        battle.setSeed(ThreadLocalRandom.current().nextLong());
        battle.setName(PlaceNames.sector(new java.util.Random(battle.getSeed())));
        battle.setObjective(game.getObjective().copy());   // reglas del objetivo de la partida (de su tipo)
        battle.setStartedAtGameSeconds(nowGameSeconds);
        battle.setTurnDurationSeconds(BattleRules.tickGameSeconds(game.getSpeedFactor()));   // un tick: 5 s reales
        battle.setStrategyEveryTurns(BattleRules.TICKS_PER_PHASE);   // la estrategia se elige por fase
        battle.setNextTurnAtGameSeconds(nowGameSeconds + battle.getTurnDurationSeconds());
        battle = battles.save(battle);

        OrderType hold = orderTypes.findByCode("HOLD")
                .orElseThrow(() -> new IllegalStateException("Falta la orden HOLD en el catálogo."));

        BattleSide attacker = newSide(battle, SideRole.ATTACKER, attackerUserId);
        BattleSide defender = newSide(battle, SideRole.DEFENDER, defenderUserId);

        FleetTemplates.Template fleet = FleetTemplates.defaultTemplate();
        spawnFleet(attacker, fleet, hold);
        spawnFleet(defender, fleet, hold);
        return battle;
    }

    /**
     * Crea los grupos de una flota en la retaguardia del bando, uno por fila de la plantilla, y la anota en el bando.
     * La profundidad se traduce a zona del eje: el defensor la cuenta desde el otro extremo.
     */
    private void spawnFleet(BattleSide side, FleetTemplates.Template fleet, OrderType hold) {
        int zone = BattleRules.depth(side.getSideRole(), SPAWN_DEPTH);
        for (FleetTemplates.Group group : fleet.groups()) {
            ShipClass shipClass = classes.findByCode(group.classCode())
                    .orElseThrow(() -> new IllegalStateException("Falta la clase " + group.classCode()));
            stacks.save(newStack(side, shipClass, zone, group.ships(), hold));
        }
        side.setFleetCode(fleet.code());
        sides.save(side);
    }

    /**
     * El jugador elige otra flota en la pantalla previa: se quitan sus grupos y se crean los de la nueva. Solo antes de
     * pulsar "Empezar" (hasta entonces no hay órdenes ni turnos que apunten a los grupos). Con la partida bloqueada,
     * como markReady. Devuelve los errores para el usuario (vacía si fue bien).
     */
    @Transactional
    public List<String> chooseFleet(Long gameId, Long userId, String fleetCode) {
        FleetTemplates.Template fleet = FleetTemplates.byCode(fleetCode).orElse(null);
        if (fleet == null) {
            return List.of("Esa flota no existe.");
        }
        Game game = games.findByIdForUpdate(gameId).orElse(null);
        if (game == null) {
            return List.of("La partida no existe.");
        }
        BattleSide side = sides.findFirstByBattleGameIdAndUserIdOrderByBattleIdDesc(gameId, userId).orElse(null);
        if (side == null) {
            return List.of("No tienes ninguna batalla en esta partida.");
        }
        if (side.getBattle().getStatus() != BattleStatus.ACTIVE || side.isReady()) {
            return List.of("La flota solo se puede cambiar antes de empezar la batalla.");
        }
        if (fleet.code().equals(side.getFleetCode())) {
            return List.of();
        }
        OrderType hold = orderTypes.findByCode("HOLD")
                .orElseThrow(() -> new IllegalStateException("Falta la orden HOLD en el catálogo."));
        List<BattleStack> own = stacks.findBySideBattleId(side.getBattle().getId()).stream()
                .filter(s -> s.getSide().getId().equals(side.getId())).toList();
        stacks.deleteAll(own);
        stacks.flush();
        side.setGroupCounter(0);   // los nombres de los grupos vuelven a numerarse desde el primero
        spawnFleet(side, fleet, hold);
        return List.of();
    }

    /** La batalla espera a que los dos bandos pulsen "Empezar": hasta entonces no corre su reloj de turnos. */
    public static boolean waitingStart(List<BattleSide> battleSides) {
        return battleSides.stream().anyMatch(s -> !s.isReady());
    }

    /**
     * El jugador pulsa "Empezar" en la pantalla previa. Cuando lo han hecho los dos, arranca el reloj de la batalla:
     * el primer turno se resuelve un turno completo después. Con la partida bloqueada, como el tic, para que los dos
     * clics a la vez no se pisen.
     */
    @Transactional
    public List<String> markReady(Long gameId, Long userId) {
        Game game = games.findByIdForUpdate(gameId).orElse(null);
        if (game == null) {
            return List.of("La partida no existe.");
        }
        BattleSide side = sides.findFirstByBattleGameIdAndUserIdOrderByBattleIdDesc(gameId, userId).orElse(null);
        if (side == null) {
            return List.of("No tienes ninguna batalla en esta partida.");
        }
        Battle battle = side.getBattle();
        if (battle.getStatus() != BattleStatus.ACTIVE || side.isReady()) {
            return List.of();
        }
        side.setReady(true);
        sides.save(side);
        if (!waitingStart(sides.findByBattleId(battle.getId()))) {
            long now = game.currentGameSeconds(Instant.now());
            battle.setStartedAtGameSeconds(now);
            battle.setNextTurnAtGameSeconds(now + battle.getTurnDurationSeconds());
            battles.save(battle);
        }
        return List.of();
    }

    private BattleSide newSide(Battle battle, SideRole role, Long userId) {
        BattleSide side = new BattleSide();
        side.setBattle(battle);
        side.setSideRole(role);
        side.setUserId(userId);
        side.setReady(userId == null);   // el jugador pulsa "Empezar"; el bot ya está listo
        side.setMorale(battle.getObjective().getStartMorale());
        side.setSupplies(settings.findFirstByOrderByIdAsc().map(BattleSettings::getInitialSupplies).orElse(1000.0));
        return sides.save(side);
    }

    private BattleStack newStack(BattleSide side, ShipClass shipClass, int zone, int ships, OrderType hold) {
        BattleStack s = new BattleStack();
        s.setSide(side);
        s.setShipClass(shipClass);
        s.setZoneIndex(zone);
        s.setShipCount(ships);
        s.setHullPool((double) ships * shipClass.getHull());
        s.setShieldPool((double) ships * shipClass.getShield());
        s.setMorale(shipClass.getMorale());
        s.setDefaultOrder(hold);   // sin orden del jugador, el grupo mantiene posición
        GroupNames.assign(s);
        return s;
    }
}
