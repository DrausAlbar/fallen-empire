package com.microgames.fallenempire.battle.config.seed;

import java.util.List;

import com.microgames.fallenempire.battle.entities.ModifierOperation;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.StrategyType;
import com.microgames.fallenempire.battle.entities.StrategyTypeModifier;
import com.microgames.fallenempire.battle.repository.StrategyTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.StrategyTypeRepository;

/**
 * Pasos ensure* de las estrategias y sus modificadores.
 */
final class StrategyMigrations {

    private StrategyMigrations() {
    }

    /** Patrullas de combate: velocidad (propulsores) moderada y potencia de los sensores leve. */
    static final double COMBAT_PATROLS_SPEED = 1.15;

    static final double COMBAT_PATROLS_SENSORS = 1.10;

    static final String COMBAT_PATROLS_NAME = "Patrullas de combate";

    static final String COMBAT_PATROLS_DESCRIPTION =
            "Todos los grupos van más rápido (velocidad ×1,15, que también les hace algo más ágiles) "
                    + "y sus sensores ganan algo de potencia (×1,1).";

    /**
     * Estrategia base (la de por defecto, gratis): Patrullas de combate. Se crea una vez.
     */
    static void ensureBaseStrategy(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo) {
        if (repo.existsByCode("COMBAT_PATROLS")) {
            return;
        }
        StrategyType t = new StrategyType();
        t.setCode("COMBAT_PATROLS");
        t.setName(COMBAT_PATROLS_NAME);
        t.setDescription(COMBAT_PATROLS_DESCRIPTION);
        t.setCommandCost(0);
        t.setDurationTurns(4);
        t.setDefaultStrategy(true);
        StrategyType saved = repo.save(t);
        combatPatrolsModifiers(modRepo, saved);
    }

    /**
     * La antigua estrategia base, Toma de posiciones (evasión y exposición ×1,1), pasa a ser Patrullas de combate:
     * se conserva la fila (los bandos que la tienen elegida la siguen teniendo) y se cambian su código, su nombre,
     * su descripción y sus modificadores.
     */
    static void ensureCombatPatrols(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo) {
        repo.findByCode("TAKE_POSITIONS").ifPresent(t -> {
            t.setCode("COMBAT_PATROLS");
            t.setName(COMBAT_PATROLS_NAME);
            t.setDescription(COMBAT_PATROLS_DESCRIPTION);
            StrategyType saved = repo.save(t);
            modRepo.deleteAll(modRepo.findByStrategyTypeId(saved.getId()));
            combatPatrolsModifiers(modRepo, saved);
        });
    }

    static void combatPatrolsModifiers(StrategyTypeModifierRepository modRepo, StrategyType type) {
        strategyModifier(modRepo, type, ModifierStat.SPEED, COMBAT_PATROLS_SPEED);
        strategyModifier(modRepo, type, ModifierStat.SENSORS, COMBAT_PATROLS_SENSORS);
    }

    /** Disparos concentrados: el doble de naves hace fuego focalizado (la mitad del grupo en vez de una cuarta parte). */
    static final double FOCUSED_FIRE_FACTOR = 2.0;

    static final String FOCUSED_FIRE_NAME = "Disparos concentrados";

    static final String FOCUSED_FIRE_DESCRIPTION =
            "El doble de naves de cada grupo concentra su fuego (la mitad del grupo en vez de una cuarta parte): "
                    + "más naves enemigas destruidas, a cambio de más daño perdido al sobrar.";

    /**
     * Disparos concentrados (antes Eliminación de objetivos, con precisión ×1,15, velocidad ×1,2 y evasión ×0,9):
     * se conserva la fila y se cambian su código, nombre, descripción y modificadores; si no existe, se crea.
     */
    static void ensureFocusedFire(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo) {
        StrategyType t = repo.findByCode("TARGET_ELIMINATION").orElse(null);
        if (t == null) {
            if (repo.existsByCode("FOCUSED_FIRE")) {
                return;
            }
            t = new StrategyType();
            t.setCommandCost(0);
            t.setDurationTurns(4);
        }
        t.setCode("FOCUSED_FIRE");
        t.setName(FOCUSED_FIRE_NAME);
        t.setDescription(FOCUSED_FIRE_DESCRIPTION);
        StrategyType saved = repo.save(t);
        if (saved.getId() != null) {
            modRepo.deleteAll(modRepo.findByStrategyTypeId(saved.getId()));
        }
        strategyModifier(modRepo, saved, ModifierStat.FOCUS_FIRE, FOCUSED_FIRE_FACTOR);
    }

    /** Maniobras evasivas: más maniobrabilidad (la evasión multiplica la agilidad = velocidad × maniobrabilidad). */
    static final double EVASIVE_MANEUVERS_EVASION = 1.3;

    static final String EVASIVE_MANEUVERS_DESCRIPTION =
            "Todos los grupos maniobran mejor (maniobrabilidad ×1,3): esquivan más los disparos.";

