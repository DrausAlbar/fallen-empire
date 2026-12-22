package com.microgames.fallenempire.map.catalog;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceFamily;

/**
 * Foto del catálogo de lugares, sin base de datos: todas las fichas (por código) y las tablas de porcentajes. La usan
 * la cascada de probabilidades ({@link PlaceOdds}), las comprobaciones ({@link PlaceCatalogCheck}), la herramienta y,
 * más adelante, el generador del mapa.
 */
public final class PlaceCatalog {

    private final List<GalaxyTemplate> galaxies;
    private final List<SectorType> sectors;
    private final List<StarType> stars;
    private final List<PlanetType> planets;
    private final List<PlanetSize> sizes;
    private final List<DistrictKind> districts;
    private final List<TraitType> traits;
    private final List<RichnessLevel> richness;
    private final List<ResourceFamily> families;
    private final List<Resource> resources;
    private final Map<WeightTable, Map<String, Map<String, Double>>> weights = new EnumMap<>(WeightTable.class);
    private final Map<PlaceKind, Map<String, String>> names = new EnumMap<>(PlaceKind.class);

    private PlaceCatalog(List<GalaxyTemplate> galaxies, List<SectorType> sectors, List<StarType> stars,
                         List<PlanetType> planets, List<PlanetSize> sizes, List<DistrictKind> districts,
                         List<TraitType> traits, List<RichnessLevel> richness, List<ResourceFamily> families,
                         List<Resource> resources) {
        this.galaxies = galaxies;
        this.sectors = sectors;
        this.stars = stars;
        this.planets = planets;
        this.sizes = sizes;
        this.districts = districts;
        this.traits = traits;
        this.richness = richness;
        this.families = families;
        this.resources = resources;
    }

    public static PlaceCatalog of(Collection<GalaxyTemplate> galaxies, Collection<SectorType> sectors,
                                  Collection<StarType> stars, Collection<PlanetType> planets,
                                  Collection<PlanetSize> sizes, Collection<DistrictKind> districts,
                                  Collection<TraitType> traits, Collection<RichnessLevel> richness,
                                  Collection<ResourceFamily> families, Collection<Resource> resources,
                                  Collection<PlaceWeight> weights) {
        PlaceCatalog c = new PlaceCatalog(byCode(galaxies, PlaceEntry::getCode), byCode(sectors, PlaceEntry::getCode),
                byCode(stars, PlaceEntry::getCode), byCode(planets, PlaceEntry::getCode),
                byCode(sizes, PlaceEntry::getCode), byCode(districts, PlaceEntry::getCode),
                byCode(traits, PlaceEntry::getCode), byCode(richness, PlaceEntry::getCode),
                byCode(families, ResourceFamily::getCode), byCode(resources, Resource::getCode));
        for (PlaceWeight w : weights) {
            c.weights.computeIfAbsent(w.getTable(), k -> new HashMap<>())
                    .computeIfAbsent(w.getRowCode(), k -> new HashMap<>()).put(w.getColumnCode(), w.getValue());
        }
        c.names.put(PlaceKind.GALAXY, names(c.galaxies));
        c.names.put(PlaceKind.SECTOR, names(c.sectors));
        c.names.put(PlaceKind.STAR, names(c.stars));
        c.names.put(PlaceKind.PLANET, names(c.planets));
        c.names.put(PlaceKind.SIZE, names(c.sizes));
        c.names.put(PlaceKind.DISTRICT, names(c.districts));
        c.names.put(PlaceKind.TRAIT, names(c.traits));
        c.names.put(PlaceKind.RICHNESS, names(c.richness));
        Map<String, String> fam = new LinkedHashMap<>();
        c.families.forEach(f -> fam.put(f.getCode(), f.getName()));
        c.names.put(PlaceKind.FAMILY, fam);
        Map<String, String> res = new LinkedHashMap<>();
        c.extractable().forEach(r -> res.put(r.getCode(), r.getName()));
        c.names.put(PlaceKind.RESOURCE, res);
        return c;
    }

