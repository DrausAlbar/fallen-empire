package com.microgames.fallenempire.diplomacy;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.diplomacy.rules.DiplomacyRules;
import com.microgames.fallenempire.diplomacy.rules.TreatyType;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.engine.PulseStage;
import com.microgames.fallenempire.game.engine.PulseStep;
import com.microgames.fallenempire.game.entities.Game;

/**
 * Diplomacia en el pulso (paso 11), antes de los encuentros: caducan las propuestas e invitaciones sin respuesta,
 * acaban la no agresión y los tratados rotos al cumplir su plazo, avisa cuando empieza una guerra declarada y cierra
 * las salidas de alianza (pasando el liderazgo al miembro más antiguo y disolviendo las alianzas vacías).
 */
@Component
public class DiplomacyStep implements PulseStep {

    private final TreatyRepository treaties;
    private final AllianceRepository alliances;
    private final AllianceMemberRepository members;
    private final EmpireLog log;

    public DiplomacyStep(TreatyRepository treaties, AllianceRepository alliances, AllianceMemberRepository members,
                         EmpireLog log) {
        this.treaties = treaties;
        this.alliances = alliances;
        this.members = members;
        this.log = log;
    }

    @Override
    public PulseStage stage() {
        return PulseStage.LOGISTICS;
    }

    @Override
    public String code() {
        return "diplomacia";
    }

    @Override
    public void run(PulseContext context) {
        Game game = context.game();
        long now = context.atGameSeconds();
        for (Treaty t : treaties.findByGameIdOrderById(game.getId())) {
            switch (t.getStatus()) {
                case PROPOSED -> {
                    if (now - t.getProposedAtGameSeconds() > DiplomacyRules.PROPOSAL_TTL_SECONDS) {
                        treaties.delete(t);
                    }
                }
                case ACTIVE -> active(game, t, now);
                case ENDING -> {
                    if (now >= t.getEndsAtGameSeconds()) {
                        t.end();
                        both(game, t, now, "Fin del tratado de " + t.getType().getLabel(), "El tratado roto ya no vale.");
                    }
                }
                case ENDED -> {
                }
            }
        }
        memberships(game, now);
    }

    private void active(Game game, Treaty t, long now) {
        if (t.getType() == TreatyType.NON_AGGRESSION && t.getEndsAtGameSeconds() > 0 && now >= t.getEndsAtGameSeconds()) {
            t.end();
            both(game, t, now, "Fin de la no agresión", "Ha acabado el plazo del tratado de no agresión.");
        } else if (t.getType() == TreatyType.WAR && !t.isAnnounced() && t.inForce(now)) {
            t.setAnnounced(true);
            both(game, t, now, "Empieza la guerra", "Ya estáis en guerra: vuestras flotas y defensas combaten.");
        }
    }

    private void memberships(Game game, long now) {
        List<AllianceMember> all = members.findByAllianceGameIdOrderById(game.getId());
        for (AllianceMember m : all) {
            boolean expiredInvite = m.getStatus() == AllianceMember.Status.INVITED
                    && now - m.getSinceGameSeconds() > DiplomacyRules.PROPOSAL_TTL_SECONDS;
            boolean left = m.getStatus() == AllianceMember.Status.LEAVING && now >= m.getEndsAtGameSeconds();
            if (expiredInvite || left) {
                members.delete(m);
            }
        }
        List<AllianceMember> rest = members.findByAllianceGameIdOrderById(game.getId());
        for (Alliance a : alliances.findByGameIdOrderById(game.getId())) {
            List<AllianceMember> inside = rest.stream().filter(m -> m.getAlliance().getId().equals(a.getId())
                    && m.getStatus() != AllianceMember.Status.INVITED).toList();
            if (inside.isEmpty()) {
                rest.stream().filter(m -> m.getAlliance().getId().equals(a.getId())).forEach(members::delete);
                alliances.delete(a);
                continue;
            }
            boolean leaderStays = inside.stream().anyMatch(m -> m.getPlayer().getId().equals(a.getLeader().getId())
                    && m.getStatus() == AllianceMember.Status.MEMBER);
            if (!leaderStays) {
                Optional<AllianceMember> next = inside.stream().filter(m -> m.getStatus() == AllianceMember.Status.MEMBER)
                        .min(Comparator.comparingLong(AllianceMember::getSinceGameSeconds)
                                .thenComparing(AllianceMember::getId));
                next.ifPresent(n -> {
                    a.setLeader(n.getPlayer());
                    log.add(game, n.getPlayer(), now, LogKind.REPORT, "Lideras " + a.getName(),
                            "Ahora eres el líder de la alianza " + a.getName() + ".");
                });
            }
        }
    }

    private void both(Game game, Treaty t, long now, String title, String text) {
        String with = " (" + t.getType().getLabel() + ")";
        log.add(game, t.getPlayerA(), now, LogKind.ALERT, title, text + with);
        log.add(game, t.getPlayerB(), now, LogKind.ALERT, title, text + with);
    }
}