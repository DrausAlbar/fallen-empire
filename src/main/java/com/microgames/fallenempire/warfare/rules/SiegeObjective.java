package com.microgames.fallenempire.warfare.rules;

import com.microgames.fallenempire.game.rules.ColonyModule;

/**
 * Intención de una flota que asedia una colonia (docs/plan-colonias.md 5.3 y paso 7.5): bloquear, saquear o
 * conquistar. Cada objetivo dice sus efectos; la {@link ProtectionPolicy} de la partida decide si se permite.
 */
public interface SiegeObjective extends ColonyModule {

    SiegeEffects effects();
}