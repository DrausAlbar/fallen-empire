package com.microgames.fallenempire.diplomacy.rules;

/**
 * Los ocho tratados entre jugadores (docs/plan-colonias.md P14b). Sin tratado, dos jugadores son neutrales. La guerra
 * se declara (no se propone) y vale tras un aviso; los demás se proponen y valen al aceptarse.
 */
public enum TreatyType {

    WAR("Guerra", "Sus flotas y defensas combaten y se pueden asediar. Se declara; termina con un tratado de paz."),
    PEACE("Paz", "Termina una guerra. Para volver a declararla hay que romper antes la paz (con aviso)."),
    PASSAGE("Derecho de paso", "Las flotas de los dos pueden detenerse en los sistemas que controla el otro."),
    TRADE("Comercio", "Abre el comercio entre los dos (depósitos y contratos, fase 12)."),
    VISION("Intercambio de visión", "Cada uno ve lo que ve el otro."),
    NON_AGGRESSION("No agresión", "No se pueden declarar la guerra hasta que acabe su plazo; no se puede romper antes."),
    VASSALAGE("Protectorado", "El vasallo paga al protector un % de sus impuestos; el protector lo defiende y el "
            + "vasallo no declara guerras."),
    MUTUAL_DEFENSE("Defensa mutua", "Si alguien declara la guerra a uno, entra en guerra también con el otro.");

    private final String label;
    private final String description;

    TreatyType(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }

    /** Si impide declarar la guerra mientras está en vigor. */
    public boolean blocksWar() {
        return this == PEACE || this == NON_AGGRESSION || this == VASSALAGE || this == MUTUAL_DEFENSE;
    }

    /** Si se puede romper por cuenta propia (con aviso). */
    public boolean breakable() {
        return this != WAR && this != NON_AGGRESSION;
    }

    /** Si se propone y espera a que el otro acepte (todos menos la guerra). */
    public boolean proposed() {
        return this != WAR;
    }
}