package com.microgames.fallenempire.admin;

import com.microgames.fallenempire.battle.missions.common.Retreat;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.mechanics.ammo.Ammo;
import com.microgames.fallenempire.battle.combat.ActiveCombat;
import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.mechanics.missiles.Countermeasures;
import com.microgames.fallenempire.battle.mechanics.propulsion.EmergencyManeuvers;
import com.microgames.fallenempire.battle.mechanics.signature.EmissionFormulas;
import com.microgames.fallenempire.battle.mechanics.propulsion.Fuel;
import com.microgames.fallenempire.battle.mechanics.intel.ContactMemory;
import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.combat.SensorProfile;
import com.microgames.fallenempire.battle.combat.TrackingFormulas;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.SensorSweep;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassEquipment;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.TrackingChannel;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.EquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.core.ObjectiveRules;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.mechanics.sensors.SensorPowerFormula;

/**
 * Fichas de la herramienta de administración: el catálogo de naves, armas y equipamiento tal como está en la BD, y
 * las mecánicas del combate con sus constantes y tablas calculadas con las mismas fórmulas que el motor. Solo lee.
 */
@Service
public class AdminCatalogService {

    /** Distancias que se muestran en las tablas (línea a línea son 4 zonas). */
    // Tabla de acierto por distancia: columnas cada HIT_TABLE_STEP unidades hasta HIT_TABLE_MAX
    private static final int HIT_TABLE_STEP = 400;
    private static final int HIT_TABLE_MAX = 1600;
    // Paso con el que se busca la mejor distancia de un arma dentro de su alcance
    private static final int BEST_DISTANCE_STEP = 50;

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

    // ---------- Valor de las naves ----------

    /** Clase de referencia: las tasas de puntos a daño y a vida salen de ella, que queda al 100 %. */
    public static final String VALUE_REFERENCE = "CRUISER";
    /** Eje de la escala de firmas (logarítmico): de esta firma a la siguiente. */
    private static final double SIGNATURE_AXIS_MIN = 100;
    private static final double SIGNATURE_AXIS_MAX = 20000;

    /**
     * Equilibrio entre grupos de igual valor (BALANCE_BUDGET puntos: tantas naves de cada clase como quepan). El valor
     * de cada clase lo calcula ShipValue (firma, velocidad y maniobrabilidad).
     * <ul>
     * <li>Ataque: ticks que tarda su grupo en destruir un grupo de igual valor de cada clase de los tamaños que prefieren
     *     sus armas (media de las velocidades de destrucción).</li>
     * <li>Resistencia: ticks que aguanta su grupo frente a un grupo de igual valor de cada clase que lleva armas hechas
     *     para su tamaño.</li>
     * </ul>
     * Cada disparo cuenta su acierto a la mejor distancia (con la firma del grupo entero, así un grupo más numeroso es
     * más fácil de acertar) y el daño útil de un impacto (escudo, dureza y blindaje). Lo que le toca a cada clase sale de
     * su reparto (ataque y resistencia) con las tasas del crucero (★, 100 %).
     */
    @Transactional(readOnly = true)
    public List<AdminView.ValueRow> values() {
        List<ShipClass> all = sortedClasses();
        Map<Long, List<ShipClassWeapon>> armed = armedLoadouts(loadouts.findAll());
        Map<Long, Double> flares = flareChances(loadouts.findAll());
        List<ShipClass> list = all.stream().filter(c -> c.getValue() > 0).toList();
        Map<Long, double[]> raw = new HashMap<>();   // { ataque (1/ticks), resistencia (ticks), acierto recibido }
        for (ShipClass c : list) {
            raw.put(c.getId(), new double[] { equalValueOffense(c, list, armed, flares), equalValueDefense(c, list, armed, flares),
                    equalValueHitReceived(c, list, armed) });
        }
        ShipClass ref = list.stream().filter(c -> VALUE_REFERENCE.equals(c.getCode())).findFirst().orElse(null);
        double offRate = 0;
        double defRate = 0;
        if (ref != null && ref.getOffenseShare() > 0 && ref.getDefenseShare() > 0) {
            double[] r = raw.get(ref.getId());
            offRate = r[0] / ref.getOffenseShare();
            defRate = r[1] / ref.getDefenseShare();
        }
        List<AdminView.ValueRow> rows = new ArrayList<>();
        for (ShipClass c : list) {
            double[] r = raw.get(c.getId());
            double offTarget = c.getOffenseShare() * offRate;
            double defTarget = c.getDefenseShare() * defRate;
            rows.add(new AdminView.ValueRow(c.getCode(), c.getName(), c.getRole() == null ? "—" : c.getRole(),
                    c.getSize() == null ? "—" : c.getSize().getLabel(), c.getSignature(),
                    signatureAxisPercent(c.getSignature()), c.getSpeed(), num(agility(c)), num(c.getValue()),
                    num(c.getSignature() > 0 ? c.getValue() / c.getSignature() : 0),
                    c.getOffenseShare(), c.getDefenseShare(), c.getUtilityShare(), pct(r[2]),
                    num(Math.round(groupShips(c) * 10) / 10.0), num(c.getSignature() > 0
                            ? Math.round(100.0 * c.getHull() / c.getSignature()) / 100.0 : 0),
                    ticksText(r[0] > 0 ? 1 / r[0] : -1), ticksText(offTarget > 0 ? 1 / offTarget : -1),
                    percentOf(r[0], offTarget), ticksText(r[1]), ticksText(defTarget), percentOf(r[1], defTarget),
                    ref != null && c.getId().equals(ref.getId())));
        }
        return rows;
    }

    /** Valor de cada grupo en el equilibrio (≈ dos acorazados). */
    public static final double BALANCE_BUDGET = 30_000;
    /** Tope de los ticks que se cuentan (un grupo que no le hace daño a otro). */
    private static final double MAX_BALANCE_TICKS = 100_000;

    /** Naves de la clase que caben en un grupo de BALANCE_BUDGET puntos (no entero). */
    static double groupShips(ShipClass c) {
        return c.getValue() > 0 ? BALANCE_BUDGET / c.getValue() : 0;
    }

    /** Armas que disparan de cada clase (sin las bahías de servicio). */
    private static Map<Long, List<ShipClassWeapon>> armedLoadouts(List<ShipClassWeapon> mounted) {
        Map<Long, List<ShipClassWeapon>> armed = new HashMap<>();
        for (ShipClassWeapon l : mounted) {
            if (!l.getWeapon().isPassive()) {
                armed.computeIfAbsent(l.getShipClass().getId(), k -> new ArrayList<>()).add(l);
            }
        }
        return armed;
    }

    /** Defensa de bengalas de cada clase (0 si no lleva). */
    static Map<Long, Double> flareChances(List<ShipClassWeapon> mounted) {
        Map<Long, List<ShipClassWeapon>> byClass = new HashMap<>();
        mounted.forEach(l -> byClass.computeIfAbsent(l.getShipClass().getId(), k -> new ArrayList<>()).add(l));
        Map<Long, Double> flares = new HashMap<>();
        byClass.forEach((id, list) -> flares.put(id, Countermeasures.baseChance(list)));
        return flares;
    }

    /** Acierto de un arma contra un grupo de igual valor de la clase, a su mejor distancia (misiles: sus bengalas). */
    static double groupHit(Weapon w, ShipClass c, double flares) {
        if (w.isInterceptable()) {
            return bestHit(w, c, flares);
        }
        double signature = c.getSignature() * CombatFormulas.impactGroupFactor(c.getSize(), groupShips(c));
        double best = 0;
        for (int u = 0; u <= Math.max(0, w.getRangeUnits()); u += BEST_DISTANCE_STEP) {
            best = Math.max(best, CombatFormulas.hitChance(
                    CombatFormulas.sizeFactor(c.getSignature(), w.getResolution()),
                    CombatFormulas.signatureBonus(signature, w.getMinSignature()), REFERENCE_INTEL_ACCURACY,
                    CombatFormulas.dodgeFactor(agility(c), CombatFormulas.distanceSteps(u),
                            w.getProjectileSpeed(), w.getTrackingSpeed()), 1.0));
        }
        return best;
    }

    /** Ticks que tarda un grupo de igual valor de la clase a en destruir uno de la clase b (MAX_BALANCE_TICKS si nunca). */
    static double equalValueTicks(ShipClass a, List<ShipClassWeapon> weaponsOfA, ShipClass b) {
        return equalValueTicks(a, weaponsOfA, b, 0);
    }

    /** Igual, con las bengalas de b (probabilidad base de desviar un misil). */
    static double equalValueTicks(ShipClass a, List<ShipClassWeapon> weaponsOfA, ShipClass b, double flaresOfB) {
        double rate = 0;
        for (ShipClassWeapon l : weaponsOfA) {
            Weapon w = l.getWeapon();
            rate += l.getMounts() * Ammo.sustainedShotsPerTurn(w) * groupHit(w, b, flaresOfB) * usefulDamage(w, b);
        }
        rate *= groupShips(a);
        double life = groupShips(b) * (b.getHull() + b.getShield());
        return rate <= 1e-12 ? MAX_BALANCE_TICKS : Math.min(MAX_BALANCE_TICKS, life / rate);
    }

    /** Ataque: media de 1 / ticks contra las clases de los tamaños que prefieren sus armas. */
    private static double equalValueOffense(ShipClass c, List<ShipClass> classes, Map<Long, List<ShipClassWeapon>> armed,
                                            Map<Long, Double> flares) {
        List<ShipClassWeapon> own = armed.getOrDefault(c.getId(), List.of());
        java.util.Set<ShipSize> sizes = new java.util.HashSet<>();
        own.forEach(l -> {
            if (l.getWeapon().getPreferredSize() != null) {
                sizes.add(l.getWeapon().getPreferredSize());
            }
        });
        List<ShipClass> targets = classes.stream().filter(t -> sizes.isEmpty() || sizes.contains(t.getSize())).toList();
        if (own.isEmpty() || targets.isEmpty()) {
            return 0;
        }
        return targets.stream().mapToDouble(t -> 1 / equalValueTicks(c, own, t, flares.getOrDefault(t.getId(), 0.0))).average().orElse(0);
    }

