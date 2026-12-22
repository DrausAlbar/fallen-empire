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
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.catalog.seed.ConstructionCatalogBaseline;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.map.catalog.DistrictKindRepository;
import com.microgames.fallenempire.map.catalog.seed.PlaceCatalogFixture;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Herramienta, Economía → Construcciones: el borrador, la validación y no borrar lo que se usa. */
class AdminConstructionServiceTest {

    private final PlaceCatalogFixture f = PlaceCatalogFixture.seeded();
    private final MemoryTable<ConstructionType> types = new MemoryTable<>("fe_construction_type", 1);
    private final MemoryTable<ColonyBuilding> built = new MemoryTable<>("fe_colony_building", 1);
    private final MemoryTable<ColonyConstruction> queued = new MemoryTable<>("fe_colony_construction", 1);
    private final MemoryTable<ShipClass> classes = new MemoryTable<>("fe_ship_class", 1);
    private final AdminConstructionService service;

    AdminConstructionServiceTest() {
        ConstructionCatalogBaseline.seed(types.repository(ConstructionTypeRepository.class));
        service = new AdminConstructionService(types.repository(ConstructionTypeRepository.class),
                f.economy.buildings.repository(ProductionBuildingRepository.class),
                f.districts.repository(DistrictKindRepository.class),
                built.repository(ColonyBuildingRepository.class),
                queued.repository(ColonyConstructionRepository.class),
                classes.repository(FleetShipClassRepository.class));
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
        assertEquals(24, page.rows().size());
        assertEquals("CON25", page.nextCode());
        assertEquals(2, page.rows().stream().filter(r -> r.kind().equals("DEFENSE")).count(), "batería y plataforma");
        assertEquals(List.of(ConstructionCatalogBaseline.BATTERY_CLASS),
                page.defenseClasses().stream().map(AdminConstructionService.Option::value).toList());
        List<String> buildingCodes = page.buildings().stream().map(AdminConstructionService.Option::value).toList();
        for (AdminConstructionService.Row r : page.rows()) {
            assertTrue(r.kind().equals("PRODUCTION") == !r.productionBuilding().isEmpty(), r.code());
            assertTrue(r.productionBuilding().isEmpty() || buildingCodes.contains(r.productionBuilding()), r.code());
            assertFalse(r.districts().isEmpty(), r.code());
        }
        assertEquals(17, page.rows().stream().filter(r -> !r.productionBuilding().isEmpty()).count(),
                "un edificio por cada edificio de producción");
        assertTrue(page.districts().stream().anyMatch(o -> o.value().equals(ConstructionType.ORBITAL)));
    }

    @Test
    void createsAndValidates() {
        Map<String, String> ok = form("Torre de comunicaciones", "HOUSING", "", "DIS01", "ORB");
        ok.put("code", "CON25");
        assertEquals(List.of(), service.save(null, ok));
        ConstructionType t = types.repository(ConstructionTypeRepository.class).findByCode("CON25").orElseThrow();
        assertEquals("DIS01,ORB", t.getDistricts());

        Map<String, String> bad = form("Mina", "PRODUCTION", "", new String[0]);
        bad.put("code", "con 1");
        bad.put("maxLevel", "99");
        List<String> errors = service.save(null, bad);
        assertTrue(errors.contains("El código: de 2 a 10 letras mayúsculas o cifras."), errors.toString());
        assertTrue(errors.contains("Ya hay otra construcción llamada Mina."), errors.toString());
        assertTrue(errors.contains("Una construcción de producción necesita su edificio de producción."));
        assertTrue(errors.contains("Marca al menos un distrito donde se construye."));
        assertTrue(errors.contains("Nivel máximo: entre 1 y " + AdminConstructionService.MAX_LEVEL + "."));
    }

    @Test
    void editsAndDoesNotDeleteWhatIsUsed() {
        Map<String, String> edit = form("Mina profunda", "PRODUCTION", "BLD003", "DIS03");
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
    void defensesNeedAStaticClassAndUnits() {
        Map<String, String> noClass = form("Torreta", "DEFENSE", "", "ORB");
        noClass.put("code", "CON25");
        noClass.put("defenseUnits", "2");
        assertFalse(service.save(null, noClass).isEmpty());
        noClass.put("defenseClass", ConstructionCatalogBaseline.BATTERY_CLASS);
        assertEquals(List.of(), service.save(null, noClass));
        assertEquals(2, types.repository(ConstructionTypeRepository.class).findByCode("CON25").orElseThrow()
                .getDefenseUnits());
        Map<String, String> housing = form("Casas", "HOUSING", "", "DIS01");
        housing.put("code", "CON26");
        housing.put("defenseClass", ConstructionCatalogBaseline.BATTERY_CLASS);
        assertFalse(service.save(null, housing).isEmpty(), "solo las defensas llevan clase de defensa");
    }
}