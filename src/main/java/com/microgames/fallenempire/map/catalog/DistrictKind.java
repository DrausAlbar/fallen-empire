package com.microgames.fallenempire.map.catalog;

import java.util.Arrays;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Tipo de distrito natural (Habitable, Fértil, Yacimiento, Yermo). Un distrito puede tener varios; si dos se excluyen,
 * gana el que va antes por código. Los de {@code sourceFamilies} llevan una fuente (recurso + riqueza) de esas familias.
 * El de reserva ({@code fallback}) es el que queda si a un distrito no le toca ninguno.
 */
@Entity
@Table(name = "fe_district_kind")
public class DistrictKind extends PlaceEntry {

    public static final int MAX_CODES = 100;

    /** Códigos de los tipos de distrito con los que no puede coincidir, separados por comas. */
    @Column(nullable = false, length = MAX_CODES)
    private String excludes = "";

    /** Códigos de las familias de recursos de su fuente, separados por comas (vacío: no lleva fuente). */
    @Column(nullable = false, length = MAX_CODES)
    private String sourceFamilies = "";

    @Column(nullable = false)
    private boolean fallback;

    protected DistrictKind() {
    }

    public DistrictKind(String code, String name) {
        super(code, name);
    }

    public String getExcludes() { return excludes; }
    public void setExcludes(String excludes) { this.excludes = excludes; }
    public String getSourceFamilies() { return sourceFamilies; }
    public void setSourceFamilies(String sourceFamilies) { this.sourceFamilies = sourceFamilies; }
    public boolean isFallback() { return fallback; }
    public void setFallback(boolean fallback) { this.fallback = fallback; }

    public List<String> excludedCodes() {
        return codes(excludes);
    }

    public List<String> sourceFamilyCodes() {
        return codes(sourceFamilies);
    }

    /** Lista de códigos de un campo separado por comas. */
    public static List<String> codes(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(csv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
