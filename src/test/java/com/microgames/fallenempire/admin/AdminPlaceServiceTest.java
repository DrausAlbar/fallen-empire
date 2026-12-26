package com.microgames.fallenempire.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.economy.catalog.ResourceFamilyRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.map.catalog.DistrictZone;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.map.catalog.StarType;
import com.microgames.fallenempire.map.catalog.WeightTable;
import com.microgames.fallenempire.map.catalog.seed.PlaceCatalogFixture;

/** Pestaña Lugares de la herramienta sobre el borrador del catálogo de lugares en memoria. */
class AdminPlaceServiceTest {

    private final PlaceCatalogFixture f = PlaceCatalogFixture.seeded();
    private final AdminPlaceService service = service(f);

    // ---------- Consulta ----------

    @Test
    void vistaPreviaGeneraUnMapaConSusTablas() {
        PlaceViews.Preview p = service.preview(null, null);
        assertEquals(List.of(), p.problems());
        assertEquals("GAL01", p.template());
        assertEquals(6, p.players(), "por defecto, el máximo de la plantilla");
        assertEquals(5, p.tables().size());
        assertEquals(6 + 1, p.tables().get(0).rows().size(), "un inicio por jugador y la diferencia");
        assertEquals(11, p.tables().get(1).rows().size(), "un recurso extraíble por fila");
        assertEquals(6, p.map().systems().stream().filter(PlaceViews.MapSystem::home).count());
        assertFalse(p.map().lanes().isEmpty());
    }

    @Test
    void vistaPreviaAjustaLasPlazasALaPlantilla() {
        assertEquals(2, service.preview("GAL01", 1).players());
        assertEquals(6, service.preview("GAL01", 40).players());
        assertEquals("GAL01", service.preview("NO", 3).template());
    }

    @Test
    void resumenSinAvisosYConLaCascada() {
        PlaceViews.Summary s = service.summary();
        assertEquals(List.of(), s.problems());
        assertEquals(5, s.tables().size());
        PlaceViews.Table sectors = s.tables().get(1);
        assertEquals(8, sectors.rows().size());
        assertEquals("Brazo espiral", sectors.rows().get(0).cells().get(0));
    }

    @Test
    void paginaDeUnCatalogoConSusFichasYSusTablas() {
        PlaceViews.KindPage p = service.page(PlaceKind.PLANET);
        assertEquals(9, p.entries().size());
        assertEquals("PLA10", p.blank().code());
        assertEquals(List.of("PLANET_SIZES", "PLANET_DISTRICTS", "PLANET_TERRAINS", "PLANET_CLIMATES", "PLANET_ZONES",
                "PLANET_RESOURCES", "PLANET_TRAITS"),
                p.matrices().stream().map(PlaceViews.Matrix::table).toList());
        PlaceViews.Matrix sizes = p.matrices().get(0);
        PlaceViews.MatrixRow continental = sizes.rows().get(0);
        assertEquals("40", continental.cells().get(2).value());
        assertEquals("40 %", continental.cells().get(2).share(), "pesos 0/15/40/35/10 suman 100");
        assertEquals("", continental.cells().get(0).value(), "los ceros se ven vacíos");
        assertNull(service.page(PlaceKind.RESOURCE), "los recursos se editan en su pestaña");
        assertEquals(11, service.nav().size());
    }

    @Test
    void unaFichaQueOtraNombraNoSePuedeBorrar() {
        PlaceViews.EntryView large = service.page(PlaceKind.SIZE).entries().get(3);
        assertEquals("TAM4", large.code());
        assertEquals(List.of("el planeta natal de Galaxia pequeña (2–6 jugadores)"), large.usages());
        assertFalse(service.delete(PlaceKind.SIZE, "TAM4").isEmpty());
        assertEquals(5, f.sizes.rows().size());
    }

    // ---------- Crear y cambiar ----------

    @Test
    void creaUnaFichaConElSiguienteCodigo() {
        Map<String, String> form = starForm("Estrella de neutrones", "1", "2");
        assertEquals(List.of(), service.create(PlaceKind.STAR, form));
        StarType s = f.stars.rows().get(8);
        assertEquals("EST09", s.getCode());
        assertEquals(160, s.getSolarEnergyPercent());
        assertEquals("#AABBCC", s.getColor());
    }

    @Test
    void conErroresNoGuardaNada() {
        Map<String, String> form = starForm("Púlsar", "4", "2");
        form.put("color", "rojo");
        List<String> errors = service.create(PlaceKind.STAR, form);
        assertEquals(List.of("Ya hay otra ficha llamada Púlsar.", "Color: tiene que ser un color #RRGGBB.",
                "El mínimo de planetas no puede pasar del máximo."), errors);
        assertEquals(8, f.stars.rows().size());
    }

