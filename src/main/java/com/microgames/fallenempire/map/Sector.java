package com.microgames.fallenempire.map;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import com.microgames.fallenempire.map.catalog.SectorRole;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Sector de una galaxia: un grupo de sistemas con muchas rutas dentro y pocas hacia los sectores vecinos. Guarda su tipo
 * (catálogo de lugares), su papel y su riqueza concreta por familia de recursos (la de su tipo con la variación al
 * azar), copiados al generar: cambiar el catálogo no cambia los mapas ya hechos.
 */
@Entity
@Table(name = "fe_sector")
public class Sector {

    public static final int MAX_NAME = 60;
    static final int MAX_RICHNESS = 200;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "galaxy_id", nullable = false)
    private Galaxy galaxy;

    @Column(nullable = false, length = MAX_NAME)
    private String name;

    /** Código del tipo de sector (SEC01…). */
    @Column(name = "type_code", nullable = false, length = 10)
    private String typeCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "VARCHAR(16) NOT NULL")
    private SectorRole role = SectorRole.NORMAL;

    /** Zona de facción: 1, 2 o 3 en los sectores de facción; 0 en los demás. */
    @Column(nullable = false)
    private int zone;

    /** Centro del sector en unidades de mapa. */
    @Column(nullable = false)
    private int x;

    @Column(nullable = false)
    private int y;

    /** Riqueza por familia en %, como "FAM01:112,FAM02:95" (100 = normal). */
    @Column(nullable = false, length = MAX_RICHNESS)
    private String richness = "";

    /** Jugador ({@code GamePlayer}) que domina el sector por poder político (paso 9.2); null = nadie. */
    @Column(name = "controller_player_id")
    private Long controllerId;

    protected Sector() {
    }

    public Sector(Galaxy galaxy, String name, String typeCode, SectorRole role, int x, int y) {
        this.galaxy = galaxy;
        this.name = name;
        this.typeCode = typeCode;
        this.role = role;
        this.x = x;
        this.y = y;
    }

    public Long getId() { return id; }
    public Galaxy getGalaxy() { return galaxy; }
    public String getName() { return name; }
    public String getTypeCode() { return typeCode; }
    public SectorRole getRole() { return role; }
    public int getZone() { return zone; }
    public void setZone(int zone) { this.zone = zone; }
    public int getX() { return x; }
    public int getY() { return y; }
    public String getRichness() { return richness; }
    public Long getControllerId() { return controllerId; }
    public void setControllerId(Long controllerId) { this.controllerId = controllerId; }

    /** Riqueza de cada familia en % (código de familia → %), en el orden guardado. */
    public Map<String, Integer> richnessByFamily() {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (richness.isBlank()) {
            return out;
        }
        for (String part : richness.split(",")) {
            String[] kv = part.split(":", 2);
            out.put(kv[0].trim(), Integer.parseInt(kv[1].trim()));
        }
        return out;
    }

    public void setRichnessByFamily(Map<String, Integer> byFamily) {
        this.richness = byFamily.entrySet().stream().map(e -> e.getKey() + ":" + e.getValue())
                .collect(Collectors.joining(","));
    }
}