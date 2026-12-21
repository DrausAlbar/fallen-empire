package com.microgames.fallenempire.battle.mechanics.intel;

import java.util.List;

import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.mechanics.signature.Signatures;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Lo que hay de un bando en cada zona, para el bulto y el enmascaramiento: la suma y el mayor de las firmas de radar
 * y de las emisiones térmicas de sus grupos. Las naves del observador no cuentan.
 */
public record ZoneMass(double[] signatures, double[] thermals, double[] biggestSignatures, double[] biggestThermals) {

    public static ZoneMass of(CombatState st, StatResolver stats, List<BattleStack> stacks) {
        int n = BattleRules.LAST_ZONE + 1;
        ZoneMass m = new ZoneMass(new double[n], new double[n], new double[n], new double[n]);
        for (BattleStack s : stacks) {
            int zone = st.zoneOf(s);
            if (zone < 0 || zone >= n) {
                continue;
            }
            double sig = Signatures.radarSignature(stats, s);
            double heat = Signatures.thermalEmission(stats, s);
            m.signatures[zone] += sig;
            m.thermals[zone] += heat;
            m.biggestSignatures[zone] = Math.max(m.biggestSignatures[zone], sig);
            m.biggestThermals[zone] = Math.max(m.biggestThermals[zone], heat);
        }
        return m;
    }

    public double signature(int zone) {
        return at(signatures, zone);
    }

    public double thermal(int zone) {
        return at(thermals, zone);
    }

    public double biggestSignature(int zone) {
        return at(biggestSignatures, zone);
    }

    public double biggestThermal(int zone) {
        return at(biggestThermals, zone);
    }

    private static double at(double[] values, int zone) {
        return zone >= 0 && zone < values.length ? values[zone] : 0;
    }
}
