package com.microgames.fallenempire.colony.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.factions.catalog.Faction;
import com.microgames.fallenempire.factions.catalog.FactionRepository;
import com.microgames.fallenempire.logistics.LogisticsOrder;
import com.microgames.fallenempire.logistics.LogisticsOrderRepository;
import com.microgames.fallenempire.map.MapFleets;
import com.microgames.fallenempire.map.NpcStations;
import com.microgames.fallenempire.map.Sector;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.warfare.Encounter;
import com.microgames.fallenempire.warfare.EncounterRepository;

/**
 * Mapa de la galaxia de la web de colonias: todos conocen sectores, estrellas, rutas, quién domina cada sector y las
 * estaciones; lo de dentro de un sistema, solo con visión. Ana (100) mira salvo que se diga otra cosa.
 */
class GalaxyMapServiceTest {

    private final DomainViewFixture x = new DomainViewFixture();
    private final long game = x.f.game.getId();

    private GalaxyMap.Data data() {
        return x.maps.data(game, DomainViewFixture.ANA, false).orElseThrow();
    }

    private static GalaxyMap.SystemPoint system(GalaxyMap.Data d, long id) {
        return d.sistemas().stream().filter(s -> s.id() == id).findFirst().orElseThrow();
    }

    private static long systemOf(Colony c) {
        return c.getPlanet().getSystem().getId();
    }

    @Test
    void todosConocenSectoresEstrellasRutasYEstaciones() {
        GalaxyMap.Data d = data();
        assertEquals(x.f.sectors.rows().size(), d.sectores().size());
        assertEquals(x.f.systems.rows().size(), d.sistemas().size());
        assertEquals(x.f.lanes.rows().size(), d.rutas().size());
        assertTrue(d.sistemas().stream().noneMatch(GalaxyMap.SystemPoint::vision));
        long npc = x.f.sectors.rows().stream().filter(s -> NpcStations.npc(s.getRole())).count();
        assertTrue(npc > 0, "la galaxia de prueba tiene núcleo imperial y zonas de facción");
        assertEquals(npc, d.sistemas().stream().filter(s -> s.estacion() != null).count(),
                "una estación por sector no jugador, aunque no se vea");
        assertTrue(d.sistemas().stream().filter(s -> s.estacion() != null)
                .allMatch(s -> s.estacion().startsWith("Estación de ")));
        assertEquals(GalaxyMapService.NOTE_SIGHT, d.nota());
    }

    @Test
    void cadaDuenoTieneSuTonoYLasFaccionesDominanSusSectores() {
        GalaxyMap.Data d = data();
        assertEquals("tuyo", d.duenos().get("tuyo").tono());
        assertEquals("Tu dominio", d.duenos().get("tuyo").nombre());
        String berto = "j" + x.berto.getOwner().getId();
        assertEquals("Berto", d.duenos().get(berto).nombre());
        assertEquals("rival", d.duenos().get(berto).tono());
        assertEquals("imperio", d.duenos().get("FAC01").tono());
        assertEquals("legitimistas", d.duenos().get("FAC02").tono());
        for (Sector s : x.f.sectors.rows()) {
            GalaxyMap.Sector v = d.sectores().stream().filter(o -> o.id() == s.getId()).findFirst().orElseThrow();
            if (NpcStations.npc(s.getRole())) {
                assertTrue(v.control() != null && v.control().startsWith("FAC"), "lo domina su facción");
            } else {
                assertNull(v.control(), "nadie domina aún los sectores de los jugadores");
            }
            assertTrue(v.nombre().startsWith("Sector "));
            assertFalse(v.tipo().isBlank());
        }
    }

