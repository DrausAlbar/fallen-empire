package com.microgames.fallenempire.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.colony.ColonyBuilding;
import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyConstruction;
import com.microgames.fallenempire.colony.ColonyConstructionRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionModifier;
import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.seed.ConstructionVariantsBaseline;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.catalog.seed.ConstructionCatalogBaseline;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.map.catalog.DistrictKindRepository;
import com.microgames.fallenempire.map.catalog.DistrictZoneRepository;
import com.microgames.fallenempire.map.catalog.seed.PlaceCatalogFixture;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Herramienta, Economía → Construcciones: el borrador, la validación y no borrar lo que se usa. */
class AdminConstructionServiceTest {

    private final PlaceCatalogFixture f = PlaceCatalogFixture.seeded();
    private final MemoryTable<ConstructionType> types = new MemoryTable<>("fe_construction_type", 1);
    private final MemoryTable<ConstructionModifier> modifiers = new MemoryTable<>("fe_construction_modifier", 1);
    private final MemoryTable<ColonyBuilding> built = new MemoryTable<>("fe_colony_building", 1);
    private final MemoryTable<ColonyConstruction> queued = new MemoryTable<>("fe_colony_construction", 1);
    private final MemoryTable<ShipClass> classes = new MemoryTable<>("fe_ship_class", 1);
    private final AdminConstructionService service;

    AdminConstructionServiceTest() {
        ConstructionCatalogBaseline.seed(types.repository(ConstructionTypeRepository.class));
        ConstructionVariantsBaseline.seed(types.repository(ConstructionTypeRepository.class),
                modifiers.repository(ConstructionModifierRepository.class));
        service = new AdminConstructionService(types.repository(ConstructionTypeRepository.class),
                f.economy.buildings.repository(ProductionBuildingRepository.class),
                f.districts.repository(DistrictKindRepository.class),
                built.repository(ColonyBuildingRepository.class),
                queued.repository(ColonyConstructionRepository.class),
                classes.repository(FleetShipClassRepository.class),
                f.zones.repository(DistrictZoneRepository.class),
                modifiers.repository(ConstructionModifierRepository.class),
                f.economy.resources.repository(ResourceRepository.class),
                new ConstructionSheets(f.economy.buildings.repository(ProductionBuildingRepository.class),
                        f.economy.recipes.repository(RecipeRepository.class),
                        f.economy.resources.repository(ResourceRepository.class)));
        ShipClass battery = new ShipClass();
        ReflectionTestUtils.setField(battery, "id", 1L);
        battery.setCode(ConstructionCatalogBaseline.BATTERY_CLASS);
        battery.setName("Batería planetaria");
        classes.repository(FleetShipClassRepository.class).save(battery);
    }

    private static Map<String, String> form(String name, String kind, String building, String... districts) {
        Map<String, String> m = new HashMap<>(Map.of("name", name, "kind", kind, "productionBuilding", building,
                "maxLevel", "3", "buildSeconds", "7200", "costCredits", "100", "energy", "-1", "storage", "0",
                "housing", "0", "notes", ""));
        for (String d : districts) {
            m.put("district_" + d, "on");
        }
        return m;
    }

    @Test
    void theDraftIsCompleteAndConsistent() {
        AdminConstructionService.Page page = service.page();
        assertEquals(47, page.rows().size());
        assertEquals("CON49", page.nextCode());
        assertEquals(2, page.rows().stream().filter(r -> r.kind().equals("DEFENSE")).count(), "batería y plataforma");
        assertEquals(List.of(ConstructionCatalogBaseline.BATTERY_CLASS),
                page.defenseClasses().stream().map(AdminConstructionService.Option::value).toList());
        List<String> buildingCodes = page.buildings().stream().map(AdminConstructionService.Option::value).toList();
        for (AdminConstructionService.Row r : page.rows()) {
            assertTrue(r.kind().equals("PRODUCTION") == !r.productionBuilding().isEmpty(), r.code());
            assertTrue(r.productionBuilding().isEmpty() || buildingCodes.contains(r.productionBuilding()), r.code());
            assertFalse(r.districts().isEmpty(), r.code());
        }
        assertEquals(19, page.rows().stream().map(AdminConstructionService.Row::productionBuilding)
                .filter(b -> !b.isEmpty()).distinct().count(), "todos los edificios de producción se construyen");
        assertEquals(24, page.rows().stream().filter(r -> !r.productionBuilding().isEmpty()).count(),
                "uno por edificio de producción y las 5 variantes por zona");
        assertTrue(page.districts().stream().anyMatch(o -> o.value().equals(ConstructionType.ORBITAL)));
    }

