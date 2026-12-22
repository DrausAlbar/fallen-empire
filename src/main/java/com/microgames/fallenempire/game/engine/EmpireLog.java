package com.microgames.fallenempire.game.engine;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.rules.ImperialCalendar;

/**
 * Registro de sucesos de cada imperio: las mecánicas escriben aquí sus informes y avisos; el jugador los lee en la
 * pantalla del registro (al abrirla, quedan vistos).
 */
@Component
public class EmpireLog {

    /** Sucesos que se enseñan como mucho (los más recientes). */
    public static final int SHOWN = 200;

    private final EmpireLogRepository entries;
    private final GamePlayerRepository players;

    public EmpireLog(EmpireLogRepository entries, GamePlayerRepository players) {
        this.entries = entries;
        this.players = players;
    }

    /** El registro de un usuario en una partida (y lo marca visto), o vacío si no juega en ella. */
    @Transactional
    public Optional<List<Line>> readAll(long gameId, long userId) {
        return players.findByGameIdAndUserId(gameId, userId).map(this::readAll);
    }

    /** Sucesos sin ver de un usuario en una partida. */
    @Transactional(readOnly = true)
    public long unseen(long gameId, long userId) {
        return players.findByGameIdAndUserId(gameId, userId).map(this::unseen).orElse(0L);
    }

    public EmpireLogEntry add(Game game, GamePlayer player, long atGameSeconds, LogKind kind, String title,
                              String text) {
        return entries.save(new EmpireLogEntry(game, player, atGameSeconds, kind, title, text));
    }

    /** Sucesos sin ver de un jugador. */
    public long unseen(GamePlayer player) {
        return entries.countByPlayerIdAndSeen(player.getId(), false);
    }

    /** Los sucesos de un jugador, del más reciente al más antiguo, y los marca vistos. */
    public List<Line> readAll(GamePlayer player) {
        List<EmpireLogEntry> all = entries.findByPlayerIdOrderByIdDesc(player.getId());
        List<Line> out = all.stream().limit(SHOWN).map(e -> new Line(ImperialCalendar.date(e.getAtGameSeconds()),
                e.getKind().name().toLowerCase(), e.getKind().getLabel(), e.getTitle(), e.getText(), !e.isSeen()))
                .toList();
        all.stream().filter(e -> !e.isSeen()).forEach(e -> e.setSeen(true));
        return out;
    }

    /** Un suceso para la pantalla: fecha imperial, clase (CSS y texto), título, texto y si es nuevo. */
    public record Line(String date, String kind, String kindLabel, String title, String text, boolean fresh) {
    }
}