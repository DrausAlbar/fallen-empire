package com.microgames.fallenempire.colony.catalog;

import java.util.List;

import com.microgames.fallenempire.map.catalog.Urbanizability;

/** Clase de construcción de una colonia. */
public enum ConstructionKind {
    /** Edificio de producción del catálogo de economía (extracción, generación, refinado, fábricas). */
    PRODUCTION("Producción"),
    /** Viviendas: población en los distritos de urbanizabilidad media o alta y en el orbital. */
    HOUSING("Viviendas"),
    /** Hábitat: un poco de población también donde la urbanizabilidad es baja (los planetas inhabitables). */
    HABITAT("Hábitat"),
    /** Almacén: más capacidad para las mercancías de la colonia. */
    STORAGE("Almacén"),
    /** Edificio diplomático: depósitos de los tratados de comercio (paso 12). */
    DIPLOMATIC("Diplomático"),
    /** Astillero: uno por colonia, en el orbital, ya construido al fundarla; cada nivel acorta lo que tarda cada nave. */
    SHIPYARD("Astillero"),
    /**
     * Defensa planetaria u orbital (paso 7.4): cada nivel pone en los combates de su sistema unidades de una clase
     * estática del catálogo de naves.
     */
    DEFENSE("Defensa"),
    /** Funda al terminar la subcolonia en la luna del planeta (paso 9.1). */
    MOON_COLONY("Colonia lunar"),
    /** Construye al terminar la base estelar del sistema (paso 9.1). */
    SYSTEM_BASE("Base estelar"),
    /**
     * Centro de gobierno local: uno por colonia, en el distrito orbital, ya construido al fundarla. Da la energía y
     * los créditos de partida de la colonia (sus campos de energía y créditos por nivel).
     */
    LOCAL_GOVERNMENT("Gobierno local"),
    /**
     * Gobierno de distrito: uno por distrito natural. Sube la producción de los edificios de su distrito
     * ({@link ConstructionType#getDistrictProductionPercent}) y permite elegir su {@link DistrictSpecialization}.
     */
    DISTRICT_OFFICE("Gobierno de distrito");

    /**
     * Edificios permanentes, en el orden en que se ponen: toda colonia nace con ellos a nivel 1, hay uno por colonia y no
     * se demuelen; solo se suben de nivel.
     */
    public static final List<ConstructionKind> PERMANENT = List.of(LOCAL_GOVERNMENT, SHIPYARD);

    private final String label;

    ConstructionKind(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** Urbanizabilidad mínima del distrito natural donde se construye; la industria no la mira. */
    public Urbanizability minUrbanizability() {
        return switch (this) {
            case HOUSING -> Urbanizability.MEDIUM;
            case HABITAT -> Urbanizability.LOW;
            case DIPLOMATIC -> Urbanizability.HIGH;
            default -> Urbanizability.NONE;
        };
    }

    /** Solo uno por colonia (se sube de nivel, no se construye otro). */
    public boolean onePerColony() {
        return PERMANENT.contains(this);
    }

    /** Solo uno por distrito. */
    public boolean onePerDistrict() {
        return this == DISTRICT_OFFICE;
    }

    /**
     * Si se puede demoler: los permanentes ({@link #PERMANENT}), no; la colonia lunar y la base estelar tampoco, porque
     * lo que fundaron sigue ahí.
     */
    public boolean demolishable() {
        return switch (this) {
            case MOON_COLONY, SYSTEM_BASE -> false;
            default -> !PERMANENT.contains(this);
        };
    }
}