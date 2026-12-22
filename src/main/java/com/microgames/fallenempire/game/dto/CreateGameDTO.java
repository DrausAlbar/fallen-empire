package com.microgames.fallenempire.game.dto;

import com.microgames.fallenempire.game.rules.ColonyRules;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class CreateGameDTO {

    @NotNull(message = "Elige un tipo de partida")
    private Long gameTypeId;

    @NotNull
    @Min(value = 1, message = "Mínimo 1 jugador")
    private Integer maxPlayers = 10;

    @NotNull
    private Double speedFactor = 1.0;

    /** Horas hasta que empieza la partida (0 = en cuanto el sistema la arranque). */
    @NotNull
    @Min(0)
    @Max(168)
    private Integer startDelayHours = 24;

    /** Colonias: duración en ciclos (solo si el tipo deja elegirla). */
    private Integer durationCycles = ColonyRules.STANDARD_DURATION_CYCLES;

    public Integer getDurationCycles() { return durationCycles; }
    public void setDurationCycles(Integer durationCycles) { this.durationCycles = durationCycles; }

    public Long getGameTypeId() { return gameTypeId; }
    public void setGameTypeId(Long gameTypeId) { this.gameTypeId = gameTypeId; }

    public Integer getMaxPlayers() { return maxPlayers; }
    public void setMaxPlayers(Integer maxPlayers) { this.maxPlayers = maxPlayers; }

    public Double getSpeedFactor() { return speedFactor; }
    public void setSpeedFactor(Double speedFactor) { this.speedFactor = speedFactor; }

    public Integer getStartDelayHours() { return startDelayHours; }
    public void setStartDelayHours(Integer startDelayHours) { this.startDelayHours = startDelayHours; }
}
