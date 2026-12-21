package com.microgames.fallenempire.battle.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Estados de los botones de postquemadores y maniobras de la tarjeta grande, y el color del casco. */
class GroupPanelTest {

    private static final BattleView.Exposure EXPOSURE = new BattleView.Exposure("Contacto", "contact", 1, "fa-eye-slash");

    @Test
    void sinElSistemaEstaApagado() {
        assertEquals("off", BattleView.GroupPanel.fuelState(false, true, 100));
    }

    @Test
    void sinCombustibleEsRojoFijoAunqueEsteEncendido() {
        assertEquals("empty", BattleView.GroupPanel.fuelState(true, true, 0));
        assertEquals("empty", BattleView.GroupPanel.fuelState(true, false, 0));
    }

    @Test
    void enReservaAvisaEncendidoOApagado() {
        int low = BattleView.GroupPanel.FUEL_LOW_PERCENT;
        assertEquals("low", BattleView.GroupPanel.fuelState(true, false, low));
        assertEquals("low", BattleView.GroupPanel.fuelState(true, true, 1));
    }

    @Test
    void conCombustibleEncendidoOListo() {
        int fuel = BattleView.GroupPanel.FUEL_LOW_PERCENT + 1;
        assertEquals("on", BattleView.GroupPanel.fuelState(true, true, fuel));
        assertEquals("ready", BattleView.GroupPanel.fuelState(true, false, fuel));
    }

    @Test
    void colorDelCascoPorLoQueLeQueda() {
        assertEquals("ok", panel(60, 100).hullLevel());
        assertEquals("mid", panel(59, 100).hullLevel());
        assertEquals("low", panel(29, 100).hullLevel());
        assertEquals(0, panel(5, 0).hullPercent());
    }

    @Test
    void colorDeLaBarraDeCombustible() {
        assertEquals("ok", fuel(100).fuelLevel());
        assertEquals("ok", fuel(66).fuelLevel());
        assertEquals("mid", fuel(65).fuelLevel());
        assertEquals("mid", fuel(33).fuelLevel());
        assertEquals("low", fuel(32).fuelLevel());
        assertEquals("low", fuel(1).fuelLevel());
        assertEquals("empty", fuel(0).fuelLevel());
    }

    @Test
    void gastaCombustibleSoloEncendidoYConDeposito() {
        BattleView.GroupPanel on = new BattleView.GroupPanel("CL-1", "Crucero", 3, null, "position", "En espera",
                0, 0, 1, 1, null, EXPOSURE, false, "Propulsores", 75, 40, true, true, true, false, 40, null, null, null, null, null);
        BattleView.GroupPanel dry = new BattleView.GroupPanel("CL-1", "Crucero", 3, null, "position", "En espera",
                0, 0, 1, 1, null, EXPOSURE, false, "Propulsores", 75, 40, true, true, true, false, 0, null, null, null, null, null);
        assertEquals(true, on.fuelBurning());
        assertEquals(false, dry.fuelBurning());
        assertEquals(false, fuel(40).fuelBurning());
    }

    @Test
    void laPotenciaSoloActuaConLosSensoresEnActivo() {
        assertTrue(new BattleView.SensorPanel("Sensor", "ACTIVE", java.util.List.of(), "HIGH", java.util.List.of(), "WIDE",
                java.util.List.of(), 65, "Analizando", 120, 0, 0, 0, java.util.List.of()).powerActive());
        assertFalse(new BattleView.SensorPanel("Sensor", "PASSIVE", java.util.List.of(), "HIGH", java.util.List.of(), "WIDE",
                java.util.List.of(), 65, "Analizando", 120, 0, 0, 0, java.util.List.of()).powerActive());
    }

    @Test
    void lecturasDelModoElegidoDeLosSensores() {
        BattleView.SensorReading passive = new BattleView.SensorReading("PASSIVE", "Pasivo", "", 0, 4000, 100);
        BattleView.SensorReading active = new BattleView.SensorReading("ACTIVE", "Activo", "", 10, 4400, 100);
        assertEquals(active, new BattleView.SensorPanel("Sensor", "ACTIVE", java.util.List.of(passive, active), "NORMAL",
                java.util.List.of(), "WIDE", java.util.List.of(), 65, "Analizando", 100, 0, 0, 0, java.util.List.of())
                .current());
        assertEquals(passive, new BattleView.SensorPanel("Sensor", "?", java.util.List.of(passive, active), "NORMAL",
                java.util.List.of(), "WIDE", java.util.List.of(), 65, "Analizando", 100, 0, 0, 0, java.util.List.of())
                .current());
    }

    @Test
    void estadoDeLasPistasSegunElUmbralMasBajo() {
        BattleView.FireControlPanel fc = new BattleView.FireControlPanel("Computadora", 3, "+1", 75, java.util.List.of(),
                java.util.List.of(new BattleView.WeaponMark(1, "Láser", 40), new BattleView.WeaponMark(2, "Cañón", 100)));
        assertEquals("free", fc.state(new BattleView.TrackView("Principal", null, null, 0, "", false)));
        assertEquals("tracking", fc.state(new BattleView.TrackView("Principal", "K07", "Crucero", 39, "2 t", false)));
        assertEquals("ready", fc.state(new BattleView.TrackView("Principal", "K07", "Crucero", 40, "", false)));
    }

