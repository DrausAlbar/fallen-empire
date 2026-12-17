package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.combat.CombatEngine;
import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.combat.InfoFormulas;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.WaveType;
import com.microgames.fallenempire.battle.entities.SensorType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassEquipment;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.EquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Fichas de la herramienta de administración: el catálogo de naves, armas y equipamiento tal como está en la BD, y
 * las mecánicas del combate con sus constantes y tablas calculadas con las mismas fórmulas que el motor. Solo lee.
 */
@Service
public class AdminCatalogService {

    /** Distancias que se muestran en las tablas (línea a línea son 4 zonas). */
    private static final int MAX_DISTANCE = 4;
    /** Firmas de referencia para la tabla de los sensores. */
    private static final int[][] SENSOR_REFERENCES = { { 6 }, { 25 }, { 40 }, { 100 } };
    private static final String[] SENSOR_REFERENCE_NAMES = { "Firma 6 (caza ligero)", "Firma 25 (destructor)",
            "Firma 40 (crucero)", "Firma 100 (acorazado)" };

    /** Niveles de información desde los que se dispara, para el selector de la tabla de impacto. */
    public enum InfoLevel {
        POSITION("Posición fijada (30)", InfoFormulas.POSITION_INFO),
        IDENTIFIED("Identificado (60)", InfoFormulas.IDENTIFIED_INFO),
        STATUS("Estado (75)", InfoFormulas.STATUS_INFO),
        FULL("Información completa (90)", InfoFormulas.FULL_INFO);

        private final String label;
        private final double info;

        InfoLevel(String label, double info) {
            this.label = label;
            this.info = info;
        }

        public String getLabel() { return label; }
        public double getInfo() { return info; }
    }

    private final ShipClassRepository classes;
    private final WeaponRepository weapons;
    private final ShipClassWeaponRepository loadouts;
    private final EquipmentRepository equipment;
    private final ShipClassEquipmentRepository classEquipment;

    public AdminCatalogService(ShipClassRepository classes, WeaponRepository weapons,
                               ShipClassWeaponRepository loadouts, EquipmentRepository equipment,
                               ShipClassEquipmentRepository classEquipment) {
        this.classes = classes;
        this.weapons = weapons;
        this.loadouts = loadouts;
        this.equipment = equipment;
        this.classEquipment = classEquipment;
    }

    // ---------- Naves ----------

    // ---------- Valor de las naves ----------

    /** Turnos de regeneración de escudo que cuentan en la vida. */
    public static final int VALUE_REGEN_TURNS = 4;
    /** Clase de referencia: las tasas de puntos a daño y a vida salen de ella, que queda al 100 %. */
    public static final String VALUE_REFERENCE = "CRUISER";

