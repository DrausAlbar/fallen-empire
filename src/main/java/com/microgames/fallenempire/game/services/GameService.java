package com.microgames.fallenempire.game.services;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.entities.BattleGoal;
import com.microgames.fallenempire.battle.entities.BattleStatus;
import com.microgames.fallenempire.game.names.PlaceNames;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.repository.BattleSideRepository;
import com.microgames.fallenempire.battle.repository.BattleRepository;
import com.microgames.fallenempire.game.dto.CreateGameDTO;
import com.microgames.fallenempire.game.dto.GameSummary;
import com.microgames.fallenempire.game.dto.GameView;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.entities.GameType;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.game.repository.GameTypeRepository;
import com.microgames.fallenempire.colony.EmpireService;
import com.microgames.fallenempire.map.GalaxyService;
import com.microgames.fallenempire.game.rules.ColonyRules;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.player.PlayerAccount;
import com.microgames.fallenempire.player.PlayerAccountRepository;
import com.microgames.fallenempire.player.PlayerStatsService;

@Service
public class GameService {

    public static final String TEST_TYPE_CODE = "TEST";

    /** Pruebas de batalla: el único tipo de partida que ven los jugadores; el resto, solo el personal. */
    public static final String BATTLE_TEST_TYPE_CODE = "BATTLE_TEST";
    public static final double BATTLE_TEST_SPEED = 1.0;
    /** Pruebas de batalla al mejor de 5: como mucho 5 batallas; gana quien tenga más victorias (puede haber empate). */
    public static final int BATTLE_TEST_BEST_OF = 5;

    /** Colonias (docs/plan-colonias.md): por ahora solo para el personal; sus partidas tienen mapa. */
    public static final String COLONIES_TYPE_CODE = "COLONIES";

    private final GameRepository gameRepository;
    private final GameTypeRepository gameTypeRepository;
    private final GamePlayerRepository gamePlayerRepository;
    private final PlayerAccountRepository playerAccounts;
    private final PlayerStatsService playerStats;
    private final BattleRepository battleRepository;
    private final BattleSideRepository battleSideRepository;
    private final GalaxyService galaxies;
    private final EmpireService empires;

    public GameService(GameRepository gameRepository,
            GameTypeRepository gameTypeRepository,
            GamePlayerRepository gamePlayerRepository,
            PlayerAccountRepository playerAccounts,
            PlayerStatsService playerStats,
            BattleRepository battleRepository,
            BattleSideRepository battleSideRepository,
            GalaxyService galaxies,
            EmpireService empires) {
        this.galaxies = galaxies;
        this.empires = empires;
        this.battleRepository = battleRepository;
        this.battleSideRepository = battleSideRepository;
        this.playerAccounts = playerAccounts;
        this.playerStats = playerStats;
        this.gameRepository = gameRepository;
        this.gameTypeRepository = gameTypeRepository;
        this.gamePlayerRepository = gamePlayerRepository;
    }

    // ---------- Permisos ----------

    /** El personal ve y usa todos los tipos; los jugadores, solo las pruebas de batalla. */
    private boolean isAllowed(GameType type, boolean staff) {
        return staff || BATTLE_TEST_TYPE_CODE.equals(type.getCode());
    }

    public static boolean isBattleTest(Game game) {
        return BATTLE_TEST_TYPE_CODE.equals(game.getGameType().getCode());
    }

    // ---------- Crear ----------

    @Transactional(readOnly = true)
    public List<GameType> availableTypes(boolean staff) {
        return gameTypeRepository.findAll().stream()
                .filter(t -> isAllowed(t, staff))
                .sorted(Comparator.comparing((GameType t) -> !BATTLE_TEST_TYPE_CODE.equals(t.getCode()))
                        .thenComparing(GameType::getId))
                .toList();
    }

    /** Lo que se juega en la partida, para su nombre: las pruebas de batalla son batallas espaciales. */
    static String gameLabel(GameType type) {
        return BATTLE_TEST_TYPE_CODE.equals(type.getCode()) ? BattleGoal.OPEN_BATTLE.getLabel() : type.getName();
    }

