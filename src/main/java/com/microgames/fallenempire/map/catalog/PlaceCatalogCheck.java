package com.microgames.fallenempire.map.catalog;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.economy.catalog.Resource;

/**
 * Comprobaciones del catálogo de lugares, sin base de datos: lo que impediría generar un mapa como se decidió (cada
 * sistema con todos los recursos, sectores especiales, planeta natal…) y dónde se usa cada ficha (para no borrar lo que
 * otra ficha nombra; los porcentajes de una ficha borrada se borran con ella).
 */
public final class PlaceCatalogCheck {

    private PlaceCatalogCheck() {
    }

    /** Avisos del catálogo (vacío si todo está bien). */
    public static List<String> problems(PlaceCatalog c) {
        List<String> out = new ArrayList<>();
        basics(c, out);
        galaxies(c, out);
        rowsWithWeight(c, WeightTable.SECTOR_STARS, out);
        rowsWithWeight(c, WeightTable.PLANET_SIZES, out);
        rowsWithWeight(c, WeightTable.CLIMATE_TERRAINS, out);
        climates(c, out);
        deposits(c, out);
        for (StarType s : c.stars()) {
            if (s.getMaxPlanets() > 0 && PlaceOdds.shares(c, WeightTable.STAR_PLANETS, s.getCode()).isEmpty()) {
                out.add(s.getName() + ": no tiene pesos de planetas (" + WeightTable.STAR_PLANETS.getLabel() + ").");
            }
            if (s.hasHabitableZone() && s.getHabitableFrom() > s.getHabitableTo()) {
                out.add(s.getName() + ": su franja habitable empieza después de acabar.");
            }
        }
        for (SectorType s : c.sectors()) {
            for (String fam : c.codes(PlaceKind.FAMILY)) {
                if (c.weight(WeightTable.SECTOR_RICHNESS, s.getCode(), fam) <= 0) {
                    out.add(s.getName() + ": le falta la riqueza de " + c.name(PlaceKind.FAMILY, fam) + ".");
                }
            }
        }
        if (c.planets().stream().anyMatch(p -> !p.isMoon() && p.getMoonChancePercent() > 0 && p.getMaxMoons() > 0) && c.moonType().isEmpty()) {
            out.add("Hay planetas con lunas pero ningún tipo de planeta es una luna.");
        }
        resourcesHaveAPlace(c, out);
        references(c, out);
        return out;
    }

    /** Dónde nombra otra ficha a esta (sin contar los porcentajes); vacío si se puede borrar. */
    public static List<String> usages(PlaceCatalog c, PlaceKind kind, String code) {
        List<String> out = new ArrayList<>();
        for (GalaxyTemplate g : c.galaxies()) {
            if ((kind == PlaceKind.PLANET && code.equals(g.getHomePlanetType()))
                    || (kind == PlaceKind.SIZE && code.equals(g.getHomePlanetSize()))
                    || (kind == PlaceKind.RICHNESS && code.equals(g.getHomeRichness()))) {
                out.add("el planeta natal de " + g.getName());
            }
            if (HomeLayout.parse(g.getHomeDistricts()).stream().anyMatch(e -> names(e, kind, code))) {
                out.add("los distritos del natal de " + g.getName());
            }
        }
        for (DistrictZone z : c.zones()) {
            if (kind == PlaceKind.ZONE && !z.getCode().equals(code) && z.excludedCodes().contains(code)) {
                out.add("las exclusiones de " + z.getName());
            }
            if (kind == PlaceKind.FAMILY && z.getBlockedFamily().equals(code)) {
                out.add("los yacimientos que no salen en " + z.getName());
            }
        }
        for (DistrictKind d : c.districts()) {
            if (kind == PlaceKind.ZONE && (d.getFixedClimate().equals(code) || d.getFixedFeature().equals(code)
                    || d.blockedZoneCodes().contains(code))) {
                out.add("el terreno " + d.getName());
            }
        }
        for (TraitType t : c.traits()) {
            if (kind == PlaceKind.FAMILY && code.equals(t.getFamily())) {
                out.add("el rasgo " + t.getName());
            }
            if (kind == PlaceKind.ZONE && code.equals(t.getZone())) {
                out.add("el rasgo " + t.getName());
            }
        }
        if (kind == PlaceKind.FAMILY) {
            for (Resource r : c.extractable(code)) {
                out.add("el recurso " + r.getName());
            }
        }
        return out;
    }

