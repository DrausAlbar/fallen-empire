package com.microgames.fallenempire.battle.view;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import com.microgames.fallenempire.battle.mechanics.ammo.Ammo;
import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.combat.TrackingFormulas;
import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ModifierOperation;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.OrderTypeModifier;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;

/**
 * Fichas de la ventana de órdenes y de la tarjeta del grupo: qué hace cada orden y misión, y los datos de cada arma
 * y bahía de servicio (con su tabla de esquive por distancia). Solo lee el catálogo: los modificadores de una orden
 * los da quien llama.
 */
public final class Facts {

    private Facts() {
    }

    /**
     * Datos de una orden para la ventana y la tarjeta de muestra de la administración: naves, destino,
     * duración, enfriamiento, coste y efectos. modifiersOf da los modificadores de la orden (solo se piden para
     * las órdenes que los muestran).
     */
    public static List<BattleView.Fact> orderFacts(OrderType type,
                                              Function<OrderType, List<OrderTypeModifier>> modifiersOf) {
        if (Bombing.is(type)) {
            return bombingFacts(type);
        }
        if (Reconnaissance.is(type)) {
            return reconnaissanceFacts(type);
        }
        List<BattleView.Fact> f = new ArrayList<>();
        OrderBehavior b = type.getBehavior();
        f.add(new BattleView.Fact("Naves", "grupo entero", "Para mandar solo una parte, antes divide el grupo."));
        if (b == OrderBehavior.FALL_BACK) {
            f.add(new BattleView.Fact("Destino", "zona de la retaguardia a elegir", null));
        } else if (type.getZoneOffset() > 0) {
            int max = Math.max(type.getZoneOffset(), type.getMaxZoneOffset());
            f.add(new BattleView.Fact("Destino", (max > type.getZoneOffset() ? type.getZoneOffset() + "–" + max
                    : String.valueOf(max)) + (max == 1 ? " zona" : " zonas") + " adelante", null));
        }
        if (type.getDurationTurns() > 0 && b != OrderBehavior.HOLD) {
            f.add(new BattleView.Fact(type.getZoneOffset() > 0 ? "En destino" : "Duración",
                    ViewText.turnsLabel(type.getDurationTurns()), null));
        }
        if (type.isSpeedChoice()) {
            f.add(new BattleView.Fact("Marcha", "a elegir: 60, 80 o 100 % o los postquemadores",
                    "Más marcha, viaje más corto y más agilidad, pero más firma (se le ve antes)."));
        }
        if (type.getThrottle() > 0) {
            f.add(new BattleView.Fact("Marcha", type.getThrottle() + " % en la ida y en destino (más velocidad y más firma)", null));
        }
        if (type.isAutoReturn()) {
            f.add(new BattleView.Fact("Regreso", MissionLifecycle.stealthyReturn(type)
                    ? "vuelve sigiloso a su marcha; si lo detectan, enciende los postquemadores (más rápido, más firma)"
                    : "vuelve a su zona con los postquemadores (más rápido, más firma)", null));
        }
        f.add(new BattleView.Fact("Enfriamiento", type.getCooldownTurns() > 0
                ? ViewText.turnsLabel(type.getCooldownTurns()) + ", desde que termina" : "ninguno", null));
        for (OrderTypeModifier m : modifiersOf.apply(type)) {
            String stat = statLabel(m.getStat());
            if (stat != null) {
                f.add(new BattleView.Fact(stat, (m.getOperation() == ModifierOperation.MULTIPLY ? "×" : "+")
                        + ViewText.decimal(m.getAmount())
                        + (m.isOnStation() ? " (en destino)" : ""), null));
            }
        }
        return f;
    }

    /** Nombre de una estadística modificable para la ficha de las órdenes. */
    private static String statLabel(ModifierStat stat) {
        return switch (stat) {
            case DAMAGE -> "Daño";
            case PENETRATION -> "Penetración";
            case ACCURACY -> "Precisión";
            case EVASION -> "Evasión";
            case SIGNATURE -> "Firma";
            case THERMAL_EMISSION -> "Emisión térmica";
            case ELECTRONIC_EMISSION -> "Emisión electrónica";
            case SPEED -> "Velocidad";
            case SENSORS -> "Frecuencia de los sensores";
            case ACQUISITION -> "Adquisición";
            case SHIELD_REGEN -> "Regeneración del escudo";
            case TRACKABILITY -> "Facilidad de fijación";
            case TRACKING -> "Seguimiento";
            case INFO_LOSS -> "Pérdida de inteligencia enemiga";
            case REVEAL -> "Emisión al disparar";
            case REACH -> "Alcance de las armas";
            case SENSOR_RANGE -> "Tolerancia del foco de los sensores";
            case FOCUS_FIRE -> "Naves con fuego focalizado";
            case INTEL_TARGET -> "Objetivo de inteligencia (puntos)";
        };
    }

