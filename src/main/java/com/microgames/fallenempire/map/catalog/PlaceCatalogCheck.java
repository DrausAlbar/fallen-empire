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
        for (StarType s : c.stars()) {
            if (s.getMaxPlanets() > 0 && PlaceOdds.shares(c, WeightTable.STAR_PLANETS, s.getCode()).isEmpty()) {
                out.add(s.getName() + ": no tiene pesos de planetas (" + WeightTable.STAR_PLANETS.getLabel() + ").");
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
        }
        for (DistrictKind d : c.districts()) {
            if (kind == PlaceKind.DISTRICT && !d.getCode().equals(code) && d.excludedCodes().contains(code)) {
                out.add("las exclusiones de " + d.getName());
            }
            if (kind == PlaceKind.FAMILY && d.sourceFamilyCodes().contains(code)) {
                out.add("las fuentes de " + d.getName());
            }
        }
        for (TraitType t : c.traits()) {
            if (kind == PlaceKind.FAMILY && code.equals(t.getFamily())) {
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
        long fallbacks = c.districts().stream().filter(DistrictKind::isFallback).count();
        if (fallbacks != 1) {
            out.add("Tiene que haber exactamente un tipo de distrito de reserva (hay " + fallbacks + ").");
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
        }
    }

    private static void rowsWithWeight(PlaceCatalog c, WeightTable table, List<String> out) {
        for (String row : c.rows(table)) {
            if (PlaceOdds.shares(c, table, row).isEmpty()) {
                out.add(c.name(table.getRows(), row) + ": no tiene pesos en \"" + table.getLabel() + "\".");
            }
        }
    }

    /** Cada recurso extraíble tiene que poder salir: una familia con distrito y algún planeta con ese distrito y peso. */
    private static void resourcesHaveAPlace(PlaceCatalog c, List<String> out) {
        for (Resource r : c.extractable()) {
            String fam = r.getFamily().getCode();
            List<DistrictKind> kinds = c.districts().stream().filter(d -> d.sourceFamilyCodes().contains(fam)).toList();
            if (kinds.isEmpty()) {
                out.add(r.getName() + ": su familia no sale en ningún tipo de distrito.");
                continue;
            }
            boolean somewhere = c.planets().stream().anyMatch(p -> c.weight(WeightTable.PLANET_RESOURCES, p.getCode(),
                    r.getCode()) > 0 && kinds.stream().anyMatch(k -> c.weight(WeightTable.PLANET_DISTRICTS,
                            p.getCode(), k.getCode()) > 0));
            if (!somewhere) {
                out.add(r.getName() + ": no sale en ningún tipo de planeta (le falta peso o distrito).");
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
            for (String x : d.excludedCodes()) {
                if (!c.exists(PlaceKind.DISTRICT, x)) {
                    out.add(d.getName() + ": excluye un tipo de distrito que no existe (" + x + ").");
                }
            }
            for (String f : d.sourceFamilyCodes()) {
                if (!c.exists(PlaceKind.FAMILY, f)) {
                    out.add(d.getName() + ": su fuente es de una familia que no existe (" + f + ").");
                }
            }
        }
        for (TraitType t : c.traits()) {
            if (t.getTarget() == TraitTarget.FAMILY_RICHNESS && !c.exists(PlaceKind.FAMILY, t.getFamily())) {
                out.add(t.getName() + ": modifica la riqueza de una familia, pero no dice cuál.");
            }
        }
    }
}
