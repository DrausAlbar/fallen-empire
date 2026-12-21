package com.microgames.fallenempire.battle.services;

import java.util.List;
import java.util.Locale;

import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.IntelChannel;

/**
 * Fuentes de señal de un contacto para su tarjeta pequeña: la señal bruta que captó el bando en el último tick por
 * cada canal (BattleVisibility, CombatEngine.recordSignals), marcando el que dio el objetivo más alto. Para el
 * equilibrio: es el valor tal cual, sin convertir a inteligencia.
 */
public final class SignalViews {

    /** Por debajo, el canal no capta nada (la señal es 0 si el sensor no llega). */
    private static final double HEARD_MIN = 1e-6;

    private SignalViews() {
    }

    /** Los cinco canales en orden fijo: radar, electrónico, térmico, bulto de la zona y disparos. */
    static List<BattleView.SignalView> of(BattleVisibility v) {
        IntelChannel lead = v.getDetectedBy();
        return List.of(
                view(IntelChannel.RADAR, "Firma (radar)", v.getRadarSignal(), lead),
                view(IntelChannel.ELECTRONIC, "Emisión electrónica", v.getElectronicSignal(), lead),
                view(IntelChannel.THERMAL, "Emisión térmica", v.getThermalSignal(), lead),
                view(IntelChannel.ZONE, "Bulto de la zona", v.getZoneSignal(), lead),
                view(IntelChannel.FIRE, "Disparos", v.getFireSignal(), lead));
    }

    /** Muestra para la herramienta: térmica la que manda, radar de apoyo y el resto sin señal. */
    public static List<BattleView.SignalView> sample() {
        return List.of(
                view(IntelChannel.RADAR, "Firma (radar)", 0.62, IntelChannel.THERMAL),
                view(IntelChannel.ELECTRONIC, "Emisión electrónica", 0, IntelChannel.THERMAL),
                view(IntelChannel.THERMAL, "Emisión térmica", 1.84, IntelChannel.THERMAL),
                view(IntelChannel.ZONE, "Bulto de la zona", 0.35, IntelChannel.THERMAL),
                view(IntelChannel.FIRE, "Disparos", 0, IntelChannel.THERMAL));
    }

    private static BattleView.SignalView view(IntelChannel channel, String label, double signal, IntelChannel lead) {
        boolean heard = signal > HEARD_MIN;
        return new BattleView.SignalView(label, heard ? value(signal) : "—", heard, heard && channel == lead);
    }

    /** "×1,84": la señal con dos decimales. */
    static String value(double signal) {
        return "×" + String.format(Locale.ROOT, "%.2f", signal).replace('.', ',');
    }
}