    /** Fichas de la misión de bombardeo: requisitos, objetivo, controles y estados (Bombing). */
    private static List<BattleView.Fact> bombingFacts(OrderType type) {
        List<BattleView.Fact> f = new ArrayList<>();
        f.add(new BattleView.Fact("Naves", "grupo entero", "Para mandar solo una parte, antes divide el grupo."));
        f.add(new BattleView.Fact("Requisitos", "exposición en «" + IntelLevel.STEALTH.label() + "» y "
                + Math.round(Bombing.MIN_FUEL) + " % de combustible",
                "El enemigo no debe verlo y necesita combustible para volver. Debe estar en espera de órdenes."));
        f.add(new BattleView.Fact("Objetivo", "un grupo enemigo con «" + Bombing.TARGET_MIN_LEVEL.label() + "» o más",
                "Lo sigue la pista Objetivo de la computadora de bombardeo."));
        f.add(new BattleView.Fact("Salida", "cuando el torpedo está listo",
                "Recargado y con munición. Mientras tanto la orden sigue en espera y se puede cambiar."));
        f.add(new BattleView.Fact("Destino", "la zona anterior a la del objetivo",
                "Fijada al salir; si el objetivo está en su zona o detrás, ataca desde la suya."));
        f.add(new BattleView.Fact("Controles", "marcha " + Bombing.MISSION_THROTTLE + " %, sensores en pasivo,"
                + " armas bloqueadas", "Las bengalas defienden siempre."));
        f.add(new BattleView.Fact("Si lo detectan", "con «" + Bombing.DETECTED_LEVEL.label() + "» o si le disparan",
                "Marcha al " + Bombing.DETECTED_THROTTLE + " %, puede encender postquemadores y maniobras y combate;"
                        + " solo el torpedo sigue bloqueado. Sigue hacia el objetivo."));
        f.add(new BattleView.Fact("En destino", ViewText.turnsLabel(type.getDurationTurns()),
                "Desbloquea las armas y lanza el torpedo al objetivo; si no puede, a otra pista. Cumplida si lo lanza"
                        + " al objetivo, aunque lo intercepten."));
        f.add(new BattleView.Fact("Vuelta", "al origen al " + Bombing.RETURN_THROTTLE + " %, postquemadores y maniobras",
                "Combate mientras vuelve y los controles quedan libres."));
        f.add(new BattleView.Fact("Cancelar", "sin castigo", "Vuelve a su origen sin enfriamiento."));
        f.add(new BattleView.Fact("Enfriamiento", ViewText.turnsLabel(type.getCooldownTurns()) + ", desde que termina", null));
        return f;
    }

    /** Fichas de la misión de reconocimiento: requisitos, controles y estados (Reconnaissance). */
    private static List<BattleView.Fact> reconnaissanceFacts(OrderType type) {
        List<BattleView.Fact> f = new ArrayList<>();
        f.add(new BattleView.Fact("Naves", "grupo entero", "Para mandar solo una parte, antes divide el grupo."));
        f.add(new BattleView.Fact("Requisitos", "exposición en «" + IntelLevel.STEALTH.label() + "» y "
                + Math.round(Reconnaissance.MIN_FUEL) + " % de combustible",
                "El enemigo no debe verlo y necesita combustible para escapar si lo atacan. Debe estar en espera de órdenes."));
        f.add(new BattleView.Fact("Zona objetivo", "la suya o hacia delante, hasta el primer contacto enemigo",
                "Cuentan los contactos que ves, los recordados y los fantasmas. Sin contactos delante, hasta el final."));
        f.add(new BattleView.Fact("En destino", ViewText.turnsLabel(type.getDurationTurns()),
                "Sensores en el modo que elijas al dar la orden: Pasivo (solo escucha, no se delata) o Activo (radar"
                        + " a potencia baja y enfocado: ve más, pero su emisión puede delatarlo)."));
        f.add(new BattleView.Fact("Controles", "marcha " + type.getThrottle() + " %, sensores en pasivo en el viaje,"
                + " armas bloqueadas", "Los fija la misión hasta que termina: la vuelta empieza al " + Reconnaissance.MISSION_THROTTLE + " % en pasivo, pero ya los puedes cambiar. Las bengalas defienden siempre."));
        f.add(new BattleView.Fact("Si lo detectan", "con «" + Reconnaissance.CANCEL_LEVEL.label() + "» se cancela",
                "Vuelve a su origen al " + MissionLifecycle.CANCELLED_THROTTLE + " % de marcha, con todo bloqueado."));
        f.add(new BattleView.Fact("Si le disparan", "responde esa UT y se retira",
                "Retirada: a la zona anterior a su origen, con postquemadores y maniobras de emergencia, solo bengalas."
                        + " Volviendo de una misión cumplida, solo enciende postquemadores y maniobras."));
        f.add(new BattleView.Fact("Enfriamiento", ViewText.turnsLabel(type.getCooldownTurns()) + ", desde que termina", null));
        return f;
    }