    public List<GalaxyTemplate> galaxies() { return galaxies; }
    public List<SectorType> sectors() { return sectors; }
    public List<StarType> stars() { return stars; }
    public List<PlanetType> planets() { return planets; }
    public List<PlanetSize> sizes() { return sizes; }
    public List<DistrictKind> districts() { return districts; }
    public List<TraitType> traits() { return traits; }
    public List<RichnessLevel> richness() { return richness; }
    public List<ResourceFamily> families() { return families; }
    public List<Resource> resources() { return resources; }

    /** Recursos extraíbles: los que tienen familia (salen en las fuentes de los planetas), por código. */
    public List<Resource> extractable() {
        return resources.stream().filter(r -> r.getFamily() != null).toList();
    }

    /** Recursos extraíbles de una familia. */
    public List<Resource> extractable(String familyCode) {
        return extractable().stream().filter(r -> r.getFamily().getCode().equals(familyCode)).toList();
    }

    /** Códigos de un catálogo, en orden. */
    public List<String> codes(PlaceKind kind) {
        return List.copyOf(names.getOrDefault(kind, Map.of()).keySet());
    }

    /** Nombre de una ficha; el propio código si no existe. */
    public String name(PlaceKind kind, String code) {
        return names.getOrDefault(kind, Map.of()).getOrDefault(code, code);
    }

    public boolean exists(PlaceKind kind, String code) {
        return code != null && names.getOrDefault(kind, Map.of()).containsKey(code);
    }

    /** Valor de una celda (0 si no hay fila). */
    public double weight(WeightTable table, String row, String column) {
        return weights.getOrDefault(table, Map.of()).getOrDefault(row, Map.of()).getOrDefault(column, 0.0);
    }

    /**
     * Columnas que admite una tabla: en la mezcla de la galaxia, solo los sectores normales; alrededor de las estrellas,
     * los planetas que no son lunas; en los recursos, los extraíbles.
     */
    public List<String> columns(WeightTable table) {
        return switch (table) {
            case GALAXY_SECTORS -> sectors.stream().filter(s -> s.getRole() == SectorRole.NORMAL)
                    .map(PlaceEntry::getCode).toList();
            case STAR_PLANETS -> planets.stream().filter(p -> !p.isMoon()).map(PlaceEntry::getCode).toList();
            default -> codes(table.getColumns());
        };
    }

    /** Filas de una tabla: todas las fichas de su catálogo. */
    public List<String> rows(WeightTable table) {
        return codes(table.getRows());
    }

    public Optional<GalaxyTemplate> galaxy(String code) { return find(galaxies, code); }
    public Optional<SectorType> sector(String code) { return find(sectors, code); }
    public Optional<StarType> star(String code) { return find(stars, code); }
    public Optional<PlanetType> planet(String code) { return find(planets, code); }
    public Optional<PlanetSize> size(String code) { return find(sizes, code); }
    public Optional<DistrictKind> district(String code) { return find(districts, code); }

    /** Tipo de luna (el primero marcado como luna), si hay. */
    public Optional<PlanetType> moonType() {
        return planets.stream().filter(PlanetType::isMoon).findFirst();
    }

    // ---------- Piezas ----------

    private static <T extends PlaceEntry> Optional<T> find(List<T> list, String code) {
        return list.stream().filter(x -> x.getCode().equals(code)).findFirst();
    }

    private static <T> List<T> byCode(Collection<T> list, Function<T, String> code) {
        List<T> copy = new ArrayList<>(list);
        copy.sort(Comparator.comparing(code));
        return List.copyOf(copy);
    }

    private static Map<String, String> names(List<? extends PlaceEntry> list) {
        Map<String, String> map = new LinkedHashMap<>();
        list.forEach(e -> map.put(e.getCode(), e.getName()));
        return map;
    }
}
