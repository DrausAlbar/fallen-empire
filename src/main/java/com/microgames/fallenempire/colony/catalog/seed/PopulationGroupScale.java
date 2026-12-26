package com.microgames.fallenempire.colony.catalog.seed;

import java.util.Map;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;

/**
 * Paso a los grupos de población (24-12-2026, decisión del usuario): los puestos de trabajo, antes en personas (20 y 40
 * por nivel), pasan a espacios para un grupo (1 y 2), y las viviendas alojan 5 veces más, como toda la población. Las
 * viviendas solo cambian si siguen con el valor del borrador anterior; los puestos, siempre que pasen de lo que admite
 * la herramienta, que solo puede ser la escala antigua. Repetirlo no hace nada.
 */
final class PopulationGroupScale {

    /** Personas de la escala antigua que hacen un espacio de trabajo. */
    static final int OLD_JOBS_PER_SPACE = 20;
    /** Población por nivel en el borrador anterior, por código. */
    static final Map<String, Integer> OLD_HOUSING = Map.of("CON01", 100, "CON02", 40);
    static final int HOUSING_SCALE = 5;

    private PopulationGroupScale() {
    }

    static void ensure(ConstructionTypeRepository repo) {
        for (ConstructionType t : repo.findAll()) {
            boolean jobs = scaleJobs(t);
            boolean housing = scaleHousing(t);
            if (jobs || housing) {
                repo.save(t);
            }
        }
    }

    private static boolean scaleJobs(ConstructionType t) {
        if (t.getJobs() <= ConstructionType.MAX_WORK_SPACES) {
            return false;
        }
        t.setJobs(Math.clamp(Math.round((float) t.getJobs() / OLD_JOBS_PER_SPACE), 1, ConstructionType.MAX_WORK_SPACES));
        return true;
    }

    private static boolean scaleHousing(ConstructionType t) {
        Integer old = OLD_HOUSING.get(t.getCode());
        if (old == null || t.getHousing() != old) {
            return false;
        }
        t.setHousing(old * HOUSING_SCALE);
        return true;
    }
}