    /** Clases con alguna arma de cañón hecha para el tamaño de c (si no hay, todas las armadas). */
    private static List<ShipClass> countersOf(ShipClass c, List<ShipClass> classes,
                                              Map<Long, List<ShipClassWeapon>> armed) {
        List<ShipClass> counters = classes.stream().filter(a -> armed.getOrDefault(a.getId(), List.of()).stream()
                .anyMatch(l -> !l.getWeapon().isInterceptable() && l.getWeapon().getPreferredSize() == c.getSize()))
                .toList();
        return counters.isEmpty() ? classes.stream().filter(a -> armed.containsKey(a.getId())).toList() : counters;
    }

    /** Resistencia: media de los ticks que aguanta frente a sus contrarias. */
    private static double equalValueDefense(ShipClass c, List<ShipClass> classes, Map<Long, List<ShipClassWeapon>> armed,
                                            Map<Long, Double> flares) {
        return countersOf(c, classes, armed).stream()
                .mapToDouble(a -> equalValueTicks(a, armed.get(a.getId()), c, flares.getOrDefault(c.getId(), 0.0))).average().orElse(MAX_BALANCE_TICKS);
    }

    /** Acierto medio que recibe de las armas de cañón hechas para su tamaño (grupo de igual valor). */
    private static double equalValueHitReceived(ShipClass c, List<ShipClass> classes,
                                                Map<Long, List<ShipClassWeapon>> armed) {
        return countersOf(c, classes, armed).stream().flatMap(a -> armed.get(a.getId()).stream())
                .map(ShipClassWeapon::getWeapon)
                .filter(w -> !w.isInterceptable() && w.getPreferredSize() == c.getSize())
                .mapToDouble(w -> groupHit(w, c, 0)).average().orElse(1.0);
    }

    /** Ticks con su equivalencia en minutos ("—" si nunca). */
    static String ticksText(double ticks) {
        if (ticks < 0 || ticks >= MAX_BALANCE_TICKS) {
            return "—";
        }
        return num(Math.round(ticks)) + " (" + num(Math.round(ticks * BattleRules.TICK_SECONDS / 6.0) / 10.0) + " min)";
    }

    /** Posición (0-100 %) de una firma en el eje logarítmico de la escala de firmas. */
    static int signatureAxisPercent(double signature) {
        double t = Math.log(Math.max(SIGNATURE_AXIS_MIN, signature) / SIGNATURE_AXIS_MIN)
                / Math.log(SIGNATURE_AXIS_MAX / SIGNATURE_AXIS_MIN);
        return (int) Math.round(100 * CombatFormulas.clamp(t, 0, 1));
    }

    /** Puntería por inteligencia de referencia para el equilibrio: ×1 (sin bonificación ni penalización). */
    private static final double REFERENCE_INTEL_ACCURACY = 1.0;

    /** Acierto de un arma de cañón contra una clase a una distancia en unidades, con ese factor de inteligencia. */
    static double hitAt(Weapon w, ShipClass c, int distanceUnits, double intelFactor) {
        return CombatFormulas.hitChance(
                CombatFormulas.sizeFactor(c.getSignature(), w.getResolution()),
                CombatFormulas.signatureBonus(c.getSignature(), w.getMinSignature()),
                intelFactor,
                CombatFormulas.dodgeFactor(agility(c), CombatFormulas.distanceSteps(distanceUnits),
                        w.getProjectileSpeed(), w.getTrackingSpeed()), 1.0);
    }

    static double bestHit(Weapon w, ShipClass c, double flares) {
        if (w.isInterceptable()) {   // lo que pasa las bengalas del blanco a su mejor distancia (sin antiaéreos)
            return CombatFormulas.MISSILE_HIT_CHANCE * (1 - CombatFormulas.missileStopChance(flares,
                    CombatFormulas.MISSILE_DEFENSE_FULL_DISTANCE, w.getMissileSpeed()));
        }
        double best = 0;
        for (int u = 0; u <= Math.max(0, w.getRangeUnits()); u += BEST_DISTANCE_STEP) {
            best = Math.max(best, hitAt(w, c, u, REFERENCE_INTEL_ACCURACY));
        }
        return best;
    }

    /** Daño útil de un impacto contra una nave de la clase: su vida / impactos para destruirla (escudo, dureza, blindaje). */
    static double usefulDamage(Weapon w, ShipClass c) {
        int hits = hitsToKill(w.getDamage(), w.getPenetration(),
                CombatFormulas.armorFactor(w.getPenetration(), c.getArmor()), c);
        return (c.getHull() + c.getShield()) / (double) hits;
    }

    private static int percentOf(double actual, double target) {
        return target <= 0 ? 0 : (int) Math.round(100 * actual / target);
    }

    // ---------- Matriz de combate ----------

    /**
     * Mejor probabilidad de impacto (inteligencia "Evaluando") de cada arma montada contra cada clase, y la distancia a la
     * que la consigue. Los misiles salen aparte: impactan si pasan el antiaéreo y la defensa propia del blanco.
     */
    @Transactional(readOnly = true)
    public List<AdminView.MatrixRow> hitMatrix() {
        List<ShipClass> all = sortedClasses();
        Map<Long, Double> flares = flareChances(loadouts.findAll());
        Map<Long, List<String>> usedBy = new HashMap<>();
        for (ShipClassWeapon l : loadouts.findAll()) {
            usedBy.computeIfAbsent(l.getWeapon().getId(), k -> new ArrayList<>()).add(l.getShipClass().getName());
        }
        List<AdminView.MatrixRow> rows = new ArrayList<>();
        for (Weapon w : sortedWeapons()) {
            if (w.isPassive() || !usedBy.containsKey(w.getId())) {
                continue;
            }
            List<AdminView.MatrixCell> cells = new ArrayList<>();
            for (ShipClass c : all) {
                if (w.isInterceptable()) {
                    double through = 1 - CombatFormulas.missileStopChance(flares.getOrDefault(c.getId(), 0.0),
                            CombatFormulas.MISSILE_DEFENSE_FULL_DISTANCE, w.getMissileSpeed());
                    int value = (int) Math.round(100 * through);
                    cells.add(new AdminView.MatrixCell(value, "pasa sus bengalas",
                            w.getPreferredSize() == c.getSize(), value));
                    continue;
                }
                int bestD = 0;
                double best = -1;
                for (int d = 0; d <= Math.max(0, w.getRangeUnits()); d += BEST_DISTANCE_STEP) {
                    double p = hitAt(w, c, d, REFERENCE_INTEL_ACCURACY);
                    if (p > best + 1e-9) {
                        best = p;
                        bestD = d;
                    }
                }
                int value = (int) Math.round(100 * best);
                cells.add(new AdminView.MatrixCell(value,
                        bestD == 0 ? "a quemarropa" : "a " + bestD + " u",
                        w.getPreferredSize() == c.getSize(), value));
            }
            rows.add(new AdminView.MatrixRow(w.getName() + (w.isInterceptable() ? " (misil)" : ""),
                    "res. " + num(w.getResolution()) + " · " + String.join(", ", usedBy.get(w.getId())), cells));
        }
        return rows;
    }

    /**
     * Ticks que tarda un grupo de cada clase (fila) en destruir un grupo de igual valor (BALANCE_BUDGET) de cada clase
     * (columna), con todas sus armas a su mejor distancia (equalValueTicks). Sin regeneración, intercepción ni
     * modificadores: sirve para comparar.
     */
    @Transactional(readOnly = true)
    public List<AdminView.MatrixRow> killMatrix() {
        List<ShipClass> all = sortedClasses().stream().filter(c -> c.getValue() > 0).toList();
        Map<Long, List<ShipClassWeapon>> armed = armedLoadouts(loadouts.findAll());
        Map<Long, Double> flares = flareChances(loadouts.findAll());
        List<AdminView.MatrixRow> rows = new ArrayList<>();
        for (ShipClass a : all) {
            List<ShipClassWeapon> own = armed.get(a.getId());
            if (own == null) {
                continue;
            }
            List<AdminView.MatrixCell> cells = new ArrayList<>();
            for (ShipClass b : all) {
                double t = equalValueTicks(a, own, b, flares.getOrDefault(b.getId(), 0.0));
                int ticks = t >= MAX_BALANCE_TICKS ? -1 : (int) Math.min(9999, Math.round(t));
                cells.add(new AdminView.MatrixCell(ticks, ticks < 0 ? "no le hace daño" : "≈ " + ticks
                        + " ticks (" + num(Math.round(ticks * BattleRules.TICK_SECONDS / 6.0) / 10.0) + " min)",
                        a.getId().equals(b.getId()), killHeat(ticks)));
            }
            rows.add(new AdminView.MatrixRow(a.getName() + " ×" + num(Math.round(groupShips(a) * 10) / 10.0),
                    own.stream().map(l -> l.getMounts() + "× " + l.getWeapon().getName())
                            .reduce((x, y) -> x + ", " + y).orElse(""), cells));
        }
        return rows;
    }

    /** Intensidad del mapa de calor de un tiempo de destrucción: 1 turno = 100, 1000 turnos o nunca = 0 (logarítmica). */
    static int killHeat(int ticks) {
        if (ticks <= 0) {
            return 0;
        }
        return (int) Math.round(100 * CombatFormulas.clamp(1 - Math.log(ticks) / Math.log(1000), 0, 1));
    }

