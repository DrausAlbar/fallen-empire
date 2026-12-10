package com.microgames.fallenempire.game.services;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

@Service
public class GameService {

    public static final String TEST_TYPE_CODE = "TEST";

    private final GameRepository gameRepository;
    private final GameTypeRepository gameTypeRepository;
    private final GamePlayerRepository gamePlayerRepository;

    public GameService(GameRepository gameRepository,
            GameTypeRepository gameTypeRepository,
            GamePlayerRepository gamePlayerRepository) {
        this.gameRepository = gameRepository;
        this.gameTypeRepository = gameTypeRepository;
        this.gamePlayerRepository = gamePlayerRepository;
    }

    // ---------- Permisos ----------

    /**
     * Un tipo de pago solo se permite al personal, y solo el tipo TEST por ahora.
     */
    private boolean isAllowed(GameType type, boolean staff) {
        return !type.isPremium() || (staff && TEST_TYPE_CODE.equals(type.getCode()));
    }

    // ---------- Crear ----------

    @Transactional(readOnly = true)
    public List<GameType> availableTypes(boolean staff) {
        return staff
                ? gameTypeRepository.findByPremiumFalseOrCode(TEST_TYPE_CODE)
                : gameTypeRepository.findByPremiumFalse();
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
        if (dto.getMaxPlayers() < type.getMinPlayers() || dto.getMaxPlayers() > type.getMaxPlayersLimit()) {
            errors.add("El número de jugadores debe estar entre " + type.getMinPlayers()
                    + " y " + type.getMaxPlayersLimit() + ".");
        }
        if (dto.getSpeedFactor() < 1.0 || dto.getSpeedFactor() > type.getMaxSpeedFactor()) {
            errors.add("La velocidad debe estar entre x1 y x" + type.getMaxSpeedFactor() + ".");
        }
        return errors;
    }

    /** Fase 2: aquí se llamará al generador del mapa. */
    @Transactional
    public Game createGame(CreateGameDTO dto, Long creatorUserId) {
        Instant now = Instant.now();

        Game game = new Game();
        game.setName(dto.getName().trim());
        game.setGameType(gameTypeRepository.getReferenceById(dto.getGameTypeId()));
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

        return saved;
    }

    // ---------- Unirse ----------

    /**
     * Valida y une en una sola transacción, con la partida bloqueada, para que dos
     * personas
     * no ocupen a la vez la última plaza. Devuelve los errores (lista vacía =
     * éxito).
     * Fase 2: recibirá el sector elegido y asignará el planeta inicial aquí mismo.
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
        return List.of();
    }

    // ---------- Listado ----------

    @Transactional(readOnly = true)
    public List<GameSummary> listGames(Long userId) {
        List<Game> games = gameRepository.findByStatusInOrderByCreatedAtDesc(
                List.of(GameStatus.LOBBY, GameStatus.RUNNING));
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
                    !joined && players < g.getMaxPlayers());
        }).toList();
    }

    /** Vacío si la partida no existe o el usuario no participa en ella. */
    @Transactional(readOnly = true)
    public Optional<GameView> getGameView(Long gameId, Long userId) {
        if (!gamePlayerRepository.existsByGameIdAndUserId(gameId, userId)) {
            return Optional.empty();
        }
        return gameRepository.findById(gameId).map(g -> new GameView(
                g.getId(),
                g.getName(),
                g.getStatus(),
                g.getSpeedFactor(),
                g.currentGameSeconds(Instant.now()),
                LocalDateTime.ofInstant(g.getStartsAt(), ZoneId.systemDefault())));
    }
    // ---------- Ciclo de vida (lo llama el scheduler) ----------

    @Transactional
    public int startDueGames(Instant now) {
        List<Game> due = gameRepository.findByStatusAndStartsAtLessThanEqual(GameStatus.LOBBY, now);
        int started = 0;
        for (Game game : due) {
            long players = gamePlayerRepository.countByGameId(game.getId());
            if (players >= game.getGameType().getMinPlayers()) {
                game.start(now); // el reloj de juego arranca en 0
                started++;
            }
        }
        return started;
    }
}