package com.microgames.fallenempire.map.generation;

import java.util.List;

import com.microgames.fallenempire.map.catalog.DistrictRules;
import com.microgames.fallenempire.map.catalog.GalaxyTemplate;
import com.microgames.fallenempire.map.catalog.HomeLayout;
import com.microgames.fallenempire.map.catalog.OrbitBand;
import com.microgames.fallenempire.map.catalog.OrbitZones;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlanetSize;
import com.microgames.fallenempire.map.catalog.PlanetType;
import com.microgames.fallenempire.map.catalog.RichnessLevel;
import com.microgames.fallenempire.map.catalog.StarType;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Source;
import com.microgames.fallenempire.map.generation.Work.Body;
import com.microgames.fallenempire.map.generation.Work.District;
import com.microgames.fallenempire.map.generation.Work.Sys;

/**
 * Planeta natal de plantilla, igual para todos y sin azar (docs/diseno-distritos.md 6): el tipo, el tamaño y la
 * riqueza de la plantilla de galaxia, en la zona orbital templada, siempre habitable, sin rasgos ni lunas, y con los distritos escritos en
 * la plantilla ({@link HomeLayout}: terreno, clima, características y yacimientos). Bueno pero no perfecto: lo que no tiene lo saca
 * de su sistema o lo compra. Si la plantilla no escribe distritos, tiene los de su tamaño, del primer terreno y sin yacimiento
 * (la herramienta lo avisa).
 */
final class HomePlanet {

    private HomePlanet() {
    }

    static Body build(PlaceCatalog c, GalaxyTemplate g) {
        PlanetType type = c.planet(g.getHomePlanetType()).orElseThrow();
        PlanetSize size = c.size(g.getHomePlanetSize()).orElseThrow();
        RichnessLevel base = level(c, g.getHomeRichness());
        OrbitBand band = OrbitZones.temperate(c).orElse(null);
        Body b = new Body(type.getCode(), size.getCode());
        b.home = true;
        b.orbitBand = band == null ? "" : band.getCode();
        b.habitable = true;
        List<HomeLayout.Entry> layout = HomeLayout.parse(g.getHomeDistricts());
        if (layout.isEmpty()) {
            for (int i = 0; i < size.getDistricts(); i++) {
                b.districts.add(plain(c));
            }
            return b;
        }
        for (HomeLayout.Entry e : layout) {
            b.districts.add(district(c, e, base));
        }
        return b;
    }

    /**
     * Dónde va el natal: en el sistema más cercano al centro del sector cuya estrella tiene franja habitable (si
     * ninguna la tiene, el más cercano), en la primera órbita de la franja (o la central). Sustituye a ese planeta.
     */
    static void place(PlaceCatalog c, List<Sys> systems, Body home) {
        Sys best = null;
        for (Sys s : systems) {
            boolean banded = c.star(s.starTypeCode).map(StarType::hasHabitableZone).orElse(false);
            if (banded && !s.planets.isEmpty() && (best == null || closer(s, best))) {
                best = s;
            }
        }
        if (best == null) {
            best = systems.get(0);
            for (Sys s : systems) {
                if (closer(s, best)) {
                    best = s;
                }
            }
        }
        StarType star = c.star(best.starTypeCode).orElse(null);
        int index = star != null && star.hasHabitableZone()
                ? Math.min(star.getHabitableFrom(), best.planets.size()) - 1
                : best.planets.size() / 2;
        best.planets.set(Math.max(0, index), home);
    }

    // ---------- Piezas ----------

    private static District district(PlaceCatalog c, HomeLayout.Entry e, RichnessLevel base) {
        District d = new District();
        d.kindCode = e.kind();
        d.zones.addAll(e.zones());
        d.slots = DistrictRules.slots(c, d.kindCode, d.zones);
        int slot = 1;
        for (HomeLayout.Deposit deposit : e.deposits()) {
            RichnessLevel level = deposit.richness().isEmpty() ? base : level(c, deposit.richness());
            d.sources.add(new Source(slot++, e.kind(), deposit.resource(), level.getCode(), level.getYieldPercent()));
        }
        return d;
    }

    /** Distrito del primer terreno, sin zonas ni yacimiento. */
    private static District plain(PlaceCatalog c) {
        District d = new District();
        d.kindCode = c.districts().get(0).getCode();
        d.slots = DistrictRules.slots(c, d.kindCode, d.zones);
        return d;
    }

    private static RichnessLevel level(PlaceCatalog c, String code) {
        return c.richness().stream().filter(r -> r.getCode().equals(code)).findFirst().orElseThrow();
    }

    private static boolean closer(Sys a, Sys b) {
        return Math.hypot(a.x, a.y) < Math.hypot(b.x, b.y);
    }
}
