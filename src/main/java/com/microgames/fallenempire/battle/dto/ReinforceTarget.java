package com.microgames.fallenempire.battle.dto;

/** Un grupo propio de la misma clase al que se puede unir: indicativo, naves y zona. */
public record ReinforceTarget(Long id, String name, int ships, String zone) {
}
