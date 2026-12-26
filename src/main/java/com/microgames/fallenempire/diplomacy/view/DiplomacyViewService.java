package com.microgames.fallenempire.diplomacy.view;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.diplomacy.Alliance;
import com.microgames.fallenempire.diplomacy.AllianceMember;
import com.microgames.fallenempire.diplomacy.AllianceMemberRepository;
import com.microgames.fallenempire.diplomacy.Diplomacy;
import com.microgames.fallenempire.diplomacy.Treaty;
import com.microgames.fallenempire.diplomacy.TreatyRepository;
import com.microgames.fallenempire.diplomacy.rules.DiplomacyRules;
import com.microgames.fallenempire.diplomacy.rules.Relations;
import com.microgames.fallenempire.diplomacy.rules.TreatyType;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.player.PlayerAccount;
import com.microgames.fallenempire.player.PlayerAccountRepository;

/**
 * Pantalla de diplomacia (paso 11): los demás jugadores con su relación, las propuestas recibidas y enviadas, los
 * tratados en vigor y la alianza del jugador con sus invitaciones.
 */
@Service
public class DiplomacyViewService {

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final EmpireRepository empires;
    private final TreatyRepository treaties;
    private final AllianceMemberRepository members;
    private final Diplomacy diplomacy;
    private final PlayerAccountRepository accounts;

    public DiplomacyViewService(GameRepository games, GamePlayerRepository players, EmpireRepository empires,
                                TreatyRepository treaties, AllianceMemberRepository members, Diplomacy diplomacy,
                                PlayerAccountRepository accounts) {
        this.games = games;
        this.players = players;
        this.empires = empires;
        this.treaties = treaties;
        this.members = members;
        this.diplomacy = diplomacy;
        this.accounts = accounts;
    }

    /** Cabecera: la partida y si ya ha empezado (la página lleva además el marco de la web de colonias, DomainFrame). */
    public record Head(long gameId, String gameName, String date, long credits, boolean running) {
    }

    /** Otro jugador: su alianza, cómo está con el jugador y los tratados que tienen. */
    public record Other(long playerId, String name, String alliance, String relation, String relationKind,
                        List<String> treaties, boolean allied, boolean invitable) {
    }

    /** Propuesta pendiente: recibida (se acepta o rechaza) o enviada (se retira). */
    public record Proposal(long id, String player, String type, String detail, String expires) {
    }

    /** Tratado en vigor, con su estado (guerra por empezar, avisando de su fin…) y si se puede romper. */
    public record TreatyRow(long id, String player, String type, String detail, String status, boolean breakable) {
    }

    public record TypeOption(String value, String label, String description) {
    }

    public record Member(String name, String status, boolean leader) {
    }

    public record AllianceView(String name, String leader, boolean freeTreaties, boolean amLeader, boolean leaving,
                               List<Member> members) {
    }

    public record Invite(long memberId, String alliance, String expires) {
    }

    public record Page(Head head, List<Other> others, List<Proposal> incoming, List<Proposal> outgoing,
                       List<TreatyRow> treaties, AllianceView alliance, List<Invite> invites, List<TypeOption> types,
                       boolean free, int minCycles, int maxCycles, int defaultCycles, int minTribute, int maxTribute,
                       int defaultTribute, String warNotice) {
    }