    @Test
    void cambiaUnaFichaYLeeCasillasYListas() {
        Map<String, String> form = new HashMap<>();
        form.put("name", "Costa");
        form.put("notes", "Agua de mar.");
        form.put("urbanizability", "MEDIUM");
        form.put("urbanSteps", "-1");
        form.put("slotsDelta", "0");
        form.put("depositResource", "RES000");
        form.put("excludes|ZON03", "true");
        form.put("excludes|ZON04", "true"); // a sí misma: se ignora
        assertEquals(List.of(), service.save(PlaceKind.ZONE, "ZON04", form));
        DistrictZone z = f.zones.rows().stream().filter(x -> x.getCode().equals("ZON04")).findFirst().orElseThrow();
        assertEquals("ZON03", z.getExcludes());
        assertEquals(-1, z.getUrbanSteps());
        assertEquals("RES000", z.getDepositResource());
        assertFalse(z.isClimate());
        assertEquals("Agua de mar.", z.getNotes());
    }

    @Test
    void reglasEntreCampos() {
        Map<String, String> terrain = new HashMap<>(Map.of("name", "Montaña", "slots", "3", "urbanSteps", "-1",
                "minDeposits", "1", "maxDeposits", "2", "fixedClimate", "ZON04", "sourceFamilies|FAM01", "true"));
        assertEquals(List.of("El clima fijo de un terreno tiene que ser un clima, no una característica."),
                service.save(PlaceKind.DISTRICT, "TER03", terrain));
        terrain.put("fixedClimate", "");
        assertEquals(List.of(), service.save(PlaceKind.DISTRICT, "TER03", terrain));
        Map<String, String> chance = new HashMap<>(Map.of("name", "Fértil", "target", "ZONE_CHANCE", "family", "",
                "zone", "", "modifierPercent", "50"));
        assertEquals(List.of("Un rasgo que cambia la probabilidad de una característica tiene que decir cuál."),
                service.save(PlaceKind.TRAIT, "RAS01", chance));
        Map<String, String> home = galaxyForm();
        home.put("homeDistricts", "TER99/ZON01/;TER03/ZON01///");
        assertEquals(List.of("Distritos del natal: código desconocido (terreno): TER99.",
                "Distritos del natal: distrito mal escrito: \"TER03/ZON01///\" (terreno/zonas/yacimientos)."),
                service.save(PlaceKind.GALAXY, "GAL01", home));
        Map<String, String> band = starForm("Púlsar", "1", "3");
        band.put("habitableFrom", "3");
        band.put("habitableTo", "2");
        assertEquals(List.of("La franja habitable va de una órbita a otra igual o mayor (0 y 0 = sin franja)."),
                service.save(PlaceKind.STAR, "EST08", band));
        Map<String, String> trait = new HashMap<>(Map.of("name", "Fértil", "target", "FAMILY_RICHNESS",
                "family", "", "zone", "", "modifierPercent", "50"));
        assertEquals(List.of("Un rasgo que cambia la riqueza de una familia tiene que decir cuál."),
                service.save(PlaceKind.TRAIT, "RAS01", trait));
    }

    // ---------- Borrar ----------

    @Test
    void borrarUnaFichaBorraSusPorcentajes() {
        assertTrue(f.weights.rows().stream().anyMatch(w -> w.getColumnCode().equals("RAS14")));
        assertEquals(List.of(), service.delete(PlaceKind.TRAIT, "RAS14"));
        assertEquals(13, f.traits.rows().size());
        assertTrue(f.weights.rows().stream().noneMatch(w -> w.getColumnCode().equals("RAS14")));
    }

    @Test
    void lasFamiliasSeEditanAquiYNoSeBorranSiTienenRecursos() {
        assertFalse(service.delete(PlaceKind.FAMILY, "FAM01").isEmpty());
        assertEquals(List.of(), service.create(PlaceKind.FAMILY, new HashMap<>(Map.of("name", "Exóticos"))));
        assertEquals("FAM05", f.economy.families.rows().get(4).getCode());
        assertEquals(List.of(), service.delete(PlaceKind.FAMILY, "FAM05"));
        assertEquals(4, f.economy.families.rows().size());
    }

    // ---------- Tablas de porcentajes ----------