    /**
     * Valor de cada clase para equilibrar: el guardado en la clase (ShipClass.value, sembrado como firma^0,8),
     * repartido según su rol (offenseShare, defenseShare y utilityShare). Las clases sin valor no salen. Daño por turno = monturas ×
     * daño / (recarga + 1) de sus armas (sin puntería). Vida = casco + escudo + 4 turnos de regeneración; vida
     * efectiva = vida / acierto medio que recibe (media, entre las armas con puntería montadas en alguna clase, de su
     * mejor probabilidad de impacto con información "estado"), así la firma baja y la agilidad cuentan como defensa. Las
     * tasas de puntos a daño y a vida salen del crucero.
     */
    @Transactional(readOnly = true)
    public List<AdminView.ValueRow> values() {
        List<ShipClassWeapon> all = loadouts.findAll();
        Map<Long, Double> dpsByClass = new HashMap<>();
        Map<Long, Weapon> aimed = new HashMap<>();
        for (ShipClassWeapon l : all) {
            Weapon w = l.getWeapon();
            if (w.isService()) {
                continue;
            }
            dpsByClass.merge(l.getShipClass().getId(), l.getMounts() * w.getDamage() / (w.getCooldownTurns() + 1.0),
                    Double::sum);
            if (!w.isInterceptable()) {
                aimed.put(w.getId(), w);
            }
        }
        List<ShipClass> list = sortedClasses().stream().filter(c -> c.getValue() > 0).toList();
        Map<Long, double[]> raw = new HashMap<>();   // { valor, dps, vida, acierto medio, vida efectiva }
        for (ShipClass c : list) {
            double hit = averageHitOn(c, aimed.values());
            double life = c.getHull() + c.getShield() + VALUE_REGEN_TURNS * (double) c.getShieldRegen();
            raw.put(c.getId(), new double[] { c.getValue(),
                    dpsByClass.getOrDefault(c.getId(), 0.0), life, hit, hit > 0 ? life / hit : life });
        }
        ShipClass ref = list.stream().filter(c -> VALUE_REFERENCE.equals(c.getCode())).findFirst().orElse(null);
        double dpsRate = 0;
        double lifeRate = 0;
        if (ref != null && ref.getOffenseShare() > 0 && ref.getDefenseShare() > 0) {
            double[] r = raw.get(ref.getId());
            dpsRate = r[1] / (r[0] * ref.getOffenseShare() / 100.0);
            lifeRate = r[4] / (r[0] * ref.getDefenseShare() / 100.0);
        }
        List<AdminView.ValueRow> rows = new ArrayList<>();
        for (ShipClass c : list) {
            double[] r = raw.get(c.getId());
            double dpsTarget = r[0] * c.getOffenseShare() / 100.0 * dpsRate;
            double lifeTarget = r[0] * c.getDefenseShare() / 100.0 * lifeRate;
            rows.add(new AdminView.ValueRow(c.getName(), c.getRole() == null ? "—" : c.getRole(), num(r[0]),
                    c.getOffenseShare(), c.getDefenseShare(), c.getUtilityShare(), pct(r[3]),
                    (int) Math.round(r[1]), (int) Math.round(dpsTarget), percentOf(r[1], dpsTarget),
                    (int) Math.round(r[2]), (int) Math.round(r[4]), (int) Math.round(lifeTarget),
                    percentOf(r[4], lifeTarget), ref != null && c.getId().equals(ref.getId())));
        }
        return rows;
    }

    /** Media, entre las armas dadas, de su mejor probabilidad de impacto contra la clase (información "estado"). */
    private static double averageHitOn(ShipClass c, java.util.Collection<Weapon> aimed) {
        if (aimed.isEmpty()) {
            return 1.0;
        }
        double sum = 0;
        for (Weapon w : aimed) {
            double best = 0;
            for (int d = 0; d <= w.getRangeZones(); d++) {
                best = Math.max(best, CombatFormulas.hitChance(
                        CombatFormulas.signatureFactor(c.getSignature(), w.getResolution()),
                        CombatFormulas.infoLevelFactor(InfoFormulas.STATUS_INFO),
                        CombatFormulas.dodgeFactor(agility(c), d, w.getProjectileSpeed(), w.getTrackingSpeed(),
                                w.getTraverse()), 1.0));
            }
            sum += best;
        }
        return sum / aimed.size();
    }

    private static String shares(ShipClass c) {
        if (c.getOffenseShare() + c.getDefenseShare() + c.getUtilityShare() == 0) {
            return "—";
        }
        return c.getOffenseShare() + " / " + c.getDefenseShare() + " / " + c.getUtilityShare() + " %";
    }

    private static int percentOf(double actual, double target) {
        return target <= 0 ? 0 : (int) Math.round(100 * actual / target);
    }

    // ---------- Armas ----------