    // ---------- Piezas ----------

    private static void basics(PlaceCatalog c, List<String> out) {
        if (c.galaxies().isEmpty()) {
            out.add("No hay ninguna plantilla de galaxia.");
        }
        if (c.sizes().isEmpty()) {
            out.add("No hay tamaños de planeta.");
        }
        if (c.richness().isEmpty()) {
            out.add("No hay niveles de riqueza.");
        }
        if (c.districts().stream().noneMatch(d -> d.getSlots() > 0)) {
            out.add("No hay terrenos con cupos.");
        }
        if (c.zones(true).isEmpty()) {
            out.add("No hay climas: la urbanizabilidad será siempre media.");
        }
        if (c.orbits().isEmpty()) {
            out.add("No hay zonas orbitales: la órbita no cambiará nada.");
        }
        for (SectorRole role : List.of(SectorRole.PLAYER_START, SectorRole.IMPERIAL_CORE, SectorRole.FACTION_ZONE)) {
            if (c.sectors().stream().noneMatch(s -> s.getRole() == role)) {
                out.add("No hay ningún tipo de sector \"" + role.getLabel() + "\".");
            }
        }
    }

    private static void galaxies(PlaceCatalog c, List<String> out) {
        for (GalaxyTemplate g : c.galaxies()) {
            if (g.getMaxNeutralSectors() > 0 && PlaceOdds.neutralSectors(c, g.getCode()).isEmpty()) {
                out.add(g.getName() + ": no tiene mezcla de sectores neutrales.");
            }
            if (c.planet(g.getHomePlanetType()).map(PlanetType::isMoon).orElse(true)) {
                out.add(g.getName() + ": el planeta natal necesita un tipo de planeta que no sea luna.");
            }
            if (!c.exists(PlaceKind.SIZE, g.getHomePlanetSize())) {
                out.add(g.getName() + ": el planeta natal necesita un tamaño.");
            }
            if (!c.exists(PlaceKind.RICHNESS, g.getHomeRichness())) {
                out.add(g.getName() + ": el planeta natal necesita un nivel de riqueza.");
            }
            if (HomeLayout.parse(g.getHomeDistricts()).isEmpty()) {
                out.add(g.getName() + ": el planeta natal no tiene distritos escritos.");
            }
            for (String p : HomeLayout.problems(c, g.getHomeDistricts())) {
                out.add(g.getName() + ", distritos del natal: " + p + ".");
            }
        }
    }

    private static void rowsWithWeight(PlaceCatalog c, WeightTable table, List<String> out) {
        for (String row : c.rows(table)) {
            if (PlaceOdds.shares(c, table, row).isEmpty()) {
                out.add(c.name(table.getRows(), row) + ": no tiene pesos en \"" + table.getLabel() + "\".");
            }
        }
    }

    /** Cada tipo de planeta necesita climas para cuando es habitable y para cuando no (los que le puedan tocar). */
    private static void climates(PlaceCatalog c, List<String> out) {
        for (PlanetType p : c.planets()) {
            if (p.getHabitableChancePercent() > 0
                    && DistrictRules.climates(c, p.getCode(), true, null, null).isEmpty()) {
                out.add(p.getName() + ": puede ser habitable, pero no tiene pesos de climas habitables.");
            }
            if (DistrictRules.climates(c, p.getCode(), false, null, null).isEmpty()) {
                out.add(p.getName() + ": no tiene pesos de climas para cuando no es habitable.");
            }
        }
    }

    /** Un terreno con yacimientos tiene que decir de qué familias son. */
    private static void deposits(PlaceCatalog c, List<String> out) {
        for (DistrictKind d : c.districts()) {
            if (d.getMaxDeposits() > 0
                    && PlaceOdds.shares(c, WeightTable.TERRAIN_FAMILIES, d.getCode()).isEmpty()) {
                out.add(d.getName() + ": trae yacimientos, pero no tiene pesos en \""
                        + WeightTable.TERRAIN_FAMILIES.getLabel() + "\".");
            }
        }
    }

