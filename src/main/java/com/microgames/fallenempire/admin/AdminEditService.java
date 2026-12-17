package com.microgames.fallenempire.admin;

import com.microgames.fallenempire.battle.combat.InfoFormulas;
import com.microgames.fallenempire.battle.config.ShipComponents;
import com.microgames.fallenempire.battle.entities.BattleSettings;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.WaveType;
import com.microgames.fallenempire.battle.entities.SensorType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassEquipment;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.BattleSettingsRepository;
import com.microgames.fallenempire.battle.repository.EquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Edición del catálogo desde la herramienta de administración: los valores de cada clase de nave (con sus armas, su
 * propulsión y sus sensores), de cada arma y de cada pieza de equipamiento. La velocidad y los sensores de la clase
 * salen de lo montado (ShipComponents) y se recalculan al guardar. Cada campo tiene su tipo y sus límites; si alguno no es válido no se guarda nada. Los cambios se
 * aplican al momento, también en las batallas en curso, y los pasos ensure* del seeder no los pisan (solo cambian
 * los valores que siguen siendo los anteriores).
 */
@Service
public class AdminEditService {

    /** Ranuras de armas que se pueden editar en cada clase. */
    private static final int[] SLOTS = { 1, 2 };
    private static final int MAX_MOUNTS = 50;

    /** Equipamiento que se elige en la ficha de la nave; solo la propulsión lleva número de piezas. */
    private static final EquipmentType[] COMPONENT_TYPES = { EquipmentType.PROPULSION, EquipmentType.SENSOR };

    private enum Kind { INT, DECIMAL, TEXT, BOOL, CHOICE }

    /** Campo editable: cómo se lee para el formulario y cómo se interpreta lo enviado (lanza si no es válido). */
    private record Spec<T>(String group, String key, String label, String hint, Kind kind, double min, double max,
                           Function<T, String> read, BiConsumer<T, Object> write, List<String[]> choices) {
    }

    private static final List<Spec<ShipClass>> SHIP_FIELDS = List.of(
            text("General", "name", "Nombre", null, ShipClass::getName, ShipClass::setName),
            choice("General", "size", "Tamaño", "lo que se ve de él con solo contacto",
                    sizeChoices(false), c -> c.getSize() == null ? "" : c.getSize().name(),
                    (c, v) -> c.setSize(ShipSize.valueOf(v))),
            dec("Valor y rol", "value", "Valor", "coste futuro; se sembró como firma^0,8", 0, 10_000,
                    ShipClass::getValue, ShipClass::setValue),
            text("Valor y rol", "role", "Rol", null, ShipClass::getRole, ShipClass::setRole),
            integer("Valor y rol", "offenseShare", "Ataque %", "ataque + resistencia + utilidad = 100", 0, 100,
                    ShipClass::getOffenseShare, ShipClass::setOffenseShare),
            integer("Valor y rol", "defenseShare", "Resistencia %", null, 0, 100,
                    ShipClass::getDefenseShare, ShipClass::setDefenseShare),
            integer("Valor y rol", "utilityShare", "Utilidad %", null, 0, 100,
                    ShipClass::getUtilityShare, ShipClass::setUtilityShare),
            integer("Defensa", "hull", "Casco", "por nave", 1, 1_000_000, ShipClass::getHull, ShipClass::setHull),
            integer("Defensa", "shield", "Escudo", "por nave", 0, 1_000_000, ShipClass::getShield, ShipClass::setShield),
            integer("Defensa", "shieldRegen", "Regeneración", "por nave y turno", 0, 1_000_000,
                    ShipClass::getShieldRegen, ShipClass::setShieldRegen),
            dec("Defensa", "shieldHardness", "Dureza del escudo", "0-100: frena la penetración", 0, 100,
                    ShipClass::getShieldHardness, ShipClass::setShieldHardness),
            integer("Defensa", "armor", "Blindaje", null, 0, 10_000, ShipClass::getArmor, ShipClass::setArmor),
            dec("Defensa", "missileDefense", "Defensa antimisil", "0-1 (0,7 = 70 %), a su mejor distancia", 0, 1,
                    ShipClass::getMissileDefense, ShipClass::setMissileDefense),
            dec("Movimiento y esquive", "maneuverability", "Maniobrabilidad", "agilidad = velocidad / 100 × maniobrabilidad",
                    0, 100, ShipClass::getManeuverability, ShipClass::setManeuverability),
            integer("Detección", "signature", "Firma", "por nave; la del grupo (detección) crece con sus naves", 1, 100_000,
                    ShipClass::getSignature, ShipClass::setSignature),
            integer("Otros", "commandRadius", "Radio de mando", null, 0, 100,
                    ShipClass::getCommandRadius, ShipClass::setCommandRadius),
            integer("Otros", "resupplyAmmo", "Reparte munición",
                    "por nave y turno a los grupos propios en posición a 1 zona o menos (0 = no reparte)", 0, 1_000_000,
                    ShipClass::getResupplyAmmo, ShipClass::setResupplyAmmo));