    @Transactional(readOnly = true)
    public List<AdminView.WeaponRow> weapons() {
        Map<Long, List<String>> usedBy = new HashMap<>();
        for (ShipClassWeapon l : loadouts.findAll()) {
            usedBy.computeIfAbsent(l.getWeapon().getId(), k -> new ArrayList<>())
                    .add(l.getShipClass().getName() + " ×" + l.getMounts() + " (arma " + l.getSlot() + ")");
        }
        List<AdminView.WeaponRow> rows = new ArrayList<>();
        for (Weapon w : sortedWeapons()) {
            rows.add(new AdminView.WeaponRow(w.getCode(), w.getName(), num(w.getValue()), num(w.getDamage()), num(w.getPenetration()),
                    pct(CombatFormulas.minShieldBleed(w.getPenetration())), num(w.getResolution()),
                    num(w.getProjectileSpeed()), num(w.getTrackingSpeed()), num(w.getTraverse()),
                    w.isService() || w.isInterceptable() ? "—" : num(CombatFormulas.idealDistance(
                            w.getProjectileSpeed(), w.getTrackingSpeed(), w.getTraverse())),
                    w.getRangeZones(), num(w.getLockThreshold()), w.getCooldownTurns(), w.isInterceptable(),
                    w.getInterceptCapacity(), w.getMinVisibility(),
                    w.getPreferredSize() == null ? "—" : w.getPreferredSize().getLabel(),
                    num(w.getRevealGain()), num(w.getRevealCap()), num(w.getRepairHull()), num(w.getRepairShield()),
                    w.getAmmoCapacity(), w.getMagazineSize(), num(w.getCadence()), num(w.getAmmoCost()), w.isService(), usedBy.getOrDefault(w.getId(), List.of())));
        }
        return rows;
    }

    // ---------- Equipamiento ----------

    @Transactional(readOnly = true)
    public List<AdminView.EquipmentRow> equipment() {
        Map<Long, List<String>> mountedOn = new HashMap<>();
        for (ShipClassEquipment m : classEquipment.findAll()) {
            mountedOn.computeIfAbsent(m.getEquipment().getId(), k -> new ArrayList<>()).add(m.getShipClass().getName()
                    + (m.getEquipment().getType() == EquipmentType.PROPULSION
                            ? " ×" + m.getQuantity() + " → velocidad " + m.getShipClass().getSpeed()
                            : m.getSlot() != null ? " · arma " + m.getSlot() : ""));
        }
        List<AdminView.EquipmentRow> rows = new ArrayList<>();
        for (Equipment e : equipment.findAll().stream()
                .sorted(Comparator.comparing(Equipment::getType).thenComparing(Equipment::getId)).toList()) {
            SensorType st = e.getSensorType();
            List<AdminView.SensorCapRow> caps = new ArrayList<>();
            if (st != null) {
                for (int i = 0; i < SENSOR_REFERENCES.length; i++) {
                    int sig = SENSOR_REFERENCES[i][0];
                    List<Integer> byDistance = new ArrayList<>();
                    for (int d = 0; d <= MAX_DISTANCE; d++) {
                        byDistance.add((int) Math.round(
                                InfoFormulas.equilibrium(InfoFormulas.passiveGain(e.getPower(), st.getFalloff(),
                                        e.getWaveType() == null ? WaveType.LONG.getWavelength()
                                                : e.getWaveType().getWavelength(), sig, d),
                                        InfoFormulas.INFO_LOSS_RATE)));
                    }
                    caps.add(new AdminView.SensorCapRow(SENSOR_REFERENCE_NAMES[i], sig, byDistance));
                }
            }
            rows.add(new AdminView.EquipmentRow(e.getCode(), e.getName(), e.getType().name(), e.getType().getLabel(),
                    e.getDescription(), equipmentStats(e), mountedOn.getOrDefault(e.getId(), List.of()), caps));
        }
        return rows;
    }

    /** Pestañas del equipamiento: un tipo por pestaña, con su número de piezas (los tipos sin piezas, al final). */
    @Transactional(readOnly = true)
    public List<AdminView.TypeTab> equipmentTabs(String selected) {
        Map<EquipmentType, Integer> counts = new java.util.EnumMap<>(EquipmentType.class);
        for (Equipment e : equipment.findAll()) {
            counts.merge(e.getType(), 1, Integer::sum);
        }
        List<AdminView.TypeTab> tabs = new ArrayList<>();
        for (EquipmentType t : EquipmentType.values()) {
            tabs.add(new AdminView.TypeTab(t.name(), t.getMountLabel(), counts.getOrDefault(t, 0), t.name().equals(selected)));
        }
        tabs.sort(Comparator.comparing((AdminView.TypeTab t) -> t.count() == 0));
        return tabs;
    }