    /** Las pruebas de batalla tienen jugadores, velocidad e inicio fijos: se ignora lo que llegue del formulario. */
    private static void applyTypeRules(CreateGameDTO dto, GameType type) {
        if (BATTLE_TEST_TYPE_CODE.equals(type.getCode())) {
            dto.setMaxPlayers(2);
            dto.setSpeedFactor(BATTLE_TEST_SPEED);
            dto.setStartDelayHours(0);
        }
    }

    @Transactional(readOnly = true)
    public List<String> validate(CreateGameDTO dto, boolean staff) {
        List<String> errors = new ArrayList<>();

        GameType type = gameTypeRepository.findById(dto.getGameTypeId()).orElse(null);
        if (type == null) {
            errors.add("El tipo de partida no existe.");
            return errors;
        }
        if (!isAllowed(type, staff)) {
            // TODO: comprobar aquí el derecho de acceso cuando existan los pagos
            errors.add("No tienes acceso a este tipo de partida.");
            return errors;
        }
        applyTypeRules(dto, type);
        if (dto.getMaxPlayers() < type.getMinPlayers() || dto.getMaxPlayers() > type.getMaxPlayersLimit()) {
            errors.add("El número de jugadores debe estar entre " + type.getMinPlayers()
                    + " y " + type.getMaxPlayersLimit() + ".");
        }
        if (dto.getSpeedFactor() < 1.0 || dto.getSpeedFactor() > type.getMaxSpeedFactor()) {
            errors.add("La velocidad debe estar entre x1 y x" + type.getMaxSpeedFactor() + ".");
        }
        if (type.getColony().allowsOptions() && (dto.getDurationCycles() == null
                || !ColonyRules.validDuration(dto.getDurationCycles()))) {
            errors.add("La duración debe estar entre " + ColonyRules.MIN_DURATION_CYCLES + " y "
                    + ColonyRules.MAX_DURATION_CYCLES + " ciclos.");
        }
        if (errors.isEmpty()) {
            errors.addAll(galaxies.problems(type, dto.getMaxPlayers()));
        }
        return errors;
    }

    /** Crea la partida con su creador dentro y, si su tipo tiene mapa, lo genera (para todas sus plazas). */
    @Transactional
    public Game createGame(CreateGameDTO dto, Long creatorUserId) {
        Instant now = Instant.now();
        GameType type = gameTypeRepository.findById(dto.getGameTypeId())
                .orElseThrow(() -> new IllegalStateException("El tipo de partida no existe."));
        applyTypeRules(dto, type);

        Game game = new Game();
        game.setName(PlaceNames.game(gameLabel(type), java.util.concurrent.ThreadLocalRandom.current()));
        game.setGameType(type);
        game.setObjective(type.getObjective().copy());   // las del tipo (aquí se aplicarán las opciones elegidas)
        game.setColony(colonyRules(type, dto));
        game.setCreatedById(creatorUserId);
        game.setMaxPlayers(dto.getMaxPlayers());
        game.setSpeedFactor(dto.getSpeedFactor());
        game.setCreatedAt(now);
        game.setStartsAt(now.plus(Duration.ofHours(dto.getStartDelayHours())));
        game.setClockRealAt(now);
        Game saved = gameRepository.save(game);

        // El creador entra automáticamente (siempre hay hueco: maxPlayers >= 1)
        GamePlayer creator = new GamePlayer();
        creator.setGame(saved);
        creator.setUserId(creatorUserId);
        gamePlayerRepository.save(creator);

        galaxies.generateFor(saved);
        return saved;
    }

    /** Reglas de colonias de la partida: las del tipo con las opciones elegidas (solo las que el tipo deja). */
    static ColonyRules colonyRules(GameType type, CreateGameDTO dto) {
        ColonyRules rules = type.getColony().copy();
        if (rules.allowsOptions() && dto.getDurationCycles() != null
                && ColonyRules.validDuration(dto.getDurationCycles())) {
            rules.setDurationCycles(dto.getDurationCycles());
        }
        return rules;
    }

