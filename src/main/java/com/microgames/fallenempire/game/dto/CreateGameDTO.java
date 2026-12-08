package com.microgames.fallenempire.game.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class CreateGameDTO {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 60, message = "El nombre no puede tener más de 60 caracteres")
    private String name;

    @NotNull(message = "Elige un tipo de partida")
    private Long gameTypeId;

    @NotNull
    @Min(value = 2, message = "Mínimo 2 jugadores")
    private Integer maxPlayers = 10;

    @NotNull
    private Double speedFactor = 1.0;

    /** Horas hasta que empieza la partida (0 = en cuanto el sistema la arranque). */
    @NotNull
    @Min(0)
    @Max(168)
    private Integer startDelayHours = 24;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Long getGameTypeId() { return gameTypeId; }
    public void setGameTypeId(Long gameTypeId) { this.gameTypeId = gameTypeId; }

    public Integer getMaxPlayers() { return maxPlayers; }
    public void setMaxPlayers(Integer maxPlayers) { this.maxPlayers = maxPlayers; }

    public Double getSpeedFactor() { return speedFactor; }
    public void setSpeedFactor(Double speedFactor) { this.speedFactor = speedFactor; }

    public Integer getStartDelayHours() { return startDelayHours; }
    public void setStartDelayHours(Integer startDelayHours) { this.startDelayHours = startDelayHours; }
}
