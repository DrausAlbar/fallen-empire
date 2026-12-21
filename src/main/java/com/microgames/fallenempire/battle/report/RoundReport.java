package com.microgames.fallenempire.battle.report;

import java.util.List;

import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Informe de una ronda para un bando, tal como se guarda (JSON en BattleTurnLog.summaryAttacker / summaryDefender) y
 * se muestra. Se rehace en cada UT de la ronda (RoundReportBuilder.add): la ronda en curso se ve en vivo.
 * Solo contiene lo que sabe el bando que lo lee: del enemigo, lo que permite su inteligencia.
 *
 * @param lastTurn       último UT sumado
 * @param own            balance propio de la ronda
 * @param enemy          balance enemigo de la ronda (solo lo confirmado)
 * @param ownTotals      pérdidas propias de toda la batalla al terminar el último UT
 * @param enemyTotals    pérdidas enemigas confirmadas de toda la batalla
 * @param uts            UT de la ronda con hechos clave o avisos nuevos, en orden
 * @param activeWarnings avisos vigentes al terminar el último UT (se repiten en la ronda mientras duren)
 * @param combat         combate de cada grupo propio en la ronda
 * @param missions       misiones cumplidas, fallidas, canceladas o anuladas
 * @param orders         órdenes dadas por el jugador y las que no se pudieron cumplir
 * @param result         final de la batalla (null si sigue)
 */
