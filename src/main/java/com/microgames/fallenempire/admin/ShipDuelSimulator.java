package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.battle.mechanics.ammo.Ammo;
import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.mechanics.missiles.Countermeasures;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;

/**
 * Duelo de la herramienta: un grupo de una clase contra un grupo de otra, a una distancia fija, hasta que uno cae o se
 * llega al tope. Es el valor esperado tick a tick (sin dados) con las fórmulas del motor: cada montura sigue su ciclo
 * de disparo con su munición (FireSchedule); los cañones aciertan con CombatFormulas.hitChance contra la firma del
 * grupo que queda; los misiles pasan el antiaéreo del propio blanco (atiende por tick los misiles que le da su
 * cadencia, con un intento por tick de vuelo simulado, y esas monturas no disparan) y sus bengalas (que se
 * gastan); cada impacto quita el daño útil del arma contra la clase (vida / impactos para destruir una nave, como la
 * tabla de equilibrio). Los dos bandos disparan a la vez con lo que tenían al empezar el tick y la potencia de fuego
 * baja con la vida que le queda al grupo. Sin regeneración de escudos ni reparaciones (en combate no hay), sin
 * modificadores y con la pista lista. Puro, sin repositorios.
 */
public final class ShipDuelSimulator {

    /** Tope de ticks del duelo (20 rondas). */
    public static final int MAX_TICKS = 1200;
    /** Puntos de la curva de vida que se devuelven como mucho. */
    public static final int MAX_CURVE_POINTS = 240;

    private ShipDuelSimulator() {
    }

    /** Un bando: la clase, sus armas (ranuras) y sus naves. */
    public record Side(ShipClass ship, List<ShipClassWeapon> loadout, int ships) {
    }

    /** El duelo: los dos bandos, la distancia (unidades) y el factor de inteligencia de la puntería de los dos. */
    public record Input(Side a, Side b, int distance, double intelFactor) {
    }

    /** Lo que hizo un arma de un bando: acierto al empezar, disparos por montura y daño total causado. */
    public record WeaponLine(String name, int mounts, boolean inRange, boolean missile, double startHit,
                             int shotsPerMount, double damage, int dryAt) {
    }

    /** Resultado de un bando: naves al empezar y al acabar, vida que le queda, daño causado y sus armas. */
    public record SideResult(String name, int shipsStart, int shipsLeft, double lifeLeft, double lifePercent,
                             double damageDealt, int destroyedAt, List<WeaponLine> weapons) {
    }

    /** Un punto de la curva: vida (%) de cada bando al acabar ese tick. */
    public record Point(int tick, double a, double b) {
    }

    /** Resultado: los dos bandos, los ticks que duró, quién gana (A, B, EMPATE o NADIE) y la curva de vida. */
    public record Result(SideResult a, SideResult b, int ticks, String outcome, boolean timeLimit,
                         List<Point> curve) {
    }

    public static Result simulate(Input in) {
        Fleet a = new Fleet(in.a());
        Fleet b = new Fleet(in.b());
        a.prepare(b, in.distance(), in.intelFactor());
        b.prepare(a, in.distance(), in.intelFactor());
        List<Point> points = new ArrayList<>();
        points.add(new Point(0, 100, 100));
        int tick = 0;
        while (tick < MAX_TICKS && a.alive() && b.alive()) {
            a.startTick();
            b.startTick();
            // primero los misiles (ocupan a los antiaéreos que los atienden), luego las demás armas, como en el motor
            double toB = a.attack(b, tick, in.distance(), in.intelFactor(), true);
            double toA = b.attack(a, tick, in.distance(), in.intelFactor(), true);
            toB += a.attack(b, tick, in.distance(), in.intelFactor(), false);
            toA += b.attack(a, tick, in.distance(), in.intelFactor(), false);
            b.take(toB, tick);
            a.take(toA, tick);
            tick++;
            points.add(new Point(tick, a.percent(), b.percent()));
            if (toA <= 0 && toB <= 0 && !a.canHurt(b, in.distance()) && !b.canHurt(a, in.distance())) {
                break;   // ninguno puede hacer más daño (sin munición, sin alcance o sin acierto)
            }
        }
        return new Result(a.result(), b.result(), tick, outcome(a, b), tick >= MAX_TICKS && a.alive() && b.alive(),
                downsample(points));
    }

    /** Quién gana: el que queda en pie; si caen los dos a la vez, empate; si no cae nadie, NADIE. */
    static String outcome(Fleet a, Fleet b) {
        if (a.alive() && !b.alive()) {
            return "A";
        }
        if (b.alive() && !a.alive()) {
            return "B";
        }
        return a.alive() ? "NADIE" : "EMPATE";
    }

