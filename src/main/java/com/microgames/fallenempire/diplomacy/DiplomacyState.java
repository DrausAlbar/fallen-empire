package com.microgames.fallenempire.diplomacy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.diplomacy.rules.Relations;

/** Las relaciones de una partida, leídas de sus tratados en vigor y sus alianzas. */
@Component
public class DiplomacyState implements Diplomacy {

    private final TreatyRepository treaties;
    private final AllianceMemberRepository members;

    public DiplomacyState(TreatyRepository treaties, AllianceMemberRepository members) {
        this.treaties = treaties;
        this.members = members;
    }

    @Override
    @Transactional(readOnly = true)
    public Relations relations(long gameId, long now) {
        List<Relations.Link> links = new ArrayList<>();
        for (Treaty t : treaties.findByGameIdOrderById(gameId)) {
            if (t.inForce(now)) {
                links.add(new Relations.Link(t.getPlayerA().getId(), t.getPlayerB().getId(), t.getType()));
            }
        }
        Map<Long, Long> allianceOf = new HashMap<>();
        Map<Long, Long> effective = new HashMap<>();
        for (AllianceMember m : members.findByAllianceGameIdOrderById(gameId)) {
            if (m.counts(now)) {
                Alliance a = m.getAlliance();
                allianceOf.put(m.getPlayer().getId(), a.getId());
                if (!a.isFreeTreaties()) {
                    effective.put(m.getPlayer().getId(), a.getLeader().getId());
                }
            }
        }
        return new Relations(links, allianceOf, effective);
    }
}