    /** Valores de una pieza según su tipo. */
    private static List<AdminView.Stat> equipmentStats(Equipment e) {
        List<AdminView.Stat> stats = new ArrayList<>();
        switch (e.getType()) {
            case SENSOR -> {
                SensorType st = e.getSensorType();
                stats.add(new AdminView.Stat("Potencia", num(e.getPower())));
                stats.add(new AdminView.Stat("Alcance", st == null ? "—" : st.getLabel()));
                stats.add(new AdminView.Stat("Conserva por zona", st == null ? "—" : pct(st.getFalloff())));
                stats.add(new AdminView.Stat("Onda", e.getWaveType() == null ? "—"
                        : e.getWaveType().getLabel() + " (" + num(e.getWaveType().getWavelength()) + ")"));
            }
            case PROPULSION -> {
                stats.add(new AdminView.Stat("Empuje por propulsor", num(e.getThrust())));
                stats.add(new AdminView.Stat("Postquemadores: empuje", "×" + num(e.getAfterburnerThrust())));
                stats.add(new AdminView.Stat("Postquemadores: firma", "×" + num(e.getAfterburnerSignature())));
            }
            case FIRE_CONTROL -> {
                stats.add(new AdminView.Stat("Canales de seguimiento", String.valueOf(e.getChannels())));
                stats.add(new AdminView.Stat("Adquisición por turno", num(e.getAcquisition())));
            }
            default -> {
            }
        }
        stats.add(new AdminView.Stat("Valor", num(e.getValue())));
        return stats;
    }

    // ---------- Mecánicas ----------

    /** Las armas que disparan con puntería (sin misiles ni bahías), para el selector. */
    @Transactional(readOnly = true)
    public List<AdminView.Option> weaponOptions(String selected) {
        return sortedWeapons().stream().filter(w -> !w.isService())
                .map(w -> new AdminView.Option(w.getCode(), w.getName(), w.getCode().equals(selected))).toList();
    }

    public List<AdminView.Option> infoOptions(InfoLevel selected) {
        List<AdminView.Option> options = new ArrayList<>();
        for (InfoLevel l : InfoLevel.values()) {
            options.add(new AdminView.Option(l.name(), l.getLabel(), l == selected));
        }
        return options;
    }

    @Transactional(readOnly = true)
    public Weapon weapon(String code) {
        return weapons.findByCode(code).orElseGet(() -> sortedWeapons().stream()
                .filter(w -> !w.isService()).findFirst().orElse(null));
    }

    /** Probabilidad de impacto del arma contra cada clase, por distancia, con ese nivel de información. */
    @Transactional(readOnly = true)
    public List<AdminView.HitRow> hitTable(Weapon w, InfoLevel level) {
        List<AdminView.HitRow> rows = new ArrayList<>();
        if (w == null) {
            return rows;
        }
        for (ShipClass c : sortedClasses()) {
            double sig = CombatFormulas.signatureFactor(c.getSignature(), w.getResolution());
            List<Integer> byDistance = new ArrayList<>();
            for (int d = 0; d <= MAX_DISTANCE; d++) {
                if (d > w.getRangeZones()) {
                    byDistance.add(-1);
                    continue;
                }
                double p = w.isInterceptable() ? CombatFormulas.MISSILE_HIT_CHANCE
                        : CombatFormulas.hitChance(sig, CombatFormulas.infoLevelFactor(level.getInfo()),
                                CombatFormulas.dodgeFactor(agility(c), d, w.getProjectileSpeed(),
                                        w.getTrackingSpeed(), w.getTraverse()), 1.0);
                byDistance.add((int) Math.round(100 * p));
            }
            rows.add(new AdminView.HitRow(c.getName(), c.getSignature(), num(agility(c)),
                    w.isInterceptable() ? "—" : pct(sig), byDistance));
        }
        return rows;
    }

