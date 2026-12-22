package com.microgames.fallenempire.victory;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.engine.PulseStage;
import com.microgames.fallenempire.game.engine.PulseStep;
import com.microgames.fallenempire.map.Galaxy;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.Sector;
import com.microgames.fallenempire.map.SectorRepository;
import com.microgames.fallenempire.victory.rules.PointsRules;

/** Puntos de sector (paso 9.3): tras el control, cada sector dominado da sus puntos a su dueño. */
@Component
public class SectorPointsStep implements PulseStep {

    private final GalaxyRepository galaxies;
    private final SectorRepository sectors;
    private final EmpireRepository empires;

    public SectorPointsStep(GalaxyRepository galaxies, SectorRepository sectors, EmpireRepository empires) {
        this.galaxies = galaxies;
        this.sectors = sectors;
        this.empires = empires;
    }

    @Override
    public PulseStage stage() {
        return PulseStage.CONTROL;
    }

    /** Detrás de «control» en la misma etapa. */
    @Override
    public String code() {
        return "control-puntos";
    }

    @Override
    public void run(PulseContext context) {
        Optional<Galaxy> galaxy = galaxies.findByGameId(context.game().getId());
        if (galaxy.isEmpty()) {
            return;
        }
        for (Sector s : sectors.findByGalaxyIdOrderById(galaxy.get().getId())) {
            if (s.getControllerId() != null) {
                empires.findByPlayerId(s.getControllerId())
                        .ifPresent(e -> e.setPoints(e.getPoints() + PointsRules.SECTOR_POINTS_PER_PULSE));
            }
        }
    }
}