public record RoundReport(int round, int lastTurn, SideBalance own, SideBalance enemy,
                          BattleTotals ownTotals, BattleTotals enemyTotals, List<UtEntry> uts,
                          List<ReportItem> activeWarnings, List<GroupCombat> combat, List<MissionLine> missions,
                          List<OrderEntry> orders, String result) {

    public RoundReport {
        own = own == null ? SideBalance.EMPTY : own;
        enemy = enemy == null ? SideBalance.EMPTY : enemy;
        ownTotals = ownTotals == null ? BattleTotals.EMPTY : ownTotals;
        enemyTotals = enemyTotals == null ? BattleTotals.EMPTY : enemyTotals;
        uts = uts == null ? List.of() : uts;
        activeWarnings = activeWarnings == null ? List.of() : activeWarnings;
        combat = combat == null ? List.of() : combat;
        missions = missions == null ? List.of() : missions;
        orders = orders == null ? List.of() : orders;
    }

    /** Lo que pasa de esta ronda a la siguiente: las pérdidas de la batalla y los avisos vigentes. */
    public Carry carry() {
        return new Carry(ownTotals, enemyTotals, activeWarnings);
    }

    /** Cómo ve el jugador un tick: su UT dentro de la ronda, como en el marcador ("UT 12"). */
    public static String utLabel(int turn) {
        return "UT " + ((Math.max(1, turn) - 1) % BattleRules.TICKS_PER_ROUND + 1);
    }

    /** UT de la ronda, el más reciente primero (para la vista por UT). */
    public List<UtEntry> utsNewestFirst() {
        return uts.reversed();
    }

    /** Hechos clave de toda la ronda, en orden. */
    public List<TimedItem> facts() {
        return uts.stream().flatMap(u -> u.facts().stream().map(f -> new TimedItem(u.turn(), f))).toList();
    }

    /** Sin nada que contar: ni pérdidas, ni hechos, ni avisos, ni combate, ni misiones, ni órdenes. */
    public boolean quiet() {
        return own.isEmpty() && enemy.isEmpty() && uts.isEmpty() && activeWarnings.isEmpty() && combat.isEmpty()
                && missions.isEmpty() && orders.isEmpty() && result == null;
    }

    // ---------- Piezas ----------

    /** Lo que se arrastra de un UT al siguiente. */
    public record Carry(BattleTotals own, BattleTotals enemy, List<ReportItem> activeWarnings) {
        public static final Carry EMPTY = new Carry(BattleTotals.EMPTY, BattleTotals.EMPTY, List.of());

        public Carry {
            own = own == null ? BattleTotals.EMPTY : own;
            enemy = enemy == null ? BattleTotals.EMPTY : enemy;
            activeWarnings = activeWarnings == null ? List.of() : activeWarnings;
        }
    }

    /**
     * Balance de un bando en un periodo. Destruidas, su valor, grupos aniquilados, naves que emprenden la retirada y
     * moral perdida se suman; dañadas y en estado crítico son las del final del periodo.
     */
    public record SideBalance(int shipsDestroyed, long valueDestroyed, int groupsDestroyed, int shipsDamaged,
                              int shipsCritical, int shipsRetreated, long moraleLost, List<ClassCount> byClass) {
        public static final SideBalance EMPTY = new SideBalance(0, 0, 0, 0, 0, 0, 0, List.of());

        public SideBalance {
            byClass = byClass == null ? List.of() : byClass;
        }

        public boolean isEmpty() {
            return shipsDestroyed == 0 && groupsDestroyed == 0 && shipsDamaged == 0 && shipsRetreated == 0
                    && moraleLost == 0;
        }
    }

    /** Naves destruidas de una clase ("Clase desconocida" si no se sabe) y su valor. */
    public record ClassCount(String className, int ships, long value) {
    }

    /**
     * Pérdidas de toda la batalla. fleetValue = valor de la flota que queda (solo en la propia; 0 en la enemiga, que no
     * se conoce).
     */
    public record BattleTotals(int shipsDestroyed, long valueDestroyed, long fleetValue) {
        public static final BattleTotals EMPTY = new BattleTotals(0, 0, 0);

        /** Porcentaje del valor de la flota inicial perdido (0 si no se conoce la flota). */
        public int percentLost() {
            long initial = valueDestroyed + fleetValue;
            return fleetValue <= 0 || initial <= 0 ? 0 : (int) Math.round(100.0 * valueDestroyed / initial);
        }
    }

    /** Un UT con algo que contar: sus hechos clave y los avisos que aparecen en él. */
    public record UtEntry(int turn, List<ReportItem> facts, List<ReportItem> warnings) {
        public UtEntry {
            facts = facts == null ? List.of() : facts;
            warnings = warnings == null ? List.of() : warnings;
        }
    }

    /**
     * Un hecho o un aviso. key identifica un aviso entre UT (para saber si es nuevo); kind decide icono y color
     * (loss, kill, retreat, mission-ok, mission-fail, mission-cancel, objective, end, critical, ammo, fuel).
     */
    public record ReportItem(String key, String kind, String text) {
    }

    /** Un hecho con el UT en que pasó. */
    public record TimedItem(int turn, ReportItem item) {
    }

    /** Combate de un grupo propio: lo que disparó, lo que recibió y los misiles de un lado y otro. */
    public record GroupCombat(String name, String className, int shipsLost, boolean destroyed,
                              List<FireLine> fired, List<FireLine> received,
                              MissileCount missilesOut, MissileCount missilesIn) {
        public GroupCombat {
            fired = fired == null ? List.of() : fired;
            received = received == null ? List.of() : received;
            missilesOut = missilesOut == null ? MissileCount.EMPTY : missilesOut;
            missilesIn = missilesIn == null ? MissileCount.EMPTY : missilesIn;
        }

        public long shots() {
            return fired.stream().mapToLong(FireLine::shots).sum();
        }

        public long hits() {
            return fired.stream().mapToLong(FireLine::hits).sum();
        }

        /** Daño hecho: lo que quitó al escudo y al casco de sus blancos. */
        public long damageDealt() {
            return fired.stream().mapToLong(FireLine::damage).sum();
        }

        /** Daño recibido: lo que le quitaron al escudo y al casco. */
        public long damageReceived() {
            return received.stream().mapToLong(FireLine::damage).sum();
        }

        /** Eficacia: daño hecho por disparo (0 si no disparó). */
        public long efficiency() {
            long shots = shots();
            return shots == 0 ? 0 : Math.round((double) damageDealt() / shots);
        }
    }

    /**
     * Fuego entre un grupo propio y otro, con un arma: el otro como se le conoce (indicativo o "Desconocido", su clase
     * si se sabe), disparos, impactos y a dónde fue el daño del blanco: escudo, lo que paró el blindaje y casco.
     */
    public record FireLine(String other, String otherClass, String weapon, long shots, long hits, long shield,
                           long armor, long hull) {
        public long damage() {
            return shield + hull;
        }
    }

    /** Misiles: lanzados, derribados por los antiaéreos, desviados por las bengalas e impactos. */
    public record MissileCount(long launched, long shotDown, long flared, long hits) {
        public static final MissileCount EMPTY = new MissileCount(0, 0, 0, 0);

        public boolean isEmpty() {
            return launched == 0;
        }

        public MissileCount plus(MissileCount o) {
            return new MissileCount(launched + o.launched, shotDown + o.shotDown, flared + o.flared, hits + o.hits);
        }
    }

    /**
     * Una misión que termina sin seguir su curso normal o que se cumple: resultado (Cumplida, Fallida, Cancelada o
     * Anulada), motivo y consecuencia. kind: mission-ok, mission-fail o mission-cancel.
     */
    public record MissionLine(int turn, String group, String mission, String outcome, String reason,
                              String consequence, String kind) {
    }

    /** Una orden: la dada por el jugador (rejected null) o la que no se pudo cumplir, con el motivo. */
    public record OrderEntry(int turn, String group, String order, String rejected) {
    }
}
