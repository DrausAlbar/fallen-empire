package com.microgames.fallenempire.battle.config.seed;

import java.util.List;

import com.microgames.fallenempire.battle.entities.ServicePriority;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.Tactic;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.TacticRepository;

/**
 * Pasos ensure* de las tácticas de cada clase.
 */
final class TacticMigrations {

    private TacticMigrations() {
    }

    /**
     * Tácticas de las naves con bahías: qué hacen primero, reparar (la de por defecto) o dar munición. Al crearlas,
     * "Combate estándar" deja de ser la de por defecto de esas clases.
     */
    static void ensureServiceTactics(TacticRepository repo, ShipClassRepository classes) {
        for (String classCode : List.of("SUPPORT_SHIP", "CAPITAL")) {
            ShipClass c = classes.findByCode(classCode).orElse(null);
            if (c == null || repo.findByCode("REPAIR_FIRST_" + classCode).isPresent()) {
                continue;
            }
            repo.findByCode("STANDARD_" + classCode).ifPresent(t -> {
                t.setDefaultTactic(false);
                repo.save(t);
            });
            repo.save(serviceTactic("REPAIR_FIRST_" + classCode, "Prioridad: reparaciones",
                    "Sus bahías reparan primero; si no hay nada que reparar, reabastecen.", c,
                    ServicePriority.REPAIR, true));
            repo.save(serviceTactic("RESUPPLY_FIRST_" + classCode, "Prioridad: munición",
                    "Sus bahías reabastecen primero; si nadie necesita munición, reparan.", c,
                    ServicePriority.RESUPPLY, false));
        }
    }

    static Tactic serviceTactic(String code, String name, String description, ShipClass c,
                                        ServicePriority priority, boolean byDefault) {
        Tactic t = new Tactic();
        t.setCode(code);
        t.setName(name);
        t.setDescription(description);
        t.setShipClass(c);
        t.setActivationTicks(12);
        t.setDefaultTactic(byDefault);
        t.setServicePriority(priority);
        return t;
    }

    /** Táctica de relleno de cada clase: "Combate estándar", sin bonificaciones, la de por defecto. */
    static void ensureStandardTactics(TacticRepository repo, ShipClassRepository classes) {
        for (ShipClass c : classes.findAll()) {
            String code = "STANDARD_" + c.getCode();
            if (repo.findByCode(code).isPresent()) {
                continue;
            }
            Tactic t = new Tactic();
            t.setCode(code);
            t.setName("Combate estándar");
            t.setDescription("Sin bonificaciones por ahora: las tácticas de cada nave se están diseñando.");
            t.setShipClass(c);
            t.setActivationTicks(12);
            t.setDefaultTactic(true);
            repo.save(t);
        }
    }
}