    /** Deja como mucho MAX_CURVE_POINTS puntos (siempre el primero y el último). */
    static List<Point> downsample(List<Point> points) {
        if (points.size() <= MAX_CURVE_POINTS) {
            return points;
        }
        List<Point> out = new ArrayList<>();
        double step = (points.size() - 1) / (double) (MAX_CURVE_POINTS - 1);
        for (int i = 0; i < MAX_CURVE_POINTS; i++) {
            out.add(points.get((int) Math.round(i * step)));
        }
        return out;
    }

    /** Daño útil de un impacto del arma contra una nave de la clase: su vida / impactos para destruirla. */
    static double usefulDamage(Weapon w, ShipClass c) {
        int hits = WeaponSimulator.hitsToKill(w, c);
        return hits >= WeaponSimulator.MAX_HITS ? 0 : (c.getHull() + c.getShield()) / (double) hits;
    }

    /**
     * Misiles que puede atender una nave por tick con sus antiaéreos: disparos por tick de su cadencia × monturas
     * (como MissileDefense.baseInterceptCapacity, sin modificadores).
     */
    static double interceptPerShip(List<ShipClassWeapon> loadout) {
        double total = 0;
        for (ShipClassWeapon l : loadout) {
            if (l.getWeapon().getInterceptCapacity() > 0) {
                total += Ammo.shotsPerTurn(l.getWeapon()) * (double) l.getMounts();
            }
        }
        return total;
    }

    /** Bengalas por nave al empezar: el cargador de su contramedida (no tienen reserva). */
    static double flaresPerShip(List<ShipClassWeapon> loadout) {
        ShipClassWeapon l = Countermeasures.slotOf(loadout);
        return l == null ? 0 : Math.max(1, l.getWeapon().getMagazineSize()) * (double) l.getMounts();
    }

    /** Estado de un bando durante el duelo. */
    static final class Fleet {
        private final Side side;
        private final double lifePerShip;
        private final double lifeStart;
        private final List<ShipClassWeapon> guns = new ArrayList<>();
        private final List<FireSchedule> schedules = new ArrayList<>();
        private final double[] damageBy;
        private final int[] shotsBy;
        private final int[] dryAt;
        private final double flareChance;
        private final double interceptPerShip;
        private double life;
        private double flares;
        private double dealt;
        private int destroyedAt = -1;
        // misiles que su antiaéreo atiende en este tick: los que aún ocupan monturas y los atendidos en total
        private double engaged;
        private double engagedTotal;

        Fleet(Side side) {
            this.side = side;
            ShipClass c = side.ship();
            this.lifePerShip = Math.max(1, c.getHull() + c.getShield());
            this.lifeStart = lifePerShip * Math.max(1, side.ships());
            this.life = lifeStart;
            for (ShipClassWeapon l : side.loadout()) {
                if (!l.getWeapon().isPassive() && l.getMounts() > 0) {
                    guns.add(l);
                    schedules.add(FireSchedule.withAmmo(l.getWeapon()));
                }
            }
            this.damageBy = new double[guns.size()];
            this.shotsBy = new int[guns.size()];
            this.dryAt = new int[guns.size()];
            java.util.Arrays.fill(dryAt, -1);
            this.flareChance = Countermeasures.baseChance(side.loadout());
            this.interceptPerShip = ShipDuelSimulator.interceptPerShip(side.loadout());
            this.flares = flaresPerShip(side.loadout()) * Math.max(1, side.ships());
        }

        boolean alive() {
            return life > 1e-9;
        }

        /** Naves que disparan: la vida que queda en naves (no entero: la potencia baja con la vida). */
        double firingShips() {
            return life / lifePerShip;
        }

        /** Naves que quedan (para la firma del grupo y el resultado): las que aún tienen algo de vida. */
        int shipsLeft() {
            return alive() ? (int) Math.ceil(life / lifePerShip - 1e-9) : 0;
        }

        double percent() {
            return Math.round(1000 * life / lifeStart) / 10.0;
        }

        /** Al empezar el tick: el antiaéreo aún no ha atendido ningún misil. */
        void startTick() {
            engaged = 0;
            engagedTotal = 0;
        }

