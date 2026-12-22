package com.microgames.fallenempire.diplomacy;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AllianceMemberRepository extends JpaRepository<AllianceMember, Long> {

    List<AllianceMember> findByAllianceGameIdOrderById(Long gameId);
}