    @Test
    void lasColoniasYElControlDeUnSistemaSoloSeVenConVision() {
        long mine = systemOf(x.ana);
        long theirs = systemOf(x.berto);
        x.f.systems.rows().stream().filter(s -> s.getId() == theirs).findFirst().orElseThrow()
                .setControllerId(x.berto.getOwner().getId());
        x.seen = Set.of(mine);
        GalaxyMap.Data d = data();
        GalaxyMap.SystemPoint a = system(d, mine);
        assertTrue(a.vision());
        assertTrue(a.natal());
        assertEquals(List.of(new GalaxyMap.ColonyCount("tuyo", 1)), a.colonias());
        assertEquals(List.of(new GalaxyMap.OwnColony(x.ana.getId(), x.ana.getName())), a.mias());
        GalaxyMap.SystemPoint b = system(d, theirs);
        assertFalse(b.vision());
        assertTrue(b.colonias().isEmpty());
        assertNull(b.control(), "sin visión no se sabe quién controla el sistema");
        assertFalse(b.natal(), "natal es solo el de quien mira");

        x.seen = Set.of(mine, theirs);
        b = system(data(), theirs);
        String berto = "j" + x.berto.getOwner().getId();
        assertEquals(List.of(new GalaxyMap.ColonyCount(berto, 1)), b.colonias());
        assertEquals(berto, b.control());
        assertTrue(b.mias().isEmpty());
    }

    @Test
    void losJugadoresDeTuAlianzaSonAliados() {
        Map<String, GalaxyMap.Owner> owners = GalaxyMapService.owners(1, Map.of(1L, "Ana", 2L, "Berto", 3L, "Carla"),
                Map.of(1L, "Orden", 2L, "Orden", 3L, "Otra"), List.of(), "Dominio");
        assertEquals("aliado", owners.get("j2").tono());
        assertEquals("Orden", owners.get("j2").alianza());
        assertEquals("rival", owners.get("j3").tono());
        assertEquals("Orden", owners.get("tuyo").alianza());
        Map<String, GalaxyMap.Owner> spectator = GalaxyMapService.owners(0, Map.of(2L, "Berto"), Map.of(), List.of(),
                "Dominio");
        assertFalse(spectator.containsKey("tuyo"), "quien no juega no tiene dominio");
        assertEquals("rival", spectator.get("j2").tono());
    }

    @Test
    void lasFlotasAjenasSoloSeVenConVisionYLosCombatesTambien() {
        long mine = systemOf(x.ana);
        long theirs = systemOf(x.berto);
        x.markers.add(new MapFleets.Marker(mine, 0, 0, true, "Primera flota (3)"));
        x.markers.add(new MapFleets.Marker(theirs, 0, 0, false, "Flota ajena (2)"));
        x.markers.add(new MapFleets.Marker(theirs, mine, 0.5, false, "Flota ajena (1)"));
        x.encounters.repository(EncounterRepository.class)
                .save(new Encounter(x.f.game, star(mine), 0, x.ana.getOwner().getId() + ""));
        x.encounters.repository(EncounterRepository.class)
                .save(new Encounter(x.f.game, star(theirs), 0, x.berto.getOwner().getId() + ""));
        x.seen = Set.of(mine);
        GalaxyMap.Data d = data();
        assertEquals(2, d.flotas().size(), "la suya y la ajena que viaja hacia un sistema que ve");
        GalaxyMap.Fleet own = d.flotas().get(0);
        assertTrue(own.propia());
        assertFalse(own.enViaje());
        assertEquals(system(d, mine).x(), own.x());
        GalaxyMap.Fleet coming = d.flotas().get(1);
        assertTrue(coming.enViaje());
        assertEquals(Long.valueOf(mine), coming.hacia());
        double midX = (system(d, mine).x() + system(d, theirs).x()) / 2;
        assertEquals(midX, coming.x(), 0.2, "a mitad de tramo");
        assertEquals(GalaxyMapService.COMBAT, system(d, mine).combate());
        assertNull(system(d, theirs).combate(), "un combate sin visión no se ve");
    }