    /** Añade a la ficha del arma lo que necesita de la computadora de tiro del grupo: umbral de pista y fijación propia. */
    public static List<BattleView.Fact> withTracking(List<BattleView.Fact> facts, BattleStack s, ShipClassWeapon slot) {
        Weapon w = slot.getWeapon();
        if (w.isService()) {
            return facts;
        }
        List<BattleView.Fact> f = new ArrayList<>(facts);
        f.add(new BattleView.Fact("Umbral de pista", Math.round(100 * TrackingFormulas.threshold(w.getLockThreshold()))
                + " %", "Dispara a un blanco cuando la pista de la computadora de tiro del grupo sobre él llega a este"
                        + " punto. La computadora (" + acquisitionLabel(s.getShipClass()) + ") sigue a la vez una pista"
                        + " principal, una prioritaria y una de oportunidad."));
        if (TrackingFormulas.needsWeaponLock(w.getLockTicks())) {
            f.add(new BattleView.Fact("Fijación propia", ViewText.decimal(w.getLockTicks()) + " UT con la pista completa",
                    "Además de la pista, el arma fija su blanco antes de cada lanzamiento: se llena antes cuanto mejor"
                            + " es la pista y se gasta al disparar."));
        }
        return f;
    }

    /** Ficha completa de un arma del grupo propio. */
    public static List<BattleView.Fact> weaponFacts(Weapon w, int mounts, int ships) {
        List<BattleView.Fact> f = new ArrayList<>();
        if (w.isService()) {
            return serviceFacts(w, mounts, ships);
        }
        f.add(new BattleView.Fact("Monturas", mounts + " por nave · " + (long) mounts * ships + " en el grupo",
                "Cada montura dispara una vez por andanada y tira su propio dado."));
        f.add(new BattleView.Fact("Daño por impacto", ViewText.decimal(w.getDamage()), null));
        f.add(new BattleView.Fact("Penetración", ViewText.decimal(w.getPenetration()),
                "Frente al blindaje y al escudo: cuanto más alta, más daño pasa del escudo al casco."));
        if (w.isInterceptable()) {
            f.add(new BattleView.Fact("Misil", "impacta seguro si no lo derriban",
                    "Lo pueden interceptar los antiaéreos enemigos y la defensa propia del blanco."));
        } else {
            f.add(new BattleView.Fact("Resolución", ViewText.decimal(w.getResolution()),
                    "Tamaño de nave (firma de serie) contra el que acierta el 75 %: con naves más pequeñas, bastante"
                            + " menos (la mitad deja el 43 %); con más grandes, hasta el 100 %."));
            f.add(new BattleView.Fact("Firma mínima", ViewText.decimal(w.getMinSignature()),
                    "Firma del grupo blanco que necesita: con más firma (más naves, postquemadores, emisión) acierta"
                            + " más, hasta ×" + ViewText.decimal(CombatFormulas.SIGNATURE_BONUS_MAX) + "; con menos, menos."));
            f.add(new BattleView.Fact("Proyectil", ViewText.decimal(w.getProjectileSpeed()),
                    "Velocidad del proyectil: cuanto más lento, más tiempo tiene el blanco para apartarse de lejos."));
            f.add(new BattleView.Fact("Seguimiento", ViewText.decimal(w.getTrackingSpeed()),
                    "Lo que sigue la montura: de cerca, un blanco ágil cruza el visor deprisa y las monturas lentas no lo"
                            + " siguen."));
            f.add(new BattleView.Fact("Distancia ideal", Math.round(CombatFormulas.DISTANCE_STEP_UNITS
                    * CombatFormulas.idealDistance(w.getProjectileSpeed(), w.getTrackingSpeed())) + " u",
                    "Donde menos esquivan sus blancos, sean cuales sean: √(proyectil / seguimiento) - 1 pasos."));
            f.add(new BattleView.Fact("Alcance máximo", w.getRangeUnits() + " u",
                    "Distancia máxima entre su grupo y el blanco, en unidades del eje (el campo mide 3000)."));
        }
        f.add(new BattleView.Fact("Inteligencia mínima", IntelLevel.of(w.getMinIntel()).display(),
                "Inteligencia sobre el blanco que necesita para seguirlo y dispararle."));
        f.add(new BattleView.Fact("Fijación", Math.round(100 * w.getLockThreshold()) + " %",
                "Barra de fijación que necesita para disparar al blanco."));
        f.add(new BattleView.Fact("Recarga", ViewText.turnsLabel(w.getCooldownTurns()),
                w.getCooldownTurns() == 0 ? "Dispara en cada UT." : "UT sin disparar tras cada andanada."));
        if (w.getPreferredSize() != null) {
            f.add(new BattleView.Fact("Blanco preferido", w.getPreferredSize().getLabel(),
                    "Da más peso a los blancos de este tamaño al elegir a quién disparar."));
        }
        if (w.getInterceptCapacity() > 0) {
            f.add(new BattleView.Fact("Intercepción", Ammo.shotsPerTurn(w) + " misiles por montura y UT",
                    "Protege a los grupos de su bando a su alcance. Contra cada misil hace un intento ("
                            + Math.round(100 * CombatFormulas.INTERCEPT_ATTEMPT_CHANCE) + " %) al lanzarse y otro por"
                            + " cada UT de vuelo: cuanto más lejos se lance, más fácil derribarlo. Cada misil atendido"
                            + " ocupa un disparo, que esa UT no dispara."));
        }
        if (w.getEmission() > 0) {
            f.add(new BattleView.Fact("Emisión", ViewText.decimal(w.getEmission()) + " por disparo ("
                    + w.getEmissionType().getLabel().toLowerCase() + ")", "Disparar delata: si el sensor pasivo enemigo "
                    + "oye la andanada, su inteligencia sobre el grupo salta de golpe y luego se pierde poco a poco. "
                    + "Muchas naves disparando emiten mucho; una sola, poco."));
        }
        return f;
    }

