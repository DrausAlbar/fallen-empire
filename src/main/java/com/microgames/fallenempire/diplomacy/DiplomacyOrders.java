package com.microgames.fallenempire.diplomacy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.diplomacy.rules.DiplomacyRules;
import com.microgames.fallenempire.diplomacy.rules.Relations;
import com.microgames.fallenempire.diplomacy.rules.TreatyType;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.player.PlayerAccount;
import com.microgames.fallenempire.player.PlayerAccountRepository;

/**
 * Órdenes de diplomacia de la pantalla de diplomacia (paso 11): proponer, aceptar, rechazar y romper tratados,
 * declarar la guerra (con los defensores que arrastra) y las alianzas (crear, invitar, entrar, salir, tratados libres).
 */
@Service
public class DiplomacyOrders {

    static final String NO_EMPIRE = "No tienes un Dominio en esa partida.";
    static final String NO_PLAYER = "Ese jugador no está en la partida.";
    static final String NO_TREATY = "Ese tratado no existe o no es tuyo.";
    static final String NOT_YOURS = "Esa propuesta no es para ti.";
    static final String EXPIRED = "Esa propuesta ha caducado.";
    static final String IN_ALLIANCE = "Ya estás en una alianza: sal antes.";
    static final String TARGET_IN_ALLIANCE = "Ese jugador ya está en una alianza.";
    static final String NOT_LEADER = "Solo el líder de la alianza puede hacerlo.";
    static final String NO_ALLIANCE = "No estás en ninguna alianza.";
    static final String NO_INVITE = "Esa invitación no existe.";

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final TreatyRepository treaties;
    private final AllianceRepository alliances;
    private final AllianceMemberRepository members;
    private final EmpireRepository empires;
    private final Diplomacy diplomacy;
    private final EmpireLog log;
    private final PlayerAccountRepository accounts;

    public DiplomacyOrders(GameRepository games, GamePlayerRepository players, TreatyRepository treaties,
                           AllianceRepository alliances, AllianceMemberRepository members, EmpireRepository empires,
                           Diplomacy diplomacy, EmpireLog log, PlayerAccountRepository accounts) {
        this.accounts = accounts;
        this.games = games;
        this.players = players;
        this.treaties = treaties;
        this.alliances = alliances;
        this.members = members;
        this.empires = empires;
        this.diplomacy = diplomacy;
        this.log = log;
    }

    /** Quien da la orden en su partida, en el momento de juego actual. */
    private record Actor(Game game, GamePlayer player, long now, Relations relations) {
    }

    private Optional<Actor> actor(long gameId, long userId) {
        Optional<Game> game = games.findById(gameId);
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        if (game.isEmpty() || player.isEmpty() || empires.findByPlayerId(player.get().getId()).isEmpty()) {
            return Optional.empty();
        }
        long now = game.get().currentGameSeconds(Instant.now());
        return Optional.of(new Actor(game.get(), player.get(), now, diplomacy.relations(gameId, now)));
    }

    /** Quien firma por el otro jugador: él, o el líder de su alianza sin tratados libres. */
    private Optional<GamePlayer> counterpart(Actor a, long targetPlayerId) {
        Optional<GamePlayer> target = players.findById(targetPlayerId)
                .filter(p -> p.getGame().getId().equals(a.game().getId()));
        return target.flatMap(t -> players.findById(a.relations().effective(t.getId())));
    }

    private DiplomacyRules.Situation situation(Actor a, GamePlayer other, TreatyType type) {
        long me = a.player().getId();
        long them = other.getId();
        Relations r = a.relations();
        List<Treaty> between = live(a.game().getId()).stream().filter(t -> t.between(me, them)).toList();
        boolean same = between.stream().anyMatch(t -> t.getType() == type);
        boolean atWar = between.stream().anyMatch(t -> t.getType() == TreatyType.WAR && t.getStatus() != Treaty.Status.PROPOSED);
        boolean blocked = between.stream().anyMatch(t -> t.getType().blocksWar()
                && t.getStatus() != Treaty.Status.PROPOSED && t.inForce(a.now()));
        return new DiplomacyRules.Situation(me == them, r.effective(me) == me, r.allied(me, them),
                r.protectorOf(me) != null, same, atWar, blocked);
    }

