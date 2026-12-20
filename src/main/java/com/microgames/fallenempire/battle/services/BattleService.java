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

    /** Código de clase y número de naves. */
    private record FleetEntry(String classCode, int ships) {
    }

    /** Todos los grupos empiezan en su retaguardia (profundidad propia 1: 0 = tu reserva ... 3 = tu frente). */
    private static final int SPAWN_DEPTH = 1;

    /** Flota prefijada y simétrica para los dos bandos; provisional, para probar y equilibrar. */
    private static final List<FleetEntry> SKIRMISH_FLEET = List.of(
            new FleetEntry("CAPITAL", 1),
            new FleetEntry("BATTLESHIP", 3),
            new FleetEntry("CRUISER", 5),
            new FleetEntry("LIGHT_FIGHTER", 40),
            new FleetEntry("HEAVY_FIGHTER", 10),
            new FleetEntry("DESTROYER", 8),
            new FleetEntry("SUPPORT_SHIP", 2));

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
     * Batalla entre dos jugadores con la flota de prueba (la misma para los dos). La partida ya debe estar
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

        for (FleetEntry entry : SKIRMISH_FLEET) {
            ShipClass shipClass = classes.findByCode(entry.classCode())
                    .orElseThrow(() -> new IllegalStateException("Falta la clase " + entry.classCode()));
            // La profundidad se traduce a zona del eje: el defensor la cuenta desde el otro extremo.
            stacks.save(newStack(attacker, shipClass, BattleRules.depth(SideRole.ATTACKER, SPAWN_DEPTH),
                    entry.ships(), hold));
            stacks.save(newStack(defender, shipClass, BattleRules.depth(SideRole.DEFENDER, SPAWN_DEPTH),
                    entry.ships(), hold));
        }
        return battle;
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
