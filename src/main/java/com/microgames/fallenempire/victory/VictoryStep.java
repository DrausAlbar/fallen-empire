package com.microgames.fallenempire.victory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.diplomacy.Diplomacy;
import com.microgames.fallenempire.diplomacy.rules.Relations;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.engine.PulseStage;
import com.microgames.fallenempire.game.engine.PulseStep;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.player.PlayerAccount;
import com.microgames.fallenempire.player.PlayerAccountRepository;
import com.microgames.fallenempire.player.PlayerStatsService;
import com.microgames.fallenempire.victory.rules.PointsRules;
import com.microgames.fallenempire.victory.rules.VictoryCondition;
import com.microgames.fallenempire.victory.rules.VictoryConditions;
import com.microgames.fallenempire.victory.rules.VictoryResult;
import com.microgames.fallenempire.victory.rules.VictoryStandings;

/**
 * Victoria (paso 9.3): al final de cada pulso, la condición de victoria de la partida mira la clasificación. Si alguien
 * gana, la partida termina (el motor no hace más pulsos), se guarda el ganador (si es uno solo) y todos reciben la
 * clasificación final en su registro.
 */
@Component
public class VictoryStep implements PulseStep {

    private final EmpireRepository empires;
    private final EmpireLog log;
    private final PlayerAccountRepository accounts;
    private final PlayerStatsService stats;
    private final Diplomacy diplomacy;

    /** Sin diplomacia: cada uno por su cuenta. */
    public VictoryStep(EmpireRepository empires, EmpireLog log, PlayerAccountRepository accounts,
                       PlayerStatsService stats) {
        this(empires, log, accounts, stats, (game, now) -> Relations.none());
    }

    @Autowired
    public VictoryStep(EmpireRepository empires, EmpireLog log, PlayerAccountRepository accounts,
                       PlayerStatsService stats, Diplomacy diplomacy) {
        this.diplomacy = diplomacy;
        this.empires = empires;
        this.log = log;
        this.accounts = accounts;
        this.stats = stats;
    }

    @Override
    public PulseStage stage() {
        return PulseStage.VICTORY;
    }

    @Override
    public String code() {
        return "victoria";
    }

    @Override
    public void run(PulseContext context) {
        Game game = context.game();
        Optional<VictoryCondition> condition = game.getGameType() == null ? Optional.empty()
                : VictoryConditions.forType(game.getGameType().getVictoryType()).filter(VictoryCondition::ready);
        if (condition.isEmpty()) {
            return;
        }
        List<Empire> all = empires.findByGameIdOrderById(game.getId());
        // Una alianza gana junta (paso 11): sus puntos se suman y la representa su imperio de menor id.
        Relations relations = diplomacy.relations(game.getId(), context.atGameSeconds());
        Map<Long, Long> teamOf = teams(all, relations);
        Map<Long, Long> points = new TreeMap<>();
        all.forEach(e -> points.merge(teamOf.get(e.getId()), e.getPoints(), Long::sum));
        List<VictoryStandings.Score> scores = new ArrayList<>();
        points.forEach((team, sum) -> scores.add(new VictoryStandings.Score(team, sum)));
        VictoryResult result = condition.get().evaluate(new VictoryStandings(scores, game.getColony().getPointsGoal(),
                PointsRules.timeUp(context.atGameSeconds(), game.getColony().getDurationCycles())));
        if (!result.decided()) {
            return;
        }
        List<Empire> winners = all.stream().filter(e -> result.winners().contains(teamOf.get(e.getId()))).toList();
        boolean oneTeam = result.winners().size() == 1;
        game.finish(Instant.now());
        game.setWinnerUserId(winners.size() == 1 ? winners.get(0).getPlayer().getUserId() : null);
        record(all, winners, oneTeam);
        String board = standings(all);
        for (Empire e : all) {
            boolean won = winners.contains(e);
            log.add(game, e.getPlayer(), context.atGameSeconds(), won ? LogKind.REPORT : LogKind.ALERT,
                    won ? (winners.size() == 1 ? "Victoria" : oneTeam ? "Victoria de la alianza" : "Victoria compartida")
                            : "Fin de la partida",
                    result.reason() + ". " + board);
        }
    }

    /** Historial (paso 9.4): una victoria para el ganador único; con empate, empate para los ganadores; derrota para el resto. */
    private void record(List<Empire> all, List<Empire> winners, boolean oneTeam) {
        List<Long> users = all.stream().map(e -> e.getPlayer().getUserId()).toList();
        if (winners.size() == 1) {
            stats.recordGame(winners.get(0).getPlayer().getUserId(), users);
            return;
        }
        if (oneTeam) {
            winners.forEach(w -> stats.recordGame(w.getPlayer().getUserId(), List.of(w.getPlayer().getUserId())));
            stats.recordGame(null, all.stream().filter(e -> !winners.contains(e)).map(e -> e.getPlayer().getUserId())
                    .toList());
            return;
        }
        stats.recordGameDraw(winners.stream().map(e -> e.getPlayer().getUserId()).toList());
        stats.recordGame(null, all.stream().filter(e -> !winners.contains(e)).map(e -> e.getPlayer().getUserId())
                .toList());
    }

    /** Equipo de cada imperio (id de imperio → id del imperio que representa a su alianza, o él mismo). */
    static Map<Long, Long> teams(List<Empire> all, Relations relations) {
        Map<Long, Long> byAlliance = new HashMap<>();
        Map<Long, Long> out = new HashMap<>();
        for (Empire e : all) {
            Long alliance = relations.allianceOf(e.getPlayer().getId());
            out.put(e.getId(), alliance == null ? e.getId() : byAlliance.computeIfAbsent(alliance, k -> e.getId()));
        }
        return out;
    }

    /** Clasificación por puntos, para el aviso final. */
    private String standings(List<Empire> all) {
        List<Empire> sorted = new ArrayList<>(all);
        sorted.sort(Comparator.comparingLong(Empire::getPoints).reversed().thenComparing(Empire::getId));
        StringBuilder out = new StringBuilder("Clasificación: ");
        for (int i = 0; i < sorted.size(); i++) {
            Empire e = sorted.get(i);
            out.append(i == 0 ? "" : ", ").append(i + 1).append(". ").append(name(e.getPlayer().getUserId()))
                    .append(" (").append(e.getPoints()).append(")");
        }
        return out.append('.').toString();
    }

    private String name(Long userId) {
        return accounts.findById(userId).map(PlayerAccount::getUsername).orElse("Jugador " + userId);
    }
}
