package com.microgames.fallenempire.game.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.microgames.fallenempire.battle.core.ObjectiveSettings;

/** Catálogo de tipos de partida. Un tipo de pago es una fila con premium = true y otros límites. */
@Entity
@Table(name = "fe_game_type")
public class GameType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(nullable = false)
    private boolean premium = false;

    @Column(nullable = false)
    private int minPlayers;

    @Column(nullable = false)
    private int maxPlayersLimit;

    @Column(nullable = false)
    private double maxSpeedFactor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, columnDefinition = "VARCHAR(30) NOT NULL")
    private VictoryType victoryType;

    /** Reglas del objetivo de las batallas de este tipo (prediseñadas); la partida las copia al crearse. */
    @Embedded
    private ObjectiveSettings objective = ObjectiveSettings.standard();

    /** Plantilla de galaxia (catálogo de lugares) del mapa de sus partidas; vacío = sin mapa. */
    @Column(name = "galaxy_template_code", nullable = false, length = 10,
            columnDefinition = "VARCHAR(10) NOT NULL DEFAULT ''")
    private String galaxyTemplateCode = "";

    public GameType() {
    }

    public GameType(String code, String name, boolean premium, int minPlayers,
                    int maxPlayersLimit, double maxSpeedFactor, VictoryType victoryType) {
        this.code = code;
        this.name = name;
        this.premium = premium;
        this.minPlayers = minPlayers;
        this.maxPlayersLimit = maxPlayersLimit;
        this.maxSpeedFactor = maxSpeedFactor;
        this.victoryType = victoryType;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public boolean isPremium() { return premium; }
    public int getMinPlayers() { return minPlayers; }
    public int getMaxPlayersLimit() { return maxPlayersLimit; }
    public double getMaxSpeedFactor() { return maxSpeedFactor; }
    public void setMaxSpeedFactor(double maxSpeedFactor) { this.maxSpeedFactor = maxSpeedFactor; }
    public VictoryType getVictoryType() { return victoryType; }
    public ObjectiveSettings getObjective() { return objective; }
    public void setObjective(ObjectiveSettings objective) { this.objective = objective; }
    public String getGalaxyTemplateCode() { return galaxyTemplateCode; }
    public void setGalaxyTemplateCode(String galaxyTemplateCode) { this.galaxyTemplateCode = galaxyTemplateCode; }
}