    /** Nombres de las clases, en el orden de las columnas de las matrices. */
    @Transactional(readOnly = true)
    public List<AdminView.Option> classColumns() {
        return sortedClasses().stream()
                .map(c -> new AdminView.Option(String.valueOf(c.getSignature()), c.getName(), false)).toList();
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
                    num(w.getResolution()),
                    num(w.getProjectileSpeed()), num(w.getTrackingSpeed()), num(w.getMinSignature()),
                    w.isService() || w.isInterceptable() ? "—" : num(CombatFormulas.DISTANCE_STEP_UNITS
                            * CombatFormulas.idealDistance(w.getProjectileSpeed(), w.getTrackingSpeed())),
                    w.getRangeUnits(), w.isInterceptable() ? num(w.getMissileSpeed()) : "—",
                    w.getResupplyBudget() > 0 ? num(w.getResupplyBudget()) : "—", num(w.getLockThreshold()), w.getCooldownTurns(), w.isInterceptable(),
                    w.getInterceptCapacity(), IntelLevel.of(w.getMinIntel()).display(),
                    w.getPreferredSize() == null ? "—" : w.getPreferredSize().getLabel(),
                    num(w.getEmission()), w.getEmission() > 0 ? w.getEmissionType().getLabel() : "—", num(w.getRepairHull()), num(w.getRepairShield()),
                    w.getAmmoCapacity(), w.getMagazineSize(), num(w.getCadence()), num(w.getAmmoCost()), w.isService(), usedBy.getOrDefault(w.getId(), List.of())));
        }
        return rows;
    }

    // ---------- Simulador de un arma ----------

    /** Nivel de inteligencia de referencia del simulador (sin él, la puntería ×1 de las tablas de equilibrio). */
    public static final String SIM_REFERENCE_INTEL = "REFERENCE";

    /**
     * Blancos del simulador: cada clase con su firma y las naves de referencia de su tamaño (los valores por defecto
     * de los controles).
     */
    @Transactional(readOnly = true)
    public List<AdminView.SimTarget> simulatorTargets() {
        return sortedClasses().stream().map(c -> new AdminView.SimTarget(c.getCode(), c.getName(), c.getSignature(),
                CombatFormulas.groupReference(c.getSize()))).toList();
    }

    /** Niveles de inteligencia del simulador: la referencia (×1) y los de IntelLevel con su factor de puntería. */
    public List<AdminView.Option> simulatorIntelOptions() {
        List<AdminView.Option> options = new ArrayList<>();
        options.add(new AdminView.Option(SIM_REFERENCE_INTEL, "Referencia (×" + num(REFERENCE_INTEL_ACCURACY)
                + ", la de las tablas)", true));
        for (IntelLevel l : IntelLevel.values()) {
            if (l.threshold() >= IntelLevel.POSITIONING.threshold()) {
                options.add(new AdminView.Option(l.name(), l.label() + " (×"
                        + num(Math.round(CombatFormulas.intelAccuracyFactor(l.threshold()) * 100) / 100.0) + ")", false));
            }
        }
        return options;
    }

    /**
     * Una montura del arma dispara a una nave de la clase (WeaponSimulator): null si el arma o la clase no existen o
     * el arma no dispara (bahías y bengalas).
     */
    @Transactional(readOnly = true)
    public WeaponSimulator.Result simulate(String weaponCode, String shipCode, int distance, double signature,
                                           int groupShips, String intel) {
        Weapon w = weapons.findByCode(weaponCode).orElse(null);
        ShipClass c = classes.findByCode(shipCode).orElse(null);
        if (w == null || c == null || w.isPassive()) {
            return null;
        }
        double flares = flareChances(loadouts.findAll()).getOrDefault(c.getId(), 0.0);
        return WeaponSimulator.simulate(new WeaponSimulator.Input(w, c, signature > 0 ? signature : c.getSignature(),
                groupShips, Math.max(0, distance), simulatorIntelFactor(intel), flares));
    }

    // ---------- Duelo entre naves ----------

    /** Tope de naves de cada bando en el duelo. */
    public static final int DUEL_MAX_SHIPS = 500;

    /**
     * Duelo entre un grupo de la clase A y otro de la clase B a una distancia (ShipDuelSimulator); null si alguna clase
     * no existe.
     */
    @Transactional(readOnly = true)
    public ShipDuelSimulator.Result simulateDuel(String codeA, int shipsA, String codeB, int shipsB, int distance,
                                                 String intel) {
        ShipClass a = classes.findByCode(codeA).orElse(null);
        ShipClass b = classes.findByCode(codeB).orElse(null);
        if (a == null || b == null) {
            return null;
        }
        return ShipDuelSimulator.simulate(new ShipDuelSimulator.Input(
                new ShipDuelSimulator.Side(a, loadoutOf(a), duelShips(shipsA)),
                new ShipDuelSimulator.Side(b, loadoutOf(b), duelShips(shipsB)),
                Math.max(0, distance), simulatorIntelFactor(intel)));
    }

    /** Alcance máximo de las armas montadas que disparan (tope del deslizador de distancia del duelo). */
    @Transactional(readOnly = true)
    public int duelRange() {
        return loadouts.findAll().stream().map(ShipClassWeapon::getWeapon).filter(w -> !w.isPassive())
                .mapToInt(Weapon::getRangeUnits).max().orElse(0);
    }

    private List<ShipClassWeapon> loadoutOf(ShipClass c) {
        return loadouts.findByShipClassId(c.getId()).stream()
                .sorted(Comparator.comparingInt(ShipClassWeapon::getSlot)).toList();
    }

    private static int duelShips(int ships) {
        return Math.max(1, Math.min(DUEL_MAX_SHIPS, ships));
    }

    /** Factor de puntería del nivel elegido: la referencia (×1) o el de IntelLevel. */
    private static double simulatorIntelFactor(String intel) {
        if (intel == null || SIM_REFERENCE_INTEL.equals(intel)) {
            return REFERENCE_INTEL_ACCURACY;
        }
        try {
            return CombatFormulas.intelAccuracyFactor(IntelLevel.valueOf(intel).threshold());
        } catch (IllegalArgumentException e) {
            return REFERENCE_INTEL_ACCURACY;
        }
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
        List<ShipClass> targets = sortedClasses();
        List<AdminView.EquipmentRow> rows = new ArrayList<>();
        for (Equipment e : equipment.findAll().stream()
                .sorted(Comparator.comparing(Equipment::getType).thenComparing(Equipment::getId)).toList()) {
            List<AdminView.SensorCapRow> caps = new ArrayList<>();
            if (e.getType() == EquipmentType.SENSOR) {
                SensorProfile sensor = SensorProfile.of(e);
                for (ShipClass target : targets) {
                    // un grupo del número de naves de referencia de su tamaño
                    int ships = CombatFormulas.groupReference(target.getSize());
                    double factor = IntelFormulas.groupFactor(ships);
                    double sig = target.getSignature() * factor;
                    double thermal = EmissionFormulas.groupThermal(target.getThermalEmission(), 1.0, 1.0, ships);
                    double electronic = EmissionFormulas.groupElectronic(target.getSensorEmission(),
                            SensorMode.ACTIVE.emission(), SensorPowerFormula.effective(target, SensorMode.ACTIVE,
                                    SensorPower.NORMAL), 1.0, ships);
                    List<Integer> radar = new ArrayList<>();
                    List<Integer> heat = new ArrayList<>();
                    List<Integer> radio = new ArrayList<>();
                    for (int d : SENSOR_DISTANCES) {
                        radar.add((int) Math.round(sensorTarget(e, d, sig)));
                        heat.add((int) Math.round(sensor.soloHeard(d, thermal, SENSOR_TABLE_SHIPS, true)));
                        radio.add((int) Math.round(sensor.soloHeard(d, electronic, SENSOR_TABLE_SHIPS, false)));
                    }
                    caps.add(new AdminView.SensorCapRow(target.getName(), ships, (int) Math.round(sig), radar, heat,
                            radio));
                }
            }
            rows.add(new AdminView.EquipmentRow(e.getCode(), e.getName(), e.getType().name(), e.getType().getLabel(),
                    e.getDescription(), equipmentStats(e), mountedOn.getOrDefault(e.getId(), List.of()), caps));
        }
        return rows;
    }

    /** Distancias de referencia (unidades del eje) de la tabla de los sensores: misma zona … retaguardias. */
    public static final int[] SENSOR_DISTANCES = { 0, 400, 800, 1400, 2100 };
    /** Naves del grupo observador en la tabla de los sensores. */
    private static final int SENSOR_TABLE_SHIPS = 5;

    /** Objetivo de inteligencia de un grupo de 5 naves con ese sensor, solo, sin zona ni modificadores. */
    static double sensorTarget(Equipment e, double distance, double groupSignature) {
        return SensorProfile.of(e).soloTarget(distance, groupSignature, SENSOR_TABLE_SHIPS);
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
                stats.add(new AdminView.Stat("Potencia", num(e.getSensorPower())));
                stats.add(new AdminView.Stat("Amplitud", num(e.getSensorAmplitude())));
                stats.add(new AdminView.Stat("Frecuencia", num(e.getSensorFrequency()) + " (eficiencia "
                        + num(IntelFormulas.ceiling(e.getSensorFrequency())) + ")"));
                stats.add(new AdminView.Stat("Emisión electrónica", num(e.getSensorEmission())));
                stats.add(new AdminView.Stat("Pasivo: sensibilidad electrónica", num(e.getSensorElectronicSensitivity())));
                stats.add(new AdminView.Stat("Pasivo: sensibilidad térmica", num(e.getSensorThermalSensitivity())));
            }
            case PROPULSION -> {
                stats.add(new AdminView.Stat("Empuje por propulsor", num(e.getThrust())));
                stats.add(new AdminView.Stat("Postquemadores: empuje", "×" + num(e.getAfterburnerThrust())));
                stats.add(new AdminView.Stat("Emisión térmica (1 propulsor)", num(EmissionFormulas.thermalFromThrust(e.getThrust()))));
                stats.add(new AdminView.Stat("Postquemadores: térmica", "×" + num(e.getAfterburnerThermal())));
                stats.add(new AdminView.Stat("Maniobras de emergencia", e.isEmergencyManeuvers() ? "Sí" : "No"));
            }
            case FIRE_CONTROL -> {
                stats.add(new AdminView.Stat("Pistas", e.getChannels() + " · "
                        + TrackingChannel.labels(e.getTrackTypes())));
                stats.add(new AdminView.Stat("Adquisición (subida por tick × " + num(TrackingFormulas.TRACK_RATE_SCALE) + ")", num(e.getAcquisition())));
                stats.add(new AdminView.Stat("Retención", pct(e.getRetention()) + " por tick · se suelta en "
                        + TrackingFormulas.ticksToDrop(e.getRetention()) + " ticks"));
                stats.add(new AdminView.Stat("Bonificación de oportunidad", "×" + num(e.getOpportunityBonus())
                        + (e.hasTrack(TrackingChannel.OPPORTUNITY) ? "" : " (sin pista de oportunidad)")));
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

    public List<AdminView.Option> infoOptions(IntelLevel selected) {
        List<AdminView.Option> options = new ArrayList<>();
        for (IntelLevel l : IntelLevel.values()) {
            if (l != IntelLevel.STEALTH) {
                options.add(new AdminView.Option(l.name(), l.label() + " (" + num(l.threshold()) + ")", l == selected));
            }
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
    public List<AdminView.HitRow> hitTable(Weapon w, IntelLevel level) {
        List<AdminView.HitRow> rows = new ArrayList<>();
        if (w == null) {
            return rows;
        }
        for (ShipClass c : sortedClasses()) {
            double sig = CombatFormulas.sizeFactor(c.getSignature(), w.getResolution());
            List<Integer> byDistance = new ArrayList<>();
            for (int d = 0; d <= HIT_TABLE_MAX; d += HIT_TABLE_STEP) {
                if (d > w.getRangeUnits()) {
                    byDistance.add(-1);
                    continue;
                }
                double p = w.isInterceptable() ? CombatFormulas.MISSILE_HIT_CHANCE : hitAt(w, c, d, CombatFormulas.intelAccuracyFactor(level.threshold()));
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
     * desgasta y deja pasar más), como en DamagePhase.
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
            CombatFormulas.Impact hit = CombatFormulas.impact(w.getDamage(), pen, c.getShieldHardness(), c.getShield(),
                    c.getShield(), armor, Double.MAX_VALUE);
            rows.add(new AdminView.DamageRow(c.getName(), c.getShield(), c.getHull(), (int) Math.round(c.getShieldHardness()),
                    c.getArmor(), c.getShield() > 0 ? pct(CombatFormulas.shieldHardnessFactor(pen, c.getShieldHardness(), 1.0)) : "—",
                    num(Math.round(hit.shield())), num(Math.round(hit.hull())),
                    hitsToKill(w.getDamage(), pen, armor, c)));
        }
        return rows;
    }

    /** Impactos seguidos contra una nave con el escudo lleno hasta que su casco llega a 0 (como mucho 9999). */
    private static int hitsToKill(double damage, double pen, double armorFactor, ShipClass c) {
        double shield = c.getShield();
        double hull = c.getHull();
        for (int hits = 1; hits < 10_000; hits++) {
            CombatFormulas.Impact hit = CombatFormulas.impact(damage, pen, c.getShieldHardness(), shield, c.getShield(),
                    armorFactor, hull);
            shield -= hit.shield();
            hull -= hit.hull();
            if (hull <= 1e-9) {
                return hits;
            }
        }
        return 9999;
    }

    /** Todas las mecánicas de la batalla con sus constantes actuales, en el orden en que conviene leerlas. */
    public List<AdminView.Section> mechanics() {
        List<AdminView.Section> s = new ArrayList<>();
        s.add(section("tiempo", "fa-clock", "Tiempo: tick, ronda y fase",
                "El tick es la unidad mínima: todo lo que va \"por turno\" (velocidad, inteligencia, recargas, "
                        + "enfriamientos, regeneración) va por tick, sea cual sea la velocidad de la partida.",
                List.of(
                        rule("Tick", BattleRules.TICK_SECONDS + " s reales", "Cada tick se resuelve entero en el servidor."),
                        rule("Ronda", BattleRules.TICKS_PER_ROUND + " ticks (" + BattleRules.TICKS_PER_ROUND
                                * BattleRules.TICK_SECONDS / 60 + " min)", "El informe de batalla es por ronda."),
                        rule("Fase", BattleRules.ROUNDS_PER_PHASE + " rondas (" + BattleRules.TICKS_PER_PHASE
                                + " ticks)", "La estrategia del bando se elige por fase y da 1 punto de mando."),
                        rule("Límite", BattleRules.MAX_ROUNDS + " rondas (" + BattleRules.MAX_TICKS + " ticks)",
                                "Ver \"Fin de la batalla\"."),
                        rule("Determinismo", "Random(semilla × 1 000 003 + tick)",
                                "Un único generador por tick para órdenes y combate: mismo estado y semilla, mismo "
                                        + "resultado.")),
                null));
        s.add(section("tick", "fa-list-ol", "Qué pasa en cada tick",
                "El orden importa: lo que se decide en un paso lo ven los siguientes.", List.of(),
                List.of("Estrategias: al empezar cada fase se aplica la elegida; se activan las tácticas pendientes.",
                        "Órdenes: se valida la de cada grupo en posición; si no vale, la de por defecto y, si "
                                + "tampoco, una al azar. Los grupos en misión siguen con ella.",
                        "Maniobras: refuerzos (uniones), divisiones, cancelaciones e inicio de misiones; cada viaje "
                                + "avanza según la velocidad del grupo.",
                        "Inteligencia: cada bando calcula el objetivo y la velocidad de su inteligencia sobre cada "
                                + "grupo enemigo (sensores, naves, bulto y enmascaramiento de la zona, misiones) y se acerca a él.",
                        "Fijación: cada computadora de tiro elige blancos para sus canales y sube sus barras.",
                        "Disparo: disparan los grupos que pueden combatir (también de viaje; no los que tienen las armas "
                                + "bloqueadas: reconocimiento, misión cancelada y retirada; el reconocimiento en misión "
                                + "responde si le disparan ese tick). Primero los misiles (intercepción y defensa propia), luego "
                                + "las armas de más daño esperado; cada montura de cada nave tira su dado.",
                        "Daño: fuego focalizado y disperso sobre naves virtuales; escudo, penetración y blindaje. "
                                + "Quien dispara y quien recibe quedan en combate activo.",
                        "Delación: cada disparo acerca la inteligencia del enemigo sobre quien dispara a su tope.",
                        "Después del combate: regeneración de escudos, servicio de las bahías (reparar o reabastecer "
                                + "a los grupos sin combate activo) y recargas.",
                        "Fin: aniquilación o límite de rondas. El tick se suma al informe de su ronda.")));
        s.add(section("firma", "fa-signal", "La firma como referencia",
                "La firma es el tamaño de la nave y la medida de todo lo demás: lo que cuesta, lo rápida que es, lo "
                        + "fácil que es acertarle y lo fácil que es verla. Escala actual: caza ligero 120, pesado 600, "
                        + "destructor 2400, crucero 4800, nave de apoyo 8000, acorazado 14600, capital 15000.",
                List.of(
                        rule("Valor (coste)", "≈ 1,15 × firma", "Se guarda en cada clase y se ajusta a mano; reparte "
                                + "puntos entre ataque, resistencia y utilidad (pestaña Resumen)."),
                        rule("Velocidad", "100 × √(empuje total / firma)", "El doble de velocidad pide 4 veces el "
                                + "empuje; los propulsores van en unidades de firma."),
                        rule("Puntería", "resolución del arma frente a la firma", "La resolución es la firma del "
                                + "blanco para el que está hecha el arma: contra él, 75 % de base."),
                        rule("Detección", "señal: firma del grupo frente a la que necesita el radar", "El cono va en "
                                + "unidades de firma: es la firma que el radar necesita a distancia 0."),
                        rule("Firma de impacto", "firma física × (naves / referencia)^"
                                + num(CombatFormulas.IMPACT_GROUP_EXPONENT) + " frente a la firma mínima del arma",
                                "Sin marcha, postquemadores ni emisión: lo grande se acierta mejor. Referencia: pequeñas "
                                + CombatFormulas.GROUP_REFERENCE_SMALL + ", medianas " + CombatFormulas.GROUP_REFERENCE_MEDIUM
                                + ", grandes " + CombatFormulas.GROUP_REFERENCE_LARGE + " naves."),
                        rule("Firma física", "firma × modificadores de firma", "El tamaño: no cambia con la marcha "
                                + "ni con los sensores. En tránsito ×" + num(CombatFormulas.TRANSIT_SIGNATURE_MULTIPLIER)
                                + " (también las emisiones)."),
                        rule("Firma del grupo (detección y control de zona)", "firma × naves^"
                                + num(IntelFormulas.GROUP_EXPONENT), "Cada vez que se dobla el número de naves, ×"
                                + num(Math.round(Math.pow(2, IntelFormulas.GROUP_EXPONENT) * 100) / 100.0)
                                + ". No depende del tamaño de las naves: 10 cazas ligeros, "
                                + num(Math.round(120 * IntelFormulas.groupFactor(10))) + ".")),
                null));
        s.add(section("movimiento", "fa-route", "Zonas y movimiento",
                "El campo es un eje continuo partido en 9 zonas; cada grupo tiene su posición exacta. Armas y sensores "
                        + "cuentan la distancia en zonas.",
                List.of(
                        rule("Eje", BattleRules.AXIS_LENGTH + " unidades", "Anchos de zona: "
                                + java.util.Arrays.toString(BattleRules.ZONE_WIDTHS) + " (Tierra de nadie y las "
                                + "retaguardias, más anchas)."),
                        rule("Avance por tick", "velocidad × " + num(BattleRules.TRAVEL_SPEED_FACTOR) + " unidades",
                                "Cada flota empieza en el centro de su retaguardia; los viajes van en línea recta al "
                                        + "centro de la zona de destino."),
                        rule("Marcha", Throttle.THROTTLE_CHOICES + " %", "Velocidad × marcha / 100, agilidad × "
                                + "marcha / " + Throttle.CRUISE_THROTTLE + " y emisión térmica × marcha / "
                                + Throttle.CRUISE_THROTTLE + " (mínimo ×" + num(EmissionFormulas.THROTTLE_THERMAL_FLOOR)
                                + "; crucero = " + Throttle.CRUISE_THROTTLE
                                + " %)."),
                        rule("Postquemadores", "empuje × postquemador, emisión térmica × postquemador",
                                "El jugador los enciende y apaga a mano (botón PQ): en posición dan más evasión y "
                                        + "más calor; en viaje, el "
                                        + "resto del trayecto se recalcula con la velocidad nueva. También los encienden "
                                        + "las órdenes: el avance con postquemadores, la vuelta de una misión cumplida y "
                                        + "la retirada. La marcha no cuenta. Se apagan solos sin combustible."),
                        rule("Combustible", "−" + num(Fuel.BURN_PER_TICK) + " % por tick con postquemadores (0-"
                                        + num(Fuel.FULL) + " %)",
                                "A 0 no se encienden: el grupo viaja a su velocidad normal (si se acaba a mitad de "
                                        + "viaje, sigue a esa velocidad). Lo recargan las bahías de servicio a quien "
                                        + "reparan o reabastecen y, si no tienen nada que hacer, a quien le falte."),
                        rule("Depósito lleno", "empuje total × " + num(Fuel.COST_PER_THRUST)
                                        + " suministros por nave",
                                "Nº de propulsores × empuje / 100: caza ligero 3, acorazado 20. Se paga con el "
                                        + "presupuesto de las bahías que sobre y los suministros del bando."),
                        rule("Maniobras de emergencia", "maniobrabilidad ×"
                                        + num(EmergencyManeuvers.MANEUVERABILITY_FACTOR) + ", −"
                                        + num(EmergencyManeuvers.FUEL_PER_TICK) + " % de combustible por tick",
                                "Las enciende el jugador en grupos con propulsores que las permiten (ligeros y "
                                        + "medios). Se suman al gasto de los postquemadores y se apagan solas sin "
                                        + "combustible."),
                        rule("Zona de un grupo en viaje", "pasa a la siguiente a mitad del tramo",
                                "Los grupos en viaje cuentan en la zona por la que pasan: reciben fuego de paso."),
                        rule("Distancia de disparo", "zonas + 1 por cada Reserva implicada",
                                "Dentro de la misma zona es 0.")),
                null));
        s.add(section("informacion", "fa-eye", "Inteligencia",
                "Cada bando tiene un valor 0-100 por grupo enemigo. Cada tick se calcula por separado un objetivo y una "
                        + "velocidad de escaneo, y la inteligencia se acerca al objetivo: sube a la velocidad de escaneo "
                        + "del mejor observador o "
                        + "baja al ritmo de pérdida. Lo que se sabe decide lo que se ve, si cada arma puede disparar y con "
                        + "qué puntería. Valores provisionales.",
                List.of(
                        rule("Niveles", intelLevels(), "Todos empiezan en 0 (furtivos): no salen en el mapa."),
                        rule("Objetivo", "puntos × calidad − " + num(IntelFormulas.COUNTERWEIGHT),
                                "Puntos = base " + num(IntelFormulas.BASE_TARGET) + " + naves + otros observadores + misión. "
                                        + "Calidad = señal × modo de los sensores (del mejor observador). El "
                                        + "contrapeso deja en 0 las detecciones flojas; el techo de su frecuencia lo limita."),
                        rule("Velocidad de escaneo", pct(IntelFormulas.RADAR_SPEED) + " × (cono / "
                                + num(IntelFormulas.CONE_REFERENCE) + ")^" + num(IntelFormulas.CONE_SPEED_EXPONENT)
                                + " × barrido × señal por tick",
                                "Un cono ancho barre antes; Enfocado, a la mitad. SENSORS la multiplica."),
                        rule("Pérdida", pct(IntelFormulas.DECAY_RATE) + " + " + pct(IntelFormulas.DECAY_LOST_RATE)
                                        + " × parte perdida del exceso por tick (tope " + pct(IntelFormulas.MAX_DECAY_RATE) + ")",
                                "Cuando el objetivo está por debajo (sale del radar o baja su firma). Parte perdida = 1 − "
                                        + "objetivo / inteligencia: fuera del radar se pierde deprisa, pero nunca de golpe. "
                                        + "INFO_LOSS del grupo la multiplica."),
                        rule("Modo de los sensores", sensorModes(),
                                "Lo elige el jugador en cada grupo. En Pasivo el radar se apaga: no emite, y solo oye el "
                                        + "sensor pasivo."),
                        rule("Canales", "radar, pasivo electrónico y pasivo térmico",
                                "Cada canal da su objetivo con su techo; manda el más alto (su velocidad), y los otros "
                                        + "suman como observadores de apoyo sin pasar ese techo."),
                        rule("Naves del mejor observador", "+" + num(IntelFormulas.SHIPS_BONUS_FACTOR) + " × ln(n), sin techo",
                                "1 nave +0, 5 naves +" + num(IntelFormulas.shipsBonus(5)) + ", 10 naves +"
                                        + num(IntelFormulas.shipsBonus(10)) + ", 40 naves +"
                                        + num(IntelFormulas.shipsBonus(40)) + ". Cada vez crece más despacio; "
                                        + "se multiplica por la calidad."),
                        rule("Otros observadores", "+" + num(IntelFormulas.SUPPORT_BONUS) + " × su calidad, la mitad, ...",
                                "Lo que observan lo mismo suma poco."),
                        rule("Bulto de la zona", "la zona entera como una mancha, techo " + num(IntelFormulas.ZONE_CEILING)
                                        + " (" + IntelLevel.of(IntelFormulas.ZONE_CEILING).label() + ")",
                                "Radar y térmico con la suma de firmas y de térmicas de los grupos del bando observado en la "
                                        + "zona del blanco: estar juntos delata que hay algo, no cuántos ni de qué tamaño. "
                                        + "Las naves del observador no cuentan."),
                        rule("Enmascaramiento", "lo que pasa de " + num(IntelFormulas.MASK_FLOOR) + " × √claridad",
                                "Claridad = (su firma / la del mayor de la zona) × frecuencia del observador × "
                                        + num(IntelFormulas.MASK_RESOLUTION) + ", como mucho 1 (en el térmico, con la "
                                        + "térmica). El grande esconde al pequeño; la frecuencia alta lo rompe. El "
                                        + "electrónico no se enmascara. Objetivo final: el mayor entre el bulto y el suyo."),
                        rule("Misión (INTEL_TARGET)", "+ puntos", "El reconocimiento en destino suma puntos al objetivo."),
                        rule("Disparar delata (pulso)", "emisión del arma × disparos^"
                                        + num(IntelFormulas.GROUP_EXPONENT) + ", salto " + pct(IntelFormulas.PULSE_JUMP)
                                        + " del camino",
                                "Cada andanada emite por su canal (térmica o electrónica; REVEAL la "
                                        + "multiplica). El pasivo enemigo la oye como cualquier emisión (distancia, "
                                        + "sensibilidad, techo del canal) y su inteligencia salta hacia ese objetivo; si ya "
                                        + "sabía más o nadie lo oye, nada. Después se pierde poco a poco."),
                        rule("Último contacto", ContactMemory.GHOST_TURNS + " ticks",
                                "Un grupo que vuelve a ser furtivo deja su último contacto en el mapa. Si reaparece "
                                        + "antes, el último contacto se queda y el grupo sale con otro indicativo y "
                                        + "sin memoria (el observador no sabe que es el mismo)."),
                        rule("Herencia de información", "naves, casco y escudo caducan a los "
                                        + ContactMemory.STALE_TURNS + " ticks",
                                "Se mantienen el tamaño (desde Posicionando) y la clase (desde Escaneando). El número "
                                        + "de naves (desde Analizando) y el casco y el escudo (desde Evaluando) quedan "
                                        + "como último dato con su antigüedad hasta caducar. El enfriamiento de armas "
                                        + "se pierde.")),
                null));
        s.add(section("sensores", "fa-satellite-dish", "Sensores",
                "Dos canales en el mismo equipo. El radar (Activo) ve la firma: tiene cono (la firma que necesita), "
                        + "frecuencia (techo de detalle y alcance), emisión electrónica (lo que delata) y potencia "
                        + "(alcance). El sensor pasivo oye las emisiones electrónica (radares) y térmica (motores) del "
                        + "enemigo con su sensibilidad. El jugador elige el barrido: Amplio (rápido, solo lo grande) o "
                        + "Enfocado (cono ×" + num(SensorSweep.FOCUSED.coneFactor()) + ", velocidad ×"
                        + num(SensorSweep.FOCUSED.speedFactor()) + "). La señal sube con lo que el blanco se deja ver y "
                        + "baja con la distancia.",
                List.of(
                        rule("Firma necesaria", "cono × barrido ÷ p × 2^(distancia / d)",
                                "d = " + num(IntelFormulas.RADAR_DOUBLING_DISTANCE) + " × ("
                                        + num(IntelFormulas.FREQUENCY_REFERENCE) + " / frecuencia)^0,5 unidades "
                                        + "(frecuencia 3: " + num(Math.round(IntelFormulas.doublingDistance(3, 1))) + "; 6: "
                                        + num(Math.round(IntelFormulas.doublingDistance(6, 1))) + "). SENSOR_RANGE alarga d. "
                                        + "Misma zona 0, frente a frente 800, línea a línea 1400, retaguardias 2100."),
                        rule("Eficiencia (techo del radar)", num(IntelFormulas.CEILING_BASE) + " + " + num(IntelFormulas.CEILING_PER_FREQUENCY)
                                        + " × frecuencia (tope " + num(IntelFormulas.CEILING_MAX) + ")",
                                "Hasta qué inteligencia lleva el radar: frecuencia 3 → "
                                        + IntelLevel.of(IntelFormulas.ceiling(3)).label() + ", 5 → "
                                        + IntelLevel.of(IntelFormulas.ceiling(5)).label() + ", 6 → "
                                        + IntelLevel.of(IntelFormulas.ceiling(6)).label() + "."),
                        rule("Señal", "(firma de detección / firma necesaria)^" + num(IntelFormulas.SIGNAL_EXPONENT)
                                        + ", tope ×" + num(IntelFormulas.SIGNAL_MAX),
                                "Multiplicador positivo o negativo: el doble de firma ×1,41, la mitad ×0,71. La firma de "
                                        + "radar es la física × el factor del número de naves. Bajarla no resta: baja el "
                                        + "objetivo y la inteligencia cae hacia él. Lo mismo para el pasivo con la emisión."),
                        rule("Emisión térmica", num(EmissionFormulas.THERMAL_BASE) + " × (empuje / "
                                        + num(EmissionFormulas.THRUST_REFERENCE) + ")^"
                                        + num(EmissionFormulas.THERMAL_THRUST_EXPONENT) + " por nave",
                                "× marcha o postquemadores × THERMAL_EMISSION × factor del número de naves. Más empuje "
                                        + "básico, más calor: muchos cazas no emiten como un acorazado."),
                        rule("Emisión electrónica", "la del radar × p × ELECTRONIC_EMISSION × factor de naves",
                                "Solo en Activo: en Pasivo, 0."),
                        rule("Pasivo: emisión necesaria", "sensibilidad × 2^(distancia / d)",
                                "Electrónica d = " + num(IntelFormulas.ELECTRONIC_DOUBLING_DISTANCE) + ", techo "
                                        + num(IntelFormulas.ELECTRONIC_CEILING) + " ("
                                        + IntelLevel.of(IntelFormulas.ELECTRONIC_CEILING).label() + "); térmica d = "
                                        + num(IntelFormulas.THERMAL_DOUBLING_DISTANCE) + ", techo "
                                        + num(IntelFormulas.THERMAL_CEILING) + " ("
                                        + IntelLevel.of(IntelFormulas.THERMAL_CEILING).label() + "). Velocidad fija "
                                        + pct(IntelFormulas.PASSIVE_SPEED) + " por tick × señal: escuchar no es barrer."),
                        rule("Potencia", "p = potencia / " + num(IntelFormulas.POWER_REFERENCE) + " × ajuste ("
                                        + sensorPowers() + ")",
                                "Firma necesaria ÷ p (la señal sube × √p, con su tope, así que contra "
                                        + "un blanco que ya se ve bien no añade nada); emisión electrónica × p. La potencia solo actúa con los "
                                        + "sensores en Activo; en Pasivo la potencia no actúa (p = 1).")),
                null));
        s.add(section("fijacion", "fa-crosshairs", "Rastreo y fijación (computadora de tiro)",
                "Cada grupo tiene una computadora de tiro con un pool de pistas: cada pista sigue un blanco distinto y "
                        + "su barra sube cada tick. Las armas no rastrean: cada una dispara a una pista cuya barra llega "
                        + "a su umbral. Los misiles y torpedos, además, fijan su blanco antes de cada lanzamiento.",
                List.of(
                        rule("Tipos de pista", TrackingChannel.labels(List.of(TrackingChannel.POOL)),
                                "Los tipos que tiene cada grupo (sin límite de número) los da su computadora de tiro. "
                                        + "Cada blanco lo sigue una sola pista. Solo se rastrea desde "
                                        + IntelLevel.of(TrackingFormulas.TRACK_MIN_INTEL).display()
                                        + " y si alguna arma del grupo puede seguir al blanco."),
                        rule("Objetivo", "solo el blanco objetivo de la misión",
                                "Se elige antes que las demás: si otra pista ya lo seguía, se cambian los papeles con "
                                        + "su barra. Sin objetivo de misión, queda libre. Es una pista más: las armas "
                                        + "disparan a la pista lista de más daño esperado."),
                        rule("Valor de un blanco", "suma del daño esperado de las armas que le alcanzan",
                                "El tamaño preferido de cada arma pesa ×"
                                        + num(CombatFormulas.PREFERRED_TARGET_WEIGHT) + "."),
                        rule("Prioritaria", "la que elige el jugador o la que más vale",
                                "Sin elección del jugador, cambia si otro vale ×"
                                        + num(TrackingFormulas.CHANNEL_SWITCH_MARGIN) + " más."),
                        rule("Principal", "estable",
                                "Solo la releva la prioritaria: cuando su barra la alcanza y su blanco vale ×"
                                        + num(TrackingFormulas.PRINCIPAL_SWITCH_MARGIN) + " más (la del jugador, "
                                        + "sin margen). Se cambian los papeles sin perder ninguna barra."),
                        rule("Oportunidad", "valor × subida / (1 + distancia)",
                                "Lo que se puede aprovechar ahora; cambia si otro es ×"
                                        + num(TrackingFormulas.CHANNEL_SWITCH_MARGIN) + " mejor. Su barra sube con"
                                        + " la bonificación de oportunidad de la computadora (por defecto ×"
                                        + num(TrackingFormulas.DEFAULT_OPPORTUNITY_BONUS) + ")."),
                        rule("Subida por tick", "adquisición × " + num(TrackingFormulas.TRACK_RATE_SCALE)
                                        + " × facilidad de fijación (TRACKABILITY) × F_inteligencia",
                                "F_inteligencia lineal: ×" + num(CombatFormulas.MIN_INTEL_LOCK) + " con 0 a ×"
                                        + num(CombatFormulas.MAX_INTEL_LOCK) + " con Completado."),
                        rule("Pérdida", "conserva la retención de la computadora por tick (por defecto "
                                        + pct(TrackingFormulas.DEFAULT_RETENTION) + ")",
                                "Si ya no se puede rastrear (inteligencia o alcance). Por debajo de "
                                        + pct(TrackingFormulas.TRACK_DROP_BELOW) + " se suelta. Disparar no la gasta."),
                        rule("Umbral de pista del arma", "0-1",
                                "Dispara a la pista lista de más daño esperado. Ligeras bajo, pesadas alto."),
                        rule("Fijación propia (misiles y torpedos)", "sube pista / ticks de fijación por tick",
                                "Con la pista completa tarda sus ticks; con media pista, el doble. Se gasta al "
                                        + "disparar. Cambia de blanco solo si otro vale ×"
                                        + num(TrackingFormulas.WEAPON_SWITCH_MARGIN) + " más. Corre a la vez que "
                                        + "la cadencia: manda la más lenta.")),
                null));
        s.add(section("punteria", "fa-bullseye", "Puntería",
                "Probabilidad de impacto de cada disparo = F_tamaño × F_firma × F_info × F_esquive × precisión, con tope "
                        + "y sin suelo. Cada montura de cada nave tira su dado.",
                List.of(
                        rule("F_tamaño", "1 / (1 + ⅓ × (resolución / tamaño)²)",
                                "Tamaño = firma de serie de la clase, por nave. 75 % con tamaño = resolución; 43 % con la "
                                        + "mitad; con naves más grandes, hasta 100 %: solo resta."),
                        rule("F_firma", "(firma del grupo / firma mínima del arma)^"
                                        + num(CombatFormulas.SIGNATURE_BONUS_EXPONENT),
                                "Entre ×" + num(CombatFormulas.SIGNATURE_BONUS_MIN) + " y ×"
                                        + num(CombatFormulas.SIGNATURE_BONUS_MAX) + ". La firma del grupo es la de "
                                        + "impacto: la física (sin marcha ni emisión) × el factor de naves del impacto."),
                        rule("F_inteligencia", "×" + num(CombatFormulas.MIN_INTEL_ACCURACY) + " en Posicionando → ×"
                                        + num(CombatFormulas.MAX_INTEL_ACCURACY) + " en Completado, en línea recta",
                                "Cada arma decide desde qué inteligencia dispara (inteligencia mínima)."),
                        rule("Evasión del blanco (E)", "velocidad actual / 100 × maniobrabilidad",
                                "La velocidad a la que va: la de su marcha (50, 75 o 100 % de la de la clase) o la de "
                                        + "los postquemadores, con los modificadores de velocidad y evasión."),
                        rule("F_esquive", "1 / (1 + (E·(d+1) / V)²) × 1 / (1 + (E / ((d+1)·T))²)",
                                "d = distancia en unidades / " + num(CombatFormulas.DISTANCE_STEP_UNITS)
                                        + ". V velocidad del proyectil (de lejos el blanco se aparta mientras vuela) y T "
                                        + "seguimiento (de cerca cruza el visor)."),
                        rule("Distancia ideal", "(√(V / T) - 1) × " + num(CombatFormulas.DISTANCE_STEP_UNITS) + " u",
                                "Donde el arma esquiva menos, sea cual sea el blanco; V × T dice lo ágil que puede ser."),
                        rule("Alcance", "unidades del mapa", "Distancia entre las posiciones de los dos grupos; el arma "
                                + "llega hasta su alcance máximo."),
                        rule("Tope", pct(CombatFormulas.MAX_HIT_CHANCE), "Nunca se acierta seguro.")),
                null));
        s.add(section("dano", "fa-burst", "Daño, escudo y blindaje",
                "Cada grupo atacado se convierte en naves virtuales con la vida media del grupo; cada impacto cae en "
                        + "una de ellas con el daño del arma, sin dado.",
                List.of(
                        rule("Fuego focalizado", pct(CombatFormulas.FOCUS_FRACTION) + " de las naves",
                                "Redondeando hacia abajo: sus impactos van en paquete contra una nave; lo que sobra "
                                        + "al destruirla se pierde. El resto, cada impacto a una nave al azar."),
                        rule("Escudo", pct(CombatFormulas.SHIELD_AFFECTED_SHARE) + " del impacto × penetración / dureza",
                                "Esa parte va al escudo, reducida por su dureza (tope 100 %; la dureza baja con el escudo "
                                        + "que le queda). Si el escudo no la cubre entera, lo que falta pasa al casco."),
                        rule("Paso al casco", pct(CombatFormulas.SHIELD_BLEED_SHARE) + " del impacto",
                                "Siempre, aunque quede escudo; en el casco actúa el blindaje."),
                        rule("Blindaje", pct(1 - CombatFormulas.ARMOR_AFFECTED_SHARE) + " + "
                                        + pct(CombatFormulas.ARMOR_AFFECTED_SHARE) + " × penetración / blindaje",
                                "Sobre lo que llega al casco: esa parte siempre entra; el blindaje solo reduce el resto.")),
                null));
        s.add(section("misiles", "fa-rocket", "Misiles",
                "Misiles y torpedos no usan la puntería: si pasan las defensas, impactan. Se resuelven antes que las demás "
                        + "armas.",
                List.of(
                        rule("Antiaéreo: misiles que atiende", "disparos por tick de su cadencia × monturas × naves",
                                "Lo intentan los antiaéreos del bando del blanco cuyo alcance llega al blanco, del más "
                                        + "avanzado al más retrasado. Cadencia 0,5: 2 misiles por montura. Cada misil "
                                        + "atendido gasta 1 munición y ocupa ese disparo de la montura, que no dispara."),
                        rule("Antiaéreo: intentos por misil", "1 + ⌊distancia / velocidad del misil⌋",
                                "El misil se resuelve en el tick en que se lanza; su vuelo se simula: un intento al "
                                        + "lanzarse y otro por cada tick entero de vuelo (velocidad en unidades por tick, "
                                        + "como las naves): más lejos o más lento, más intentos."),
                        rule("Antiaéreo: derribo", "1 − (1 − " + pct(CombatFormulas.INTERCEPT_ATTEMPT_CHANCE) + ")^intentos",
                                pct(CombatFormulas.interceptChance(CombatFormulas.INTERCEPT_ATTEMPT_CHANCE, 1)) + " con 1 intento, "
                                        + pct(CombatFormulas.interceptChance(CombatFormulas.INTERCEPT_ATTEMPT_CHANCE, 2)) + " con 2, "
                                        + pct(CombatFormulas.interceptChance(CombatFormulas.INTERCEPT_ATTEMPT_CHANCE, 3))
                                        + " con 3."),
                        rule("Bengalas", "Weapon.selfDefense × distancia × velocidad",
                                "Después del antiaéreo, solo contra misiles lanzados a su propio grupo; cada misil gasta 1 "
                                        + "bengala de una nave. Distancia: " + pct(CombatFormulas.MISSILE_DEFENSE_CLOSE_FACTOR)
                                        + " a quemarropa → 100 % a " + num(CombatFormulas.MISSILE_DEFENSE_FULL_DISTANCE)
                                        + " u. Velocidad: " + num(CombatFormulas.MISSILE_REFERENCE_SPEED) + " / velocidad, tope ×"
                                        + num(CombatFormulas.MISSILE_SPEED_MAX_FACTOR) + "."),
                        rule("Impacto", pct(CombatFormulas.MISSILE_HIT_CHANCE), "El que pasa, impacta.")),
                null));
        s.add(section("municion", "fa-box-open", "Munición y suministros",
                "Cada arma tiene cargador, cadencia, recarga y reserva por nave. El daño sostenido de la herramienta "
                        + "usa el ciclo completo.",
                List.of(
                        rule("Cadencia", "ticks entre disparos", "Menor que 1: varios disparos por tick, redondeando "
                                + "hacia abajo (0,5 = 2; 0,4 = 2). Mayor que 1, se redondea hacia arriba."),
                        rule("Ciclo", "cargador / (vaciarlo + recarga + 1)", "Al vaciarse el cargador se llena desde la "
                                + "reserva y el arma pasa su recarga sin disparar."),
                        rule("Gasto", "1 por nave y disparo", "La recarga sale de la reserva de la nave; sin cargador ni "
                                + "reserva no dispara ni intercepta. Los misiles además gastan su fijación."),
                        rule("Combate activo", ActiveCombat.ACTIVE_COMBAT_TICKS + " ticks",
                                "Desde que el grupo disparó o le dispararon por última vez: mientras dura no recibe "
                                        + "munición ni reparaciones.")),
                null));
        s.add(section("reparacion", "fa-screwdriver-wrench", "Servicio: reparación y reabastecimiento",
                "Las bahías de servicio (nave de apoyo y capital) atienden, tras la regeneración de escudos, a los "
                        + "grupos propios sin combate activo a su alcance (él incluido). Cada tick, un grupo con bahías "
                        + "repara o reabastece, no las dos cosas: su táctica decide qué hace primero.",
                List.of(
                        rule("Reparación", "bahías × naves × reparación del arma", "Casco al de menor porcentaje y lo "
                                + "que sobra al siguiente; el escudo igual. No revive naves."),
                        rule("Reabastecimiento", "bahías × naves × suministros de la bahía",
                                "Primero a los grupos con la misión Reabastecimiento y luego al de menos munición. El "
                                        + "coste de cada munición se descuenta de ese presupuesto y de los suministros "
                                        + "del bando; se llena primero el arma más cara y lo que sobra pasa a la siguiente. "
                                        + "Las bahías no gastan munición."),
                        rule("Gasto", "sin munición: cada bahía espera su cadencia", "Lo que limita el servicio son los suministros del bando y el presupuesto de cada bahía.")),
                null));
        s.add(section("ordenes", "fa-flag", "Órdenes y tácticas",
                "Movimientos, misiones, grupos y tácticas. Las órdenes van con el grupo entero: para mandar solo "
                        + "una parte, antes se divide el grupo.",
                List.of(
                        rule("Movimientos", "Mantener posición · Avanzar · Repliegue · Retirada",
                                "El repliegue va a la retaguardia que se elija a velocidad normal; la retirada cancela "
                                        + "la misión y vuelve con postquemadores, en tránsito. Ninguno se cancela."),
                        rule("Misiones", "Patrullar · Reabastecimiento · Reconocimiento · Bombardeo", "Patrullar: el grupo se "
                                + "queda donde está, en misión y combatiendo; se cancela con la Retirada. "
                                + "Reconocimiento y Bombardeo: ver sus secciones. Al terminar una misión, cumplida o "
                                + "fracasada, los controles quedan libres (la retirada por fracaso no los da: va sola)."),
                        rule("Misión cancelada", "vuelve a su origen al " + MissionLifecycle.CANCELLED_THROTTLE
                                + " % de marcha", "Estado común a todas las misiones: todo bloqueado (solo las "
                                + "bengalas); si le disparan, fracasa y se retira. Al llegar empieza el enfriamiento. El bombardeo cancelado no: "
                                + "vuelve con los controles libres y sin enfriamiento."),
                        rule("Retirada", "zona anterior a su origen, con postquemadores y maniobras de emergencia",
                                "En tránsito y con las armas bloqueadas (solo las bengalas); lo mismo al fracasar una "
                                        + "misión."),
                        rule("Tácticas", "Combate estándar", "Bonificaciones constantes del grupo; al cambiarla tarda "
                                + "sus ticks de activación."),
                        rule("Enfriamiento", "empieza al terminar la orden", "Tras una retirada de emergencia, +"
                                + Retreat.WITHDRAW_ORDER_PENALTY_TURNS + " tick a las demás órdenes."),
                        rule("Dividir", "de 1 nave a todas menos una", "Al momento, en posición y sin orden en curso: "
                                + "las naves elegidas pasan a un grupo nuevo en la misma zona, con la táctica, la "
                                + "munición, el combustible y los enfriamientos del original, y reciben sus propias "
                                + "órdenes en la misma UT (SplitRules)."),
                        rule("Reforzar", "a otro grupo de su clase y zona", "El otro debe estar en posición y sin "
                                + "más orden que mantener posición; se suman naves, casco y escudo."),
                        rule("Grupos", "hasta " + BattleRules.MAX_GROUPS_PER_SIDE + " por bando", "Dividir no se "
                                + "puede con el tope alcanzado.")),
                null));
        s.add(section("reconocimiento", "fa-binoculars", "Misión: Reconocimiento (caza ligero)",
                "Va sin dejarse ver a una zona, escucha allí y vuelve. Reglas en Reconnaissance; las armas, en "
                        + "FireControl.",
                List.of(
                        rule("Requisitos", "exposición por debajo de " + Reconnaissance.EXPOSED_LEVEL.display()
                                + " · combustible ≥ " + num(Reconnaissance.MIN_FUEL) + " %", "Además, en espera de "
                                + "órdenes: en posición, sin misión, sin recibir "
                                + "refuerzos y sin el enfriamiento."),
                        rule("Zona objetivo", "la suya o delante, hasta el primer contacto", "Contactos con al menos "
                                + Reconnaissance.CONTACT_LEVEL.display() + ", recordados y fantasmas; sin contactos "
                                + "delante, hasta el final del campo."),
                        rule("Duración", Reconnaissance.STATION_TICKS + " ticks en destino", "Enfriamiento "
                                + Reconnaissance.COOLDOWN_TICKS + " ticks desde que termina la misión, acabe como acabe."),
                        rule("Controles", "marcha " + Reconnaissance.MISSION_THROTTLE + " % · sensores "
                                + Reconnaissance.TRAVEL_SENSOR_MODE.getLabel() + " a potencia "
                                + Reconnaissance.SENSOR_POWER.getLabel() + " · armas bloqueadas", "En destino, el modo que "
                                + "eligió al dar la orden: " + Reconnaissance.DEFAULT_STATION_MODE.getShortLabel()
                                + " (por defecto: solo escucha) o Activo (radar a esa potencia y "
                                + Reconnaissance.ACTIVE_STATION_SWEEP.getLabel() + ": ve más, pero emite). "
                                + "Postquemadores y maniobras apagados; el jugador no los cambia."),
                        rule("Cancelación", "el enemigo llega a " + Reconnaissance.CANCEL_LEVEL.display(),
                                "En la ida o en destino: misión cancelada, vuelve a su origen."),
                        rule("Fracaso", "le disparan (también misiles) en misión o cancelada", "En misión responde "
                                + "ese tick; después, retirada."),
                        rule("Misión cumplida", "empieza la vuelta a la marcha de la misión, en pasivo", "Los "
                                + "controles quedan libres. Si le disparan, enciende postquemadores y maniobras de "
                                + "emergencia, sin retirarse.")),
                null));
        s.add(bombingSection());
        s.add(section("objetivo", "fa-flag", "Objetivo de la batalla",
                "Las reglas son del tipo de partida (ObjectiveSettings en fe_game_type): la partida las copia al "
                        + "crearse y cada batalla al empezar. Los valores de abajo son los de la Partida normal.",
                List.of(
                        rule("Tipo de partida", "Partida normal: con objetivo", "Un tipo sin objetivo solo se gana "
                                + "destruyendo la flota (o al límite de rondas)."),
                        rule("Zona", "Tierra de nadie (zona " + ObjectiveRules.OBJECTIVE_ZONE + ")",
                                "La zona central del eje."),
                        rule("Firma en la zona", "firma de serie de los grupos parados", "Firma de la clase × factor "
                                + "del número de naves, sin modificadores, marcha ni emisión. Solo cuentan los grupos "
                                + "quietos en la zona: los que van de paso, no (ZoneControl)."),
                        rule("Tomar el control", ObjectiveRules.CAPTURE_TICKS + " ticks seguidos por delante",
                                "Quien tiene más firma en la zona sin controlarla cuenta los ticks; si lo alcanzan, lo "
                                        + "superan o se va, vuelve a empezar. Al llegar la toma y el rival la pierde. "
                                        + "El control sigue aunque la zona se vacíe (Capture)."),
                        rule("Moral", num(ObjectiveRules.START_MORALE) + " al empezar", "Al cerrar cada ronda, el "
                                + "bando sin el control pierde " + num(ObjectiveRules.MORALE_LOSS_PER_ROUND)
                                + " de moral si el rival lo tiene (MoraleDrain). A 0 pierde la batalla."),
                        rule("Moral de clase y grupo", "sin uso todavía", "Cada clase tiene su moral (100 por "
                                + "defecto) y cada grupo empieza con la de su clase, pero aún no cambia ni decide "
                                + "nada.")),
                null));
        s.add(section("fin", "fa-flag-checkered", "Fin de la batalla", null,
                List.of(
                        rule("Derrota", "sin naves", null),
                        rule("Derrota por moral", "moral del bando a 0", "La baja el objetivo en poder del rival. Si "
                                + "los dos bandos caen a la vez, empate."),
                        rule("Límite de rondas", String.valueOf(BattleRules.MAX_ROUNDS),
                                "Gana quien tenga al menos " + num(BattleRules.TURN_LIMIT_HULL_RATIO)
                                        + " veces el casco total del otro; si no, empate.")),
                null));
        return s;
    }

    /** Sección de la misión de bombardeo (Bombing), con sus constantes en vivo. */
    private static AdminView.Section bombingSection() {
        return section("bombardeo", "fa-bomb", "Misión: Bombardeo (caza pesado)",
                "Espera al torpedo, va sin dejarse ver hasta la zona anterior a la de un grupo enemigo, lo ataca y "
                        + "vuelve. Reglas en Bombing; las armas, en FireControl; la pista Objetivo, en TrackingPhase.",
                List.of(
                        rule("Requisitos", "exposición por debajo de " + Bombing.EXPOSED_LEVEL.display()
                                + " · combustible ≥ " + num(Bombing.MIN_FUEL) + " %", "Además, en espera de órdenes, "
                                + "sin el enfriamiento."),
                        rule("Objetivo", "grupo enemigo vivo con " + Bombing.TARGET_MIN_LEVEL.display() + " o más",
                                "Se guarda en BattleStack.missionTargetId y lo sigue la pista Objetivo."),
                        rule("Salida", "torpedo (" + Bombing.STRIKE_WEAPON_CODE + ") recargado y con munición",
                                "Mientras no lo está, la orden pasa al tick siguiente; sin munición se anula. Sale en el "
                                        + "mismo tick en que está listo."),
                        rule("Destino", "zona anterior a la del objetivo", "Fijada al salir. Si el objetivo está en "
                                + "su zona o detrás, ataca desde la suya."),
                        rule("Ida", "marcha " + Bombing.MISSION_THROTTLE + " % · sensores "
                                + Bombing.SENSOR_MODE.getLabel() + " a potencia " + Bombing.SENSOR_POWER.getLabel()
                                + " · armas bloqueadas", "En tránsito; solo las bengalas. La computadora sigue las "
                                + "pistas y fija el torpedo para atacar al llegar."),
                        rule("Detectada", "el enemigo llega a " + Bombing.DETECTED_LEVEL.display()
                                + " o le disparan", "Marcha " + Bombing.DETECTED_THROTTLE + " %, combate, puede "
                                + "encender postquemadores y maniobras; solo el torpedo sigue bloqueado. No cancela."),
                        rule("Ataque", Bombing.STRIKE_TICKS + " tick en destino", "Armas libres; las armas prefieren "
                                + "el objetivo si su pista está lista. Cumplida si lanza el torpedo al objetivo, "
                                + "aunque lo intercepten; si no, vuelve igual sin cumplirla."),
                        rule("Vuelta", "marcha " + Bombing.RETURN_THROTTLE + " % con postquemadores y maniobras",
                                "Combatiendo y con los controles libres."),
                        rule("Cancelar", "con la Retirada, en la ida", "Sin castigo: vuelve a su origen combatiendo, "
                                + "con los controles libres y sin enfriamiento."),
                        rule("Enfriamiento", Bombing.COOLDOWN_TICKS + " ticks desde que termina", null)),
                null);
    }

    private static AdminView.Section section(String id, String icon, String title, String text,
                                             List<AdminView.Rule> rules, List<String> steps) {
        return new AdminView.Section(id, icon, title, text, rules, steps == null ? List.of() : steps);
    }

    private static AdminView.Rule rule(String name, String value, String note) {
        return new AdminView.Rule(name, value, note);
    }

    /** "Baja ×0,5 · Normal ×1 · Alta ×1,25": la tabla de SensorPower. */
    private static String sensorPowers() {
        List<String> parts = new ArrayList<>();
        for (SensorPower p : SensorPower.values()) {
            parts.add(p.getLabel() + " ×" + num(p.factor()));
        }
        return String.join(" · ", parts);
    }

    /** "Activos: calidad ×1, emisión ×1, con potencia · Pasivos: ...": la tabla de SensorMode. */
    private static String sensorModes() {
        List<String> parts = new ArrayList<>();
        for (SensorMode m : SensorMode.values()) {
            parts.add(m.getLabel() + ": calidad ×" + num(m.quality()) + ", emisión ×"
                    + num(m.emission()) + (m.powered() ? ", con potencia" : ", sin potencia"));
        }
        return String.join(" · ", parts);
    }

    /** "Contacto 20 · Posicionando 40 · ...": los niveles con su umbral. */
    private static String intelLevels() {
        List<String> parts = new ArrayList<>();
        for (IntelLevel l : IntelLevel.values()) {
            if (l != IntelLevel.STEALTH) {
                parts.add(l.label() + " " + num(l.threshold()));
            }
        }
        return String.join(" · ", parts);
    }

    // ---------- Ayudas ----------

    private List<ShipClass> sortedClasses() {
        return classes.findAll().stream().sorted(Comparator.comparing(ShipClass::getId)).toList();
    }

    private List<Weapon> sortedWeapons() {
        return weapons.findAll().stream().sorted(Comparator.comparing(Weapon::getId)).toList();
    }

    /** Agilidad base de la clase: velocidad / 100 × maniobrabilidad (sin modificadores). */
    /** Evasión de referencia de una clase: a su marcha de crucero, sin postquemadores. */
    private static double agility(ShipClass c) {
        return CombatFormulas.evasion(c.getSpeed() * Throttle.CRUISE_THROTTLE / 100.0, c.getManeuverability());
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