    private static final List<Spec<Weapon>> WEAPON_FIELDS = List.of(
            text("General", "name", "Nombre", null, Weapon::getName, Weapon::setName),
            dec("General", "value", "Valor", "coste futuro, para el equilibrio", 0, 1_000_000,
                    Weapon::getValue, Weapon::setValue),
            choice("General", "preferredSize", "Tamaño preferido", "más peso al elegir blanco",
                    sizeChoices(true), w -> w.getPreferredSize() == null ? "" : w.getPreferredSize().name(),
                    (w, v) -> w.setPreferredSize(v.isEmpty() ? null : ShipSize.valueOf(v))),
            dec("Daño", "damage", "Daño", "por impacto", 0, 1_000_000, Weapon::getDamage, Weapon::setDamage),
            dec("Daño", "penetration", "Penetración", "contra la dureza del escudo y el blindaje", 0, 10_000,
                    Weapon::getPenetration, Weapon::setPenetration),
            integer("Daño", "cooldownTurns", "Recarga", "turnos sin disparar al vaciar el cargador", 0, 100,
                    Weapon::getCooldownTurns, Weapon::setCooldownTurns),
            dec("Puntería", "resolution", "Resolución", "firma contra la que acierta el 75 %", 0, 100_000,
                    Weapon::getResolution, Weapon::setResolution),
            dec("Puntería", "projectileSpeed", "Velocidad del proyectil", "V", 0, 1000,
                    Weapon::getProjectileSpeed, Weapon::setProjectileSpeed),
            dec("Puntería", "trackingSpeed", "Seguimiento", "T", 0, 1000, Weapon::getTrackingSpeed, Weapon::setTrackingSpeed),
            dec("Puntería", "traverse", "Giro", "W; distancia ideal = √(V·T/W) - 1", 0, 1000,
                    Weapon::getTraverse, Weapon::setTraverse),
            integer("Puntería", "rangeZones", "Alcance máximo", "zonas", 0, 8, Weapon::getRangeZones, Weapon::setRangeZones),
            dec("Puntería", "lockThreshold", "Umbral de fijación", "barra con la que dispara", 0, 100,
                    Weapon::getLockThreshold, Weapon::setLockThreshold),
            integer("Puntería", "minVisibility", "Visibilidad mínima", "nivel 0-2", 0, 2,
                    Weapon::getMinVisibility, Weapon::setMinVisibility),
            bool("Misiles e intercepción", "interceptable", "Interceptable", "misil: lo atacan las defensas antimisil",
                    Weapon::isInterceptable, Weapon::setInterceptable),
            integer("Misiles e intercepción", "interceptCapacity", "Capacidad de intercepción", "misiles por montura y turno",
                    0, 1000, Weapon::getInterceptCapacity, Weapon::setInterceptCapacity),
            dec("Delación", "revealGain", "Ganancia", "información que da al enemigo por andanada", 0, 100,
                    Weapon::getRevealGain, Weapon::setRevealGain),
            dec("Delación", "revealCap", "Tope", null, 0, 100, Weapon::getRevealCap, Weapon::setRevealCap),
            dec("Servicio y suministros", "repairHull", "Reparación de casco", "por montura; > 0 = no dispara", 0, 100_000,
                    Weapon::getRepairHull, Weapon::setRepairHull),
            dec("Servicio y suministros", "repairShield", "Reparación de escudo", "por montura", 0, 100_000,
                    Weapon::getRepairShield, Weapon::setRepairShield),
            integer("Munición", "ammoCapacity", "Munición en reserva", "por nave; cada disparo gasta 1", 0, 1_000_000,
                    Weapon::getAmmoCapacity, Weapon::setAmmoCapacity),
            integer("Munición", "magazineSize", "Cargador", "disparos seguidos antes de recargar", 1, 10_000,
                    Weapon::getMagazineSize, Weapon::setMagazineSize),
            dec("Munición", "cadence", "Cadencia", "turnos entre disparos con cargador: 0,5 = 2 por turno", 0.05, 100,
                    Weapon::getCadence, Weapon::setCadence),
            dec("Munición", "ammoCost", "Coste de reponer", "suministros por cada munición repuesta", 0, 100_000,
                    Weapon::getAmmoCost, Weapon::setAmmoCost));