    /**
     * Cada recurso extraíble tiene que poder salir: un terreno con yacimientos de su familia, y algún tipo de
     * planeta con peso para el recurso donde ese terreno salga.
     */
    private static void resourcesHaveAPlace(PlaceCatalog c, List<String> out) {
        for (Resource r : c.extractable()) {
            String fam = r.getFamily().getCode();
            List<DistrictKind> kinds = c.districts().stream()
                    .filter(d -> DistrictRules.carries(c, d, fam)).toList();
            if (kinds.isEmpty()) {
                out.add(r.getName() + ": su familia no sale en ningún terreno.");
                continue;
            }
            boolean somewhere = c.planets().stream().anyMatch(p -> c.weight(WeightTable.PLANET_RESOURCES, p.getCode(),
                    r.getCode()) > 0 && kinds.stream().anyMatch(k -> PlaceOdds.districtKinds(c, p.getCode())
                            .getOrDefault(k.getCode(), 0.0) > 0));
            if (!somewhere) {
                out.add(r.getName() + ": no sale en ningún tipo de planeta (le falta peso o terreno).");
            }
        }
        for (String fam : c.codes(PlaceKind.FAMILY)) {
            if (c.extractable(fam).isEmpty()) {
                out.add("La familia " + c.name(PlaceKind.FAMILY, fam) + " no tiene recursos.");
            }
        }
    }

    private static void references(PlaceCatalog c, List<String> out) {
        for (DistrictKind d : c.districts()) {
            if (!d.getFixedClimate().isEmpty() && !c.zone(d.getFixedClimate()).map(DistrictZone::isClimate)
                    .orElse(false)) {
                out.add(d.getName() + ": su clima fijo no es un clima (" + d.getFixedClimate() + ").");
            }
            if (!d.getFixedFeature().isEmpty() && c.zone(d.getFixedFeature()).map(DistrictZone::isClimate)
                    .orElse(true)) {
                out.add(d.getName() + ": su característica fija no es una característica (" + d.getFixedFeature() + ").");
            }
        }
        for (DistrictZone z : c.zones()) {
            if (!z.getDepositResource().isEmpty() && !c.exists(PlaceKind.RESOURCE, z.getDepositResource())) {
                out.add(z.getName() + ": su yacimiento es de un recurso que no se extrae (" + z.getDepositResource()
                        + ").");
            }
            if (!z.getBlockedFamily().isEmpty() && !c.exists(PlaceKind.FAMILY, z.getBlockedFamily())) {
                out.add(z.getName() + ": quita una familia que no existe (" + z.getBlockedFamily() + ").");
            }
            for (String x : z.excludedCodes()) {
                if (!c.exists(PlaceKind.ZONE, x)) {
                    out.add(z.getName() + ": excluye algo que no existe (" + x + ").");
                }
            }
        }
        for (TraitType t : c.traits()) {
            if (t.getTarget() == TraitTarget.FAMILY_RICHNESS && !c.exists(PlaceKind.FAMILY, t.getFamily())) {
                out.add(t.getName() + ": modifica la riqueza de una familia, pero no dice cuál.");
            }
            if (t.getTarget() == TraitTarget.ZONE_CHANCE && !c.exists(PlaceKind.ZONE, t.getZone())) {
                out.add(t.getName() + ": cambia la probabilidad de una característica, pero no dice cuál.");
            }
        }
    }

    /** Si un distrito del natal nombra esa ficha. */
    private static boolean names(HomeLayout.Entry e, PlaceKind kind, String code) {
        return switch (kind) {
            case DISTRICT -> e.kind().equals(code);
            case ZONE -> e.zones().contains(code);
            case RESOURCE -> e.deposits().stream().anyMatch(d -> d.resource().equals(code));
            case RICHNESS -> e.deposits().stream().anyMatch(d -> d.richness().equals(code));
            default -> false;
        };
    }
}
