package com.microgames.fallenempire.battle.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Catálogo de estrategias de nivel 2 (cada 4 turnos).
 */
@Entity
@Table(name = "fe_strategy_type")
public class StrategyType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 80)
    private String name;

    /** Puntos de mando que cuesta elegirla. */
    @Column(nullable = false)
    private int commandCost;

    @Column(nullable = false)
    private int durationTurns = 4;

    /** Qué hace, para el selector. */
    @Column(length = 255)
    private String description;

    /** La que se aplica si el jugador no elige otra (y si no puede pagar la elegida). */
    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean defaultStrategy = false;

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getCommandCost() { return commandCost; }
    public void setCommandCost(int commandCost) { this.commandCost = commandCost; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isDefaultStrategy() { return defaultStrategy; }
    public void setDefaultStrategy(boolean defaultStrategy) { this.defaultStrategy = defaultStrategy; }
    public int getDurationTurns() { return durationTurns; }
    public void setDurationTurns(int durationTurns) { this.durationTurns = durationTurns; }
}