    /**
     * Un impacto del arma (sin la variación del ±10 %) contra una nave de cada clase con el escudo lleno: lo que
     * absorbe el escudo y lo que llega al casco, y los impactos seguidos que hacen falta para destruirla (el escudo se
     * desgasta y deja pasar más), como en CombatEngine.
     */
    @Transactional(readOnly = true)
    public List<AdminView.DamageRow> damageTable(Weapon w) {
        List<AdminView.DamageRow> rows = new ArrayList<>();
        if (w == null || w.isService()) {
            return rows;
        }
        double pen = w.getPenetration();
        for (ShipClass c : sortedClasses()) {
            double armor = CombatFormulas.armorFactor(pen, c.getArmor());
            double bleed = CombatFormulas.shieldBleed(pen, c.getShieldHardness(), c.getShield() > 0 ? 1.0 : 0.0);
            double toShield = Math.min(c.getShield(), w.getDamage() * (1 - bleed));
            double toHull = (w.getDamage() - toShield) * armor;
            rows.add(new AdminView.DamageRow(c.getName(), c.getShield(), c.getHull(), (int) Math.round(c.getShieldHardness()),
                    c.getArmor(), pct(bleed), num(Math.round(toShield)), num(Math.round(toHull)),
                    hitsToKill(w.getDamage(), pen, armor, c)));
        }
        return rows;
    }

    /** Impactos seguidos contra una nave con el escudo lleno hasta que su casco llega a 0 (como mucho 9999). */
    private static int hitsToKill(double damage, double pen, double armorFactor, ShipClass c) {
        double shield = c.getShield();
        double hull = c.getHull();
        for (int hits = 1; hits < 10_000; hits++) {
            boolean shielded = shield > 1e-9;
            double bleed = shielded
                    ? CombatFormulas.shieldBleed(pen, c.getShieldHardness(), c.getShield() > 0 ? shield / c.getShield() : 1.0)
                    : 1.0;
            double absorbed = Math.min(shield, damage * (1 - bleed));
            shield -= absorbed;
            hull -= (damage - absorbed) * armorFactor;
            if (hull <= 1e-9) {
                return hits;
            }
        }
        return 9999;
    }

