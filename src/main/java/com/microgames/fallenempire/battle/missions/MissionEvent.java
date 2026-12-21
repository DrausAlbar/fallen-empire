package com.microgames.fallenempire.battle.missions;

/**
 * Lo que el combate de un tick decide sobre la misión de un grupo (Mission.combatOutcome; MissionOutcomes los junta):
 * fracasa (retirada castigada), se cancela (vuelve a su origen), vuelve con los postquemadores o queda detectada.
 */
public enum MissionEvent { NONE, FAIL, CANCEL, AFTERBURNERS, DETECTED }