    @Test
    void laLogisticaActivaSigueElCaminoMasCorto() {
        LogisticsOrderRepository repo = x.logistics.repository(LogisticsOrderRepository.class);
        repo.save(new LogisticsOrder(x.f.game, x.ana.getOwner(), x.ana, x.berto, "R01", 10, 0, 1, null));
        LogisticsOrder paused = new LogisticsOrder(x.f.game, x.ana.getOwner(), x.berto, x.ana, "R01", 10, 0, 1, null);
        paused.setPaused(true);
        repo.save(paused);
        GalaxyMap.Data d = data();
        assertEquals(1, d.flujos().size(), "la pausada no sale");
        List<Long> camino = d.flujos().get(0).camino();
        assertEquals(systemOf(x.ana), camino.get(0));
        assertEquals(systemOf(x.berto), camino.get(camino.size() - 1));
        for (int i = 0; i < camino.size() - 1; i++) {
            long a = camino.get(i);
            long b = camino.get(i + 1);
            assertTrue(d.rutas().stream().anyMatch(r -> (r.a() == a && r.b() == b) || (r.a() == b && r.b() == a)),
                    "cada paso del camino es una ruta");
        }
        assertTrue(x.maps.data(game, DomainViewFixture.BERTO, false).orElseThrow().flujos().isEmpty(),
                "cada uno ve solo su logística");
    }

    @Test
    void laGalaxiaDibujadaCabeEnSuRadioConElCentroEnCero() {
        GalaxyMap.Data d = data();
        assertTrue(d.radio() > 0);
        assertTrue(d.sistemas().stream().allMatch(s -> Math.hypot(s.x(), s.y()) < d.radio()));
        assertTrue(d.sectores().stream().allMatch(s -> Math.hypot(s.x(), s.y()) + s.r() <= d.radio()));
        double minX = d.sectores().stream().mapToDouble(GalaxyMap.Sector::x).min().orElseThrow();
        double maxX = d.sectores().stream().mapToDouble(GalaxyMap.Sector::x).max().orElseThrow();
        assertEquals(0, minX + maxX, 0.2, "el centro de los sectores queda en 0");
    }

    @Test
    void elPersonalLoVeTodoYOtraPartidaNoTieneMapa() {
        GalaxyMap.Data d = x.maps.data(game, 999, true).orElseThrow();
        assertTrue(d.sistemas().stream().allMatch(GalaxyMap.SystemPoint::vision));
        assertEquals(GalaxyMapService.NOTE_ALL, d.nota());
        assertTrue(x.maps.data(game + 1, DomainViewFixture.ANA, true).isEmpty());
        assertTrue(x.maps.page(game + 1, "Otra", "", DomainViewFixture.ANA, false).isEmpty());
    }

    @Test
    void laPaginaMarcaElMapaEnLaNavegacion() {
        GalaxyMap.Page p = x.maps.page(game, "Colonias", "Ciclo 1 · Jornada 1", DomainViewFixture.ANA, false)
                .orElseThrow();
        assertTrue(p.nav().menus().stream().flatMap(m -> m.links().stream())
                .anyMatch(l -> l.active() && "Mapa".equals(l.label())));
        assertNotNull(p.start());
        assertFalse(p.start().mustChoose(), "Ana ya tiene sector");
        assertEquals(DomainFrameService.DEFAULT_ORN_SET, p.ornSet());
    }

    @Test
    void cadaFaccionNuevaSaleConElTonoComun() {
        List<Faction> list = x.factions.repository(FactionRepository.class).findAllByOrderByCode();
        Map<String, GalaxyMap.Owner> owners = GalaxyMapService.owners(1, Map.of(), Map.of(), list, "Dominio");
        assertEquals(list.size() + 1, owners.size());
        assertTrue(list.stream().allMatch(f -> owners.get(f.getCode()).nombre().equals(f.getName())));
        assertEquals("faccion", GalaxyMapService.FACTION_TONES.getOrDefault("FAC99", GalaxyMapService.FACTION));
    }

    private StarSystem star(long id) {
        return x.f.systems.rows().stream().filter(s -> s.getId() == id).findFirst().orElseThrow();
    }
}