    /** Tratados que no han terminado (propuestos, en vigor, avisando o la guerra aún sin empezar). */
    private List<Treaty> live(long gameId) {
        return treaties.findByGameIdOrderById(gameId).stream().filter(t -> t.getStatus() != Treaty.Status.ENDED)
                .toList();
    }

    @Transactional
    public List<String> propose(long gameId, long userId, long targetPlayerId, TreatyType type, int cycles,
                                int tribute, boolean asProtector) {
        Optional<Actor> found = actor(gameId, userId);
        if (found.isEmpty()) {
            return List.of(NO_EMPIRE);
        }
        Actor a = found.get();
        Optional<GamePlayer> other = counterpart(a, targetPlayerId);
        if (other.isEmpty()) {
            return List.of(NO_PLAYER);
        }
        if (type == TreatyType.WAR) {
            return declareWar(gameId, userId, targetPlayerId);
        }
        List<String> errors = DiplomacyRules.propose(type, situation(a, other.get(), type), cycles, tribute);
        if (!errors.isEmpty()) {
            return errors;
        }
        boolean meFirst = type != TreatyType.VASSALAGE || asProtector;
        Treaty t = new Treaty(a.game(), meFirst ? a.player() : other.get(), meFirst ? other.get() : a.player(), type,
                a.player().getId(), a.now());
        t.setCycles(type == TreatyType.NON_AGGRESSION ? cycles : 0);
        t.setTributePercent(type == TreatyType.VASSALAGE ? tribute : 0);
        treaties.save(t);
        log.add(a.game(), other.get(), a.now(), LogKind.REPORT, "Propuesta de " + type.getLabel(),
                name(a.player()) + " te propone un tratado de " + type.getLabel() + ".");
        return List.of();
    }

    @Transactional
    public List<String> accept(long gameId, long userId, long treatyId) {
        Optional<Actor> found = actor(gameId, userId);
        if (found.isEmpty()) {
            return List.of(NO_EMPIRE);
        }
        Actor a = found.get();
        Optional<Treaty> treaty = treaties.findById(treatyId).filter(t -> t.getGame().getId().equals(gameId)
                && t.getStatus() == Treaty.Status.PROPOSED);
        if (treaty.isEmpty()) {
            return List.of(NO_TREATY);
        }
        Treaty t = treaty.get();
        long me = a.player().getId();
        if (!t.between(me, t.getProposedBy()) || t.getProposedBy() == me) {
            return List.of(NOT_YOURS);
        }
        if (a.now() - t.getProposedAtGameSeconds() > DiplomacyRules.PROPOSAL_TTL_SECONDS) {
            return List.of(EXPIRED);
        }
        GamePlayer other = t.other(me);
        DiplomacyRules.Situation s = situation(a, other, t.getType());
        DiplomacyRules.Situation check = new DiplomacyRules.Situation(s.self(), s.free(), s.allied(), s.vassal(),
                false, s.atWar(), s.warBlocked());
        List<String> errors = DiplomacyRules.propose(t.getType(), check, Math.max(t.getCycles(),
                DiplomacyRules.MIN_NON_AGGRESSION_CYCLES), Math.max(t.getTributePercent(), DiplomacyRules.MIN_TRIBUTE_PERCENT));
        if (!errors.isEmpty()) {
            return errors;
        }
        if (t.getType() == TreatyType.PEACE) {
            live(gameId).stream().filter(w -> w.getType() == TreatyType.WAR && w.between(me, other.getId()))
                    .forEach(Treaty::end);
        }
        long endsAt = t.getType() == TreatyType.NON_AGGRESSION
                ? a.now() + (long) t.getCycles() * ImperialCalendar.CYCLE_SECONDS
                : 0;
        t.activate(a.now(), endsAt);
        log.add(a.game(), other, a.now(), LogKind.REPORT, "Tratado de " + t.getType().getLabel(),
                name(a.player()) + " acepta el tratado de " + t.getType().getLabel() + ".");
        return List.of();
    }

