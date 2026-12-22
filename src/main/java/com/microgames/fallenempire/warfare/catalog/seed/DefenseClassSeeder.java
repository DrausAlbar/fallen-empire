package com.microgames.fallenempire.warfare.catalog.seed;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.warfare.CombatLoadoutRepository;
import com.microgames.fallenempire.warfare.CombatWeaponRepository;

/**
 * Clases estáticas de las defensas (paso 7.4). Necesita las armas del catálogo de naves, cuya siembra no tiene orden
 * fijo entre las demás: se hace con la aplicación ya lista, detrás de todas las siembras.
 */
@Component
public class DefenseClassSeeder {

    private final FleetShipClassRepository classes;
    private final CombatWeaponRepository weapons;
    private final CombatLoadoutRepository loadouts;

    public DefenseClassSeeder(FleetShipClassRepository classes, CombatWeaponRepository weapons,
                              CombatLoadoutRepository loadouts) {
        this.classes = classes;
        this.weapons = weapons;
        this.loadouts = loadouts;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void seed() {
        DefenseClassBaseline.ensure(classes, weapons, loadouts);
    }
}