    @Test
    void theTreeHasEveryBuildingOnceByCategoryAndTier() {
        AdminConstructionService.Page page = service.page();
        List<String> inTree = page.tree().stream().flatMap(b -> b.levels().stream())
                .flatMap(l -> l.entries().stream()).map(ConstructionTree.Entry::code).sorted().toList();
        assertEquals(page.rows().stream().map(AdminConstructionService.Row::code).sorted().toList(), inTree);
        assertEquals(List.of("Administración", "Población", "Extracción y generación", "Logística", "Refinado", "Producción", "Militar"), page.tree().stream().map(ConstructionTree.Branch::label).toList());
        assertEquals(List.of("CON04", "CON25", "CON26", "CON27", "CON47"), codes(page, "Administración"));
        assertEquals(List.of("CON01", "CON02"), codes(page, "Población"));
        assertEquals(List.of("CON05", "CON06", "CON07", "CON08", "CON09", "CON10", "CON28", "CON29", "CON30", "CON31",
                "CON32", "CON33", "CON48"), codes(page, "Extracción y generación"));
        assertEquals(List.of("CON03", "CON35", "CON36", "CON37", "CON38", "CON39", "CON40", "CON41", "CON42", "CON43",
                "CON44", "CON45", "CON46"), codes(page, "Logística"));
        assertEquals(List.of("CON11", "CON12", "CON13", "CON14"), codes(page, "Refinado"));
        assertEquals(List.of("CON15", "CON16", "CON17", "CON18", "CON19", "CON20", "CON21"), codes(page, "Producción"));
        assertEquals(List.of("CON22", "CON23", "CON24"), codes(page, "Militar"));
        ConstructionTree.Level basic = page.tree().get(2).levels().get(0);
        assertEquals("T0", basic.label(), "el agua y la energía");
        assertEquals(List.of("CON05", "CON06", "CON30", "CON31", "CON32", "CON48"),
                basic.entries().stream().map(ConstructionTree.Entry::code).toList());
        ConstructionTree.Branch refining = page.tree().get(4);
        assertTrue(refining.levels().stream().filter(l -> l.label().equals("T2")).flatMap(l -> l.entries().stream())
                .anyMatch(e -> e.code().equals("CON11")), "la refinería metalúrgica hace refinados");
    }

    private static List<String> codes(AdminConstructionService.Page page, String category) {
        return page.tree().stream().filter(b -> b.label().equals(category)).flatMap(b -> b.levels().stream())
                .flatMap(l -> l.entries().stream()).map(ConstructionTree.Entry::code).sorted().toList();
    }

    @Test
    void theCategoryIsAutomaticUntilOneIsChosen() {
        assertEquals("", service.page().row("CON19").category());
        assertEquals("Producción", service.page().row("CON19").automaticCategory());
        Map<String, String> form = form("Fábrica militar", "PRODUCTION", "BLD015", "TER01");
        form.put("category", "MILITARY");
        assertEquals(List.of(), service.save("CON19", form));
        assertEquals("MILITARY", service.page().row("CON19").category());
        assertTrue(codes(service.page(), "Militar").contains("CON19"));
        form.put("category", "NOPE");
        assertEquals(List.of("La categoría no existe."), service.save("CON19", form));
        form.put("category", "");
        assertEquals(List.of(), service.save("CON19", form));
        assertTrue(codes(service.page(), "Producción").contains("CON19"));
    }