    /** Rechazar una propuesta recibida o retirar una propia. */
    @Transactional
    public List<String> reject(long gameId, long userId, long treatyId) {
        Optional<Actor> found = actor(gameId, userId);
        if (found.isEmpty()) {
            return List.of(NO_EMPIRE);
        }
        Actor a = found.get();
        long me = a.player().getId();
        Optional<Treaty> treaty = treaties.findById(treatyId).filter(t -> t.getGame().getId().equals(gameId)
                && t.getStatus() == Treaty.Status.PROPOSED
                && (t.getPlayerA().getId() == me || t.getPlayerB().getId() == me));
        if (treaty.isEmpty()) {
            return List.of(NO_TREATY);
        }
        Treaty t = treaty.get();
        if (t.getProposedBy() != me) {
            log.add(a.game(), t.other(me), a.now(), LogKind.REPORT, "Propuesta rechazada",
                    name(a.player()) + " rechaza tu propuesta de " + t.getType().getLabel() + ".");
        }
        treaties.delete(t);
        return List.of();
    }

    @Transactional
    public List<String> declareWar(long gameId, long userId, long targetPlayerId) {
        Optional<Actor> found = actor(gameId, userId);
        if (found.isEmpty()) {
            return List.of(NO_EMPIRE);
        }
        Actor a = found.get();
        Optional<GamePlayer> other = counterpart(a, targetPlayerId);
        if (other.isEmpty()) {
            return List.of(NO_PLAYER);
        }
        List<String> errors = DiplomacyRules.declareWar(situation(a, other.get(), TreatyType.WAR));
        if (!errors.isEmpty()) {
            return errors;
        }
        long from = a.now() + DiplomacyRules.WAR_NOTICE_SECONDS;
        war(a, a.player(), other.get(), from);
        String when = " La guerra empieza dentro de " + DiplomacyRules.WAR_NOTICE_SECONDS / 3600 + " jornada.";
        broadcast(a, "Declaración de guerra", name(a.player()) + " declara la guerra a " + name(other.get()) + "." + when);
        for (GamePlayer d : defenders(a, other.get())) {
            if (d.getId().equals(a.player().getId()) || a.relations().allied(d.getId(), a.player().getId())) {
                continue;
            }
            DiplomacyRules.Situation s = situation(a, d, TreatyType.WAR);
            if (s.atWar()) {
                continue;
            }
            if (s.warBlocked()) {
                log.add(a.game(), d, a.now(), LogKind.ALERT, "No puedes defender a " + name(other.get()),
                        "Tienes un tratado con " + name(a.player()) + " que impide la guerra.");
                continue;
            }
            war(a, d, a.player(), from);
            broadcast(a, "Entra en la guerra", name(d) + " defiende a " + name(other.get()) + " y entra en guerra con "
                    + name(a.player()) + ".");
        }
        empires.findByPlayerId(a.player().getId()).filter(e -> e.getProtectedUntilGameSeconds() > a.now())
                .ifPresent(e -> {
                    e.setProtectedUntilGameSeconds(a.now());
                    log.add(a.game(), a.player(), a.now(), LogKind.ALERT, "Pierdes la protección de novato",
                            "Has declarado una guerra: tu Dominio ya no está protegido.");
                });
        return List.of();
    }

    private void war(Actor a, GamePlayer by, GamePlayer against, long from) {
        Treaty t = new Treaty(a.game(), by, against, TreatyType.WAR, by.getId(), a.now());
        t.activate(from, 0);
        treaties.save(t);
    }

    /** Quienes defienden a un jugador: su alianza, su defensa mutua y su protector (quien firma por cada uno). */
    private Set<GamePlayer> defenders(Actor a, GamePlayer target) {
        Relations r = a.relations();
        Set<Long> ids = new LinkedHashSet<>();
        Long alliance = r.allianceOf(target.getId());
        for (AllianceMember m : members.findByAllianceGameIdOrderById(a.game().getId())) {
            if (alliance != null && m.counts(a.now()) && alliance.equals(m.getAlliance().getId())) {
                ids.add(r.effective(m.getPlayer().getId()));
            }
        }
        for (Treaty t : live(a.game().getId())) {
            if (t.getType() == TreatyType.MUTUAL_DEFENSE && t.inForce(a.now())
                    && (t.getPlayerA().getId().equals(target.getId()) || t.getPlayerB().getId().equals(target.getId()))) {
                ids.add(t.other(target.getId()).getId());
            }
        }
        Long protector = r.protectorOf(target.getId());
        if (protector != null) {
            ids.add(protector);
        }
        ids.remove(target.getId());
        Set<GamePlayer> out = new LinkedHashSet<>();
        ids.forEach(id -> players.findById(id).ifPresent(out::add));
        return out;
    }

