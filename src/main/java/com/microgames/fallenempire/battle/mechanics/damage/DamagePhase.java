package com.microgames.fallenempire.battle.mechanics.damage;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

import com.microgames.fallenempire.battle.combat.CombatContext;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.combat.TurnReport;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.mechanics.gunnery.Volley;

/** Fase 4 del combate: el daño de las andanadas del tick y las bajas. */
public final class DamagePhase {

    private DamagePhase() {
    }

    /**
     * Daño con naves virtuales. Al recibir su primer impacto del turno, el grupo se convierte (solo en memoria) en N
     * naves iguales con la vida de la nave media: escudo total / N y casco total / N. Así el estado del grupo se
     * refleja en sus naves (si el grupo está al 70 % de casco, cada nave también).
     *  - Fuego focalizado: el paquete de cada nave (sus impactos x daño) cae sobre la nave en el punto de mira hasta
     *    destruirla; lo que sobra del paquete que la destruye se pierde (overkill) y el siguiente va a otra nave.
     *  - Fuego disperso: cada impacto va a una nave viva al azar. Una nave cae en cuanto su casco llega a 0.
     * Escudo y penetración se aplican por impacto con el escudo que le queda a esa nave (un escudo desgastado deja
     * pasar más); lo que llega al casco se reduce con el blindaje.
     * Al terminar, las naves vivas vuelven a ser el grupo: se cuentan y se suman su casco y su escudo.
     */
    public static List<TurnReport.StackLoss> run(CombatContext ctx, List<Volley> volleys, List<double[]> dealt) {
        CombatState st = ctx.st();
        RandomGenerator rng = ctx.rng();
        Map<Long, VirtualGroup> groups = new LinkedHashMap<>();
        for (Volley v : volleys) {
            BattleStack t = v.target();
            VirtualGroup g = groups.computeIfAbsent(t.getId(), k -> new VirtualGroup(t));
            double[] d = new double[4];
            dealt.add(d);
            for (int h : v.focusHits()) {
                if (h > 0 && g.aliveCount() > 0) {
                    g.hit(g.focused(), h * v.damagePerHit(), v.penetration(), v.armorFactor(), d);
                }
            }
            for (int i = 0; i < v.spreadHits() && g.aliveCount() > 0; i++) {
                g.hit(g.randomAlive(rng), v.damagePerHit(), v.penetration(), v.armorFactor(), d);
            }
        }

        List<TurnReport.StackLoss> losses = new ArrayList<>();
        for (BattleStack t : st.allStacks()) {
            VirtualGroup g = groups.get(t.getId());
            if (g == null) {
                continue;
            }
            int before = t.getShipCount();
            double hullBefore = t.getHullPool();
            double shieldBefore = t.getShieldPool();
            g.collapse();
            if (t.getShipCount() == 0) {
                st.destroy(t);
            }
            losses.add(new TurnReport.StackLoss(t.getId(), before - t.getShipCount(),
                    hullBefore - t.getHullPool(), shieldBefore - t.getShieldPool()));
        }
        return losses;
    }
}