    // ---------- Unirse ----------

    /**
     * Valida y une en una sola transacción, con la partida bloqueada, para que dos
     * personas
     * no ocupen a la vez la última plaza. Devuelve los errores (lista vacía =
     * éxito).
     * En las partidas de colonias el jugador elige después su sector inicial en el mapa (EmpireService).
     */
    @Transactional
    public List<String> join(Long gameId, Long userId, boolean staff) {
        Game game = gameRepository.findByIdForUpdate(gameId).orElse(null);
        if (game == null) {
            return List.of("La partida no existe.");
        }
        if (!isAllowed(game.getGameType(), staff)) {
            return List.of("No tienes acceso a esta partida.");
        }
        if (game.getStatus() == GameStatus.FINISHED) {
            return List.of("La partida ya ha terminado.");
        }
        if (gamePlayerRepository.existsByGameIdAndUserId(gameId, userId)) {
            return List.of("Ya estás en esta partida.");
        }
        if (gamePlayerRepository.countByGameId(gameId) >= game.getMaxPlayers()) {
            return List.of("La partida está completa.");
        }

        GamePlayer player = new GamePlayer();
        player.setGame(game);
        player.setUserId(userId);
        gamePlayerRepository.save(player);

        // Pruebas de batalla: empieza en cuanto se une el segundo jugador (la primera batalla la crea el tic).
        if (isBattleTest(game) && game.getStatus() == GameStatus.LOBBY
                && gamePlayerRepository.countByGameId(gameId) >= game.getGameType().getMinPlayers()) {
            game.start(Instant.now());
        }
        return List.of();
    }

    // ---------- Listado ----------

    @Transactional(readOnly = true)
    public List<GameSummary> listGames(Long userId, boolean staff) {
        List<Game> games = gameRepository.findByStatusInOrderByCreatedAtDesc(
                List.of(GameStatus.LOBBY, GameStatus.RUNNING)).stream()
                .filter(g -> isAllowed(g.getGameType(), staff))
                .toList();
        if (games.isEmpty()) {
            return List.of();
        }

        List<Long> ids = games.stream().map(Game::getId).toList();
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : gamePlayerRepository.countPlayersByGameIds(ids)) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        Set<Long> joinedIds = new HashSet<>(gamePlayerRepository.findGameIdsByUserId(userId));