    private static final List<Spec<Equipment>> EQUIPMENT_COMMON = List.of(
            text("General", "name", "Nombre", null, Equipment::getName, Equipment::setName),
            dec("General", "value", "Valor", "coste futuro, para el equilibrio", 0, 1_000_000,
                    Equipment::getValue, Equipment::setValue));

    private static final List<Spec<Equipment>> PROPULSION_FIELDS = List.of(
            dec("Propulsión", "thrust", "Empuje", "por propulsor; velocidad = 100 × √(empuje total / firma)",
                    0, 100_000, Equipment::getThrust, Equipment::setThrust),
            dec("Propulsión", "afterburnerThrust", "Postquemadores: empuje",
                    "multiplicador del empuje al volver de una misión cumplida (1 = sin postquemadores)",
                    1, 10, Equipment::getAfterburnerThrust, Equipment::setAfterburnerThrust),
            dec("Propulsión", "afterburnerSignature", "Postquemadores: firma",
                    "multiplicador de la firma con los postquemadores encendidos", 0.1, 10,
                    Equipment::getAfterburnerSignature, Equipment::setAfterburnerSignature));

    private static final List<Spec<Equipment>> SENSOR_FIELDS = List.of(
            dec("Sensores", "power", "Potencia", "velocidad de la información: ganancia = 0,2 × potencia × ...", 0,
                    10_000, Equipment::getPower, Equipment::setPower),
            choice("Sensores", "sensorType", "Alcance", "lo que conserva por zona de distancia", sensorChoices(),
                    e -> e.getSensorType() == null ? "" : e.getSensorType().name(),
                    (e, v) -> e.setSensorType(SensorType.valueOf(v))),
            choice("Sensores", "waveType", "Tipo de onda", "qué firmas ve bien", waveChoices(),
                    e -> e.getWaveType() == null ? "" : e.getWaveType().name(),
                    (e, v) -> e.setWaveType(WaveType.valueOf(v))));

    private static final List<Spec<Equipment>> FIRE_CONTROL_FIELDS = List.of(
            integer("Computadora de tiro", "channels", "Canales", "blancos que sigue a la vez: Prioritario, Oportunidad"
                    + " y Sostenido (con menos, los primeros)", 0, 3, Equipment::getChannels, Equipment::setChannels),
            dec("Computadora de tiro", "acquisition", "Adquisición", "fijación por turno sobre cada blanco seguido"
                    + " (× exposición × información)", 0, 10, Equipment::getAcquisition, Equipment::setAcquisition));

    private final ShipClassRepository classes;
    private final BattleSettingsRepository settings;
    private final WeaponRepository weapons;
    private final ShipClassWeaponRepository loadouts;
    private final EquipmentRepository equipment;
    private final ShipClassEquipmentRepository classEquipment;

    public AdminEditService(ShipClassRepository classes, WeaponRepository weapons, ShipClassWeaponRepository loadouts,
                            EquipmentRepository equipment, ShipClassEquipmentRepository classEquipment,
                            BattleSettingsRepository settings) {
        this.settings = settings;
        this.classes = classes;
        this.weapons = weapons;
        this.loadouts = loadouts;
        this.equipment = equipment;
        this.classEquipment = classEquipment;
    }

    private static List<Spec<Equipment>> equipmentFields(EquipmentType type) {
        List<Spec<Equipment>> fields = new ArrayList<>(EQUIPMENT_COMMON);
        if (type == EquipmentType.PROPULSION) {
            fields.addAll(PROPULSION_FIELDS);
        } else if (type == EquipmentType.SENSOR) {
            fields.addAll(SENSOR_FIELDS);
        } else if (type == EquipmentType.FIRE_CONTROL) {
            fields.addAll(FIRE_CONTROL_FIELDS);
        }
        return fields;
    }

    // ---------- Lectura para los formularios ----------

    @Transactional(readOnly = true)
    public List<AdminView.Option> shipNav(String selected) {
        return classes.findAll().stream().sorted(Comparator.comparing(ShipClass::getId))
                .map(c -> new AdminView.Option(c.getCode(), c.getName(), c.getCode().equals(selected))).toList();
    }

