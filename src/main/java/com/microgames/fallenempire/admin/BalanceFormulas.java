package com.microgames.fallenempire.admin;

import static com.microgames.fallenempire.battle.core.doc.DocText.num;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.mechanics.ammo.Ammo;
import com.microgames.fallenempire.battle.mechanics.missiles.Countermeasures;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Fórmulas del equilibrio a igual valor (pestaña Resumen y matriz): grupo de referencia, impacto de un grupo,
 * ticks para destruir a igual valor, ofensiva, defensa y eje de firmas. Estáticas y sin base de datos.
 */
final class BalanceFormulas {

    private BalanceFormulas() {
    }

    // Paso con el que se busca la mejor distancia de un arma dentro de su alcance
    static final int BEST_DISTANCE_STEP = 50;

    /** Clase de referencia: las tasas de puntos a daño y a vida salen de ella, que queda al 100 %. */
    public static final String VALUE_REFERENCE = "CRUISER";
    /** Eje de la escala de firmas (logarítmico): de esta firma a la siguiente. */
    private static final double SIGNATURE_AXIS_MIN = 100;
    private static final double SIGNATURE_AXIS_MAX = 20000;

    /** Valor de cada grupo en el equilibrio (≈ dos acorazados). */
    public static final double BALANCE_BUDGET = 30_000;
    /** Tope de los ticks que se cuentan (un grupo que no le hace daño a otro). */
    static final double MAX_BALANCE_TICKS = 100_000;

    /** Naves de la clase que caben en un grupo de BALANCE_BUDGET puntos (no entero). */
    static double groupShips(ShipClass c) {
        return c.getValue() > 0 ? BALANCE_BUDGET / c.getValue() : 0;
    }

    /** Armas que disparan de cada clase (sin las bahías de servicio). */
    static Map<Long, List<ShipClassWeapon>> armedLoadouts(List<ShipClassWeapon> mounted) {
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
    static double equalValueOffense(ShipClass c, List<ShipClass> classes, Map<Long, List<ShipClassWeapon>> armed,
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
    static double equalValueDefense(ShipClass c, List<ShipClass> classes, Map<Long, List<ShipClassWeapon>> armed,
                                            Map<Long, Double> flares) {
        return countersOf(c, classes, armed).stream()
                .mapToDouble(a -> equalValueTicks(a, armed.get(a.getId()), c, flares.getOrDefault(c.getId(), 0.0))).average().orElse(MAX_BALANCE_TICKS);
    }

    /** Acierto medio que recibe de las armas de cañón hechas para su tamaño (grupo de igual valor). */
    static double equalValueHitReceived(ShipClass c, List<ShipClass> classes,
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
    static final double REFERENCE_INTEL_ACCURACY = 1.0;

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

    static int percentOf(double actual, double target) {
        return target <= 0 ? 0 : (int) Math.round(100 * actual / target);
    }

    /** Intensidad del mapa de calor de un tiempo de destrucción: 1 turno = 100, 1000 turnos o nunca = 0 (logarítmica). */
    static int killHeat(int ticks) {
        if (ticks <= 0) {
            return 0;
        }
        return (int) Math.round(100 * CombatFormulas.clamp(1 - Math.log(ticks) / Math.log(1000), 0, 1));
    }

    /** Agilidad base de la clase: velocidad / 100 × maniobrabilidad (sin modificadores). */
    /** Evasión de referencia de una clase: a su marcha de crucero, sin postquemadores. */
    static double agility(ShipClass c) {
        return CombatFormulas.evasion(c.getSpeed() * Throttle.CRUISE_THROTTLE / 100.0, c.getManeuverability());
    }

    /** Impactos seguidos contra una nave con el escudo lleno hasta que su casco llega a 0 (como mucho 9999). */
    static int hitsToKill(double damage, double pen, double armorFactor, ShipClass c) {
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
}
