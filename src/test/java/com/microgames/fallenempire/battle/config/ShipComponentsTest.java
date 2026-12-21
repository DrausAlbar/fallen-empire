package com.microgames.fallenempire.battle.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.TrackingChannel;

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
        sensor.setSensorAmplitude(4800);
        sensor.setSensorFrequency(3);
        sensor.setSensorEmission(10);
        sensor.setSensorElectronicSensitivity(90);
        sensor.setSensorThermalSensitivity(240);

        ShipComponents.apply(c, List.of(new ShipComponents.Mount(thruster, 2), new ShipComponents.Mount(sensor, 1)));

        assertEquals(61, c.getSpeed());
        assertEquals(4800, c.getSensorAmplitude(), 1e-9);
        assertEquals(3, c.getSensorFrequency(), 1e-9);
        assertEquals(10, c.getSensorEmission(), 1e-9);
        assertEquals(90, c.getSensorElectronicSensitivity(), 1e-9);
        assertEquals(240, c.getSensorThermalSensitivity(), 1e-9);
        assertEquals(com.microgames.fallenempire.battle.mechanics.signature.EmissionFormulas.thermalFromThrust(15),
                c.getThermalEmission(), 1e-9, "la térmica sale del empuje total");

        ShipComponents.apply(c, List.of(new ShipComponents.Mount(thruster, 2)));
        assertEquals(0, c.getSensorFrequency(), 1e-9);
        assertEquals(0, c.getSensorAmplitude(), 1e-9);
        assertEquals(0, c.getSensorThermalSensitivity(), 1e-9);
    }

    @Test
    void theGroupTakesTheChannelsAndAcquisitionOfItsFireControl() {
        ShipClass c = new ShipClass();
        c.setSignature(4800);
        Equipment slotted = piece(EquipmentType.FIRE_CONTROL);
        slotted.setChannels(2);
        slotted.setAcquisition(0.25);
        Equipment group = piece(EquipmentType.FIRE_CONTROL);
        group.setChannels(3);
        group.setAcquisition(0.6);

        // la del grupo (sin ranura) manda sobre una que aún esté montada en una ranura
        ShipComponents.apply(c, List.of(new ShipComponents.Mount(slotted, 1, 1), new ShipComponents.Mount(group, 1, null)));
        assertEquals(3, c.getTrackChannels());
        assertEquals(0.6, c.getTrackAcquisition(), 1e-9);

        // si solo hay una en ranura, vale esa
        ShipComponents.apply(c, List.of(new ShipComponents.Mount(slotted, 1, 2)));
        assertEquals(2, c.getTrackChannels());
        assertEquals(0.25, c.getTrackAcquisition(), 1e-9);
    }

    @Test
    void theGroupTakesTheTrackTypesOfItsFireControl() {
        ShipClass c = new ShipClass();
        c.setSignature(4800);
        Equipment bombing = piece(EquipmentType.FIRE_CONTROL);
        bombing.setTrackTypes(List.of(TrackingChannel.OBJECTIVE, TrackingChannel.PRINCIPAL, TrackingChannel.PRIORITY));

        ShipComponents.apply(c, List.of(new ShipComponents.Mount(bombing, 1, null)));

        // en el orden de TrackingChannel.POOL, y el número de pistas es el de sus tipos
        assertEquals(List.of(TrackingChannel.PRINCIPAL, TrackingChannel.PRIORITY, TrackingChannel.OBJECTIVE),
                c.getTrackTypes());
        assertEquals(3, c.getTrackChannels());

        // sin computadora, sin pistas
        ShipComponents.apply(c, List.of(new ShipComponents.Mount(piece(EquipmentType.SENSOR), 1, null)));
        assertEquals(List.of(), c.getTrackTypes());
        assertEquals(0, c.getTrackChannels());
    }

    @Test
    void aComputerSavedOnlyWithItsNumberOfTracksKeepsTheFirstRoles() {
        Equipment old = piece(EquipmentType.FIRE_CONTROL);
        old.setChannels(2);
        assertEquals(List.of(TrackingChannel.PRINCIPAL, TrackingChannel.PRIORITY), old.getTrackTypes());

        old.setTrack(TrackingChannel.OBJECTIVE, true);
        old.setTrack(TrackingChannel.OPPORTUNITY, true);
        assertEquals(4, old.getChannels());   // sin límite de pistas
        old.setTrack(TrackingChannel.PRIORITY, false);
        assertEquals(List.of(TrackingChannel.PRINCIPAL, TrackingChannel.OPPORTUNITY, TrackingChannel.OBJECTIVE),
                old.getTrackTypes());
        assertEquals(3, old.getChannels());
    }

    private static Equipment piece(EquipmentType type) {
        Equipment e = new Equipment();
        e.setType(type);
        return e;
    }
}
