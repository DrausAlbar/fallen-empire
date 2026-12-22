package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.warfare.CombatCatalog;
import com.microgames.fallenempire.warfare.rules.AutoCombat;
import com.microgames.fallenempire.warfare.rules.AutoCombatFormulas;
import com.microgames.fallenempire.warfare.rules.CombatShip;
import com.microgames.fallenempire.warfare.rules.CombatStack;

/**
 * Pestaña Flotas → Combate automático de la herramienta (docs/plan-colonias.md 7.2): enfrenta dos grupos en el combate
 * automático (varias veces, con semillas distintas) y en el duelo táctico de la herramienta (ShipDuelSimulator), para
 * calibrar las fórmulas del automático contra el táctico.
 */
@Service
public class AdminAutoCombatService {

    /** Combates automáticos que se simulan por comparación (semillas 1..RUNS). */
    public static final int RUNS = 20;
    /** Tope de naves de cada bando. */
    public static final int MAX_SHIPS = Simulators.DUEL_MAX_SHIPS;

    private final CombatCatalog combat;
    private final AdminCatalogService catalog;

    public AdminAutoCombatService(CombatCatalog combat, AdminCatalogService catalog) {
        this.combat = combat;
        this.catalog = catalog;
    }

    /** Lo pedido en el formulario. */
    public record Form(String classA, int shipsA, String classB, int shipsB, int distance) {
    }

    /** Resultado del combate automático: medias de RUNS combates. */
    public record AutoResult(double rounds, double shipsLeftA, double shipsLeftB, int winsA, int winsB, int draws,
                             double hitA, double hitB) {
    }

    /** Resultado del duelo táctico, con su duración en rondas automáticas equivalentes. */
    public record TacticalResult(int ticks, double equivalentRounds, int shipsLeftA, int shipsLeftB, String outcome,
                                 boolean timeLimit) {
    }

    /** La página: clases, el formulario (con valores por defecto) y, si se pidió, la comparación. */
    public record Page(List<AdminView.Option> classes, Form form, int maxShips, int duelRange, int roundTicks,
                       int runs, AutoResult auto, TacticalResult tactical, String error) {
    }

    @Transactional(readOnly = true)
    public Page page(Form requested) {
        Map<String, CombatShip> ships = combat.load();
        List<String> codes = new ArrayList<>(ships.keySet());
        int range = catalog.duelRange();
        Form form = requested == null ? defaults(codes, range) : clean(requested, range);
        List<AdminView.Option> options = ships.values().stream()
                .map(s -> new AdminView.Option(s.code(), s.name() + " (" + s.code() + ")", false)).toList();
        if (requested == null) {
            return new Page(options, form, MAX_SHIPS, range, AutoCombatFormulas.ROUND_TICKS, RUNS, null, null, null);
        }
        CombatShip a = ships.get(form.classA());
        CombatShip b = ships.get(form.classB());
        if (a == null || b == null) {
            return new Page(options, form, MAX_SHIPS, range, AutoCombatFormulas.ROUND_TICKS, RUNS, null, null,
                    "Elige dos clases que existan.");
        }
        ShipDuelSimulator.Result duel = catalog.simulateDuel(form.classA(), form.shipsA(), form.classB(),
                form.shipsB(), form.distance(), Simulators.SIM_REFERENCE_INTEL);
        TacticalResult tactical = duel == null ? null : new TacticalResult(duel.ticks(),
                round1(duel.ticks() / (double) AutoCombatFormulas.ROUND_TICKS), duel.a().shipsLeft(),
                duel.b().shipsLeft(), duel.outcome(), duel.timeLimit());
        return new Page(options, form, MAX_SHIPS, range, AutoCombatFormulas.ROUND_TICKS, RUNS,
                simulate(a, form.shipsA(), b, form.shipsB()), tactical, null);
    }

    /** RUNS combates automáticos hasta el final, sin retiradas. */
    public static AutoResult simulate(CombatShip a, int shipsA, CombatShip b, int shipsB) {
        double rounds = 0;
        double leftA = 0;
        double leftB = 0;
        int winsA = 0;
        int winsB = 0;
        int draws = 0;
        for (int seed = 1; seed <= RUNS; seed++) {
            CombatStack sa = new CombatStack(1, 1, a, shipsA, 0);
            CombatStack sb = new CombatStack(2, 2, b, shipsB, 0);
            rounds += AutoCombat.fight(List.of(sa, sb), new Random(seed), AutoCombatFormulas.MAX_SIMULATED_ROUNDS);
            leftA += sa.count();
            leftB += sb.count();
            if (sa.alive() && !sb.alive()) {
                winsA++;
            } else if (sb.alive() && !sa.alive()) {
                winsB++;
            } else {
                draws++;
            }
        }
        return new AutoResult(round1(rounds / RUNS), round1(leftA / RUNS), round1(leftB / RUNS), winsA, winsB, draws,
                bestHit(a, b, shipsB), bestHit(b, a, shipsA));
    }

    /** Mejor probabilidad de impacto (%) de las armas de {@code shooter} contra el grupo del otro bando. */
    private static double bestHit(CombatShip shooter, CombatShip target, int targetShips) {
        return round1(100 * shooter.guns().stream()
                .mapToDouble(g -> AutoCombatFormulas.hitChance(g, target, targetShips)).max().orElse(0));
    }

    private static Form defaults(List<String> codes, int range) {
        String a = codes.isEmpty() ? "" : codes.get(0);
        String b = codes.size() > 1 ? codes.get(1) : a;
        return new Form(a, 10, b, 10, range / 2);
    }

    private static Form clean(Form f, int range) {
        return new Form(f.classA() == null ? "" : f.classA(), ships(f.shipsA()), f.classB() == null ? "" : f.classB(),
                ships(f.shipsB()), Math.max(0, Math.min(range, f.distance())));
    }

    private static int ships(int n) {
        return Math.max(1, Math.min(MAX_SHIPS, n));
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