    /** Las reglas del combate con sus constantes actuales. */
    public List<AdminView.Section> mechanics() {
        List<AdminView.Section> s = new ArrayList<>();
        s.add(new AdminView.Section("Puntería",
                "Probabilidad de impacto de cada disparo = F_firma × F_info × F_esquive × modificador de precisión "
                        + "(órdenes y estrategias), con tope y sin suelo. Cada montura tira su dado.",
                List.of(
                        new AdminView.Rule("F_firma", "1 / (1 + ⅓ × (resolución / firma)²)",
                                "75 % con firma = resolución del arma; 43 % con la mitad; 92 % con el doble."),
                        new AdminView.Rule("F_info (en saltos)", "×" + num(CombatFormulas.INFO_HIT_POSITION) + " / ×"
                                + num(CombatFormulas.INFO_HIT_IDENTIFIED) + " / ×" + num(CombatFormulas.INFO_HIT_STATUS)
                                + " / ×" + num(CombatFormulas.INFO_HIT_FULL),
                                "Posición fijada (30), identificado (60), estado (75) e información completa (90). "
                                        + "Con solo contacto (<30) no se dispara."),
                        new AdminView.Rule("Agilidad del blanco (G)", "velocidad / 100 × maniobrabilidad",
                                "Con los modificadores de velocidad y evasión; ×"
                                        + num(CombatFormulas.TRANSIT_AGILITY_MULTIPLIER) + " en tránsito."),
                        new AdminView.Rule("F_esquive", "1 / (1 + (G·(d+1) / (V·T))²) × 1 / (1 + (G / ((d+1)·W))²)",
                                "d = distancia en zonas; V = velocidad del proyectil, T = seguimiento, W = giro. De lejos "
                                        + "el blanco se aparta mientras vuela el proyectil; de cerca cruza el visor."),
                        new AdminView.Rule("Distancia ideal", "√(V·T / W) - 1",
                                "Donde el arma esquiva menos: la distancia media es la más peligrosa."),
                        new AdminView.Rule("Tope", pct(CombatFormulas.MAX_HIT_CHANCE), "Nunca se acierta seguro."),
                        new AdminView.Rule("Distancia", "zonas + 1 por cada Reserva implicada",
                                "Dentro de la misma zona es 0. El arma dispara hasta su alcance máximo."))));
        s.add(new AdminView.Section("Fijación de blancos (Computadora de tiro)",
                "Cada arma de cada grupo tiene su computadora de tiro, con sus canales: cada canal sigue un blanco distinto"
                        + " y solo hay barra sobre los blancos seguidos. El arma dispara a uno de ellos cuando su barra llega"
                        + " a su umbral.",
                List.of(
                        new AdminView.Rule("Canales (en orden)", "Prioritario · Oportunidad · Sostenido",
                                "Prioritario: más daño esperado del arma. Oportunidad: el que se fija antes (subida × onda"
                                        + " del sensor frente a la firma del grupo). Los dos solo cambian si el nuevo es ×"
                                        + num(CombatEngine.CHANNEL_SWITCH_MARGIN) + " mejor. Sostenido: mantiene su blanco;"
                                        + " libre, adopta el de más barra de los otros dos."),
                        new AdminView.Rule("Subida por turno", "adquisición de la computadora × EXPOSURE × F_info de fijación",
                                "F_info de fijación lineal: ×" + num(CombatFormulas.MIN_INFO_ACCURACY) + " en el suelo a ×"
                                        + num(CombatFormulas.MAX_INFO_ACCURACY) + " con 100."),
                        new AdminView.Rule("Pérdida", "al soltar el blanco: deja de verse (posición fijada) o de estar a"
                                + " alcance del arma, o el canal cambia de blanco", "La barra se pierde entera."),
                        new AdminView.Rule("Elección de blanco", "mayor daño esperado entre los fijados",
                                "Sin mirar lo que disparan las demás armas: el daño de sobra lo reparten el fuego"
                                        + " concentrado y el disperso. El tamaño preferido pesa ×"
                                        + num(CombatFormulas.PREFERRED_TARGET_WEIGHT) + "."))));
        s.add(new AdminView.Section("Daño, escudo y blindaje",
                "Cada impacto se aplica a una nave del grupo (las naves virtuales tienen la vida media del grupo).",
                List.of(
                        new AdminView.Rule("Paso del escudo", "1 - dureza × fracción de escudo / penetración",
                                "Con un mínimo del arma y un tope de " + pct(CombatFormulas.MAX_SHIELD_BLEED)
                                        + ". Un escudo desgastado deja pasar más."),
                        new AdminView.Rule("Paso mínimo", num(CombatFormulas.MIN_BLEED_MAX) + " × pen / (pen + "
                                + num(CombatFormulas.MIN_BLEED_HALF_PENETRATION) + ")", null),
                        new AdminView.Rule("Blindaje", "penetración / blindaje",
                                "Multiplica lo que llega al casco; entre " + pct(CombatFormulas.MIN_PENETRATION_FACTOR)
                                        + " y 100 %."),
                        new AdminView.Rule("Variación", "±" + pct(CombatFormulas.DAMAGE_VARIANCE) + " por andanada", null),
                        new AdminView.Rule("Fuego focalizado", pct(CombatFormulas.FOCUS_FRACTION) + " de las naves",
                                "Redondeando hacia arriba: sus impactos van en paquete contra una nave; lo que sobra se "
                                        + "pierde. El resto dispara cada impacto a una nave al azar."))));
        s.add(new AdminView.Section("Misiles",
                "Los misiles y torpedos no usan la puntería: si pasan las defensas, impactan.",
                List.of(
                        new AdminView.Rule("Impacto", pct(CombatFormulas.MISSILE_HIT_CHANCE), null),
                        new AdminView.Rule("Intercepción del antiaéreo", pct(CombatFormulas.INTERCEPT_MAX_CHANCE),
                                "Cubre su zona y la siguiente hacia el enemigo; cada intento ocupa un arma."),
                        new AdminView.Rule("Defensa según distancia de lanzamiento",
                                pct(CombatFormulas.MISSILE_DEFENSE_CLOSE_FACTOR) + " desde la misma zona → 100 % a "
                                        + CombatFormulas.MISSILE_DEFENSE_FULL_DISTANCE + " zonas", null))));
        s.add(new AdminView.Section("Información",
                "Cada bando tiene un valor 0-100 por grupo enemigo. Cada turno gana lo que da su mejor observador (más el "
                        + "reconocimiento) y pierde una fracción de lo que sabe: si nada cambia, se equilibra.",
                List.of(
                        new AdminView.Rule("Suelo", num(InfoFormulas.INFO_FLOOR), null),
                        new AdminView.Rule("Ganancia de un sensor", num(InfoFormulas.GAIN_SCALE)
                                + " × potencia × factor de onda × alcance^distancia × cercanía",
                                "Cercanía: ×" + num(Math.round(InfoFormulas.PROXIMITY_GAIN_SAME_ZONE * 100) / 100.0)
                                        + " en la misma zona, ×" + num(InfoFormulas.PROXIMITY_GAIN_ADJACENT)
                                        + " a 1 zona."),
                        new AdminView.Rule("Factor de onda", "4/3 / (1 + onda / (3 × firma)), como mucho 1",
                                "Onda corta 8, media 25, larga 40, profunda 60."),
                        new AdminView.Rule("Firma del grupo (detección)", "firma de la nave × (naves / referencia)^"
                                + num(InfoFormulas.GROUP_SIGNATURE_EXPONENT),
                                "Referencia: pequeñas " + InfoFormulas.GROUP_REFERENCE_SMALL + ", medianas "
                                        + InfoFormulas.GROUP_REFERENCE_MEDIUM + ", grandes "
                                        + InfoFormulas.GROUP_REFERENCE_LARGE
                                        + " naves. Solo para detectar el grupo; para acertar cuenta la de la nave. "
                                        + "El enemigo no la ve."),
                        new AdminView.Rule("Cada turno", "I + G × (1 - (I/100)²) - " + pct(InfoFormulas.INFO_LOSS_RATE)
                                + " × I", "Pérdida base del 20 %; INFO_LOSS la multiplica."),
                        new AdminView.Rule("Equilibrio", "G / (100 × pérdida) = 0,33 / 0,94 / 1,7 / 4,7",
                                "Relación ganancia / pérdida que da posición fijada, identificado, estado y completa."),
                        new AdminView.Rule("Niveles", num(InfoFormulas.POSITION_INFO) + " / "
                                + num(InfoFormulas.IDENTIFIED_INFO) + " / " + num(InfoFormulas.STATUS_INFO) + " / "
                                + num(InfoFormulas.FULL_INFO),
                                "Posición fijada, identificado, estado e información completa."))));
        s.add(new AdminView.Section("Fin de la batalla", null,
                List.of(new AdminView.Rule("Límite de turnos", String.valueOf(BattleRules.MAX_TURNS),
                        "Gana quien tenga al menos " + num(BattleRules.TURN_LIMIT_HULL_RATIO)
                                + " veces el casco total del otro; si no, empate."))));
        return s;
    }

    // ---------- Ayudas ----------

    private List<ShipClass> sortedClasses() {
        return classes.findAll().stream().sorted(Comparator.comparing(ShipClass::getId)).toList();
    }

    private List<Weapon> sortedWeapons() {
        return weapons.findAll().stream().sorted(Comparator.comparing(Weapon::getId)).toList();
    }

    /** Agilidad base de la clase: velocidad / 100 × maniobrabilidad (sin modificadores). */
    private static double agility(ShipClass c) {
        return c.getSpeed() / 100.0 * c.getManeuverability();
    }

    /** Número con hasta dos decimales y coma decimal. */
    static String num(double v) {
        if (Math.abs(v - Math.rint(v)) < 1e-9) {
            return String.valueOf((long) Math.rint(v));
        }
        return String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "").replace('.', ',');
    }

    static String pct(double fraction) {
        return num(Math.round(fraction * 1000) / 10.0) + " %";
    }
}