    @Test
    void theSheetShowsEachLevelAndWhatItMakes() {
        ConstructionSheets.Sheet refinery = service.sheet("CON11").orElseThrow();
        assertTrue(refinery.specializes());
        assertEquals(5, refinery.products().size());
        assertEquals("5", refinery.products().get(0).perPulse());
        assertEquals(5, refinery.levels().size());
        assertEquals(26250, refinery.levels().get(4).credits());
        assertEquals("25 Metal", refinery.levels().get(0).goods());
        assertEquals("+50 %", refinery.levels().get(4).bonus());
        ConstructionSheets.Sheet mine = service.sheet("CON07").orElseThrow();
        assertTrue(mine.extracts());
        assertFalse(mine.specializes());
        assertEquals("10", mine.products().get(0).perPulse());
        assertTrue(service.sheet("NOPE").isEmpty());
        ConstructionSheets.Sheet farm = service.sheet("CON10").orElseThrow();
        assertFalse(farm.extracts());
        assertTrue(farm.specializes(), "reparte entre vegetal, animal y productos agrícolas");
        assertEquals(List.of("RES013", "RES014", "RES015"), farm.products().stream()
                .map(ConstructionSheets.Product::code).toList());
        assertEquals("10", farm.products().get(0).perPulse());
    }

    @Test
    void theUpkeepCanBeAutomaticOrWritten() {
        ConstructionTypeRepository repo = types.repository(ConstructionTypeRepository.class);
        Map<String, String> edit = form("Almacén", "STORAGE", "", "TER01");
        edit.put("upkeep", "0,75");
        assertEquals(List.of(), service.save("CON03", edit));
        assertEquals(0.75, repo.findByCode("CON03").orElseThrow().getUpkeep(), 1e-9);
        edit.put("upkeep", "-1");
        assertFalse(service.save("CON03", edit).isEmpty());
        edit.put("upkeep", "");
        assertEquals(List.of(), service.save("CON03", edit));
        org.junit.jupiter.api.Assertions.assertNull(repo.findByCode("CON03").orElseThrow().getUpkeep());
    }

    @Test
    void createsAndValidates() {
        Map<String, String> ok = form("Torre de comunicaciones", "HOUSING", "", "TER01", "ORB");
        ok.put("code", "CON49");
        assertEquals(List.of(), service.save(null, ok));
        ConstructionType t = types.repository(ConstructionTypeRepository.class).findByCode("CON49").orElseThrow();
        assertEquals("ORB,TER01", t.getDistricts());

        Map<String, String> bad = form("Mina", "PRODUCTION", "", new String[0]);
        bad.put("code", "con 1");
        bad.put("maxLevel", "99");
        List<String> errors = service.save(null, bad);
        assertTrue(errors.contains("El código: de 2 a 10 letras mayúsculas o cifras."), errors.toString());
        assertTrue(errors.contains("Ya hay otra construcción llamada Mina."), errors.toString());
        assertTrue(errors.contains("Una construcción de producción necesita su edificio de producción."));
        assertTrue(errors.contains("Marca al menos un terreno donde se construye."));
        assertTrue(errors.contains("Nivel máximo: entre 1 y " + AdminConstructionService.MAX_LEVEL + "."));
    }

    @Test
    void whatABuildingReplacesIsAnotherOneOfTheCatalog() {
        assertEquals("CON10", service.page().row("CON28").insteadOf(), "la hidropónica, a la granja");
        Map<String, String> edit = form("Granja hidropónica", "PRODUCTION", "BLD018", "TER01");
        assertEquals(List.of(), service.save("CON28", edit));
        assertEquals("CON10", service.page().row("CON28").insteadOf(), "sin el campo, no se toca");
        edit.put("insteadOf", "CON28");
        assertEquals(List.of("La construcción a la que sustituye debe ser otra del catálogo."),
                service.save("CON28", edit));
        edit.put("insteadOf", "");
        assertEquals(List.of(), service.save("CON28", edit));
        assertEquals("", service.page().row("CON28").insteadOf());
    }

    @Test
    void editsAndDoesNotDeleteWhatIsUsed() {
        Map<String, String> edit = form("Mina profunda", "PRODUCTION", "BLD003", "TER03");
        edit.put("extraction", "true");
        assertEquals(List.of(), service.save("CON07", edit));
        ConstructionType mine = types.repository(ConstructionTypeRepository.class).findByCode("CON07").orElseThrow();
        assertEquals("Mina profunda", mine.getName());
        assertTrue(mine.isExtraction());

        built.repository(ColonyBuildingRepository.class).save(new ColonyBuilding(null, 1, 1, "CON07", 1));
        assertEquals(List.of("No se puede borrar: hay colonias que la tienen construida o en obras."),
                service.delete("CON07"));
        assertEquals(List.of(), service.delete("CON04"));
        assertTrue(types.repository(ConstructionTypeRepository.class).findByCode("CON04").isEmpty());
    }

