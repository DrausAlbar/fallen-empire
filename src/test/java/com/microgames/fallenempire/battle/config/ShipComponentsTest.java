package com.microgames.fallenempire.battle.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.SensorType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;

class ShipComponentsTest {

    @Test
    void moreSignatureNeedsMoreThrustForTheSameSpeed() {
        assertEquals(100, CombatFormulas.speedFromThrust(40, 40));
        assertEquals(100, CombatFormulas.speedFromThrust(80, 80));
        assertEquals(71, CombatFormulas.speedFromThrust(40, 80));
        // el doble de velocidad pide 4 veces el empuje
        assertEquals(200, CombatFormulas.speedFromThrust(160, 40));
        assertEquals(1, CombatFormulas.speedFromThrust(0, 40));
    }

    @Test
    void theStandardThrustersGiveTheReferenceSpeeds() {
        assertEquals(150, CombatFormulas.speedFromThrust(2 * 9, 8));     // caza ligero
        assertEquals(122, CombatFormulas.speedFromThrust(2 * 9, 12));    // caza pesado
        assertEquals(77, CombatFormulas.speedFromThrust(2 * 7.5, 25));   // destructor
        assertEquals(53, CombatFormulas.speedFromThrust(3 * 7.5, 80));   // nave de apoyo
        assertEquals(41, CombatFormulas.speedFromThrust(17, 100));       // acorazado
        assertEquals(48, CombatFormulas.speedFromThrust(2 * 17, 150));   // capital
    }

    @Test
    void theClassTakesItsSpeedAndSensorsFromWhatItCarries() {
        ShipClass c = new ShipClass();
        c.setSignature(40);
        c.setSpeed(60);
        Equipment thruster = piece(EquipmentType.PROPULSION);
        thruster.setThrust(7.5);
        Equipment sensor = piece(EquipmentType.SENSOR);
        sensor.setPower(95.4);
        sensor.setSensorType(SensorType.LOW_FREQUENCY);

        ShipComponents.apply(c, List.of(new ShipComponents.Mount(thruster, 2), new ShipComponents.Mount(sensor, 1)));

        assertEquals(61, c.getSpeed());
        assertEquals(95, c.getSensors());
        assertEquals(SensorType.LOW_FREQUENCY, c.getSensorType());

        ShipComponents.apply(c, List.of(new ShipComponents.Mount(thruster, 2)));
        assertEquals(0, c.getSensors());
        assertNull(c.getSensorType());
    }

    @Test
    void eachWeaponSlotGetsTheChannelsAndAcquisitionOfItsOwnFireControl() {
        ShipClassWeapon first = new ShipClassWeapon();
        first.setSlot(1);
        ShipClassWeapon second = new ShipClassWeapon();
        second.setSlot(2);
        Equipment fast = piece(EquipmentType.FIRE_CONTROL);
        fast.setChannels(3);
        fast.setAcquisition(0.6);
        Equipment slow = piece(EquipmentType.FIRE_CONTROL);
        slow.setChannels(2);
        slow.setAcquisition(0.25);

        List<ShipClassWeapon> changed = ShipComponents.applyFireControl(List.of(first, second),
                List.of(new ShipComponents.Mount(fast, 1, 1), new ShipComponents.Mount(slow, 1, 2)));

        assertEquals(2, changed.size());
        assertEquals(0.6, first.getAcquisition(), 1e-9);
        assertEquals(3, first.getChannels());
        assertEquals(0.25, second.getAcquisition(), 1e-9);
        assertEquals(2, second.getChannels());
        // sin cambios, no hay nada que guardar
        assertEquals(0, ShipComponents.applyFireControl(List.of(first, second),
                List.of(new ShipComponents.Mount(fast, 1, 1), new ShipComponents.Mount(slow, 1, 2))).size());
    }

    private static Equipment piece(EquipmentType type) {
        Equipment e = new Equipment();
        e.setType(type);
        return e;
    }
}