    @Transactional(readOnly = true)
    public List<AdminView.Option> weaponNav(String selected) {
        return weapons.findAll().stream().sorted(Comparator.comparing(Weapon::getId))
                .map(w -> new AdminView.Option(w.getCode(), w.getName(), w.getCode().equals(selected))).toList();
    }

    @Transactional(readOnly = true)
    public List<AdminView.Option> equipmentNav(String selected) {
        return equipment.findAll().stream()
                .sorted(Comparator.comparing(Equipment::getType).thenComparing(Equipment::getId))
                .map(e -> new AdminView.Option(e.getCode(), e.getName(), e.getCode().equals(selected))).toList();
    }

    /** Firma del grupo para detectarlo con 1 nave, con las de referencia de su tamaño y con 4 veces más. */
    private static String groupSignatureLine(ShipClass c) {
        int ref = InfoFormulas.groupReference(c.getSize());
        return "Firma del grupo (detección): " + groupSignature(c, 1) + " con 1 nave, " + groupSignature(c, ref)
                + " con " + ref + ", " + groupSignature(c, 4 * ref) + " con " + 4 * ref;
    }

    private static String groupSignature(ShipClass c, int ships) {
        return AdminCatalogService.num(Math.round(c.getSignature() * InfoFormulas.groupSignatureFactor(c.getSize(), ships)
                * 10) / 10.0);
    }

    @Transactional(readOnly = true)
    public AdminView.ShipEdit ship(String code) {
        ShipClass c = classes.findByCode(code).orElse(null);
        if (c == null) {
            return null;
        }
        List<Weapon> all = weapons.findAll().stream().sorted(Comparator.comparing(Weapon::getId)).toList();
        List<ShipClassWeapon> current = loadouts.findByShipClassId(c.getId());
        List<AdminView.SlotEdit> slots = new ArrayList<>();
        List<ShipClassEquipment> mountedComputers = classEquipment.findByShipClassId(c.getId()).stream()
                .filter(m -> m.getEquipment().getType() == EquipmentType.FIRE_CONTROL).toList();
        List<Equipment> allComputers = equipment.findAll().stream()
                .filter(e -> e.getType() == EquipmentType.FIRE_CONTROL)
                .sorted(Comparator.comparing(Equipment::getId)).toList();
        for (int slot : SLOTS) {
            ShipClassWeapon l = current.stream().filter(s -> s.getSlot() == slot).findFirst().orElse(null);
            Long weaponId = l == null ? null : l.getWeapon().getId();
            List<AdminView.Option> options = new ArrayList<>();
            options.add(new AdminView.Option("", "— Sin arma —", weaponId == null));
            all.forEach(w -> options.add(new AdminView.Option(w.getCode(), w.getName(), w.getId().equals(weaponId))));
            Long computerId = mountedComputers.stream().filter(m -> m.getSlot() != null && m.getSlot() == slot)
                    .map(m -> m.getEquipment().getId()).findFirst().orElse(null);
            List<AdminView.Option> computers = new ArrayList<>();
            computers.add(new AdminView.Option("", "— Sin computadora de tiro —", computerId == null));
            allComputers.forEach(e -> computers.add(
                    new AdminView.Option(e.getCode(), e.getName(), e.getId().equals(computerId))));
            slots.add(new AdminView.SlotEdit(slot, slot == 1 ? "corta distancia" : "distancia",
                    l == null ? 0 : l.getMounts(), options, computers));
        }
        List<ShipClassEquipment> mounted = classEquipment.findByShipClassId(c.getId());
        List<Equipment> pieces = equipment.findAll().stream().sorted(Comparator.comparing(Equipment::getId)).toList();
        List<AdminView.ComponentEdit> components = new ArrayList<>();
        for (EquipmentType type : COMPONENT_TYPES) {
            ShipClassEquipment m = mounted.stream()
                    .filter(x -> x.getEquipment().getType() == type).findFirst().orElse(null);
            Long pieceId = m == null ? null : m.getEquipment().getId();
            List<AdminView.Option> options = new ArrayList<>();
            options.add(new AdminView.Option("", "— Sin " + type.getLabel().toLowerCase() + " —", pieceId == null));
            pieces.stream().filter(e -> e.getType() == type).forEach(e -> options.add(
                    new AdminView.Option(e.getCode(), e.getName(), e.getId().equals(pieceId))));
            components.add(new AdminView.ComponentEdit(type.name(), type.getLabel(), type.getMountLabel(),
                    type == EquipmentType.PROPULSION, m == null ? 0 : m.getQuantity(), options));
        }
        List<String> others = mounted.stream()
                .filter(m -> java.util.Arrays.stream(COMPONENT_TYPES).noneMatch(t -> t == m.getEquipment().getType())
                        && m.getEquipment().getType() != EquipmentType.FIRE_CONTROL)
                .map(AdminEditService::equipmentLabel).toList();
        double thrust = ShipComponents.thrust(mounted.stream()
                .map(m -> new ShipComponents.Mount(m.getEquipment(), m.getQuantity())).toList());
        SensorType st = c.getSensorType();
        List<String> derived = List.of(
                "Velocidad " + c.getSpeed() + " (empuje " + AdminCatalogService.num(thrust) + ")",
                "Postquemadores: velocidad " + c.getAfterburnerSpeed() + ", firma ×"
                        + AdminCatalogService.num(c.getAfterburnerSignature()),
                "Agilidad " + AdminCatalogService.num(c.getSpeed() / 100.0 * c.getManeuverability()),
                "Sensores " + c.getSensors() + (st == null ? "" : " · " + st.getLabel()),
                "Onda " + (c.getWaveType() == null ? "—" : c.getWaveType().getLabel()),
                "Alcance de los sensores " + (st == null ? "—" : AdminCatalogService.pct(st.getFalloff())) + " por zona",
                groupSignatureLine(c));
        return new AdminView.ShipEdit(c.getCode(), c.getName(), groups(SHIP_FIELDS, c), slots, components, others,
                derived);
    }

