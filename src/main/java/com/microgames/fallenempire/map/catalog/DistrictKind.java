package com.microgames.fallenempire.map.catalog;

import java.util.Arrays;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Terreno de un distrito natural (docs/diseno-distritos.md 3): Llanura, Colinas, Montaña… Cada distrito tiene uno, según
 * su clima y el tipo de planeta ({@link DistrictRules#terrains}). El terreno fija sus cupos de edificio, cambia su
 * urbanizabilidad, dice qué edificios admite (por su código, en cada construcción) y trae entre {@code minDeposits} y
 * {@code maxDeposits} <b>yacimientos</b> (recurso + riqueza), cada uno en uno de sus cupos y de las familias que diga
 * {@link WeightTable#TERRAIN_FAMILIES}.
 */
@Entity
@Table(name = "fe_district_kind")
public class DistrictKind extends PlaceEntry {

    public static final int MAX_CODES = 100;

    /** Cupos de edificio de los distritos de este terreno. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 5")
    private int slots = 5;

    /** Niveles de urbanizabilidad que suma o resta a la del clima (Montaña: −1). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int urbanSteps;

    /** Clima que tiene siempre este terreno (Asteroides: Sin atmósfera); vacío: el que salga del planeta. */
    @Column(nullable = false, length = 10, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT ''")
    private String fixedClimate = "";

    /** Característica que tiene siempre este terreno (Archipiélago: Costa); vacío: ninguna. */
    @Column(nullable = false, length = 10, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT ''")
    private String fixedFeature = "";

    /** Códigos de las características que nunca salen en este terreno, separados por comas. */
    @Column(nullable = false, length = MAX_CODES, columnDefinition = "VARCHAR(100) NOT NULL DEFAULT ''")
    private String blockedZones = "";

    /** Yacimientos que trae un distrito de este terreno, como poco. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int minDeposits;

    /** Y como mucho (0 = nunca trae; nunca más que cupos tenga el distrito). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int maxDeposits;

    protected DistrictKind() {
    }

    public DistrictKind(String code, String name) {
        super(code, name);
    }

    public int getSlots() { return slots; }
    public void setSlots(int slots) { this.slots = slots; }
    public int getUrbanSteps() { return urbanSteps; }
    public void setUrbanSteps(int urbanSteps) { this.urbanSteps = urbanSteps; }
    public String getFixedClimate() { return fixedClimate; }
    public void setFixedClimate(String fixedClimate) { this.fixedClimate = fixedClimate == null ? "" : fixedClimate; }
    public String getFixedFeature() { return fixedFeature; }
    public void setFixedFeature(String fixedFeature) { this.fixedFeature = fixedFeature == null ? "" : fixedFeature; }
    public String getBlockedZones() { return blockedZones; }
    public void setBlockedZones(String blockedZones) { this.blockedZones = blockedZones == null ? "" : blockedZones; }
    public int getMinDeposits() { return minDeposits; }
    public void setMinDeposits(int minDeposits) { this.minDeposits = minDeposits; }
    public int getMaxDeposits() { return maxDeposits; }
    public void setMaxDeposits(int maxDeposits) { this.maxDeposits = maxDeposits; }

    public List<String> blockedZoneCodes() {
        return codes(blockedZones);
    }

    /** Lista de códigos de un campo separado por comas. */
    public static List<String> codes(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(csv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
