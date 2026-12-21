package com.microgames.fallenempire.battle.dto;

public record TacticOption(Long id, String name, String description, int activationTicks, boolean active,
                           boolean pending) {
}
