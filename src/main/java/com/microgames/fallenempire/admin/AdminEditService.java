package com.microgames.fallenempire.admin;

import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.config.ShipComponents;
import com.microgames.fallenempire.battle.entities.BattleSettings;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassEquipment;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.TrackingChannel;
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
    private static final int[] SLOTS = { 1, 2, 3 };
    private static final int MAX_MOUNTS = 50;

    /** Equipamiento que se elige en la ficha de la nave; solo la propulsión lleva número de piezas. */
    private static final EquipmentType[] COMPONENT_TYPES = { EquipmentType.PROPULSION, EquipmentType.SENSOR,
            EquipmentType.FIRE_CONTROL };

    private enum Kind { INT, DECIMAL, TEXT, BOOL, CHOICE }

    /** Campo editable: cómo se lee para el formulario y cómo se interpreta lo enviado (lanza si no es válido). */
    private record Spec<T>(String group, String key, String label, String hint, Kind kind, double min, double max,
                           Function<T, String> read, BiConsumer<T, Object> write, List<String[]> choices) {
    }

    private static final List<Spec<ShipClass>> SHIP_FIELDS = List.of(
            choice("General", "size", "Tamaño", "lo que se ve de él con solo contacto",
                    sizeChoices(false), c -> c.getSize() == null ? "" : c.getSize().name(),
                    (c, v) -> c.setSize(ShipSize.valueOf(v))),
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
            dec("Movimiento y esquive", "maneuverability", "Maniobrabilidad", "agilidad = velocidad / 100 × maniobrabilidad",
                    0, 100, ShipClass::getManeuverability, ShipClass::setManeuverability),
            integer("Otros", "morale", "Moral", "0-100; valor de partida de cada grupo (aún no se usa)", 0, 100,
                    ShipClass::getMorale, ShipClass::setMorale),
            integer("Detección", "signature", "Firma", "por nave; la del grupo (detección) crece con sus naves", 1, 100_000,
                    ShipClass::getSignature, ShipClass::setSignature),
            integer("Otros", "commandRadius", "Radio de mando", null, 0, 100,
                    ShipClass::getCommandRadius, ShipClass::setCommandRadius),
            dec("Otros", "targetPriority", "Prioridad como blanco", "multiplica su valor para las computadoras de tiro"
                    + " enemigas cuando saben su clase (1 = normal)", 0, 10,
                    ShipClass::getTargetPriority, ShipClass::setTargetPriority));

    private static final List<Spec<Weapon>> WEAPON_FIELDS = List.of(
            dec("General", "value", "Valor", "coste futuro, para el equilibrio", 0, 1_000_000,
                    Weapon::getValue, Weapon::setValue),
            choice("General", "preferredSize", "Tamaño preferido", "más peso al elegir blanco",
                    sizeChoices(true), w -> w.getPreferredSize() == null ? "" : w.getPreferredSize().name(),
                    (w, v) -> w.setPreferredSize(v.isEmpty() ? null : ShipSize.valueOf(v))),
            dec("Daño", "damage", "Daño", "por impacto", 0, 1_000_000, Weapon::getDamage, Weapon::setDamage),
            dec("Daño", "penetration", "Penetración", "contra la dureza del escudo y el blindaje", 0, 10_000,
                    Weapon::getPenetration, Weapon::setPenetration),
            dec("Puntería", "resolution", "Resolución", "firma contra la que acierta el 75 %", 0, 100_000,
                    Weapon::getResolution, Weapon::setResolution),
            dec("Puntería", "projectileSpeed", "Velocidad del proyectil", "V", 0, 1000,
                    Weapon::getProjectileSpeed, Weapon::setProjectileSpeed),
            dec("Puntería", "trackingSpeed", "Seguimiento", "T: de cerca; distancia ideal = √(V/T) - 1 pasos", 0, 1000, Weapon::getTrackingSpeed, Weapon::setTrackingSpeed),
            dec("Puntería", "minSignature", "Firma mínima", "firma del grupo blanco que necesita: con más acierta más,"
                    + " con menos, menos (0 = no cuenta)", 0, 1_000_000, Weapon::getMinSignature, Weapon::setMinSignature),
            integer("Puntería", "rangeUnits", "Alcance máximo", "unidades del mapa (el eje mide 3000)", 0, 3000,
                    Weapon::getRangeUnits, Weapon::setRangeUnits),
            dec("Misiles", "missileSpeed", "Velocidad del misil", "frente a las defensas: más rápido, más difícil de"
                    + " derribar (referencia 100)", 0, 1000, Weapon::getMissileSpeed, Weapon::setMissileSpeed),
            dec("Servicio", "resupplyBudget", "Suministros por nave", "lo que reparte cada bahía por nave al"
                    + " reabastecer (0 = no reabastece)", 0, 100_000, Weapon::getResupplyBudget, Weapon::setResupplyBudget),
            dec("Puntería", "lockThreshold", "Umbral de pista", "barra de la pista del grupo con la que dispara (0-1)",
                    0, 1, Weapon::getLockThreshold, Weapon::setLockThreshold),
            dec("Puntería", "lockTicks", "Fijación propia", "ticks para fijar el blanco con la pista completa antes de"
                    + " cada disparo; se gasta al disparar (0 = no la necesita)", 0, 100,
                    Weapon::getLockTicks, Weapon::setLockTicks),
            choice("Puntería", "minIntel", "Inteligencia mínima", "nivel de inteligencia sobre el blanco para seguirlo y"
                    + " dispararle", intelChoices(), w -> IntelLevel.of(w.getMinIntel()).name(),
                    (w, v) -> w.setMinIntel(IntelLevel.valueOf(v).threshold())),
            bool("Misiles e intercepción", "interceptable", "Interceptable", "misil: lo atacan las defensas antimisil",
                    Weapon::isInterceptable, Weapon::setInterceptable),
            integer("Misiles e intercepción", "interceptCapacity", "Intercepta misiles", "más de 0: es antiaéreo; los misiles que atiende por tick salen de su cadencia",
                    0, 1000, Weapon::getInterceptCapacity, Weapon::setInterceptCapacity),
            dec("Emisión", "emission", "Emisión por disparo", "la andanada emite esto × disparos^0,68; si el pasivo"
                    + " enemigo la oye, su inteligencia salta la mitad del camino (0 = no delata)", 0, 100_000,
                    Weapon::getEmission, Weapon::setEmission),
            choice("Emisión", "emissionType", "Canal", "térmica (cañones, torpedos) o electrónica (radar de tiro,"
                    + " guiado)", emissionChoices(), w -> w.getEmissionType().name(),
                    (w, v) -> w.setEmissionType(com.microgames.fallenempire.battle.entities.EmissionType.valueOf(v))),
            dec("Servicio y suministros", "repairHull", "Reparación de casco", "por montura; > 0 = no dispara", 0, 100_000,
                    Weapon::getRepairHull, Weapon::setRepairHull),
            dec("Servicio y suministros", "repairShield", "Reparación de escudo", "por montura", 0, 100_000,
                    Weapon::getRepairShield, Weapon::setRepairShield),
            integer("Munición", "ammoCapacity", "Munición en reserva", "por nave; cada disparo gasta 1", 0, 1_000_000,
                    Weapon::getAmmoCapacity, Weapon::setAmmoCapacity),
            integer("Munición", "magazineSize", "Cargador", "disparos seguidos antes de recargar", 1, 10_000,
                    Weapon::getMagazineSize, Weapon::setMagazineSize),
            integer("Munición", "cooldownTurns", "Recarga del cargador", "turnos sin disparar al vaciar el cargador (0 = sin pausa)",
                    0, 100, Weapon::getCooldownTurns, Weapon::setCooldownTurns),
            dec("Munición", "cadence", "Cadencia", "turnos entre disparos con cargador: 0,5 = 2 por turno", 0.05, 100,
                    Weapon::getCadence, Weapon::setCadence),
            dec("Munición", "ammoCost", "Coste de reponer", "suministros por cada munición repuesta", 0, 100_000,
                    Weapon::getAmmoCost, Weapon::setAmmoCost));

    private static final List<Spec<Equipment>> EQUIPMENT_COMMON = List.of(
            dec("General", "value", "Valor", "coste futuro, para el equilibrio", 0, 1_000_000,
                    Equipment::getValue, Equipment::setValue));

    private static final List<Spec<Equipment>> PROPULSION_FIELDS = List.of(
            dec("Propulsión", "thrust", "Empuje", "por propulsor; velocidad = 100 × √(empuje total / firma) y emisión"
                    + " térmica por nave = 100 × (empuje total / 300)^1,5",
                    0, 100_000, Equipment::getThrust, Equipment::setThrust),
            dec("Propulsión", "afterburnerThrust", "Postquemadores: empuje ×",
                    "multiplicador del empuje con los postquemadores encendidos (1 = sin postquemadores)",
                    1, 10, Equipment::getAfterburnerThrust, Equipment::setAfterburnerThrust),
            dec("Propulsión", "afterburnerThermal", "Postquemadores: térmica ×",
                    "multiplicador de la emisión térmica con los postquemadores encendidos (en vez de la marcha)", 0.1, 10,
                    Equipment::getAfterburnerThermal, Equipment::setAfterburnerThermal),
            bool("Propulsión", "emergencyManeuvers", "Maniobras de emergencia",
                    "el jugador puede encenderlas: maniobrabilidad ×1,25 a cambio de 1 % de combustible por tick",
                    Equipment::isEmergencyManeuvers, Equipment::setEmergencyManeuvers));

    private static final List<Spec<Equipment>> SENSOR_FIELDS = List.of(
            dec("Sensores", "sensorAmplitude", "Amplitud", "firma de grupo que el radar necesita a distancia 0 para la señal ×1;"
                    + " ancho (alto) barre más rápido pero solo ve lo grande (10 cazas ligeros 574, 5 cruceros 14340)",
                    0, 100_000, Equipment::getSensorAmplitude, Equipment::setSensorAmplitude),
            dec("Sensores", "sensorFrequency", "Frecuencia", "techo de detalle (35 + 10 × frecuencia: 3 → Analizando, 5 →"
                    + " Escaneando, 6 → Evaluando) y alcance (más frecuencia, de más cerca)", 0, 10,
                    Equipment::getSensorFrequency, Equipment::setSensorFrequency),
            dec("Sensores", "sensorEmission", "Emisión electrónica", "lo que emite el radar de cada nave en Activo"
                    + " (× la potencia; 0 en Pasivo): la oye el sensor pasivo enemigo", 0, 10_000,
                    Equipment::getSensorEmission, Equipment::setSensorEmission),
            dec("Sensores", "sensorPower", "Potencia", "alcance del radar (100 = referencia): firma necesaria ÷ p y"
                    + " emisión × p, con p = potencia / 100 × el ajuste del jugador (Baja ×0,5, Media, Alta ×1,25;"
                    + " solo en Activo)", 1, 1000,
                    Equipment::getSensorPower, Equipment::setSensorPower),
            dec("Sensores", "sensorElectronicSensitivity", "Pasivo: sensibilidad electrónica", "emisión electrónica"
                    + " que el sensor pasivo oye a distancia 0 para la señal ×1 (menos, mejor oído; 0 = no oye);"
                    + " llega hasta Posicionando", 0, 100_000, Equipment::getSensorElectronicSensitivity,
                    Equipment::setSensorElectronicSensitivity),
            dec("Sensores", "sensorThermalSensitivity", "Pasivo: sensibilidad térmica", "emisión térmica que el"
                    + " sensor pasivo oye a distancia 0 para la señal ×1 (menos, mejor oído; 0 = no oye); llega hasta"
                    + " Analizando", 0, 100_000, Equipment::getSensorThermalSensitivity,
                    Equipment::setSensorThermalSensitivity));

    /** Una casilla por tipo de pista: las pistas de la computadora son las marcadas (sin límite de número). */
    private static List<Spec<Equipment>> trackTypeFields() {
        List<Spec<Equipment>> list = new ArrayList<>();
        for (TrackingChannel ch : TrackingChannel.POOL) {
            list.add(bool("Computadora de tiro", "track" + ch.name(), "Pista " + ch.getLabel(), trackHint(ch),
                    e -> e.hasTrack(ch), (e, on) -> e.setTrack(ch, on)));
        }
        return list;
    }

    private static String trackHint(TrackingChannel ch) {
        return switch (ch) {
            case PRINCIPAL -> "el blanco al que se dispara: estable";
            case PRIORITY -> "el que elige el jugador o el que más vale; releva a la principal";
            case OPPORTUNITY -> "lo cercano y rápido de rastrear; sube × la bonificación de oportunidad";
            case OBJECTIVE -> "solo el blanco objetivo de la misión del grupo";
            default -> "";
        };
    }

    private static final List<Spec<Equipment>> FIRE_CONTROL_FIELDS = java.util.stream.Stream.concat(
            trackTypeFields().stream(), java.util.stream.Stream.of(
            dec("Computadora de tiro", "acquisition", "Adquisición", "lo que sube cada pista por tick (× "
                    + com.microgames.fallenempire.battle.combat.TrackingFormulas.TRACK_RATE_SCALE
                    + " × facilidad de fijación × inteligencia)", 0, 10, Equipment::getAcquisition, Equipment::setAcquisition),
            dec("Computadora de tiro", "retention", "Retención", "parte de la barra que conserva por tick una pista cuyo"
                    + " blanco ya no se puede seguir (0-1)", 0, 1, Equipment::getRetention, Equipment::setRetention),
            dec("Computadora de tiro", "opportunityBonus", "Bonificación de oportunidad", "multiplica la subida de la"
                    + " pista de oportunidad (solo si la tiene)", 0, 10, Equipment::getOpportunityBonus,
                    Equipment::setOpportunityBonus))).toList();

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
    public List<AdminView.Option> equipmentNav(String selected, String type) {
        return equipment.findAll().stream()
                .filter(e -> type == null || e.getType().name().equals(type))
                .sorted(Comparator.comparing(Equipment::getType).thenComparing(Equipment::getId))
                .map(e -> new AdminView.Option(e.getCode(), e.getName(), e.getCode().equals(selected))).toList();
    }

    /** Naves de ejemplo de la firma del grupo en la ficha de la clase. */
    private static final int[] GROUP_SIGNATURE_SAMPLES = { 1, 5, 10, 40 };

    /** Firma del grupo para detectarlo (IntelFormulas.groupFactor) con varios números de naves. */
    private static String groupSignatureLine(ShipClass c) {
        StringBuilder line = new StringBuilder("Firma del grupo (detección):");
        for (int i = 0; i < GROUP_SIGNATURE_SAMPLES.length; i++) {
            int n = GROUP_SIGNATURE_SAMPLES[i];
            line.append(i == 0 ? " " : ", ").append(groupSignature(c, n)).append(" con ").append(n)
                    .append(n == 1 ? " nave" : "");
        }
        return line.toString();
    }

    private static String groupSignature(ShipClass c, int ships) {
        return AdminCatalogService.num(Math.round(c.getSignature() * IntelFormulas.groupFactor(ships)));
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
        for (int slot : SLOTS) {
            ShipClassWeapon l = current.stream().filter(s -> s.getSlot() == slot).findFirst().orElse(null);
            Long weaponId = l == null ? null : l.getWeapon().getId();
            List<AdminView.Option> options = new ArrayList<>();
            options.add(new AdminView.Option("", "— Sin arma —", weaponId == null));
            all.forEach(w -> options.add(new AdminView.Option(w.getCode(), w.getName(), w.getId().equals(weaponId))));
            slots.add(new AdminView.SlotEdit(slot, slot == 1 ? "corta distancia" : slot == 2 ? "distancia" : "apoyo (bengalas, antiaéreo…)",
                    l == null ? 0 : l.getMounts(), options));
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
                .filter(m -> java.util.Arrays.stream(COMPONENT_TYPES).noneMatch(t -> t == m.getEquipment().getType()))
                .map(AdminEditService::equipmentLabel).toList();
        double thrust = ShipComponents.thrust(mounted.stream()
                .map(m -> new ShipComponents.Mount(m.getEquipment(), m.getQuantity())).toList());
        List<String> derived = List.of(
                "Velocidad " + c.getSpeed() + " (empuje " + AdminCatalogService.num(thrust) + ")",
                "Postquemadores: velocidad " + c.getAfterburnerSpeed() + ", térmica ×"
                        + AdminCatalogService.num(c.getAfterburnerThermal()),
                "Emisión térmica por nave " + AdminCatalogService.num(c.getThermalEmission()) + " (a crucero)",
                "Agilidad " + AdminCatalogService.num(c.getSpeed() / 100.0 * c.getManeuverability()),
                "Sensores: cono " + AdminCatalogService.num(c.getSensorAmplitude()) + ", frecuencia "
                        + AdminCatalogService.num(c.getSensorFrequency()) + ", emisión electrónica "
                        + AdminCatalogService.num(c.getSensorEmission()) + ", potencia "
                        + AdminCatalogService.num(c.getSensorPower()) + "; pasivo: electrónica "
                        + AdminCatalogService.num(c.getSensorElectronicSensitivity()) + ", térmica "
                        + AdminCatalogService.num(c.getSensorThermalSensitivity()),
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
     * Vuelve a calcular la velocidad, los sensores y la computadora de tiro de la clase con su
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
    }

    /** Suministros iniciales de cada bando (ajustes generales de las batallas). */
    @Transactional(readOnly = true)
    public double initialSupplies() {
        return settings.findFirstByOrderByIdAsc().map(BattleSettings::getInitialSupplies).orElse(1000.0);
    }

    @Transactional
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

    /** Guarda los valores del arma. Devuelve los errores; si hay alguno no cambia nada. */
    @Transactional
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

    /** Niveles de inteligencia que puede pedir un arma (desde Contacto), con su umbral. */
    private static List<String[]> emissionChoices() {
        List<String[]> list = new ArrayList<>();
        for (com.microgames.fallenempire.battle.entities.EmissionType t
                : com.microgames.fallenempire.battle.entities.EmissionType.values()) {
            list.add(new String[] { t.name(), t.getLabel() });
        }
        return list;
    }

    private static List<String[]> intelChoices() {
        List<String[]> list = new ArrayList<>();
        for (IntelLevel l : IntelLevel.values()) {
            if (l != IntelLevel.STEALTH) {
                list.add(new String[] { l.name(), l.display() });
            }
        }
        return list;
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
