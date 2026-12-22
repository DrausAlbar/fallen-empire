package com.microgames.fallenempire.colony;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SystemBaseRepository extends JpaRepository<SystemBase, Long> {

    Optional<SystemBase> findBySystemId(Long systemId);
}