    @Transactional
    public List<String> breakTreaty(long gameId, long userId, long treatyId) {
        Optional<Actor> found = actor(gameId, userId);
        if (found.isEmpty()) {
            return List.of(NO_EMPIRE);
        }
        Actor a = found.get();
        long me = a.player().getId();
        Optional<Treaty> treaty = treaties.findById(treatyId).filter(t -> t.getGame().getId().equals(gameId)
                && t.getStatus() == Treaty.Status.ACTIVE
                && (t.getPlayerA().getId() == me || t.getPlayerB().getId() == me));
        if (treaty.isEmpty()) {
            return List.of(NO_TREATY);
        }
        Treaty t = treaty.get();
        if (!t.getType().breakable()) {
            return List.of(DiplomacyRules.NOT_BREAKABLE);
        }
        if (a.relations().effective(me) != me) {
            return List.of(DiplomacyRules.NOT_FREE);
        }
        t.breakOff(me, a.now() + DiplomacyRules.BREAK_NOTICE_SECONDS);
        broadcast(a, "Tratado roto", name(a.player()) + " rompe el tratado de " + t.getType().getLabel() + " con "
                + name(t.other(me)) + ". Deja de valer dentro de " + DiplomacyRules.BREAK_NOTICE_SECONDS / 3600
                + " jornada.");
        return List.of();
    }

    // ---------- Alianzas ----------

    private Optional<AllianceMember> membership(long gameId, long playerId, long now) {
        return members.findByAllianceGameIdOrderById(gameId).stream()
                .filter(m -> m.getPlayer().getId().equals(playerId) && m.counts(now)).findFirst();
    }

    @Transactional
    public List<String> createAlliance(long gameId, long userId, String name, boolean freeTreaties) {
        Optional<Actor> found = actor(gameId, userId);
        if (found.isEmpty()) {
            return List.of(NO_EMPIRE);
        }
        Actor a = found.get();
        List<String> errors = new ArrayList<>(DiplomacyRules.allianceName(name));
        if (membership(gameId, a.player().getId(), a.now()).isPresent()) {
            errors.add(IN_ALLIANCE);
        }
        if (!errors.isEmpty()) {
            return errors;
        }
        Alliance alliance = alliances.save(new Alliance(a.game(), name.trim(), a.player(), freeTreaties, a.now()));
        members.save(new AllianceMember(alliance, a.player(), AllianceMember.Status.MEMBER, a.now()));
        broadcast(a, "Nueva alianza", name(a.player()) + " funda la alianza " + alliance.getName() + ".");
        return List.of();
    }

    @Transactional
    public List<String> invite(long gameId, long userId, long targetPlayerId) {
        Optional<Actor> found = actor(gameId, userId);
        if (found.isEmpty()) {
            return List.of(NO_EMPIRE);
        }
        Actor a = found.get();
        Optional<AllianceMember> mine = membership(gameId, a.player().getId(), a.now());
        if (mine.isEmpty()) {
            return List.of(NO_ALLIANCE);
        }
        Alliance alliance = mine.get().getAlliance();
        if (!alliance.getLeader().getId().equals(a.player().getId())) {
            return List.of(NOT_LEADER);
        }
        Optional<GamePlayer> target = players.findById(targetPlayerId)
                .filter(p -> p.getGame().getId().equals(gameId) && !p.getId().equals(a.player().getId()));
        if (target.isEmpty()) {
            return List.of(NO_PLAYER);
        }
        if (membership(gameId, targetPlayerId, a.now()).isPresent()) {
            return List.of(TARGET_IN_ALLIANCE);
        }
        boolean invited = members.findByAllianceGameIdOrderById(gameId).stream().anyMatch(m ->
                m.getStatus() == AllianceMember.Status.INVITED && m.getPlayer().getId().equals(targetPlayerId)
                        && m.getAlliance().getId().equals(alliance.getId()));
        if (!invited) {
            members.save(new AllianceMember(alliance, target.get(), AllianceMember.Status.INVITED, a.now()));
            log.add(a.game(), target.get(), a.now(), LogKind.REPORT, "Invitación a " + alliance.getName(),
                    name(a.player()) + " te invita a su alianza " + alliance.getName() + ".");
        }
        return List.of();
    }