    @Test
    void savesTheVariantFieldsAndKeepsWhatTheFormDoesNotBring() {
        Map<String, String> edit = form("Gasífera", "PRODUCTION", "BLD005", "TER03");
        edit.put("extraction", "true");
        edit.put("exzone_ZON08", "on");
        edit.put("solarShown", "1");
        edit.put("extractionCoproduct", "RES010");
        edit.put("extractionCoproductRatio", "0,25");
        edit.put("modifiersShown", "1");
        edit.put("mod_PRODUCTION_ZON09", "15");
        edit.put("mod_ENERGY_ZON06", "0");
        edit.put("exzone_TER06", "on");
        edit.put("openAirShown", "1");
        edit.put("openAir", "on");
        assertEquals(List.of(), service.save("CON09", edit));
        ConstructionTypeRepository repo = types.repository(ConstructionTypeRepository.class);
        ConstructionType gas = repo.findByCode("CON09").orElseThrow();
        assertEquals("ZON08,TER06", gas.getExcludedZones(), "un terreno también se puede excluir");
        assertTrue(gas.isOpenAir());
        assertFalse(gas.isSolar(), "casilla sin marcar");
        assertEquals(0.25, gas.getExtractionCoproductRatio(), 1e-9);
        AdminConstructionService.Row row = service.page().rows().stream().filter(r -> r.code().equals("CON09"))
                .findFirst().orElseThrow();
        assertEquals(Map.of("PRODUCTION_ZON09", 15), row.modifiers(), "el 0 no se guarda");

        edit.remove("modifiersShown");
        edit.remove("solarShown");
        assertEquals(List.of(), service.save("CON09", edit));
        assertEquals(1, modifiers.repository(ConstructionModifierRepository.class).findByConstructionCode("CON09")
                .size(), "sin la tabla en el formulario, no se tocan");

        Map<String, String> bad = form("Planta eléctrica", "PRODUCTION", "BLD002", "TER04");
        bad.put("zone_ZON05", "on");
        bad.put("exzone_ZON05", "on");
        bad.put("extractionCoproduct", "RES010");
        bad.put("extractionCoproductRatio", "0");
        bad.put("modifiersShown", "1");
        bad.put("mod_HOUSING_ZON01", "-200");
        List<String> errors = service.save("CON06", bad);
        assertTrue(errors.contains("Un clima, una característica o un terreno no puede ser a la vez requerido y excluido."), errors.toString());
        assertTrue(errors.contains("Solo las de extracción llevan coproducto de extracción."), errors.toString());
        assertTrue(errors.stream().anyMatch(e -> e.startsWith("Coproducto por unidad extraída")), errors.toString());
        assertTrue(errors.stream().anyMatch(e -> e.startsWith("Modificador de ZON01")), errors.toString());

        assertEquals(List.of(), service.delete("CON09"));
        assertTrue(modifiers.repository(ConstructionModifierRepository.class).findByConstructionCode("CON09")
                .isEmpty(), "al borrar la construcción se van sus modificadores");
    }

    @Test
    void defensesNeedAStaticClassAndUnits() {
        Map<String, String> noClass = form("Torreta", "DEFENSE", "", "ORB");
        noClass.put("code", "CON49");
        noClass.put("defenseUnits", "2");
        assertFalse(service.save(null, noClass).isEmpty());
        noClass.put("defenseClass", ConstructionCatalogBaseline.BATTERY_CLASS);
        assertEquals(List.of(), service.save(null, noClass));
        assertEquals(2, types.repository(ConstructionTypeRepository.class).findByCode("CON49").orElseThrow()
                .getDefenseUnits());
        Map<String, String> housing = form("Casas", "HOUSING", "", "TER01");
        housing.put("code", "CON28");
        housing.put("defenseClass", ConstructionCatalogBaseline.BATTERY_CLASS);
        assertFalse(service.save(null, housing).isEmpty(), "solo las defensas llevan clase de defensa");
    }
}