    @Test
    void armaAsignadaAUnaPista() {
        BattleView.PanelWeapon laser = new BattleView.PanelWeapon(1, "Láser", 2, "weapon", "Corta distancia",
                "Disparando", "fire", "K07", 0, "Principal", null, 3, 5, 120, 200, 4, 1.0);
        BattleView.GroupPanel p = new BattleView.GroupPanel("CL-1", "Crucero", 3, null, "position", "En espera", 0, 0,
                1, 1, null, EXPOSURE, false, "Propulsores", 75, 40, true, false, true, false, 100, null, null,
                java.util.List.of(laser), null, null);
        assertEquals(true, p.assignedTo(1, "Principal"));
        assertEquals(false, p.assignedTo(1, "Prioritaria"));
        assertEquals(false, p.assignedTo(2, "Principal"));
    }

    @Test
    void cadenciaEnTexto() {
        assertEquals("1 por UT", BattleView.PanelWeapon.cadenceLabel(1.0));
        assertEquals("2 por UT", BattleView.PanelWeapon.cadenceLabel(0.5));
        assertEquals("3 por UT", BattleView.PanelWeapon.cadenceLabel(0.3));
        assertEquals("1 cada 3 UT", BattleView.PanelWeapon.cadenceLabel(3.0));
        assertEquals("1 cada 1,5 UT", BattleView.PanelWeapon.cadenceLabel(1.5));
    }

    @Test
    void municionPorReservaOPorCargador() {
        BattleView.PanelWeapon withReserve = new BattleView.PanelWeapon(1, "Cañón", 1, "weapon", "Distancia",
                "Disparando", "fire", null, 0, null, null, 3, 5, 50, 200, 4, 1.0);
        BattleView.PanelWeapon flares = new BattleView.PanelWeapon(3, "Bengalas", 1, "flare", "Bengalas",
                "Contra misiles", "flare", null, 0, null, null, 2, 20, 0, 0, 0, 1.0);
        BattleView.PanelWeapon bay = new BattleView.PanelWeapon(4, "Bahía", 1, "service", "Servicio",
                "Repara", "service", null, 0, null, null, 0, 0, 0, 0, 0, 0);
        assertEquals(25, withReserve.ammoPercent());
        assertEquals("mid", withReserve.ammoLevel());
        assertEquals(10, flares.ammoPercent());
        assertEquals("mid", flares.ammoLevel());
        assertEquals(-1, bay.ammoPercent());
    }

    @Test
    void ordenesPorSeccionYLaMarcada() {
        BattleView.PanelOrder hold = order(1L, "Mantener posición", "Movimientos", true);
        BattleView.PanelOrder patrol = order(2L, "Patrulla", "Misiones", false);
        BattleView.OrderPanel panel = new BattleView.OrderPanel("En espera", null, true, null, null,
                java.util.List.of(hold, patrol), null);
        assertEquals(java.util.List.of("Movimientos", "Misiones"), panel.sections());
        assertEquals(java.util.List.of(hold), panel.inSection("Movimientos"));
        assertEquals(java.util.List.of(patrol), panel.inSection("Misiones"));
        assertEquals(hold, panel.selected());
    }

    @Test
    void dividirDeUnaATodasMenosUna() {
        BattleView.GroupOps seven = new BattleView.GroupOps(7, true, null, null, false, null, java.util.List.of());
        assertEquals(1, seven.splitMin());
        assertEquals(6, seven.splitMax());
        assertEquals(3, seven.splitDefault());
        BattleView.GroupOps two = new BattleView.GroupOps(2, true, null, null, false, null, java.util.List.of());
        assertEquals(1, two.splitMax());
        assertEquals(1, two.splitDefault());
    }

    private static BattleView.PanelOrder order(Long id, String name, String group, boolean selected) {
        return new BattleView.PanelOrder("fa-solid fa-anchor", new BattleView.OrderOption(id, name, true, null, null,
                null, java.util.List.of(100), selected, java.util.List.of(), java.util.List.of(), group,
                java.util.List.of()));
    }

    private static BattleView.GroupPanel fuel(int percent) {
        return new BattleView.GroupPanel("CL-1", "Crucero", 3, null, "position", "En espera", 0, 0, 1, 1, null, EXPOSURE, false,
                "Propulsores", 75, 40, true, false, true, false, percent, null, null, null, null, null);
    }

    private static BattleView.GroupPanel panel(long hull, long hullMax) {
        return new BattleView.GroupPanel("CL-1", "Crucero", 3, null, "position", "En espera", 0, 0, hull, hullMax, null, EXPOSURE, false,
                "Propulsores", 75, 40, true, false, true, false, 100, null, null, null, null, null);
    }
}