    @Transactional(readOnly = true)
    public AdminView.WeaponEdit weapon(String code) {
        return weapons.findByCode(code)
                .map(w -> new AdminView.WeaponEdit(w.getCode(), w.getName(), groups(WEAPON_FIELDS, w)))
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public AdminView.EquipmentEdit equipmentPiece(String code) {
        Equipment e = equipment.findByCode(code).orElse(null);
        if (e == null) {
            return null;
        }
        List<String> mountedOn = classEquipment.findAll().stream()
                .filter(m -> m.getEquipment().getId().equals(e.getId()))
                .map(m -> m.getShipClass().getName() + (e.getType() == EquipmentType.PROPULSION
                        ? " ×" + m.getQuantity() + " → velocidad " + m.getShipClass().getSpeed() : ""))
                .toList();
        return new AdminView.EquipmentEdit(e.getCode(), e.getName(), e.getType().getLabel(),
                groups(equipmentFields(e.getType()), e), mountedOn);
    }

    // ---------- Guardado ----------

    /** Guarda los valores de la clase y sus armas. Devuelve los errores; si hay alguno no cambia nada. */
    @Transactional
    public List<String> saveShip(String code, Map<String, String> form) {
        ShipClass c = classes.findByCode(code).orElse(null);
        if (c == null) {
            return List.of("No existe la clase " + code + ".");
        }
        List<String> errors = new ArrayList<>();
        List<Runnable> changes = parse(SHIP_FIELDS, c, form, errors);
        int shares = sumShares(form, errors);
        if (shares >= 0 && shares != 100) {
            errors.add("Ataque + resistencia + utilidad deben sumar 100 (suman " + shares + ").");
        }
        Map<Integer, Weapon> slotWeapons = new LinkedHashMap<>();
        Map<Integer, Integer> slotMounts = new LinkedHashMap<>();
        Map<Integer, Equipment> slotComputers = new LinkedHashMap<>();
        for (int slot : SLOTS) {
            String weaponCode = form.getOrDefault("slot" + slot + ".weapon", "").trim();
            Weapon w = weaponCode.isEmpty() ? null : weapons.findByCode(weaponCode).orElse(null);
            if (!weaponCode.isEmpty() && w == null) {
                errors.add("Arma " + slot + ": no existe " + weaponCode + ".");
            }
            Integer mounts = parseInt(form.get("slot" + slot + ".mounts"));
            if (w != null && (mounts == null || mounts < 1 || mounts > MAX_MOUNTS)) {
                errors.add("Arma " + slot + ": las monturas deben ser un número entero entre 1 y " + MAX_MOUNTS + ".");
            }
            slotWeapons.put(slot, w);
            slotMounts.put(slot, mounts == null ? 0 : mounts);
            if (form.containsKey("slot" + slot + ".computer")) {
                String computerCode = form.get("slot" + slot + ".computer").trim();
                Equipment computer = computerCode.isEmpty() ? null : equipment.findByCode(computerCode)
                        .filter(x -> x.getType() == EquipmentType.FIRE_CONTROL).orElse(null);
                if (!computerCode.isEmpty() && computer == null) {
                    errors.add("Arma " + slot + ": no existe la computadora de tiro " + computerCode + ".");
                }
                slotComputers.put(slot, computer);
            }
        }
        // equipamiento: solo los tipos que vienen en el formulario
        Map<EquipmentType, Equipment> pieces = new LinkedHashMap<>();
        Map<EquipmentType, Integer> quantities = new LinkedHashMap<>();
        for (EquipmentType type : COMPONENT_TYPES) {
            String key = "comp." + type.name();
            if (!form.containsKey(key + ".equipment")) {
                continue;
            }
            String pieceCode = form.get(key + ".equipment").trim();
            Equipment e = pieceCode.isEmpty() ? null
                    : equipment.findByCode(pieceCode).filter(x -> x.getType() == type).orElse(null);
            if (!pieceCode.isEmpty() && e == null) {
                errors.add(type.getLabel() + ": no existe " + pieceCode + ".");
            }
            int quantity = 1;
            if (e != null && type == EquipmentType.PROPULSION) {
                Integer q = parseInt(form.get(key + ".quantity"));
                if (q == null || q < 1 || q > MAX_MOUNTS) {
                    errors.add(type.getMountLabel() + ": debe ser un número entero entre 1 y " + MAX_MOUNTS + ".");
                } else {
                    quantity = q;
                }
            }
            pieces.put(type, e);
            quantities.put(type, quantity);
        }
        if (!errors.isEmpty()) {
            return errors;
        }
        changes.forEach(Runnable::run);
        classes.save(c);
        List<ShipClassWeapon> current = loadouts.findByShipClassId(c.getId());
        for (int slot : SLOTS) {
            ShipClassWeapon l = current.stream().filter(s -> s.getSlot() == slot).findFirst().orElse(null);
            Weapon w = slotWeapons.get(slot);
            if (w == null) {
                if (l != null) {
                    loadouts.delete(l);
                }
                continue;
            }
            if (l == null) {
                l = new ShipClassWeapon();
                l.setShipClass(c);
                l.setSlot(slot);
            }
            l.setWeapon(w);
            l.setMounts(slotMounts.get(slot));
            loadouts.save(l);
        }
        List<ShipClassEquipment> mounted = classEquipment.findByShipClassId(c.getId());
        for (Map.Entry<Integer, Equipment> p : slotComputers.entrySet()) {
            ShipClassEquipment m = mounted.stream().filter(x -> x.getEquipment().getType() == EquipmentType.FIRE_CONTROL
                    && x.getSlot() != null && x.getSlot().equals(p.getKey())).findFirst().orElse(null);
            if (p.getValue() == null) {
                if (m != null) {
                    classEquipment.delete(m);
                }
                continue;
            }
            if (m == null) {
                m = new ShipClassEquipment();
                m.setShipClass(c);
                m.setSlot(p.getKey());
            }
            m.setEquipment(p.getValue());
            classEquipment.save(m);
        }
        for (Map.Entry<EquipmentType, Equipment> p : pieces.entrySet()) {
            ShipClassEquipment m = mounted.stream()
                    .filter(x -> x.getEquipment().getType() == p.getKey()).findFirst().orElse(null);
            if (p.getValue() == null) {
                if (m != null) {
                    classEquipment.delete(m);
                }
                continue;
            }
            if (m == null) {
                m = new ShipClassEquipment();
                m.setShipClass(c);
            }
            m.setEquipment(p.getValue());
            m.setQuantity(quantities.get(p.getKey()));
            classEquipment.save(m);
        }
        resync(c);
        return List.of();
    }

    /** Guarda los valores de la pieza y recalcula las clases que la llevan. Si hay algún error no cambia nada. */
    @Transactional
    public List<String> saveEquipment(String code, Map<String, String> form) {
        Equipment e = equipment.findByCode(code).orElse(null);
        if (e == null) {
            return List.of("No existe la pieza " + code + ".");
        }
        List<String> errors = new ArrayList<>();
        List<Runnable> changes = parse(equipmentFields(e.getType()), e, form, errors);
        if (!errors.isEmpty()) {
            return errors;
        }
        changes.forEach(Runnable::run);
        equipment.save(e);
        classEquipment.findAll().stream()
                .filter(m -> m.getEquipment().getId().equals(e.getId()))
                .map(ShipClassEquipment::getShipClass).distinct().forEach(this::resync);
        return List.of();
    }

    /**
     * Vuelve a calcular la velocidad y los sensores de la clase, y los canales y la adquisición de cada arma, con su
     * equipamiento (sin piezas, no cambia nada).
     */
    private void resync(ShipClass c) {
        List<ShipComponents.Mount> mounts = classEquipment.findByShipClassId(c.getId()).stream()
                .map(m -> new ShipComponents.Mount(m.getEquipment(), m.getQuantity(), m.getSlot())).toList();
        if (mounts.isEmpty()) {
            return;
        }
        ShipComponents.apply(c, mounts);
        classes.save(c);
        loadouts.saveAll(ShipComponents.applyFireControl(loadouts.findByShipClassId(c.getId()), mounts));
    }

    /** Guarda los valores del arma. Devuelve los errores; si hay alguno no cambia nada. */
    @Transactional
    /** Suministros iniciales de cada bando (ajustes generales de las batallas). */
    public double initialSupplies() {
        return settings.findFirstByOrderByIdAsc().map(BattleSettings::getInitialSupplies).orElse(1000.0);
    }

    public List<String> saveSettings(Map<String, String> form) {
        String raw = form.getOrDefault("initialSupplies", "").trim().replace(',', '.');
        double value;
        try {
            value = Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            return List.of("Suministros iniciales: no es un número.");
        }
        if (value < 0 || value > 100_000_000) {
            return List.of("Suministros iniciales: entre 0 y 100.000.000.");
        }
        BattleSettings s = settings.findFirstByOrderByIdAsc().orElseGet(BattleSettings::new);
        s.setInitialSupplies(value);
        settings.save(s);
        return List.of();
    }

    public List<String> saveWeapon(String code, Map<String, String> form) {
        Weapon w = weapons.findByCode(code).orElse(null);
        if (w == null) {
            return List.of("No existe el arma " + code + ".");
        }
        List<String> errors = new ArrayList<>();
        List<Runnable> changes = parse(WEAPON_FIELDS, w, form, errors);
        if (!errors.isEmpty()) {
            return errors;
        }
        changes.forEach(Runnable::run);
        weapons.save(w);
        return List.of();
    }

    // ---------- Campos ----------

    private static <T> List<AdminView.EditGroup> groups(List<Spec<T>> specs, T target) {
        Map<String, List<AdminView.EditField>> byGroup = new LinkedHashMap<>();
        for (Spec<T> s : specs) {
            String value = s.read().apply(target);
            List<AdminView.Option> choices = s.choices() == null ? List.of() : s.choices().stream()
                    .map(o -> new AdminView.Option(o[0], o[1], o[0].equals(value == null ? "" : value))).toList();
            byGroup.computeIfAbsent(s.group(), k -> new ArrayList<>()).add(new AdminView.EditField(
                    s.key(), s.label(), s.hint(), s.kind().name().toLowerCase(), value == null ? "" : value,
                    plain(s.min()), plain(s.max()), s.kind() == Kind.INT ? "1" : "any", choices));
        }
        List<AdminView.EditGroup> groups = new ArrayList<>();
        byGroup.forEach((name, fields) -> groups.add(new AdminView.EditGroup(name, fields)));
        return groups;
    }

    /** Interpreta cada campo; los errores se añaden a la lista y los cambios válidos se devuelven sin aplicar. */
    private static <T> List<Runnable> parse(List<Spec<T>> specs, T target, Map<String, String> form,
                                            List<String> errors) {
        List<Runnable> changes = new ArrayList<>();
        for (Spec<T> s : specs) {
            String raw = form.get(s.key());
            try {
                Object value = switch (s.kind()) {
                    case BOOL -> raw != null && !raw.isEmpty();
                    case TEXT -> {
                        String text = raw == null ? "" : raw.trim();
                        if (text.isEmpty() || text.length() > 80) {
                            throw new IllegalArgumentException("no puede estar vacío ni pasar de 80 caracteres");
                        }
                        yield text;
                    }
                    case CHOICE -> {
                        String v = raw == null ? "" : raw.trim();
                        if (s.choices().stream().noneMatch(o -> o[0].equals(v))) {
                            throw new IllegalArgumentException("opción no válida");
                        }
                        yield v;
                    }
                    case INT, DECIMAL -> {
                        double d = parseNumber(raw);
                        if (s.kind() == Kind.INT && d != Math.rint(d)) {
                            throw new IllegalArgumentException("debe ser un número entero");
                        }
                        if (d < s.min() || d > s.max()) {
                            throw new IllegalArgumentException("debe estar entre " + AdminCatalogService.num(s.min())
                                    + " y " + AdminCatalogService.num(s.max()));
                        }
                        yield d;
                    }
                };
                changes.add(() -> s.write().accept(target, value));
            } catch (IllegalArgumentException e) {
                errors.add(s.label() + ": " + e.getMessage() + ".");
            }
        }
        return changes;
    }

    private static int sumShares(Map<String, String> form, List<String> errors) {
        try {
            return (int) (parseNumber(form.get("offenseShare")) + parseNumber(form.get("defenseShare"))
                    + parseNumber(form.get("utilityShare")));
        } catch (IllegalArgumentException e) {
            return -1;
        }
    }

    private static double parseNumber(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("falta el valor");
        }
        try {
            double d = Double.parseDouble(raw.trim().replace(',', '.'));
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                throw new NumberFormatException();
            }
            return d;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("no es un número");
        }
    }

    private static Integer parseInt(String raw) {
        try {
            double d = parseNumber(raw);
            return d == Math.rint(d) ? (int) d : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Número sin formato regional, como lo espera un input de tipo number. */
    private static String plain(double v) {
        return BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
    }

    private static String equipmentLabel(ShipClassEquipment m) {
        return m.getEquipment().getType().getLabel() + ": " + m.getEquipment().getName()
                + (m.getQuantity() > 1 ? " ×" + m.getQuantity() : "");
    }

    private static List<String[]> sizeChoices(boolean nullable) {
        List<String[]> list = new ArrayList<>();
        if (nullable) {
            list.add(new String[] { "", "— Ninguno —" });
        }
        for (ShipSize s : ShipSize.values()) {
            list.add(new String[] { s.name(), s.getLabel() });
        }
        return list;
    }

    private static List<String[]> waveChoices() {
        List<String[]> list = new ArrayList<>();
        for (WaveType w : WaveType.values()) {
            list.add(new String[] { w.name(), w.getLabel() + " (" + AdminCatalogService.num(w.getWavelength()) + ")" });
        }
        return list;
    }

    private static List<String[]> sensorChoices() {
        List<String[]> list = new ArrayList<>();
        for (SensorType s : SensorType.values()) {
            list.add(new String[] { s.name(), s.getLabel() + " (" + AdminCatalogService.pct(s.getFalloff()) + " por zona)" });
        }
        return list;
    }

    // ---------- Constructores de campos ----------

    private interface IntGetter<T> { int get(T t); }
    private interface IntSetter<T> { void set(T t, int v); }
    private interface DecGetter<T> { double get(T t); }
    private interface DecSetter<T> { void set(T t, double v); }
    private interface BoolGetter<T> { boolean get(T t); }
    private interface BoolSetter<T> { void set(T t, boolean v); }

    private static <T> Spec<T> integer(String group, String key, String label, String hint, double min, double max,
                                       IntGetter<T> get, IntSetter<T> set) {
        return new Spec<>(group, key, label, hint, Kind.INT, min, max, t -> String.valueOf(get.get(t)),
                (t, v) -> set.set(t, (int) Math.rint((Double) v)), null);
    }

    private static <T> Spec<T> dec(String group, String key, String label, String hint, double min, double max,
                                   DecGetter<T> get, DecSetter<T> set) {
        return new Spec<>(group, key, label, hint, Kind.DECIMAL, min, max, t -> plain(get.get(t)),
                (t, v) -> set.set(t, (Double) v), null);
    }

    private static <T> Spec<T> text(String group, String key, String label, String hint,
                                    Function<T, String> get, BiConsumer<T, String> set) {
        return new Spec<>(group, key, label, hint, Kind.TEXT, 0, 0, get, (t, v) -> set.accept(t, (String) v), null);
    }

    private static <T> Spec<T> bool(String group, String key, String label, String hint,
                                    BoolGetter<T> get, BoolSetter<T> set) {
        return new Spec<>(group, key, label, hint, Kind.BOOL, 0, 0, t -> get.get(t) ? "true" : "",
                (t, v) -> set.set(t, (Boolean) v), null);
    }

    private static <T> Spec<T> choice(String group, String key, String label, String hint, List<String[]> choices,
                                      Function<T, String> get, BiConsumer<T, String> set) {
        return new Spec<>(group, key, label, hint, Kind.CHOICE, 0, 0, get, (t, v) -> set.accept(t, (String) v),
                choices);
    }
}
