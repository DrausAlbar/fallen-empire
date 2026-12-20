package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.battle.combat.Ammo;
import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Simulador de la herramienta: una montura de un arma dispara a una nave de una clase, con la distancia, la firma de la
 * nave y las naves de su grupo que se elijan. Da el resultado probable con las mismas fórmulas que el motor
 * (CombatFormulas, Ammo): probabilidad de impacto y sus factores, daño de un impacto, impactos para destruirla, lo que
 * se tarda de media y la probabilidad de destruirla en una ronda. Puro, sin repositorios.
 * <p>
 * Supuestos: el blanco va a su marcha de crucero, sin postquemadores ni modificadores; el arma tiene la pista lista
 * (sin tiempo de rastreo ni de fijación) y nunca se queda sin reserva; los misiles solo tienen en contra las bengalas
 * del blanco (sin antiaéreos de escolta).
 */
public final class WeaponSimulator {

    /** Paso (unidades) de la curva de acierto por distancia. */
    public static final int CURVE_STEP = 50;
    /** Ticks de la ventana de "destruirla en una ronda". */
    public static final int ROUND_TICKS = BattleRules.TICKS_PER_ROUND;
    /** Tope de impactos que se cuentan para destruir una nave (un arma que no le hace daño). */
    public static final int MAX_HITS = 9999;

    private WeaponSimulator() {
    }

    /**
     * Lo que se elige: el arma, la nave blanco, su firma por nave, las naves de su grupo (para la firma del grupo), la
     * distancia en unidades, el factor de inteligencia de la puntería y la probabilidad base de sus bengalas.
     */
    public record Input(Weapon weapon, ShipClass target, double signature, int groupShips, int distance,
                        double intelFactor, double flares) {
    }

    /** Un punto de la curva de acierto por distancia (porcentaje 0-100). */
    public record CurvePoint(int distance, double hit) {
    }

    /**
     * Resultado: si llega, la probabilidad de impacto y sus factores (los de cañón; en un misil, lo que pasa las
     * bengalas), la firma del grupo, el daño de un impacto con el escudo lleno, los impactos para destruirla, los
     * disparos y ticks esperados, la probabilidad de destruirla en una ronda y la curva de acierto por distancia.
     */
    public record Result(boolean inRange, boolean missile, double hitChance, double sizeFactor, double signatureBonus,
                         double intelFactor, double dodgeFactor, double evasion, double groupSignature,
                         double flareStop, int interceptAttempts, double antiAirStop, double shieldDamage, double hullDamage, int hitsToKill,
                         double expectedShots, double shotsPerTick, double expectedTicks, double expectedDamagePerTick,
                         int shotsPerRound, double killChanceInRound, List<CurvePoint> curve) {
    }

    public static Result simulate(Input in) {
        Weapon w = in.weapon();
        ShipClass c = in.target();
        boolean inRange = in.distance() >= 0 && in.distance() <= w.getRangeUnits();
        double evasion = evasion(c);
        double groupSignature = groupSignature(in.signature(), c, in.groupShips());
        double size = CombatFormulas.sizeFactor(in.signature(), w.getResolution());
        double bonus = CombatFormulas.signatureBonus(groupSignature, w.getMinSignature());
        double dodge = CombatFormulas.dodgeFactor(evasion, CombatFormulas.distanceSteps(in.distance()),
                w.getProjectileSpeed(), w.getTrackingSpeed());
        double flareStop = w.isInterceptable() ? flareStop(in.flares(), in.distance(), w.getMissileSpeed()) : 0;
        double hit = inRange ? hitChance(in, size, bonus, dodge, flareStop) : 0;

        double armor = CombatFormulas.armorFactor(w.getPenetration(), c.getArmor());
        CombatFormulas.Impact first = CombatFormulas.impact(w.getDamage(), w.getPenetration(), c.getShieldHardness(),
                c.getShield(), c.getShield(), armor, c.getHull());
        int hits = hitsToKill(w, c);
        double rate = Ammo.sustainedShotsPerTurn(w);
        double shots = hit > 0 && hits < MAX_HITS ? hits / hit : -1;
        double ticks = shots > 0 && rate > 0 ? shots / rate : -1;
        double life = c.getHull() + c.getShield();
        double perTick = hits < MAX_HITS ? rate * hit * life / hits : 0;
        int roundShots = shotsIn(w, ROUND_TICKS);
        double kill = hits < MAX_HITS ? atLeast(roundShots, hit, hits) : 0;

        int attempts = w.isInterceptable() ? CombatFormulas.interceptAttempts(in.distance(), w.getMissileSpeed()) : 0;
        double antiAir = w.isInterceptable()
                ? CombatFormulas.interceptChance(CombatFormulas.INTERCEPT_ATTEMPT_CHANCE, attempts) : 0;
        return new Result(inRange, w.isInterceptable(), hit, size, bonus, in.intelFactor(), dodge, evasion,
                groupSignature, flareStop, attempts, antiAir, first.shield(), first.hull(), hits, shots, rate, ticks, perTick,
                roundShots, kill, curve(in));
    }

