package com.microgames.fallenempire.game.rules;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * Reglas de una partida de colonias (docs/plan-colonias.md 0.2): el mapa (plantilla de galaxia; vacía = la partida no
 * tiene mapa), la duración en ciclos, el intervalo del pulso estratégico en segundos de juego, la protección de las
 * colonias, la meta de puntos de la condición de victoria (0 = sin meta: gana quien más tenga al acabar) y los créditos
 * con que empieza cada imperio.
 * <p>
 * Como {@code ObjectiveSettings}, va en el tipo de partida (valores prediseñados) y se copia a la partida al crearla;
 * ahí se aplican las opciones elegidas en el formulario, solo las que el tipo permite ({@link #allowsOptions()}).
 */
@Embeddable
public class ColonyRules {

    public static final int STANDARD_DURATION_CYCLES = 14;
    public static final int MIN_DURATION_CYCLES = 3;
    public static final int MAX_DURATION_CYCLES = 42;
    /** Seis pulsos por jornada (fijado en el paso 3.2; los ritmos de producción se calibran sobre él). */
    public static final int STANDARD_PULSE_SECONDS = 600;
    public static final ProtectionMode STANDARD_PROTECTION = ProtectionMode.IMPERIAL;
    public static final int STANDARD_POINTS_GOAL = 0;
    /** Créditos con los que nace un imperio (24-12-2026: × 10, con los precios nuevos de las mercancías). */
    public static final int STANDARD_STARTING_CREDITS = 10_000;
    /** Los de antes: un tipo de partida que aún los tiene pasa a los nuevos ({@link #ensureStartingCredits}). */
    static final int OLD_STARTING_CREDITS = 1000;
    /** Ciclos de paz al empezar la partida: nadie combate ni asedia (si la protección lo da). */
    public static final int STANDARD_PEACE_CYCLES = 1;
    /** Ciclos de protección de novato de quien entra con la partida empezada (si la protección lo da). */
    public static final int STANDARD_NEWCOMER_CYCLES = 2;

    @Column(name = "galaxy_template_code", nullable = false, length = 10,
            columnDefinition = "VARCHAR(10) NOT NULL DEFAULT ''")
    private String galaxyTemplateCode = "";

    @Column(name = "colony_duration_cycles", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 14")
    private int durationCycles = STANDARD_DURATION_CYCLES;

    @Column(name = "colony_pulse_seconds", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 600")
    private int pulseSeconds = STANDARD_PULSE_SECONDS;

    @Enumerated(EnumType.STRING)
    @Column(name = "colony_protection", nullable = false, length = 20,
            columnDefinition = "VARCHAR(20) NOT NULL DEFAULT 'IMPERIAL'")
    private ProtectionMode protection = STANDARD_PROTECTION;

    @Column(name = "colony_points_goal", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int pointsGoal = STANDARD_POINTS_GOAL;

    @Column(name = "colony_starting_credits", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 10000")
    private int startingCredits = STANDARD_STARTING_CREDITS;

    @Column(name = "colony_peace_cycles", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 1")
    private int peaceCycles = STANDARD_PEACE_CYCLES;

    @Column(name = "colony_newcomer_cycles", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 2")
    private int newcomerCycles = STANDARD_NEWCOMER_CYCLES;

    public ColonyRules() {
    }

    /** Sin mapa: los tipos de partida que no son de colonias. */
    public static ColonyRules none() {
        return new ColonyRules();
    }

    /** Las reglas prediseñadas de colonias, con el mapa de esa plantilla de galaxia. */
    public static ColonyRules standard(String galaxyTemplateCode) {
        ColonyRules r = new ColonyRules();
        r.galaxyTemplateCode = galaxyTemplateCode;
        return r;
    }

    /** Copia, para pasarlas del tipo a la partida sin compartir el objeto. */
    public ColonyRules copy() {
        ColonyRules r = new ColonyRules();
        r.galaxyTemplateCode = galaxyTemplateCode;
        r.durationCycles = durationCycles;
        r.pulseSeconds = pulseSeconds;
        r.protection = protection;
        r.pointsGoal = pointsGoal;
        r.startingCredits = startingCredits;
        r.peaceCycles = peaceCycles;
        r.newcomerCycles = newcomerCycles;
        return r;
    }

    /** Pone los créditos iniciales nuevos si siguen siendo los de antes; devuelve si cambia algo. */
    public boolean ensureStartingCredits() {
        if (startingCredits != OLD_STARTING_CREDITS) {
            return false;
        }
        startingCredits = STANDARD_STARTING_CREDITS;
        return true;
    }

    /** Si la partida tiene mapa (es de colonias). */
    public boolean hasMap() {
        return galaxyTemplateCode != null && !galaxyTemplateCode.isBlank();
    }

    /** Solo los tipos de colonias dejan elegir opciones de colonias al crear la partida. */
    public boolean allowsOptions() {
        return hasMap();
    }

    /** Si una duración elegida en el formulario vale. */
    public static boolean validDuration(int cycles) {
        return cycles >= MIN_DURATION_CYCLES && cycles <= MAX_DURATION_CYCLES;
    }

    /** Las reglas en una frase, para el formulario de nueva partida; mapName: el nombre de la plantilla. */
    public String describe(String mapName) {
        return "Mapa: " + mapName + ". Dura " + durationCycles + " ciclos (se puede elegir). "
                + protection.getLabel() + (protection == ProtectionMode.IMPERIAL && peaceCycles > 0
                ? " (" + peaceCycles + " ciclo" + (peaceCycles == 1 ? "" : "s") + " de paz al empezar)" : "")
                + ". Gana quien tenga más puntos de sector"
                + (pointsGoal > 0 ? " o llegue antes a " + pointsGoal : "") + " al acabar.";
    }

    public String getGalaxyTemplateCode() { return galaxyTemplateCode; }
    public int getDurationCycles() { return durationCycles; }
    public void setDurationCycles(int durationCycles) { this.durationCycles = durationCycles; }
    public int getPulseSeconds() { return pulseSeconds; }
    public ProtectionMode getProtection() { return protection; }
    public int getPointsGoal() { return pointsGoal; }
    public int getStartingCredits() { return startingCredits; }
    public int getPeaceCycles() { return peaceCycles; }
    public int getNewcomerCycles() { return newcomerCycles; }
}