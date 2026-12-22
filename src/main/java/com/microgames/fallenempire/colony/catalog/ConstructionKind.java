package com.microgames.fallenempire.colony.catalog;

/** Clase de construcción de una colonia. */
public enum ConstructionKind {
    /** Edificio de producción del catálogo de economía (extracción, generación, refinado, fábricas). */
    PRODUCTION("Producción"),
    /** Viviendas: población en los distritos habitables y en el distrito orbital. */
    HOUSING("Viviendas"),
    /** Hábitat: un poco de población en cualquier distrito (los planetas inhabitables). */
    HABITAT("Hábitat"),
    /** Almacén: más capacidad para las mercancías de la colonia. */
    STORAGE("Almacén"),
    /** Edificio diplomático: depósitos de los tratados de comercio (paso 12). */
    DIPLOMATIC("Diplomático"),
    /** Astillero: construye naves (paso 5.2); cada nivel acorta lo que tarda cada nave. */
    SHIPYARD("Astillero"),
    /**
     * Defensa planetaria u orbital (paso 7.4): cada nivel pone en los combates de su sistema unidades de una clase
     * estática del catálogo de naves.
     */
    DEFENSE("Defensa"),
    /** Funda al terminar la subcolonia en la luna del planeta (paso 9.1). */
    MOON_COLONY("Colonia lunar"),
    /** Construye al terminar la base estelar del sistema (paso 9.1). */
    SYSTEM_BASE("Base estelar");

    private final String label;

    ConstructionKind(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}