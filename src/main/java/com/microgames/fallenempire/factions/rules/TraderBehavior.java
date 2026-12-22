package com.microgames.fallenempire.factions.rules;

/**
 * Comerciante (paso 8.2): el Imperio Caído y las tres facciones. No atacan ni se expanden; compran y venden en su
 * estación de mercado. La reputación, los beneficios y los encargos llegarán con 8.3 y 8.4.
 */
record TraderBehavior() implements FactionBehavior {

    @Override
    public String code() {
        return FactionBehaviors.TRADER;
    }

    @Override
    public String name() {
        return "Comerciante";
    }

    @Override
    public String description() {
        return "El Imperio Caído y las tres facciones: no atacan ni se expanden; compran y venden en su estación de "
                + "mercado, por encima y por debajo del precio de referencia.";
    }
}