    /** Ficha de la bahía de servicio: lo que repara, a quién y cuándo. */
    private static List<BattleView.Fact> serviceFacts(Weapon w, int mounts, int ships) {
        long total = (long) mounts * ships;
        List<BattleView.Fact> f = new ArrayList<>();
        f.add(new BattleView.Fact("Bahías", mounts + " por nave · " + total + " en el grupo", null));
        f.add(new BattleView.Fact("Reparación", "+" + ViewText.decimal(w.getRepairHull()) + " casco y +"
                + ViewText.decimal(w.getRepairShield()) + " escudo por bahía y UT",
                "En el grupo: +" + ViewText.decimal(w.getRepairHull() * total) + " casco y +"
                        + ViewText.decimal(w.getRepairShield() * total) + " escudo por UT."));
        f.add(new BattleView.Fact("A quién", "al grupo propio más dañado de su zona, él incluido",
                "Por porcentaje: el casco al que menos casco le queda y el escudo al que menos escudo; lo que sobra"
                        + " pasa al siguiente."));
        f.add(new BattleView.Fact("Cuándo", "cada UT, tras el combate",
                "Solo si la nave de apoyo y el grupo reparado están en posición (no en viaje ni en misión)."));
        f.add(new BattleView.Fact("Naves perdidas", "no las recupera",
                "Repara el casco de las naves que quedan, como mucho hasta su máximo."));
        f.add(new BattleView.Fact("Suministros", "más adelante", "También repartirá suministros cuando existan."));
        return f;
    }

    /** Computadora de tiro del grupo: "3 pistas · adquisición 0,4". */
    public static String acquisitionLabel(ShipClass c) {
        return c.getTrackChannels() + " pistas · adquisición " + ViewText.decimal(c.getTrackAcquisition());
    }

    /** Distancias (unidades) de la tabla de alcances de la ventana. */
    private static final int RANGE_TABLE_STEP = 400;
    private static final int RANGE_TABLE_MAX = 1600;

    /** Evasión de referencia para la tabla de esquive del arma (un destructor a crucero tiene 1,7; un crucero, 0,4). */
    private static final double REFERENCE_AGILITY = 1.0;

    /**
     * Esquive del arma cada RANGE_TABLE_STEP unidades, de 0 a RANGE_TABLE_MAX, contra un blanco de agilidad
     * REFERENCE_AGILITY; -1 fuera de alcance. Los misiles solo marcan hasta dónde llegan.
     */
    public static List<BattleView.RangeCell> ranges(Weapon w) {
        List<BattleView.RangeCell> cells = new ArrayList<>();
        for (int d = 0; d <= RANGE_TABLE_MAX; d += RANGE_TABLE_STEP) {
            int value = d > w.getRangeUnits() ? -1 : (int) Math.round(100 * CombatFormulas.dodgeFactor(
                    REFERENCE_AGILITY, CombatFormulas.distanceSteps(d), w.getProjectileSpeed(), w.getTrackingSpeed()));
            cells.add(new BattleView.RangeCell(d, value));
        }
        return cells;
    }
}
