package com.microgames.fallenempire.admin;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.EquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.ShipClassEquipment;
import java.util.ArrayList;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminEditServiceTest {

    private final ShipClassRepository classes = mock(ShipClassRepository.class);
    private final WeaponRepository weapons = mock(WeaponRepository.class);
    private final ShipClassWeaponRepository loadouts = mock(ShipClassWeaponRepository.class);
    private final EquipmentRepository equipment = mock(EquipmentRepository.class);
    private final ShipClassEquipmentRepository classEquipment = mock(ShipClassEquipmentRepository.class);
    private final AdminEditService service = new AdminEditService(classes, weapons, loadouts, equipment,
            classEquipment, mock(com.microgames.fallenempire.battle.repository.BattleSettingsRepository.class));
    /** Equipamiento montado en el crucero: lo que guarda el servicio, como haría la base de datos. */
    private final List<ShipClassEquipment> mounted = new ArrayList<>();

    private ShipClass cruiser;
    private Weapon mainBattery;
    private Weapon cannon;
    private ShipClassWeapon slot2;

    @BeforeEach
    void setUp() {
        cruiser = new ShipClass();
        ReflectionTestUtils.setField(cruiser, "id", 4L);
        cruiser.setCode("CRUISER");
        cruiser.setName("Crucero");
        cruiser.setHull(800);
        mainBattery = weapon(10L, "MAIN_BATTERY");
        cannon = weapon(11L, "MEDIUM_CANNON");
        slot2 = new ShipClassWeapon();
        slot2.setShipClass(cruiser);
        slot2.setSlot(2);
        slot2.setWeapon(mainBattery);
        slot2.setMounts(4);
        when(classes.findByCode("CRUISER")).thenReturn(Optional.of(cruiser));
        when(weapons.findByCode("MAIN_BATTERY")).thenReturn(Optional.of(mainBattery));
        when(weapons.findByCode("MEDIUM_CANNON")).thenReturn(Optional.of(cannon));
        when(loadouts.findByShipClassId(4L)).thenReturn(List.of(slot2));
        when(classEquipment.findByShipClassId(4L)).thenAnswer(inv -> new ArrayList<>(mounted));
        when(classEquipment.findAll()).thenAnswer(inv -> new ArrayList<>(mounted));
        when(classEquipment.save(any())).thenAnswer(inv -> {
            ShipClassEquipment m = inv.getArgument(0);
            if (!mounted.contains(m)) {
                mounted.add(m);
            }
            return m;
        });
    }

    @Test
    void choosingThePropulsionSetsTheSpeedFromThrustAndSignature() {
        Equipment medium = piece(20L, "THRUSTER_MEDIUM", EquipmentType.PROPULSION);
        medium.setThrust(7.5);
        when(equipment.findByCode("THRUSTER_MEDIUM")).thenReturn(Optional.of(medium));
        Map<String, String> form = shipForm();
        form.put("comp.PROPULSION.equipment", "THRUSTER_MEDIUM");
        form.put("comp.PROPULSION.quantity", "2");

        List<String> errors = service.saveShip("CRUISER", form);

        assertTrue(errors.isEmpty(), errors.toString());
        assertEquals(1, mounted.size());
        assertEquals(2, mounted.get(0).getQuantity());
        assertEquals(61, cruiser.getSpeed()); // 100 × √(15 / 40)
    }

    @Test
    void savingAPieceRecalculatesTheShipsThatCarryIt() {
        Equipment medium = piece(20L, "THRUSTER_MEDIUM", EquipmentType.PROPULSION);
        medium.setThrust(7.5);
        ShipClassEquipment m = new ShipClassEquipment();
        m.setShipClass(cruiser);
        m.setEquipment(medium);
        m.setQuantity(2);
        mounted.add(m);
        cruiser.setSignature(40);
        when(equipment.findByCode("THRUSTER_MEDIUM")).thenReturn(Optional.of(medium));

        List<String> errors = service.saveEquipment("THRUSTER_MEDIUM",
                new HashMap<>(Map.of("name", "Propulsor medio estándar", "value", "3", "thrust", "10",
                        "afterburnerThrust", "2,25", "afterburnerThermal", "1,5")));

        assertTrue(errors.isEmpty(), errors.toString());
        assertEquals(10, medium.getThrust(), 1e-9);
        assertEquals(2.25, medium.getAfterburnerThrust(), 1e-9);
        assertEquals(106, cruiser.getAfterburnerSpeed(), "postquemadores: 100 × √(2 × 10 × 2,25 / 40)");
        assertEquals(3, medium.getValue(), 1e-9);
        assertEquals(71, cruiser.getSpeed()); // 100 × √(20 / 40)
        verify(classes).save(cruiser);
    }

    @Test
    void aValidShipFormChangesTheClassAndItsWeapons() {
        Map<String, String> form = shipForm();
        form.put("hull", "950");
        form.put("maneuverability", "1,25");
        form.put("slot1.weapon", "MEDIUM_CANNON");
        form.put("slot1.mounts", "3");
        form.put("slot2.mounts", "2");

        List<String> errors = service.saveShip("CRUISER", form);

        assertTrue(errors.isEmpty(), errors.toString());
        assertEquals(950, cruiser.getHull());
        assertEquals(1.25, cruiser.getManeuverability(), 1e-9);
        assertEquals(2, slot2.getMounts());
        verify(classes).save(cruiser);
        verify(loadouts).save(slot2);
        verify(loadouts).save(org.mockito.ArgumentMatchers.argThat(s -> s.getSlot() == 1
                && s.getWeapon() == cannon && s.getMounts() == 3));
    }

    @Test
    void anInvalidShipFormChangesNothing() {
        Map<String, String> form = shipForm();
        form.put("hull", "-5");
        form.put("utilityShare", "50");
        form.put("signature", "grande");

        List<String> errors = service.saveShip("CRUISER", form);

        assertEquals(3, errors.size(), errors.toString());
        assertEquals(800, cruiser.getHull());
        assertEquals("Crucero", cruiser.getName());
        verify(classes, never()).save(any());
        verify(loadouts, never()).save(any());
    }

    @Test
    void aWeaponFormAcceptsDecimalCommas() {
        Map<String, String> form = new HashMap<>();
        form.put("name", "Batería principal");
        form.put("value", "12,5");
        form.put("preferredSize", "LARGE");
        for (String key : List.of("damage", "penetration", "cooldownTurns", "resolution", "projectileSpeed",
                "trackingSpeed", "minSignature", "rangeUnits", "missileSpeed", "resupplyBudget", "lockThreshold", "lockTicks", "interceptCapacity",
                "emission", "repairHull", "repairShield", "ammoCapacity", "magazineSize", "cadence",
                "ammoCost")) {
            form.put(key, "1");
        }
        form.put("projectileSpeed", "2,5");
        form.put("minIntel", "SCANNING");
        form.put("emissionType", "ELECTRONIC");

        List<String> errors = service.saveWeapon("MAIN_BATTERY", form);

        assertTrue(errors.isEmpty(), errors.toString());
        assertEquals(2.5, mainBattery.getProjectileSpeed(), 1e-9);
        assertEquals(80, mainBattery.getMinIntel(), 1e-9);   // se elige por nivel: Escaneando (80)
        assertEquals(12.5, mainBattery.getValue(), 1e-9);
        assertEquals(false, mainBattery.isInterceptable());
        assertEquals(com.microgames.fallenempire.battle.entities.EmissionType.ELECTRONIC, mainBattery.getEmissionType());
        verify(weapons).save(mainBattery);
    }

    private static Equipment piece(long id, String code, EquipmentType type) {
        Equipment e = new Equipment();
        ReflectionTestUtils.setField(e, "id", id);
        e.setCode(code);
        e.setName(code);
        e.setType(type);
        return e;
    }

    private static Weapon weapon(long id, String code) {
        Weapon w = new Weapon();
        ReflectionTestUtils.setField(w, "id", id);
        w.setCode(code);
        w.setName(code);
        return w;
    }

    /** Formulario válido del crucero: todos los campos, con las armas actuales. */
    private static Map<String, String> shipForm() {
        Map<String, String> form = new HashMap<>();
        form.put("name", "Crucero");
        form.put("size", "MEDIUM");
        form.put("value", "19,1");
        form.put("role", "Línea");
        form.put("offenseShare", "55");
        form.put("defenseShare", "35");
        form.put("utilityShare", "10");
        form.put("hull", "800");
        form.put("shield", "360");
        form.put("shieldRegen", "40");
        form.put("shieldHardness", "55");
        form.put("armor", "50");
        form.put("maneuverability", "1");
        form.put("signature", "40");
        form.put("acquisition", "0.4");
        form.put("commandRadius", "0");
        form.put("targetPriority", "1");
        form.put("cargoCapacity", "0");
        form.put("morale", "100");
        form.put("resupplyAmmo", "0");
        form.put("slot1.weapon", "");
        form.put("slot1.mounts", "0");
        form.put("slot2.weapon", "MAIN_BATTERY");
        form.put("slot2.mounts", "4");
        return form;
    }
}
