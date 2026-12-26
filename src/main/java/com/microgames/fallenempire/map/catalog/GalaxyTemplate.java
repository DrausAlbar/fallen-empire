package com.microgames.fallenempire.map.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/**
 * Plantilla de galaxia: las reglas de un mapa (la semilla de cada partida se sortea y no se muestra). Sectores: uno
 * inicial por jugador, el núcleo imperial, las zonas de facción y los neutrales, cuyos tipos salen de
 * {@link WeightTable#GALAXY_SECTORS}. También fija el planeta natal, igual para todos.
 */
@Entity
@Table(name = "fe_galaxy_template")
public class GalaxyTemplate extends PlaceEntry {

    /** Largo máximo de los distritos escritos del natal. */
    public static final int MAX_HOME_DISTRICTS = 600;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "VARCHAR(12) NOT NULL")
    private GalaxyShape shape = GalaxyShape.SPIRAL;

    @Column(nullable = false)
    private int minPlayers = 2;

    @Column(nullable = false)
    private int maxPlayers = 6;

    @Column(nullable = false)
    private int minNeutralSectors = 2;

    @Column(nullable = false)
    private int maxNeutralSectors = 4;

    @Column(nullable = false)
    private int factionZones = 3;

    @Column(nullable = false)
    private boolean imperialCore = true;

    /** Rutas de más dentro de cada sector, en % de sus sistemas, sobre las mínimas que lo unen. */
    @Column(nullable = false)
    private int extraRoutesPercent = 30;

    /** Rutas entre dos sectores vecinos (los cuellos de botella). */
    @Column(nullable = false)
    private int minInterSectorRoutes = 1;

    @Column(nullable = false)
    private int maxInterSectorRoutes = 2;

    /** Planeta natal: tipo, tamaño y riqueza de sus fuentes (una de cada recurso extraíble), por código. */
    @Column(nullable = false, length = 10)
    private String homePlanetType = "";

    @Column(nullable = false, length = 10)
    private String homePlanetSize = "";

    @Column(nullable = false, length = 10)
    private String homeRichness = "";

    /**
     * Distritos del planeta natal, en orden: {@code tipo/tamaño/zonas/recurso/riqueza} separados por {@code ;} (zonas
     * separadas por comas; recurso y riqueza vacíos = sin yacimiento; riqueza vacía = la del natal). Lo lee
     * {@link HomeLayout}. Vacío = los distritos de su tamaño, habitables y sin yacimiento (la herramienta lo avisa).
     */
    @Column(nullable = false, length = MAX_HOME_DISTRICTS,
            columnDefinition = "VARCHAR(" + MAX_HOME_DISTRICTS + ") NOT NULL DEFAULT ''")
    private String homeDistricts = "";

    protected GalaxyTemplate() {
    }

    public GalaxyTemplate(String code, String name) {
        super(code, name);
    }

    public GalaxyShape getShape() { return shape; }
    public void setShape(GalaxyShape shape) { this.shape = shape; }
    public int getMinPlayers() { return minPlayers; }
    public void setMinPlayers(int minPlayers) { this.minPlayers = minPlayers; }
    public int getMaxPlayers() { return maxPlayers; }
    public void setMaxPlayers(int maxPlayers) { this.maxPlayers = maxPlayers; }
    public int getMinNeutralSectors() { return minNeutralSectors; }
    public void setMinNeutralSectors(int minNeutralSectors) { this.minNeutralSectors = minNeutralSectors; }
    public int getMaxNeutralSectors() { return maxNeutralSectors; }
    public void setMaxNeutralSectors(int maxNeutralSectors) { this.maxNeutralSectors = maxNeutralSectors; }
    public int getFactionZones() { return factionZones; }
    public void setFactionZones(int factionZones) { this.factionZones = factionZones; }
    public boolean isImperialCore() { return imperialCore; }
    public void setImperialCore(boolean imperialCore) { this.imperialCore = imperialCore; }
    public int getExtraRoutesPercent() { return extraRoutesPercent; }
    public void setExtraRoutesPercent(int extraRoutesPercent) { this.extraRoutesPercent = extraRoutesPercent; }
    public int getMinInterSectorRoutes() { return minInterSectorRoutes; }
    public void setMinInterSectorRoutes(int minInterSectorRoutes) { this.minInterSectorRoutes = minInterSectorRoutes; }
    public int getMaxInterSectorRoutes() { return maxInterSectorRoutes; }
    public void setMaxInterSectorRoutes(int maxInterSectorRoutes) { this.maxInterSectorRoutes = maxInterSectorRoutes; }
    public String getHomePlanetType() { return homePlanetType; }
    public void setHomePlanetType(String homePlanetType) { this.homePlanetType = homePlanetType; }
    public String getHomePlanetSize() { return homePlanetSize; }
    public void setHomePlanetSize(String homePlanetSize) { this.homePlanetSize = homePlanetSize; }
    public String getHomeRichness() { return homeRichness; }
    public void setHomeRichness(String homeRichness) { this.homeRichness = homeRichness; }
    public String getHomeDistricts() { return homeDistricts; }
    public void setHomeDistricts(String homeDistricts) { this.homeDistricts = homeDistricts == null ? "" : homeDistricts; }
}
