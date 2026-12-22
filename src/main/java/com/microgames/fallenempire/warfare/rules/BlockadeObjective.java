package com.microgames.fallenempire.warfare.rules;

/**
 * Bloquear (paso 7.5): las flotas que declaran esta intención contra una colonia la bloquean mientras dominen su
 * órbita ({@link SiegeRules#blockaded}): no entra ni sale mercancía de su almacén por logística.
 */
public final class BlockadeObjective implements SiegeObjective {

    @Override
    public String code() {
        return SiegeObjectives.BLOCKADE;
    }

    @Override
    public String name() {
        return "Bloquear";
    }

    @Override
    public String description() {
        return "Mientras las flotas que bloquean dominen la órbita (sin flotas armadas ni defensas en servicio del "
                + "dueño en el sistema), no entra ni sale mercancía de la colonia por logística.";
    }

    @Override
    public SiegeEffects effects() {
        return new SiegeEffects(true, false, false);
    }
}