    @Transactional(readOnly = true)
    public Optional<Page> page(long gameId, long userId) {
        Optional<Game> game = games.findById(gameId).filter(g -> g.getColony().hasMap());
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        Optional<Empire> empire = player.flatMap(p -> empires.findByPlayerId(p.getId()));
        if (game.isEmpty() || empire.isEmpty()) {
            return Optional.empty();
        }
        Game g = game.get();
        long me = player.get().getId();
        long now = g.currentGameSeconds(Instant.now());
        Relations relations = diplomacy.relations(gameId, now);
        Map<Long, String> names = new HashMap<>();
        List<GamePlayer> all = players.findByGameIdOrderById(gameId);
        all.forEach(p -> names.put(p.getId(), name(p)));

        List<AllianceMember> memberships = members.findByAllianceGameIdOrderById(gameId);
        Map<Long, String> allianceName = new HashMap<>();
        for (AllianceMember m : memberships) {
            if (m.counts(now)) {
                allianceName.put(m.getPlayer().getId(), m.getAlliance().getName());
            }
        }
        List<Treaty> live = treaties.findByGameIdOrderById(gameId).stream()
                .filter(t -> t.getStatus() != Treaty.Status.ENDED).toList();
        boolean inAlliance = allianceName.containsKey(me);
        Optional<AllianceMember> mine = memberships.stream()
                .filter(m -> m.getPlayer().getId() == me && m.counts(now)).findFirst();
        boolean amLeader = mine.map(m -> m.getAlliance().getLeader().getId() == me).orElse(false);

        List<Other> others = new ArrayList<>();
        for (GamePlayer p : all) {
            long id = p.getId();
            if (id == me || empires.findByPlayerId(id).isEmpty()) {
                continue;
            }
            List<String> labels = live.stream().filter(t -> t.between(me, id) && t.getStatus() != Treaty.Status.PROPOSED)
                    .map(t -> t.getType().getLabel()).toList();
            String kind = relations.allied(me, id) ? "ally"
                    : relations.hostile(me, id) ? "war"
                    : live.stream().anyMatch(t -> t.between(me, id) && t.getType() == TreatyType.WAR
                            && t.getStatus() == Treaty.Status.ACTIVE) ? "soon" : "neutral";
            String relation = switch (kind) {
                case "ally" -> "Aliado";
                case "war" -> "En guerra";
                case "soon" -> "Guerra declarada";
                default -> "Neutral";
            };
            boolean invitable = amLeader && !allianceName.containsKey(id);
            others.add(new Other(id, names.get(id), allianceName.getOrDefault(id, ""), relation, kind, labels,
                    relations.allied(me, id), invitable));
        }

        List<Proposal> incoming = new ArrayList<>();
        List<Proposal> outgoing = new ArrayList<>();
        List<TreatyRow> rows = new ArrayList<>();
        for (Treaty t : live) {
            if (t.getPlayerA().getId() != me && t.getPlayerB().getId() != me) {
                continue;
            }
            String other = names.getOrDefault(t.other(me).getId(), "?");
            String detail = detail(t, me);
            if (t.getStatus() == Treaty.Status.PROPOSED) {
                long left = t.getProposedAtGameSeconds() + DiplomacyRules.PROPOSAL_TTL_SECONDS - now;
                Proposal p = new Proposal(t.getId(), other, t.getType().getLabel(), detail,
                        ImperialCalendar.duration(Math.max(0, left)));
                (t.getProposedBy() == me ? outgoing : incoming).add(p);
            } else {
                rows.add(new TreatyRow(t.getId(), other, t.getType().getLabel(), detail, status(t, now),
                        t.getStatus() == Treaty.Status.ACTIVE && t.getType().breakable()));
            }
        }

        AllianceView alliance = mine.map(m -> alliance(m.getAlliance(), memberships, names, me, now,
                m.getStatus() == AllianceMember.Status.LEAVING)).orElse(null);
        List<Invite> invites = inAlliance ? List.of() : memberships.stream()
                .filter(m -> m.getStatus() == AllianceMember.Status.INVITED && m.getPlayer().getId() == me)
                .map(m -> new Invite(m.getId(), m.getAlliance().getName(), ImperialCalendar.duration(Math.max(0,
                        m.getSinceGameSeconds() + DiplomacyRules.PROPOSAL_TTL_SECONDS - now))))
                .toList();
        List<TypeOption> types = Arrays.stream(TreatyType.values())
                .map(t -> new TypeOption(t.name(), t.getLabel(), t.getDescription())).toList();
        Head head = new Head(g.getId(), g.getName(), ImperialCalendar.date(now), empire.get().getCredits(),
                g.getStatus() == GameStatus.RUNNING);
        return Optional.of(new Page(head, others, incoming, outgoing, rows, alliance, invites, types,
                relations.effective(me) == me, DiplomacyRules.MIN_NON_AGGRESSION_CYCLES,
                DiplomacyRules.MAX_NON_AGGRESSION_CYCLES, DiplomacyRules.DEFAULT_NON_AGGRESSION_CYCLES,
                DiplomacyRules.MIN_TRIBUTE_PERCENT, DiplomacyRules.MAX_TRIBUTE_PERCENT,
                DiplomacyRules.DEFAULT_TRIBUTE_PERCENT, ImperialCalendar.duration(DiplomacyRules.WAR_NOTICE_SECONDS)));
    }

    /** Lo propio de cada tratado: plazo de la no agresión, tributo y papel en el vasallaje, quién declaró la guerra. */
    static String detail(Treaty t, long me) {
        return switch (t.getType()) {
            case NON_AGGRESSION -> t.getCycles() + " ciclos";
            case VASSALAGE -> (t.getPlayerA().getId() == me ? "eres el protector" : "eres el vasallo")
                    + " · tributo " + t.getTributePercent() + " %";
            case WAR -> t.getProposedBy() == me ? "la declaraste tú" : "te la declararon";
            default -> "";
        };
    }

    /** Estado de un tratado que no es propuesta. */
    static String status(Treaty t, long now) {
        if (t.getStatus() == Treaty.Status.ENDING) {
            return "Roto: deja de valer en " + ImperialCalendar.duration(Math.max(0, t.getEndsAtGameSeconds() - now));
        }
        if (t.getActiveFromGameSeconds() > now) {
            return "Empieza en " + ImperialCalendar.duration(t.getActiveFromGameSeconds() - now);
        }
        if (t.getEndsAtGameSeconds() > 0) {
            return "Termina en " + ImperialCalendar.duration(Math.max(0, t.getEndsAtGameSeconds() - now));
        }
        return "En vigor";
    }

    private static AllianceView alliance(Alliance a, List<AllianceMember> memberships, Map<Long, String> names,
                                         long me, long now, boolean leaving) {
        long leader = a.getLeader().getId();
        List<Member> list = memberships.stream().filter(m -> m.getAlliance().getId().equals(a.getId()))
                .map(m -> new Member(names.getOrDefault(m.getPlayer().getId(), "?"), switch (m.getStatus()) {
                    case INVITED -> "Invitado";
                    case LEAVING -> "Sale en " + ImperialCalendar.duration(Math.max(0, m.getEndsAtGameSeconds() - now));
                    default -> "Miembro";
                }, m.getPlayer().getId() == leader)).toList();
        return new AllianceView(a.getName(), names.getOrDefault(leader, "?"), a.isFreeTreaties(), leader == me,
                leaving, list);
    }

    private String name(GamePlayer p) {
        return accounts.findById(p.getUserId()).map(PlayerAccount::getUsername).orElse("Jugador " + p.getUserId());
    }
}
