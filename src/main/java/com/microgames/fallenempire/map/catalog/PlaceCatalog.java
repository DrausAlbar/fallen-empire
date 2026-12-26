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
 * la cascada de probabilidades ({@link PlaceOdds}), las comprobaciones ({@link PlaceCatalogCheck}), la herramienta y el
 * generador del mapa. Se monta con {@link #builder()}: lo que no se da queda vacío.
 */
public final class PlaceCatalog {

    private final List<GalaxyTemplate> galaxies;
    private final List<SectorType> sectors;
    private final List<StarType> stars;
    private final List<OrbitBand> orbits;
    private final List<PlanetType> planets;
    private final List<PlanetSize> sizes;
    private final List<DistrictKind> districts;
    private final List<DistrictZone> zones;
    private final List<TraitType> traits;
    private final List<RichnessLevel> richness;
    private final List<ResourceFamily> families;
    private final List<Resource> resources;
    private final Map<WeightTable, Map<String, Map<String, Double>>> weights = new EnumMap<>(WeightTable.class);
    private final Map<PlaceKind, Map<String, String>> names = new EnumMap<>(PlaceKind.class);

    private PlaceCatalog(Builder b) {
        this.galaxies = byCode(b.galaxies, PlaceEntry::getCode);
        this.sectors = byCode(b.sectors, PlaceEntry::getCode);
        this.stars = byCode(b.stars, PlaceEntry::getCode);
        this.orbits = List.copyOf(sortedOrbits(b.orbits));
        this.planets = byCode(b.planets, PlaceEntry::getCode);
        this.sizes = byCode(b.sizes, PlaceEntry::getCode);
        this.districts = byCode(b.districts, PlaceEntry::getCode);
        this.zones = byCode(b.zones, PlaceEntry::getCode);
        this.traits = byCode(b.traits, PlaceEntry::getCode);
        this.richness = byCode(b.richness, PlaceEntry::getCode);
        this.families = byCode(b.families, ResourceFamily::getCode);
        this.resources = byCode(b.resources, Resource::getCode);
        for (PlaceWeight w : b.weights) {
            weights.computeIfAbsent(w.getTable(), k -> new HashMap<>())
                    .computeIfAbsent(w.getRowCode(), k -> new HashMap<>()).put(w.getColumnCode(), w.getValue());
        }
        names.put(PlaceKind.GALAXY, names(galaxies));
        names.put(PlaceKind.SECTOR, names(sectors));
        names.put(PlaceKind.STAR, names(stars));
        names.put(PlaceKind.ORBIT, names(byCode(orbits, PlaceEntry::getCode)));
        names.put(PlaceKind.PLANET, names(planets));
        names.put(PlaceKind.SIZE, names(sizes));
        names.put(PlaceKind.DISTRICT, names(districts));
        names.put(PlaceKind.ZONE, names(zones));
        names.put(PlaceKind.TRAIT, names(traits));
        names.put(PlaceKind.RICHNESS, names(richness));
        Map<String, String> fam = new LinkedHashMap<>();
        families.forEach(f -> fam.put(f.getCode(), f.getName()));
        names.put(PlaceKind.FAMILY, fam);
        Map<String, String> res = new LinkedHashMap<>();
        extractable().forEach(r -> res.put(r.getCode(), r.getName()));
        names.put(PlaceKind.RESOURCE, res);
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Las piezas del catálogo; cada lista que no se da queda vacía. */
    public static final class Builder {
        private Collection<GalaxyTemplate> galaxies = List.of();
        private Collection<SectorType> sectors = List.of();
        private Collection<StarType> stars = List.of();
        private Collection<OrbitBand> orbits = List.of();
        private Collection<PlanetType> planets = List.of();
        private Collection<PlanetSize> sizes = List.of();
        private Collection<DistrictKind> districts = List.of();
        private Collection<DistrictZone> zones = List.of();
        private Collection<TraitType> traits = List.of();
        private Collection<RichnessLevel> richness = List.of();
        private Collection<ResourceFamily> families = List.of();
        private Collection<Resource> resources = List.of();
        private Collection<PlaceWeight> weights = List.of();

        private Builder() {
        }

        public Builder galaxies(Collection<GalaxyTemplate> v) { galaxies = v; return this; }
        public Builder sectors(Collection<SectorType> v) { sectors = v; return this; }
        public Builder stars(Collection<StarType> v) { stars = v; return this; }
        public Builder orbits(Collection<OrbitBand> v) { orbits = v; return this; }
        public Builder planets(Collection<PlanetType> v) { planets = v; return this; }
        public Builder sizes(Collection<PlanetSize> v) { sizes = v; return this; }
        public Builder districts(Collection<DistrictKind> v) { districts = v; return this; }
        public Builder zones(Collection<DistrictZone> v) { zones = v; return this; }
        public Builder traits(Collection<TraitType> v) { traits = v; return this; }
        public Builder richness(Collection<RichnessLevel> v) { richness = v; return this; }
        public Builder families(Collection<ResourceFamily> v) { families = v; return this; }
        public Builder resources(Collection<Resource> v) { resources = v; return this; }
        public Builder weights(Collection<PlaceWeight> v) { weights = v; return this; }

        public PlaceCatalog build() {
            return new PlaceCatalog(this);
        }
    }

    public List<GalaxyTemplate> galaxies() { return galaxies; }
    public List<SectorType> sectors() { return sectors; }
    public List<StarType> stars() { return stars; }
    /** Zonas orbitales, de la más cercana a la estrella a la más lejana ({@link OrbitBand#getOffset}). */
    public List<OrbitBand> orbits() { return orbits; }
    public List<PlanetType> planets() { return planets; }
    public List<PlanetSize> sizes() { return sizes; }
    public List<DistrictKind> districts() { return districts; }
    public List<DistrictZone> zones() { return zones; }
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

    /** Los climas (excluyentes) o las características. */
    public List<DistrictZone> zones(boolean climate) {
        return zones.stream().filter(z -> z.isClimate() == climate).toList();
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

    /** Valor de una celda (0 si no hay dato). */
    public double weight(WeightTable table, String row, String column) {
        return weights.getOrDefault(table, Map.of()).getOrDefault(row, Map.of()).getOrDefault(column, 0.0);
    }

    /** Si la celda tiene dato. */
    public boolean has(WeightTable table, String row, String column) {
        return weights.getOrDefault(table, Map.of()).getOrDefault(row, Map.of()).containsKey(column);
    }

    /** Multiplicador de una tabla de factores (1 = no cambia; sin dato, 1). */
    public double factor(WeightTable table, String row, String column) {
        return has(table, row, column) ? Math.max(0, weight(table, row, column)) / 100.0 : 1.0;
    }

    /**
     * Columnas que admite una tabla: en la mezcla de la galaxia, solo los sectores normales; alrededor de las estrellas
     * y por órbita, los planetas que no son lunas; en los climas, los climas, y en las características, las demás; en los
     * recursos, los extraíbles.
     */
    public List<String> columns(WeightTable table) {
        return switch (table) {
            case GALAXY_SECTORS -> sectors.stream().filter(s -> s.getRole() == SectorRole.NORMAL)
                    .map(PlaceEntry::getCode).toList();
            case STAR_PLANETS, ORBIT_PLANETS -> planets.stream().filter(p -> !p.isMoon()).map(PlaceEntry::getCode)
                    .toList();
            case PLANET_CLIMATES -> zones(true).stream().map(PlaceEntry::getCode).toList();
            case PLANET_ZONES -> zones(false).stream().map(PlaceEntry::getCode).toList();
            default -> codes(table.getColumns());
        };
    }

    /** Filas de una tabla: todas las fichas de su catálogo (en los terrenos de cada clima, solo los climas). */
    public List<String> rows(WeightTable table) {
        return table == WeightTable.CLIMATE_TERRAINS ? zones(true).stream().map(PlaceEntry::getCode).toList()
                : codes(table.getRows());
    }

    public Optional<GalaxyTemplate> galaxy(String code) { return find(galaxies, code); }
    public Optional<SectorType> sector(String code) { return find(sectors, code); }
    public Optional<StarType> star(String code) { return find(stars, code); }
    public Optional<OrbitBand> orbit(String code) { return find(orbits, code); }
    public Optional<PlanetType> planet(String code) { return find(planets, code); }
    public Optional<PlanetSize> size(String code) { return find(sizes, code); }
    public Optional<DistrictKind> district(String code) { return find(districts, code); }
    public Optional<DistrictZone> zone(String code) { return find(zones, code); }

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

    private static List<OrbitBand> sortedOrbits(Collection<OrbitBand> list) {
        List<OrbitBand> copy = new ArrayList<>(list);
        copy.sort(Comparator.comparingInt(OrbitBand::getOffset).thenComparing(OrbitBand::getCode));
        return copy;
    }

    private static Map<String, String> names(List<? extends PlaceEntry> list) {
        Map<String, String> map = new LinkedHashMap<>();
        list.forEach(e -> map.put(e.getCode(), e.getName()));
        return map;
    }
}
