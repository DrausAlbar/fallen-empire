package com.microgames.fallenempire.admin;

import static com.microgames.fallenempire.battle.core.doc.DocText.num;
import static com.microgames.fallenempire.battle.core.doc.DocText.pct;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Tablas del equilibrio sobre el catálogo: resumen de valor de cada clase y matrices de impacto y de ticks
 * para destruir (pestaña Resumen). Solo lee.
 */
final class BalanceTables {

    private final ShipClassRepository classes;
    private final WeaponRepository weapons;
    private final ShipClassWeaponRepository loadouts;

    BalanceTables(ShipClassRepository classes, WeaponRepository weapons, ShipClassWeaponRepository loadouts) {
        this.classes = classes;
        this.weapons = weapons;
        this.loadouts = loadouts;
    }

    /**
     * Equilibrio entre grupos de igual valor (BalanceFormulas.BALANCE_BUDGET puntos: tantas naves de cada clase como quepan). El valor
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
    public List<AdminView.ValueRow> values() {
        List<ShipClass> all = sortedClasses();
        Map<Long, List<ShipClassWeapon>> armed = BalanceFormulas.armedLoadouts(loadouts.findAll());
        Map<Long, Double> flares = BalanceFormulas.flareChances(loadouts.findAll());
        List<ShipClass> list = all.stream().filter(c -> c.getValue() > 0).toList();
        Map<Long, double[]> raw = new HashMap<>();   // { ataque (1/ticks), resistencia (ticks), acierto recibido }
        for (ShipClass c : list) {
            raw.put(c.getId(), new double[] { BalanceFormulas.equalValueOffense(c, list, armed, flares), BalanceFormulas.equalValueDefense(c, list, armed, flares),
                    BalanceFormulas.equalValueHitReceived(c, list, armed) });
        }
        ShipClass ref = list.stream().filter(c -> BalanceFormulas.VALUE_REFERENCE.equals(c.getCode())).findFirst().orElse(null);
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
                    BalanceFormulas.signatureAxisPercent(c.getSignature()), c.getSpeed(), num(BalanceFormulas.agility(c)), num(c.getValue()),
                    num(c.getSignature() > 0 ? c.getValue() / c.getSignature() : 0),
                    c.getOffenseShare(), c.getDefenseShare(), c.getUtilityShare(), pct(r[2]),
                    num(Math.round(BalanceFormulas.groupShips(c) * 10) / 10.0), num(c.getSignature() > 0
                            ? Math.round(100.0 * c.getHull() / c.getSignature()) / 100.0 : 0),
                    BalanceFormulas.ticksText(r[0] > 0 ? 1 / r[0] : -1), BalanceFormulas.ticksText(offTarget > 0 ? 1 / offTarget : -1),
                    BalanceFormulas.percentOf(r[0], offTarget), BalanceFormulas.ticksText(r[1]), BalanceFormulas.ticksText(defTarget), BalanceFormulas.percentOf(r[1], defTarget),
                    ref != null && c.getId().equals(ref.getId())));
        }
        return rows;
    }

    /**
     * Mejor probabilidad de impacto (inteligencia "Evaluando") de cada arma montada contra cada clase, y la distancia a la
     * que la consigue. Los misiles salen aparte: impactan si pasan el antiaéreo y la defensa propia del blanco.
     */
    public List<AdminView.MatrixRow> hitMatrix() {
        List<ShipClass> all = sortedClasses();
        Map<Long, Double> flares = BalanceFormulas.flareChances(loadouts.findAll());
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
                for (int d = 0; d <= Math.max(0, w.getRangeUnits()); d += BalanceFormulas.BEST_DISTANCE_STEP) {
                    double p = BalanceFormulas.hitAt(w, c, d, BalanceFormulas.REFERENCE_INTEL_ACCURACY);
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
     * Ticks que tarda un grupo de cada clase (fila) en destruir un grupo de igual valor (BalanceFormulas.BALANCE_BUDGET) de cada clase
     * (columna), con todas sus armas a su mejor distancia (BalanceFormulas.equalValueTicks). Sin regeneración, intercepción ni
     * modificadores: sirve para comparar.
     */
    public List<AdminView.MatrixRow> killMatrix() {
        List<ShipClass> all = sortedClasses().stream().filter(c -> c.getValue() > 0).toList();
        Map<Long, List<ShipClassWeapon>> armed = BalanceFormulas.armedLoadouts(loadouts.findAll());
        Map<Long, Double> flares = BalanceFormulas.flareChances(loadouts.findAll());
        List<AdminView.MatrixRow> rows = new ArrayList<>();
        for (ShipClass a : all) {
            List<ShipClassWeapon> own = armed.get(a.getId());
            if (own == null) {
                continue;
            }
            List<AdminView.MatrixCell> cells = new ArrayList<>();
            for (ShipClass b : all) {
                double t = BalanceFormulas.equalValueTicks(a, own, b, flares.getOrDefault(b.getId(), 0.0));
                int ticks = t >= BalanceFormulas.MAX_BALANCE_TICKS ? -1 : (int) Math.min(9999, Math.round(t));
                cells.add(new AdminView.MatrixCell(ticks, ticks < 0 ? "no le hace daño" : "≈ " + ticks
                        + " ticks (" + num(Math.round(ticks * BattleRules.TICK_SECONDS / 6.0) / 10.0) + " min)",
                        a.getId().equals(b.getId()), BalanceFormulas.killHeat(ticks)));
            }
            rows.add(new AdminView.MatrixRow(a.getName() + " ×" + num(Math.round(BalanceFormulas.groupShips(a) * 10) / 10.0),
                    own.stream().map(l -> l.getMounts() + "× " + l.getWeapon().getName())
                            .reduce((x, y) -> x + ", " + y).orElse(""), cells));
        }
        return rows;
    }

    /** Nombres de las clases, en el orden de las columnas de las matrices. */
    public List<AdminView.Option> classColumns() {
        return sortedClasses().stream()
                .map(c -> new AdminView.Option(String.valueOf(c.getSignature()), c.getName(), false)).toList();
    }

    private List<ShipClass> sortedClasses() {
        return classes.findAll().stream().filter(c -> !c.isColoniesOnly())   // las del modo colonias no entran
                .sorted(Comparator.comparing(ShipClass::getId)).toList();
    }

    private List<Weapon> sortedWeapons() {
        return weapons.findAll().stream().sorted(Comparator.comparing(Weapon::getId)).toList();
    }
}
