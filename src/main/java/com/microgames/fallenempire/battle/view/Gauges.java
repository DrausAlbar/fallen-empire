package com.microgames.fallenempire.battle.view;

import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.entities.BattleStack;

/** Indicadores de un grupo para las tarjetas: casco y escudo en porcentaje y nivel de inteligencia. */
public final class Gauges {

    private Gauges() {
    }

    public static int hullPercent(BattleStack s) {
        return percent(s.getHullPool(), (double) s.getShipCount() * s.getShipClass().getHull());
    }

    public static int shieldPercent(BattleStack s) {
        return percent(s.getShieldPool(), (double) s.getShipCount() * s.getShipClass().getShield());
    }

    private static int percent(double value, double max) {
        if (max <= 0) {
            return 100;
        }
        return (int) Math.max(0, Math.min(100, Math.round(100.0 * value / max)));
    }

    /** Nivel de lo que se sabe de un grupo con esa inteligencia (lo mismo para los propios y los enemigos). */
    public static String knowledgeLabel(double info) {
        return knowledge(info).label();
    }

    public static BattleView.Exposure knowledge(double info) {
        IntelLevel l = IntelLevel.of(info);
        return new BattleView.Exposure(l.label(), l.kind(), l.rank(), l.icon());
    }

    /** Lo que el enemigo sabe de un grupo propio; sin fila todavía, nada (furtivo). */
    public static BattleView.Exposure exposure(Double enemyInfo) {
        return knowledge(enemyInfo == null ? 0 : enemyInfo);
    }
}