        ZoneId zone = ZoneId.systemDefault();
        return games.stream().map(g -> {
            long players = counts.getOrDefault(g.getId(), 0L);
            boolean joined = joinedIds.contains(g.getId());
            return new GameSummary(
                    g.getId(),
                    g.getName(),
                    g.getGameType().getName(),
                    g.getStatus(),
                    players,
                    g.getMaxPlayers(),
                    g.getSpeedFactor(),
                    LocalDateTime.ofInstant(g.getStartsAt(), zone),
                    joined,
                    !joined && players < g.getMaxPlayers(),
                    staff && !joined);
        }).toList();
    }

    /** Si la partida tiene mapa (es de colonias). */
    @Transactional(readOnly = true)
    public boolean hasMap(Long gameId) {
        return gameRepository.findById(gameId).map(g -> g.getColony().hasMap()).orElse(false);
    }

    /** Si el usuario es jugador de la partida. */
    @Transactional(readOnly = true)
    public boolean isPlayer(Long gameId, Long userId) {
        return gamePlayerRepository.existsByGameIdAndUserId(gameId, userId);
    }

    /**
     * Vacío si la partida no existe o el usuario no participa en ella. El personal (moderadores y master) puede verla
     * aunque no juegue: entra como espectador.
     */
    @Transactional(readOnly = true)
    public Optional<GameView> getGameView(Long gameId, Long userId, boolean staff) {
        boolean player = gamePlayerRepository.existsByGameIdAndUserId(gameId, userId);
        if (!player && !staff) {
            return Optional.empty();
        }
        return gameRepository.findById(gameId).map(g -> {
            List<GameView.PlayerScore> scores = new ArrayList<>();
            String winner = null;
            for (GamePlayer p : gamePlayerRepository.findByGameIdOrderById(g.getId())) {
                String name = playerName(p.getUserId());
                scores.add(new GameView.PlayerScore(name, p.getBattleWins(), p.getUserId().equals(userId),
                        playerStats.record(p.getUserId())));
                if (p.getUserId().equals(g.getWinnerUserId())) {
                    winner = name;
                }
            }
            return new GameView(
                    g.getId(),
                    g.getName(),
                    g.getStatus(),
                    g.getSpeedFactor(),
                    g.currentGameSeconds(Instant.now()),
                    LocalDateTime.ofInstant(g.getStartsAt(), ZoneId.systemDefault()),
                    isBattleTest(g),
                    BATTLE_TEST_BEST_OF,
                    scores,
                    winner,
                    !player,
                    battleResults(g.getId()),
                    GalaxyService.hasMap(g.getGameType()),
                    g.getColony().hasMap() ? ImperialCalendar.date(g.currentGameSeconds(Instant.now())) : null);
        });
    }

    /**
     * Batallas de la partida, de la primera a la última: los dos jugadores (en el orden en que se unieron) y el
     * ganador, "Empate" o "En curso". El bot sale como "Bot".
     */
    private List<GameView.BattleResult> battleResults(Long gameId) {
        List<Long> order = gamePlayerRepository.findByGameIdOrderById(gameId).stream()
                .map(GamePlayer::getUserId).toList();
        List<GameView.BattleResult> result = new ArrayList<>();
        int number = 0;
        for (Battle b : battleRepository.findByGameIdOrderByIdAsc(gameId)) {
            number++;
            List<BattleSide> sides = new ArrayList<>(battleSideRepository.findByBattleId(b.getId()));
            // Primero el jugador que entró antes en la partida, para que cada uno quede siempre en su lado.
            sides.sort(Comparator.comparingInt((BattleSide s) -> s.getUserId() == null ? Integer.MAX_VALUE
                    : order.indexOf(s.getUserId()) < 0 ? Integer.MAX_VALUE - 1 : order.indexOf(s.getUserId()))
                    .thenComparing(BattleSide::getId));
            String left = sides.isEmpty() ? "—" : sideName(sides.get(0));
            String right = sides.size() < 2 ? "—" : sideName(sides.get(1));
            String winner;
            boolean finished = b.getStatus() == BattleStatus.FINISHED;
            if (!finished) {
                winner = "En curso";
            } else if (b.getWinnerRole() == null) {
                winner = "Empate";
            } else {
                winner = sides.stream().filter(s -> s.getSideRole() == b.getWinnerRole()).findFirst()
                        .map(this::sideName).orElse("—");
            }
            result.add(new GameView.BattleResult(number, b.getGoal().getLabel(), b.getName(), left, right, winner, finished,
                    finished && b.getWinnerRole() == null));
        }
        return result;
    }

    private String sideName(BattleSide side) {
        return side.getUserId() == null ? "Bot" : playerName(side.getUserId());
    }

    private String playerName(Long userId) {
        return playerAccounts.findById(userId).map(PlayerAccount::getUsername).orElse("Jugador " + userId);
    }
    // ---------- Ciclo de vida (lo llama el scheduler) ----------

    @Transactional
    public int startDueGames(Instant now) {
        List<Game> due = gameRepository.findByStatusAndStartsAtLessThanEqual(GameStatus.LOBBY, now);
        int started = 0;
        for (Game game : due) {
            long players = gamePlayerRepository.countByGameId(game.getId());
            if (players >= game.getGameType().getMinPlayers()) {
                empires.assignRemaining(game, now); // colonias: sector para quien no lo eligió
                game.start(now); // el reloj de juego arranca en 0
                started++;
            }
        }
        return started;
    }
}