package com.microgames.fallenempire.admin;

import static com.microgames.fallenempire.admin.EditFields.plain;

import com.microgames.fallenempire.admin.EditFields.Kind;
import com.microgames.fallenempire.admin.EditFields.Spec;
import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.config.ShipComponents;
import com.microgames.fallenempire.battle.entities.BattleSettings;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassEquipment;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.BattleSettingsRepository;
import com.microgames.fallenempire.battle.repository.EquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
        return new AdminView.ShipEdit(c.getCode(), c.getName(), groups(ShipFields.ALL, c), slots, components, others,
                derived);
    }

    @Transactional(readOnly = true)
    public AdminView.WeaponEdit weapon(String code) {
        return weapons.findByCode(code)
                .map(w -> new AdminView.WeaponEdit(w.getCode(), w.getName(), groups(WeaponFields.ALL, w)))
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
                groups(EquipmentFields.of(e.getType()), e), mountedOn);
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
        List<Runnable> changes = parse(ShipFields.ALL, c, form, errors);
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
        List<Runnable> changes = parse(EquipmentFields.of(e.getType()), e, form, errors);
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
        List<Runnable> changes = parse(WeaponFields.ALL, w, form, errors);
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

    private static String equipmentLabel(ShipClassEquipment m) {
        return m.getEquipment().getType().getLabel() + ": " + m.getEquipment().getName()
                + (m.getQuantity() > 1 ? " ×" + m.getQuantity() : "");
    }
}
