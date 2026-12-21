package com.microgames.fallenempire.battle.mechanics.intel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.combat.CombatContext;
import com.microgames.fallenempire.battle.combat.CombatLinks;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.combat.SensorProfile;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.EmissionType;
import com.microgames.fallenempire.battle.entities.IntelChannel;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.Weapon;

/** Lo que delatan los disparos del tick (se aplica después de todas las andanadas). */
public final class FirePulse {

    /** Una andanada, solo lo que delata: quién disparó, con qué arma y cuántos disparos. */
    public record Shot(BattleStack shooter, Weapon weapon, long shots) {
    }

    private FirePulse() {
    }

    /**
     * Disparar delata al grupo con un pulso (docs/diseno-sensores.md): cada andanada emite la emisión de su arma ×
     * disparos^0,68 (IntelFormulas.volleyEmission) por su canal, × REVEAL del que dispara. Lo de cada grupo se suma
     * por canal; los observadores enemigos lo oyen con su sensor pasivo (distancia,
     * sensibilidad y techo del canal) y la inteligencia salta la mitad del camino hacia ese objetivo
     * (IntelFormulas.pulsed). Si nadie lo oye, nada. Se aplica al terminar todos los disparos, así ambos bandos disparan
     * con lo que sabían al empezar el tick.
     */
    public static void run(CombatContext ctx, List<Shot> volleys) {
        CombatState st = ctx.st();
        CombatLinks links = ctx.links();
        StatResolver stats = ctx.stats();
        Map<Long, BattleStack> shooters = new LinkedHashMap<>();
        Map<Long, double[]> emissions = new HashMap<>();   // por grupo: { térmica, electrónica }
        for (Shot v : volleys) {
            Weapon w = v.weapon();
            double factor = stats.apply(ModifierStat.REVEAL, v.shooter(), 1.0);
            double e = IntelFormulas.volleyEmission(w.getEmission(), v.shots()) * factor;
            if (e <= 0) {
                continue;
            }
            shooters.putIfAbsent(v.shooter().getId(), v.shooter());
            double[] byType = emissions.computeIfAbsent(v.shooter().getId(), id -> new double[2]);
            byType[w.getEmissionType() == EmissionType.ELECTRONIC ? 1 : 0] += e;
        }
        for (BattleStack shooter : shooters.values()) {
            double[] byType = emissions.get(shooter.getId());
            BattleSide listener = st.enemyOf(shooter.getSide());
            IntelFormulas.IntelTarget heard = pulseTarget(st, stats, IntelPhase.observers(st, listener), shooter, byType[0],
                    byType[1]);
            if (heard.signal() > 0) {
                links.visibility(listener, shooter).setFireSignal(heard.signal());   // solo informa: señal oída
            }
            if (heard.target() <= 0) {
                continue;
            }
            BattleVisibility row = links.visibility(listener, shooter);
            double before = row.getIntel();
            row.setIntel(IntelFormulas.pulsed(before, heard.target()));
            if (row.getIntel() > before) {
                row.setDetectedBy(IntelChannel.FIRE);
            }
        }
    }

    /** Lo que oyen unos observadores de las emisiones de un disparo (térmica y electrónica), juntando los dos canales. */
    public static IntelFormulas.IntelTarget pulseTarget(CombatState st, StatResolver stats, List<BattleStack> observers,
                                                 BattleStack shooter, double thermal, double electronic) {
        int position = st.positionOf(shooter);
        List<IntelFormulas.Observation> heardThermal = new ArrayList<>();
        List<IntelFormulas.Observation> heardElectronic = new ArrayList<>();
        for (BattleStack o : observers) {
            SensorProfile sensor = SensorProfile.of(o.getShipClass());
            int distance = Math.abs(st.positionOf(o) - position);
            double range = stats.apply(ModifierStat.SENSOR_RANGE, o, 1.0);
            heardThermal.add(sensor.hearThermal(distance, range, thermal, o.getShipCount(), 0));
            heardElectronic.add(sensor.hearElectronic(distance, range, electronic, o.getShipCount(), 0));
        }
        return IntelFormulas.combine(List.of(IntelFormulas.target(heardThermal), IntelFormulas.target(heardElectronic)));
    }
}