    /** Evasión del blanco a su marcha de crucero: velocidad × marcha / 100 / 100 × maniobrabilidad. */
    static double evasion(ShipClass c) {
        return CombatFormulas.evasion(c.getSpeed() * StackManeuvers.CRUISE_THROTTLE / 100.0, c.getManeuverability());
    }

    /**
     * Firma del grupo (la que mira la firma mínima del arma): firma por nave × emisión de sus sensores en Activo ×
     * factor del número de naves (IntelFormulas.groupSignatureFactor).
     */
    static double groupSignature(double signature, ShipClass c, int ships) {
        double emission = 1 + AdminCatalogService.activeEmission(c) / 100.0;
        return Math.max(0, signature) * emission * IntelFormulas.groupSignatureFactor(c.getSize(), Math.max(1, ships));
    }

    /** Probabilidad de que las bengalas del blanco desvíen el misil (distancia y velocidad del misil). */
    static double flareStop(double flares, int distance, double missileSpeed) {
        return flares <= 0 ? 0 : CombatFormulas.missileStopChance(flares, distance, missileSpeed);
    }

    /** Acierto por disparo: el de cañón (CombatFormulas.hitChance) o, en un misil, lo que pasa las bengalas. */
    private static double hitChance(Input in, double size, double bonus, double dodge, double flareStop) {
        if (in.weapon().isInterceptable()) {
            return CombatFormulas.MISSILE_HIT_CHANCE * (1 - flareStop);
        }
        return CombatFormulas.hitChance(size, bonus, in.intelFactor(), dodge, 1.0);
    }

    /** Acierto a una distancia (sin mirar el alcance), para la curva. */
    private static double hitAt(Input in, int distance) {
        Weapon w = in.weapon();
        if (w.isInterceptable()) {
            return CombatFormulas.MISSILE_HIT_CHANCE * (1 - flareStop(in.flares(), distance, w.getMissileSpeed()));
        }
        return cannonHit(w, in.target(), in.signature(), in.groupShips(), distance, in.intelFactor());
    }

    /**
     * Acierto de un arma de cañón contra un grupo de la clase (firma por nave y naves del grupo) a una distancia, con
     * ese factor de inteligencia: CombatFormulas.hitChance con el blanco a su marcha de crucero.
     */
    static double cannonHit(Weapon w, ShipClass target, double signature, int ships, int distance,
                            double intelFactor) {
        return CombatFormulas.hitChance(CombatFormulas.sizeFactor(signature, w.getResolution()),
                CombatFormulas.signatureBonus(groupSignature(signature, target, ships), w.getMinSignature()),
                intelFactor, CombatFormulas.dodgeFactor(evasion(target), CombatFormulas.distanceSteps(distance),
                        w.getProjectileSpeed(), w.getTrackingSpeed()), 1.0);
    }

    /** Curva de acierto (%) cada CURVE_STEP unidades, de 0 al alcance del arma. */
    static List<CurvePoint> curve(Input in) {
        List<CurvePoint> points = new ArrayList<>();
        int range = Math.max(0, in.weapon().getRangeUnits());
        for (int d = 0; d <= range; d += CURVE_STEP) {
            points.add(new CurvePoint(d, Math.round(1000 * hitAt(in, d)) / 10.0));
        }
        if (range % CURVE_STEP != 0) {
            points.add(new CurvePoint(range, Math.round(1000 * hitAt(in, range)) / 10.0));
        }
        return points;
    }

    /**
     * Impactos seguidos contra una nave con el escudo lleno hasta que su casco llega a 0 (el escudo se desgasta y deja
     * pasar más), como en CombatEngine; MAX_HITS si no la destruye.
     */
    static int hitsToKill(Weapon w, ShipClass c) {
        double armor = CombatFormulas.armorFactor(w.getPenetration(), c.getArmor());
        double shield = c.getShield();
        double hull = c.getHull();
        for (int hits = 1; hits < MAX_HITS; hits++) {
            CombatFormulas.Impact hit = CombatFormulas.impact(w.getDamage(), w.getPenetration(), c.getShieldHardness(),
                    shield, c.getShield(), armor, hull);
            if (hit.total() <= 1e-12) {
                return MAX_HITS;
            }
            shield -= hit.shield();
            hull -= hit.hull();
            if (hull <= 1e-9) {
                return hits;
            }
        }
        return MAX_HITS;
    }

    /** Disparos de una montura en los primeros 'ticks' ticks, con el cargador lleno y reserva sin fin (FireSchedule). */
    static int shotsIn(Weapon w, int ticks) {
        FireSchedule schedule = FireSchedule.endless(w);
        int shots = 0;
        for (int tick = 0; tick < ticks; tick++) {
            shots += schedule.fire(tick);
        }
        return shots;
    }

    /** Probabilidad de al menos k aciertos en n disparos con probabilidad p cada uno (binomial). */
    static double atLeast(int n, double p, int k) {
        if (k <= 0) {
            return 1;
        }
        if (k > n || p <= 0) {
            return 0;
        }
        if (p >= 1) {
            return 1;
        }
        double term = Math.pow(1 - p, n);   // P(0)
        double below = 0;
        for (int i = 0; i < k; i++) {
            below += term;
            term *= (double) (n - i) / (i + 1) * p / (1 - p);
        }
        return CombatFormulas.clamp(1 - below, 0, 1);
    }
}
