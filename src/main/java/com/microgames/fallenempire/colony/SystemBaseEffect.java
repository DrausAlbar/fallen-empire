package com.microgames.fallenempire.colony;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.entities.Game;

/**
 * Base estelar de sistema (paso 9.1, P10b): la encarga una colonia en su distrito orbital y, al terminar, crea la
 * base del sistema, cerca de la estrella, si aún no tiene. Una por sistema; da poder político (paso 9.2).
 */
@Component
public class SystemBaseEffect implements ConstructionEffect {

    public static final String TAKEN = "El sistema ya tiene base estelar.";

    private final SystemBaseRepository bases;
    private final EmpireLog log;

    public SystemBaseEffect(SystemBaseRepository bases, EmpireLog log) {
        this.bases = bases;
        this.log = log;
    }

    @Override
    public ConstructionKind kind() {
        return ConstructionKind.SYSTEM_BASE;
    }

    @Override
    public String problem(Colony colony) {
        return bases.findBySystemId(colony.getPlanet().getSystem().getId()).isPresent() ? TAKEN : null;
    }

    @Override
    public void complete(Game game, Colony colony, long at) {
        String system = colony.getPlanet().getSystem().getName();
        if (problem(colony) != null) {
            log.add(game, colony.getOwner(), at, LogKind.REPORT, "Base estelar sin construir en " + system,
                    "El sistema ya tenía base estelar cuando terminó la obra.");
            return;
        }
        bases.save(new SystemBase(colony.getPlanet().getSystem(), colony.getOwner(), at));
        log.add(game, colony.getOwner(), at, LogKind.REPORT, "Base estelar en " + system,
                "Tu base estelar controla el sistema " + system + ".");
    }
}