        /**
         * Daño que este bando hace al otro en el tick (sin aplicarlo todavía), con sus misiles (missiles) o con las
         * demás armas. Los misiles que atiende el antiaéreo del blanco le quitan esos disparos.
         */
        double attack(Fleet target, int tick, int distance, double intelFactor, boolean missiles) {
            double total = 0;
            for (int i = 0; i < guns.size(); i++) {
                ShipClassWeapon l = guns.get(i);
                Weapon w = l.getWeapon();
                if (w.isInterceptable() != missiles || distance > w.getRangeUnits()) {
                    continue;
                }
                int shots = schedules.get(i).fire(tick);
                shotsBy[i] += shots;
                if (dryAt[i] < 0 && schedules.get(i).dry()) {
                    dryAt[i] = tick;
                }
                if (shots == 0) {
                    continue;
                }
                double volleys = shots * (double) l.getMounts() * firingShips();
                if (w.getInterceptCapacity() > 0) {
                    double busy = Math.min(volleys, engaged);   // monturas ocupadas interceptando
                    engaged -= busy;
                    volleys -= busy;
                }
                double hits;
                if (w.isInterceptable()) {
                    double attended = target.intercept(volleys);
                    double through = volleys - attended * CombatFormulas.antiAirStopChance(
                            CombatFormulas.INTERCEPT_ATTEMPT_CHANCE, distance, w.getMissileSpeed());
                    hits = (through - target.divert(through, distance, w.getMissileSpeed()))
                            * CombatFormulas.MISSILE_HIT_CHANCE;
                } else {
                    hits = volleys * hitChance(w, target, distance, intelFactor);
                }
                double damage = hits * usefulDamage(w, target.side.ship());
                damageBy[i] += damage;
                total += damage;
            }
            return total;
        }

        /** Misiles que atiende su antiaéreo de los que le lanzan, hasta su capacidad del tick (y quedan ocupados). */
        double intercept(double missiles) {
            double free = Math.max(0, interceptPerShip * shipsLeft() - engagedTotal);
            double attended = Math.min(missiles, free);
            engaged += attended;
            engagedTotal += attended;
            return attended;
        }

        /** Misiles que las bengalas desvían de los que llegan; cada uno gasta una bengala. */
        double divert(double missiles, int distance, double missileSpeed) {
            double used = Math.min(missiles, flares);
            flares -= used;
            return used * WeaponSimulator.flareStop(flareChance, distance, missileSpeed);
        }

        /** Acierto de un cañón contra este grupo con las naves que le quedan. */
        private static double hitChance(Weapon w, Fleet target, int distance, double intelFactor) {
            ShipClass c = target.side.ship();
            return WeaponSimulator.cannonHit(w, c, c.getSignature(), Math.max(1, target.shipsLeft()), distance,
                    intelFactor);
        }

        /** Aún puede hacerle daño: alguna arma con munición, a su alcance y que le haga algo. */
        boolean canHurt(Fleet target, int distance) {
            for (int i = 0; i < guns.size(); i++) {
                Weapon w = guns.get(i).getWeapon();
                if (!schedules.get(i).dry() && distance <= w.getRangeUnits()
                        && usefulDamage(w, target.side.ship()) > 0) {
                    return true;
                }
            }
            return false;
        }

        void take(double damage, int tick) {
            if (!alive()) {
                return;
            }
            life = Math.max(0, life - damage);
            if (!alive()) {
                destroyedAt = tick + 1;
            }
        }

        SideResult result() {
            List<WeaponLine> lines = new ArrayList<>();
            double total = 0;
            for (double d : damageBy) {
                total += d;
            }
            dealt = total;
            for (int i = 0; i < guns.size(); i++) {
                ShipClassWeapon l = guns.get(i);
                lines.add(new WeaponLine(l.getWeapon().getName(), l.getMounts(),
                        startDistance <= l.getWeapon().getRangeUnits(), l.getWeapon().isInterceptable(),
                        startHit[i], shotsBy[i], damageBy[i], dryAt[i]));
            }
            return new SideResult(side.ship().getName(), Math.max(1, side.ships()), shipsLeft(), life, percent(),
                    dealt, destroyedAt, lines);
        }

        // acierto de cada arma al empezar (para el resultado): lo fija prepare()
        private double[] startHit = new double[0];
        private int startDistance;

        /** Guarda el acierto inicial de cada arma contra el otro bando (antes del primer tick). */
        void prepare(Fleet target, int distance, double intelFactor) {
            startDistance = distance;
            startHit = new double[guns.size()];
            for (int i = 0; i < guns.size(); i++) {
                Weapon w = guns.get(i).getWeapon();
                if (distance > w.getRangeUnits()) {
                    continue;
                }
                startHit[i] = w.isInterceptable()
                        ? CombatFormulas.MISSILE_HIT_CHANCE * (1 - (target.interceptPerShip > 0
                                ? CombatFormulas.antiAirStopChance(CombatFormulas.INTERCEPT_ATTEMPT_CHANCE, distance,
                                        w.getMissileSpeed()) : 0))
                                * (1 - (target.flares > 0
                                        ? WeaponSimulator.flareStop(target.flareChance, distance, w.getMissileSpeed())
                                        : 0))
                        : hitChance(w, target, distance, intelFactor);
            }
        }
    }
}