    /**
     * Maniobras evasivas tenía evasión ×1,2 y pérdida de información enemiga ×1,5; ahora solo aumenta la evasión
     * (maniobrabilidad ×1,3). Se convierte la fila antigua, reconocible por su modificador INFO_LOSS.
     */
    static void ensureEvasiveManeuvers(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo) {
        repo.findByCode("EVASIVE_MANEUVERS").ifPresent(t -> {
            List<StrategyTypeModifier> mods = modRepo.findByStrategyTypeId(t.getId());
            if (mods.stream().noneMatch(m -> m.getStat() == ModifierStat.INFO_LOSS)) {
                return;
            }
            t.setDescription(EVASIVE_MANEUVERS_DESCRIPTION);
            repo.save(t);
            modRepo.deleteAll(mods);
            strategyModifier(modRepo, t, ModifierStat.EVASION, EVASIVE_MANEUVERS_EVASION);
        });
    }

    /** Apuntar y disparar: las computadoras de tiro fijan sus blancos más rápido. */
    static final double AIM_AND_FIRE_ACQUISITION = 1.5;

    static final String AIM_AND_FIRE_DESCRIPTION =
            "Todos los grupos apuntan más rápido (adquisición ×1,5): sus armas fijan los blancos antes y disparan antes.";

    /**
     * Apuntar y disparar tenía adquisición ×1,25, seguimiento ×1,25 y evasión ×0,9; ahora solo aumenta la adquisición
     * (×1,5). Se convierte la fila antigua, reconocible por su modificador TRACKING.
     */
    static void ensureAimAndFire(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo) {
        repo.findByCode("AIM_AND_FIRE").ifPresent(t -> {
            List<StrategyTypeModifier> mods = modRepo.findByStrategyTypeId(t.getId());
            if (mods.stream().noneMatch(m -> m.getStat() == ModifierStat.TRACKING)) {
                return;
            }
            t.setDescription(AIM_AND_FIRE_DESCRIPTION);
            repo.save(t);
            modRepo.deleteAll(mods);
            strategyModifier(modRepo, t, ModifierStat.ACQUISITION, AIM_AND_FIRE_ACQUISITION);
        });
    }

    /** Resto de estrategias (gratis, como todas). Se crean una vez cada una. */
    static void ensureStrategies(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo) {
        strategy(repo, modRepo, "EVASIVE_MANEUVERS", "Maniobras evasivas", EVASIVE_MANEUVERS_DESCRIPTION, 0,
                List.of(new StatModifier(ModifierStat.EVASION, EVASIVE_MANEUVERS_EVASION)));
        strategy(repo, modRepo, "AIM_AND_FIRE", "Apuntar y disparar", AIM_AND_FIRE_DESCRIPTION, 0,
                List.of(new StatModifier(ModifierStat.ACQUISITION, AIM_AND_FIRE_ACQUISITION)));
    }

    /**
     * Estrategias en rediseño: solo se ofrece la de por defecto (Patrullas de combate) y ninguna tiene efectos. Se
     * borran sus modificadores (después de los pasos que los ponen: en cada arranque queda sin ninguno).
     */
    static void ensureStrategiesWithoutEffects(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo) {
        for (StrategyType t : repo.findAll()) {
            modRepo.deleteAll(modRepo.findByStrategyTypeId(t.getId()));
        }
        repo.findByCode("COMBAT_PATROLS").filter(t -> !STRATEGY_PLACEHOLDER.equals(t.getDescription())).ifPresent(t -> {
            t.setDescription(STRATEGY_PLACEHOLDER);
            repo.save(t);
        });
    }

    static final String STRATEGY_PLACEHOLDER = "Sin efectos por ahora: las estrategias se están rediseñando.";

    /** Las estrategias no cuestan puntos de mando. */
    static void ensureFreeStrategies(StrategyTypeRepository repo) {
        repo.findAll().stream().filter(t -> t.getCommandCost() != 0).forEach(t -> {
            t.setCommandCost(0);
            repo.save(t);
        });
    }

    /** Un modificador de estrategia: estadística y multiplicador. */
    record StatModifier(ModifierStat stat, double multiplier) {
    }

    static void strategy(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo, String code,
                          String name, String description, int cost, List<StatModifier> modifiers) {
        if (repo.existsByCode(code)) {
            return;
        }
        StrategyType t = new StrategyType();
        t.setCode(code);
        t.setName(name);
        t.setDescription(description);
        t.setCommandCost(cost);
        t.setDurationTurns(4);
        StrategyType saved = repo.save(t);
        for (StatModifier m : modifiers) {
            strategyModifier(modRepo, saved, m.stat(), m.multiplier());
        }
    }

    static void strategyModifier(StrategyTypeModifierRepository repo, StrategyType type, ModifierStat stat,
                                  double amount) {
        StrategyTypeModifier m = new StrategyTypeModifier();
        m.setStrategyType(type);
        m.setStat(stat);
        m.setOperation(ModifierOperation.MULTIPLY);
        m.setAmount(amount);
        repo.save(m);
    }
}