    @Test
    void guardaUnaTablaEnteraYLosCerosBorranLaCelda() {
        Map<String, String> form = matrixForm(WeightTable.PLANET_SIZES);
        form.put("w|PLA01|TAM1", "5");
        form.put("w|PLA01|TAM5", "");
        form.put("w|PLA02|TAM3", "12,5");
        assertEquals(List.of(), service.saveWeights(WeightTable.PLANET_SIZES, form));
        PlaceCatalog c = service.catalog();
        assertEquals(5, c.weight(WeightTable.PLANET_SIZES, "PLA01", "TAM1"));
        assertEquals(0, c.weight(WeightTable.PLANET_SIZES, "PLA01", "TAM5"));
        assertEquals(12.5, c.weight(WeightTable.PLANET_SIZES, "PLA02", "TAM3"));
        assertTrue(f.weights.rows().stream().noneMatch(w -> w.getTable() == WeightTable.PLANET_SIZES
                && w.getValue() == 0), "no se guardan ceros");
    }

    @Test
    void unaCeldaMalaNoGuardaNada() {
        int before = f.weights.rows().size();
        Map<String, String> form = matrixForm(WeightTable.PLANET_ZONES);
        form.put("w|PLA01|ZON04", "abc");
        form.put("w|PLA02|ZON04", "120");
        form.put("w|PLA03|ZON05", "0");
        assertEquals(List.of("Continental / Costa: \"abc\" no es un número.",
                "Oceánico / Costa: tiene que ir de 0 a 100."),
                service.saveWeights(WeightTable.PLANET_ZONES, form));
        assertEquals(before, f.weights.rows().size());
        assertEquals(3, service.catalog().weight(WeightTable.PLANET_ZONES, "PLA03", "ZON05"));
    }

    @Test
    void enLasTablasDeFactoresElCeroSeGuardaYVacioEsPorUno() {
        Map<String, String> form = matrixForm(WeightTable.ORBIT_ZONES);
        assertEquals("0.0", form.get("w|ZOR4|ZON06"), "un 0 guardado se ve");
        form.put("w|ZOR4|ZON06", "");
        form.put("w|ZOR3|ZON02", "0");
        assertEquals(List.of(), service.saveWeights(WeightTable.ORBIT_ZONES, form));
        PlaceCatalog c = service.catalog();
        assertEquals(1.0, c.factor(WeightTable.ORBIT_ZONES, "ZOR4", "ZON06"), "vacío = sin dato = ×1");
        assertTrue(c.has(WeightTable.ORBIT_ZONES, "ZOR3", "ZON02"));
        assertEquals(0.0, c.factor(WeightTable.ORBIT_ZONES, "ZOR3", "ZON02"), "el 0 prohíbe");
    }

    // ---------- Piezas ----------

    private static AdminPlaceService service(PlaceCatalogFixture f) {
        var r = f.repos();
        return new AdminPlaceService(r.galaxies(), r.sectors(), r.stars(), r.orbits(), r.planets(), r.sizes(),
                r.districts(), r.zones(), r.traits(), r.richness(), r.weights(),
                f.economy.families.repository(ResourceFamilyRepository.class),
                f.economy.resources.repository(ResourceRepository.class));
    }

    private static Map<String, String> starForm(String name, String min, String max) {
        Map<String, String> form = new HashMap<>();
        form.put("name", name);
        form.put("minPlanets", min);
        form.put("maxPlanets", max);
        form.put("solarEnergyPercent", "160");
        form.put("habitableFrom", "0");
        form.put("habitableTo", "0");
        form.put("color", "#aabbcc");
        return form;
    }

    /** La plantilla pequeña tal como la manda el formulario. */
    private static Map<String, String> galaxyForm() {
        Map<String, String> form = new HashMap<>();
        form.put("name", "Galaxia pequeña (2–6 jugadores)");
        form.put("shape", "SPIRAL");
        form.put("minPlayers", "2");
        form.put("maxPlayers", "6");
        form.put("minNeutralSectors", "2");
        form.put("maxNeutralSectors", "4");
        form.put("factionZones", "3");
        form.put("imperialCore", "true");
        form.put("extraRoutesPercent", "30");
        form.put("minInterSectorRoutes", "1");
        form.put("maxInterSectorRoutes", "2");
        form.put("homePlanetType", "PLA01");
        form.put("homePlanetSize", "TAM4");
        form.put("homeRichness", "RIQ3");
        return form;
    }

    /** La tabla tal como la manda el formulario: cada celda con su valor actual. */
    private Map<String, String> matrixForm(WeightTable table) {
        Map<String, String> form = new HashMap<>();
        PlaceCatalog c = service.catalog();
        for (String row : c.rows(table)) {
            for (String col : c.columns(table)) {
                double v = c.weight(table, row, col);
                boolean blank = table.getMode() == WeightTable.Mode.FACTOR ? !c.has(table, row, col) : v == 0;
                form.put("w|" + row + "|" + col, blank ? "" : String.valueOf(v));
            }
        }
        return form;
    }

}
