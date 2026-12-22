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
import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.DistrictKindRepository;
import com.microgames.fallenempire.map.catalog.GalaxyTemplateRepository;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.map.catalog.PlaceWeightRepository;
import com.microgames.fallenempire.map.catalog.PlanetSizeRepository;
import com.microgames.fallenempire.map.catalog.PlanetTypeRepository;
import com.microgames.fallenempire.map.catalog.RichnessLevelRepository;
import com.microgames.fallenempire.map.catalog.SectorTypeRepository;
import com.microgames.fallenempire.map.catalog.StarType;
import com.microgames.fallenempire.map.catalog.StarTypeRepository;
import com.microgames.fallenempire.map.catalog.TraitTypeRepository;
import com.microgames.fallenempire.map.catalog.WeightTable;
import com.microgames.fallenempire.map.catalog.seed.PlaceCatalogFixture;

/** Pestaña Lugares de la herramienta sobre el borrador del catálogo de lugares en memoria. */
class AdminPlaceServiceTest {

    private final PlaceCatalogFixture f = PlaceCatalogFixture.seeded();
    private final AdminPlaceService service = new AdminPlaceService(
            f.galaxies.repository(GalaxyTemplateRepository.class), f.sectors.repository(SectorTypeRepository.class),
            f.stars.repository(StarTypeRepository.class), f.planets.repository(PlanetTypeRepository.class),
            f.sizes.repository(PlanetSizeRepository.class), f.districts.repository(DistrictKindRepository.class),
            f.traits.repository(TraitTypeRepository.class), f.richness.repository(RichnessLevelRepository.class),
            f.weights.repository(PlaceWeightRepository.class),
            f.economy.families.repository(ResourceFamilyRepository.class),
            f.economy.resources.repository(ResourceRepository.class));

    // ---------- Consulta ----------

    @Test
    void vistaPreviaGeneraUnMapaConSusTablas() {
        PlaceViews.Preview p = service.preview(null, null);
        assertEquals(List.of(), p.problems());
        assertEquals("GAL01", p.template());
        assertEquals(6, p.players(), "por defecto, el máximo de la plantilla");
        assertEquals(5, p.tables().size());
        assertEquals(6 + 1, p.tables().get(0).rows().size(), "un inicio por jugador y la diferencia");
        assertEquals(14, p.tables().get(1).rows().size(), "un recurso extraíble por fila");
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
        assertEquals(List.of("PLANET_SIZES", "PLANET_DISTRICTS", "PLANET_RESOURCES", "PLANET_TRAITS"),
                p.matrices().stream().map(PlaceViews.Matrix::table).toList());
        PlaceViews.Matrix sizes = p.matrices().get(0);
        PlaceViews.MatrixRow continental = sizes.rows().get(0);
        assertEquals("40", continental.cells().get(2).value());
        assertEquals("40 %", continental.cells().get(2).share(), "pesos 0/15/40/35/10 suman 100");
        assertEquals("", continental.cells().get(0).value(), "los ceros se ven vacíos");
        assertNull(service.page(PlaceKind.RESOURCE), "los recursos se editan en su pestaña");
        assertEquals(9, service.nav().size());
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
        form.put("name", "Habitable");
        form.put("notes", "Viviendas.");
        form.put("excludes|DIS04", "true");
        form.put("excludes|DIS01", "true"); // a sí mismo: se ignora
        assertEquals(List.of(), service.save(PlaceKind.DISTRICT, "DIS01", form));
        DistrictKind d = f.districts.rows().get(0);
        assertEquals("DIS04", d.getExcludes());
        assertEquals("", d.getSourceFamilies());
        assertFalse(d.isFallback());
        assertEquals("Viviendas.", d.getNotes());
    }

    @Test
    void reglasEntreCampos() {
        Map<String, String> fallback = new HashMap<>(Map.of("name", "Fértil", "fallback", "true",
                "sourceFamilies|FAM05", "true"));
        assertEquals(List.of("Ya hay un tipo de distrito de reserva: Yermo. Quítaselo antes."),
                service.save(PlaceKind.DISTRICT, "DIS02", fallback));
        Map<String, String> trait = new HashMap<>(Map.of("name", "Fértil", "target", "FAMILY_RICHNESS",
                "family", "", "modifierPercent", "50"));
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
        assertEquals("FAM06", f.economy.families.rows().get(5).getCode());
        assertEquals(List.of(), service.delete(PlaceKind.FAMILY, "FAM06"));
        assertEquals(5, f.economy.families.rows().size());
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
        Map<String, String> form = matrixForm(WeightTable.PLANET_DISTRICTS);
        form.put("w|PLA01|DIS01", "abc");
        form.put("w|PLA02|DIS01", "120");
        form.put("w|PLA03|DIS01", "0");
        assertEquals(List.of("Continental / Habitable: \"abc\" no es un número.",
                "Oceánico / Habitable: tiene que ir de 0 a 100."),
                service.saveWeights(WeightTable.PLANET_DISTRICTS, form));
        assertEquals(before, f.weights.rows().size());
        assertEquals(35, service.catalog().weight(WeightTable.PLANET_DISTRICTS, "PLA03", "DIS01"));
    }

    // ---------- Piezas ----------

    private static Map<String, String> starForm(String name, String min, String max) {
        Map<String, String> form = new HashMap<>();
        form.put("name", name);
        form.put("minPlanets", min);
        form.put("maxPlanets", max);
        form.put("solarEnergyPercent", "160");
        form.put("color", "#aabbcc");
        return form;
    }

    /** La tabla tal como la manda el formulario: cada celda con su valor actual. */
    private Map<String, String> matrixForm(WeightTable table) {
        Map<String, String> form = new HashMap<>();
        PlaceCatalog c = service.catalog();
        for (String row : c.rows(table)) {
            for (String col : c.columns(table)) {
                double v = c.weight(table, row, col);
                form.put("w|" + row + "|" + col, v == 0 ? "" : String.valueOf(v));
            }
        }
        return form;
    }

}
