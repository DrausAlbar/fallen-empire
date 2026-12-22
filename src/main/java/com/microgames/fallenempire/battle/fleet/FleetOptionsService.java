package com.microgames.fallenempire.battle.fleet;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.repository.BattleSideRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;

/** Datos del selector de flota de la pantalla previa: las flotas con sus valores y la que tiene elegida el jugador. */
@Service
public class FleetOptionsService {

    private final ShipClassRepository classes;
    private final BattleSideRepository sides;

    public FleetOptionsService(ShipClassRepository classes, BattleSideRepository sides) {
        this.classes = classes;
        this.sides = sides;
    }

    @Transactional(readOnly = true)
    public List<FleetOptions.Option> options() {
        return FleetOptions.build(classes.findAll().stream().filter(c -> !c.isColoniesOnly()).toList());
    }

    /** Código de la flota del jugador en su última batalla de la partida (la de por defecto si no consta). */
    @Transactional(readOnly = true)
    public String ownFleet(Long gameId, Long userId) {
        String code = sides.findFirstByBattleGameIdAndUserIdOrderByBattleIdDesc(gameId, userId)
                .map(BattleSide::getFleetCode).orElse(null);
        return FleetTemplates.orDefault(code).code();
    }
}