    @Transactional
    public List<String> answerInvite(long gameId, long userId, long memberId, boolean accept) {
        Optional<Actor> found = actor(gameId, userId);
        if (found.isEmpty()) {
            return List.of(NO_EMPIRE);
        }
        Actor a = found.get();
        Optional<AllianceMember> invite = members.findById(memberId).filter(m ->
                m.getStatus() == AllianceMember.Status.INVITED && m.getPlayer().getId().equals(a.player().getId()));
        if (invite.isEmpty()) {
            return List.of(NO_INVITE);
        }
        if (!accept) {
            members.delete(invite.get());
            return List.of();
        }
        if (a.now() - invite.get().getSinceGameSeconds() > DiplomacyRules.PROPOSAL_TTL_SECONDS) {
            members.delete(invite.get());
            return List.of(EXPIRED);
        }
        if (membership(gameId, a.player().getId(), a.now()).isPresent()) {
            return List.of(IN_ALLIANCE);
        }
        AllianceMember m = invite.get();
        m.join(a.now());
        Alliance alliance = m.getAlliance();
        List<Long> fellows = members.findByAllianceGameIdOrderById(gameId).stream()
                .filter(x -> x.getAlliance().getId().equals(alliance.getId()) && x.counts(a.now()))
                .map(x -> x.getPlayer().getId()).toList();
        live(gameId).stream().filter(t -> t.getType() == TreatyType.WAR
                && fellows.stream().anyMatch(f -> !f.equals(a.player().getId()) && t.between(a.player().getId(), f)))
                .forEach(Treaty::end);
        members.findByAllianceGameIdOrderById(gameId).stream()
                .filter(x -> x.getStatus() == AllianceMember.Status.INVITED && x.getPlayer().getId().equals(a.player().getId()))
                .forEach(members::delete);
        broadcast(a, "Alianza " + alliance.getName(), name(a.player()) + " entra en la alianza " + alliance.getName() + ".");
        return List.of();
    }

    @Transactional
    public List<String> leave(long gameId, long userId) {
        Optional<Actor> found = actor(gameId, userId);
        if (found.isEmpty()) {
            return List.of(NO_EMPIRE);
        }
        Actor a = found.get();
        Optional<AllianceMember> mine = membership(gameId, a.player().getId(), a.now())
                .filter(m -> m.getStatus() == AllianceMember.Status.MEMBER);
        if (mine.isEmpty()) {
            return List.of(NO_ALLIANCE);
        }
        mine.get().leave(a.now() + DiplomacyRules.BREAK_NOTICE_SECONDS);
        broadcast(a, "Sale de la alianza", name(a.player()) + " sale de la alianza " + mine.get().getAlliance().getName()
                + ". Deja de contar dentro de " + DiplomacyRules.BREAK_NOTICE_SECONDS / 3600 + " jornada.");
        return List.of();
    }

    @Transactional
    public List<String> setFreeTreaties(long gameId, long userId, boolean free) {
        Optional<Actor> found = actor(gameId, userId);
        if (found.isEmpty()) {
            return List.of(NO_EMPIRE);
        }
        Actor a = found.get();
        Optional<AllianceMember> mine = membership(gameId, a.player().getId(), a.now());
        if (mine.isEmpty()) {
            return List.of(NO_ALLIANCE);
        }
        Alliance alliance = mine.get().getAlliance();
        if (!alliance.getLeader().getId().equals(a.player().getId())) {
            return List.of(NOT_LEADER);
        }
        alliance.setFreeTreaties(free);
        return List.of();
    }

    /** Aviso a todos los jugadores de la partida. */
    private void broadcast(Actor a, String title, String text) {
        for (GamePlayer p : players.findByGameIdOrderById(a.game().getId())) {
            log.add(a.game(), p, a.now(), LogKind.REPORT, title, text);
        }
    }

    private String name(GamePlayer p) {
        return accounts.findById(p.getUserId()).map(PlayerAccount::getUsername).orElse("Jugador " + p.getUserId());
    }
}