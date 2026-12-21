package com.microgames.fallenempire.battle.dto;

import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import java.util.List;
import java.util.stream.IntStream;

import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.OrderCategory;
import com.microgames.fallenempire.battle.report.RoundReport;

/**
 * Datos de la pantalla de batalla, calculados en el servidor.
 * Solo contiene lo que el jugador puede saber: del enemigo no hay cifras de naves, solo contactos detectados,
 * un indicador general y el número de grupos aún sin detectar ("contacto incierto").
 */
public record BattleView(
        Long battleId,
        Long gameId,
        int turn,                    // turno que se está a punto de resolver (el de las órdenes que se dan ahora)
        boolean finished,
        String resultLabel,          // null mientras la batalla sigue
        String endReasonLabel,
        boolean ordersOpen,
        long secondsToOrders,        // segundos REALES hasta el cierre de órdenes (ya depende de la velocidad actual)
        long orderWindowSeconds,     // segundos REALES que dura una UT completa (barra de progreso)
        double speedFactor,
        SideStats own,
        PlayerTag ownPlayer,         // jugador de cada bando (nombre y avatar), encima de su lado del campo
        PlayerTag enemyPlayer,
        int enemyContacts,           // grupos enemigos con la posición fijada (nivel 1 o 2)
        int undetectedEnemies,       // grupos enemigos sin información calculada todavía (antes del primer turno)
        List<ZoneView> zones,
        List<StackView> stacks,
        List<ReportLine> reports,
        boolean spectator,           // personal viendo una batalla en la que no juega: lo ve todo, sin órdenes
        String viewRole,             // bando desde el que se ve (ATTACKER / DEFENDER)
        StrategyView strategy,       // estrategia del bando propio (y el selector del próximo ciclo)
        StrategyView enemyStrategy,  // la del enemigo: solo para el espectador (null para el jugador)
        String battleType,           // tipo de batalla (BattleGoal), entre los dos jugadores
        String objective,            // objetivo de la batalla, debajo del tipo
        String place,                // lugar de la batalla ("Sector Ardent"), null en las antiguas
        boolean waitingStart,        // pantalla previa: algún bando aún no ha pulsado "Empezar"
        boolean ownReady,            // el bando propio ya ha pulsado "Empezar"
        boolean enemyReady,          // el rival ya ha pulsado "Empezar" (el bot siempre)
        ObjectiveView objectiveState) {   // zona del objetivo y moral; null si la batalla no tiene objetivo

    /**
     * Objetivo y moral. zone: índice de la zona en el eje; holder: quién la controla ("OWN", "ENEMY" o null);
     * capturing: quién la está tomando (mismos valores) y ticksToCapture, las UT que le faltan (null si nadie);
     * captureTicks y moraleLoss: las reglas de la batalla (de su tipo de partida), para la ayuda.
     */
    public record ObjectiveView(String zoneName, int zone, String holder, String capturing, Integer ticksToCapture,
                                int ownMorale, int enemyMorale, int captureTicks, int moraleLoss) {
        public boolean ownHolds() { return "OWN".equals(holder); }
        public boolean enemyHolds() { return "ENEMY".equals(holder); }
    }

    /**
     * Estrategia de un bando: la actual (null antes del primer turno) y hasta qué turno dura, la elegida para el
     * próximo ciclo (null = sigue la actual) y las que se pueden elegir.
     */
    public record StrategyView(String currentName, String currentDescription, int endsAtTurn, Long pendingId,
                               String pendingName, List<StrategyOption> options, boolean canChoose) {
    }

    public record StrategyOption(Long id, String name, String description, int cost, boolean selected) {
    }

    /** Nombre y avatar de un jugador (o del bot) y su papel en la batalla. */
    public record PlayerTag(String name, String icon, String role, String record) {   // record: "12 V · 5 D", null para el bot
    }

    public record SideStats(int supplies, int commandPoints, int ships) {
    }

    /** Zonas ordenadas desde tu reserva hasta la reserva enemiga. */
    /** ownGroups y enemyGroups: las mismas tarjetas, agrupadas por clase (o tamaño) y ordenadas para el mapa. */
    public record ZoneView(String name, List<UnitCard> own, List<UnitCard> enemy,
                           List<CardGroup> ownGroups, List<CardGroup> enemyGroups,
                           ZoneRuler ruler) {             // regla de distancias de la zona (ZoneRulers); null si no hay
        public ZoneView(String name, List<UnitCard> own, List<UnitCard> enemy,
                        List<CardGroup> ownGroups, List<CardGroup> enemyGroups) {
            this(name, own, enemy, ownGroups, enemyGroups, null);
        }
    }

    /**
     * Regla de una zona del mapa, en unidades del eje medidas desde la reserva propia (el borde izquierdo del mapa):
     * dónde empieza, su centro y dónde acaba, su ancho, la distancia de su centro al de la zona de atrás (toRear) y al
     * de la de delante (toFront; null en los extremos) y las marcas de la regla (ticks, en % del ancho de la zona).
     * last: la última zona, que también rotula su final.
     */
    public record ZoneRuler(int start, int center, int end, int width, Integer toRear, Integer toFront,
                            List<RulerTick> ticks, boolean last) {
    }

    /** Marca de la regla: pct, posición en % del ancho de la zona; major, marca larga. */
    public record RulerTick(double pct, boolean major) {
    }

    /** Tarjetas de una zona del mismo tipo: label ("Crucero", "Grupo pequeño", "Últimos contactos") y cuántas naves suman (0 si no se sabe). */
    public record CardGroup(String label, int ships, List<UnitCard> cards) {
    }

    /**
     * Rectángulo de un grupo en el gráfico.
     * Propio: stackId, naves, casco y escudo (%), estado y misión; info = -1.
     * Enemigo: título (clase si está identificado, si no "Grupo pequeño/mediano/grande"), statusLabel = lo que se
     * sabe, detail = número de naves (aproximado o exacto; null si aún no se conoce), naves = 0, porcentajes = -1
     * salvo con información completa, e info = información acumulada (0-100).
     * name: nombre corto del grupo ("CL-3"; en enemigos, un indicativo que no revela nada, "K07").
     * weapons: estado de las dos armas (solo en los propios; vacío en enemigos).
     */
    public record UnitCard(Long stackId, String name, String title, int ships, int hullPercent, int shieldPercent,
                           String statusLabel, String detail, boolean enemy, boolean identified, boolean hasOrder,
                           int info, String statusKind,   // statusKind: color del estado (null en enemigos)
                           List<WeaponView> weapons,
                           Exposure exposure,     // propios: lo que el enemigo sabe de él; enemigos: lo que sabes tú
                           String icon,           // insignia (/images/ships/<icon>.svg): la clase o, con solo contacto, el tamaño
                           Integer position) {    // posición en el eje (0-3000); solo en los propios

        /** Sin posición (enemigos, contactos perdidos). */
        public UnitCard(Long stackId, String name, String title, int ships, int hullPercent, int shieldPercent,
                        String statusLabel, String detail, boolean enemy, boolean identified, boolean hasOrder,
                        int info, String statusKind, List<WeaponView> weapons, Exposure exposure, String icon) {
            this(stackId, name, title, ships, hullPercent, shieldPercent, statusLabel, detail, enemy, identified,
                    hasOrder, info, statusKind, weapons, exposure, icon, null);
        }
    }

    /**
     * Lo que el enemigo sabe de un grupo propio, por niveles: label ("Solo contacto", "Posición fijada",
     * "Identificado", "Número exacto", "Información completa") y kind para el color (contact, position, identified,
     * exact o full).
     */
    /** Exposición de un grupo propio: lo que el enemigo sabe de él, por niveles (1 solo contacto … 5 información completa). */
    public record Exposure(String label, String kind, int level, String icon) {
        public static final int MAX_LEVEL = 5;
    }

    public record StackView(
            Long id,
            String name,                 // nombre corto del grupo ("CL-3")
            String className,
            String zoneName,
            int ships,
            int hullPercent,
            int shieldPercent,
            String statusLabel,
            String statusKind,           // position, mission, transit, returning o retreat (color del estado)
            String missionLabel,         // null si no tiene misión
            List<WeaponView> weapons,    // arma 1 (corta distancia) y arma 2 (distancia)
            Exposure exposure,           // lo que el enemigo sabe de este grupo
            String givenOrder,          // orden ya dada para este turno (null si no hay)
            List<OrderOption> options,   // vacío si no se pueden dar órdenes
            List<TargetOption> targets,
            Details details,
            String silhouette,
            String throttle,             // marcha actual: "Crucero · 75 %", "Postquemadores"...
            int selectedThrottle,        // marcha elegida por el jugador (50, 75 o 100)
            String throttleNote,         // null, o por qué la marcha actual no es la elegida (una orden la fija)
            String sensorMode,           // modo de los sensores: ACTIVE o PASSIVE (SensorMode)
            List<SensorModeOption> sensorModes,
            TacticView tactic,           // táctica activa, la que se está activando y las de su clase
            GroupPanel panel) {          // la tarjeta grande del grupo (se abre al pulsarlo en el mapa)

        /** La misma vista con su tarjeta grande (se construye a partir de esta). */
        public StackView withPanel(GroupPanel p) {
            return new StackView(id, name, className, zoneName, ships, hullPercent, shieldPercent, statusLabel,
                    statusKind, missionLabel, weapons, exposure, givenOrder, options, targets, details, silhouette,
                    throttle, selectedThrottle, throttleNote, sensorMode, sensorModes, tactic, p);
        }
    }

    /**
     * Tarjeta grande del grupo, la que se abre al pulsar un grupo en la batalla (GroupPanelBuilder; muestras en AdminCardSamples): la
     * cabecera (insignia, nombre corto, clase y naves), el escudo y el casco con sus valores, y la sección de los
     * propulsores (marcha, postquemadores y maniobras de emergencia, con el combustible). statusKind da el color de su
     * situación (borde): position (en espera), combat (en combate activo: ActiveCombat.inCombat, el mismo que corta la
     * munición y las bahías de servicio), mission, retreat o transit (en movimiento); la cabecera y los botones activos
     * siguen el tema del jugador.
     */
    public record GroupPanel(String name, String className, int ships, String icon,
                             String statusKind, String statusLabel,
                             long shield, long shieldMax, long hull, long hullMax,
                             Integer position,              // posición en el eje (0-3000): Movement.positionAt; null en las muestras sin ella
                             Exposure exposure,             // lo que el enemigo sabe de este grupo (IntelLevel)
                             boolean activeCombat,          // en combate activo (ActiveCombat.inCombat): el indicador rojo que parpadea
                             String engineName,
                             int throttle,                  // marcha actual: 50, 75 o 100
                             int speed,                     // velocidad actual (marcha o postquemadores): MissionLifecycle
                             boolean afterburnerAvailable,  // su propulsión tiene postquemadores
                             boolean afterburnerOn,
                             boolean emergencyAvailable,    // su propulsión permite las maniobras de emergencia
                             boolean emergencyOn,
                             int fuelPercent,
                             SensorPanel sensors,
                             FireControlPanel fireControl,
                             List<PanelWeapon> weapons,
                             OrderPanel orders,             // tácticas, movimientos y misiones (columna derecha)
                             Long stackId) {                // el grupo (para enviar sus órdenes); null en las muestras

        /** El arma de esa ranura dispara a la pista de ese nombre (botones 1-2-3 de las pistas). */
        public boolean assignedTo(int slot, String channel) {
            return weapons != null && weapons.stream()
                    .anyMatch(w -> w.slot() == slot && channel != null && channel.equals(w.track()));
        }

        /** Marchas que se pueden elegir. */
        public static final List<Integer> THROTTLES = List.of(50, 75, 100);
        /** Con este % de combustible o menos, los botones de postquemadores y maniobras avisan en rojo parpadeante. */
        public static final int FUEL_LOW_PERCENT = 10;
        /** Barra de combustible: verde desde este % (66-100). */
        public static final int FUEL_GREEN_FROM = 66;
        /** Barra de combustible: amarilla desde este % (33-65); por debajo, roja (0-32). */
        public static final int FUEL_YELLOW_FROM = 33;

        /** Color de la barra de combustible: ok (verde), mid (amarillo), low (rojo) o empty (vacío, rojo). */
        public String fuelLevel() {
            return fuelPercent <= 0 ? "empty"
                    : fuelPercent < FUEL_YELLOW_FROM ? "low"
                    : fuelPercent < FUEL_GREEN_FROM ? "mid" : "ok";
        }

        /** Está gastando combustible ahora: postquemadores o maniobras encendidos y le queda (rayas en la barra). */
        public boolean fuelBurning() {
            return fuelPercent > 0 && (afterburnerAvailable && afterburnerOn || emergencyAvailable && emergencyOn);
        }

        /** Las marcas de la barra, donde cambia de color. */
        public List<Integer> fuelMarks() {
            return List.of(FUEL_YELLOW_FROM, FUEL_GREEN_FROM);
        }

        /** Marcas del indicador de exposición: una por nivel de IntelLevel por encima de furtivo (1 … maxRank). */
        public List<Integer> exposureMarks() {
            return IntStream.rangeClosed(1, IntelLevel.maxRank()).boxed().toList();
        }

        /** THROTTLES, para la plantilla. */
        public List<Integer> throttles() {
            return THROTTLES;
        }

        public int shieldPercent() {
            return percent(shield, shieldMax);
        }

        public int hullPercent() {
            return percent(hull, hullMax);
        }

        /** Color del casco según lo que le queda: ok, mid o low. */
        public String hullLevel() {
            int p = hullPercent();
            return p < 30 ? "low" : p < 60 ? "mid" : "ok";
        }

        /** Estado del botón de los postquemadores (fuelState). */
        public String afterburnerState() {
            return fuelState(afterburnerAvailable, afterburnerOn, fuelPercent);
        }

        /** Estado del botón de las maniobras de emergencia (fuelState). */
        public String emergencyState() {
            return fuelState(emergencyAvailable, emergencyOn, fuelPercent);
        }

        /**
         * Estado de un botón que gasta combustible: off (su propulsión no lo tiene), empty (sin combustible: rojo
         * fijo), low (FUEL_LOW_PERCENT o menos: rojo parpadeante), on (encendido: amarillo parpadeante) o ready
         * (apagado y con combustible: verde).
         */
        public static String fuelState(boolean available, boolean on, int fuelPercent) {
            if (!available) {
                return "off";
            }
            if (fuelPercent <= 0) {
                return "empty";
            }
            if (fuelPercent <= FUEL_LOW_PERCENT) {
                return "low";
            }
            return on ? "on" : "ready";
        }

        private static int percent(long value, long max) {
            return max <= 0 ? 0 : (int) Math.round(100.0 * Math.max(0, Math.min(value, max)) / max);
        }
    }

    /**
     * Órdenes de la tarjeta grande (columna derecha): lo que hace ahora, la táctica (TacticView) y las órdenes que
     * puede dar, por sección (OrderCategory: Movimientos y Misiones). open: se le pueden dar órdenes ahora; si no,
     * closedReason dice por qué (espectador, batalla terminada, en misión...).
     */
    public record OrderPanel(String current, String currentDetail, boolean open, String closedReason,
                             TacticView tactic, List<PanelOrder> orders,
                             GroupOps groups) {             // dividir y reforzar (sección Grupos); null si no se muestra

        /** Secciones de órdenes, en este orden (OrderCategory); Grupos va aparte, con dividir y reforzar (GroupOps). */
        public static final List<String> SECTIONS = java.util.Arrays.stream(OrderCategory.values())
                .filter(c -> c != OrderCategory.GROUPS)
                .map(OrderCategory::getLabel).toList();

        /** Secciones del menú (para la plantilla, que no accede a constantes). */
        public List<String> sections() {
            return SECTIONS;
        }

        /** Las órdenes de una sección, en el orden del menú. */
        public List<PanelOrder> inSection(String section) {
            return orders.stream().filter(o -> section.equals(o.option().group())).toList();
        }

        /** La orden marcada (la dada para la próxima UT, o Mantener posición por defecto); null si ninguna. */
        public PanelOrder selected() {
            return orders.stream().filter(o -> o.option().selected()).findFirst().orElse(null);
        }
    }

    /**
     * Una orden de la tarjeta grande: su icono (Font Awesome), sus datos (los mismos que el menú de la batalla) y, si
     * la orden deja elegir el destino, las zonas que se pueden elegir antes de darla (vacío si no; la marcada por
     * defecto es la preferred, o la primera).
     */
    public record PanelOrder(String icon, OrderOption option, List<TargetOption> zones) {
        public PanelOrder {
            zones = zones == null ? List.of() : List.copyOf(zones);
        }

        public PanelOrder(String icon, OrderOption option) {
            this(icon, option, List.of());
        }

        /** Es un reconocimiento (la única orden con escala de misión): elige los sensores en destino. */
        public boolean reconnaissance() {
            return option.missionScale() != null && !option.missionScale().isEmpty();
        }

        /** Es un bombardeo: la lista son grupos enemigos objetivo, no zonas. */
        public boolean strike() {
            return "STRIKE".equals(option.targetKind());
        }

        /** Zona marcada al abrir la ficha: la preferida, o la primera. */
        public Long defaultZone() {
            return zones.stream().filter(TargetOption::preferred).map(TargetOption::id).findFirst()
                    .orElse(zones.isEmpty() ? null : zones.get(0).id());
        }
    }

    /**
     * Sección Grupos de la tarjeta grande: dividir (separa un número de naves en un grupo nuevo, de 1 a todas menos
     * una: SplitRules) y reforzar (la orden reinforceOrderId: se une a otro grupo propio de su clase, en su zona, en
     * posición y sin órdenes: targets). Cada una con si se puede ahora y, si no, por qué.
     */
    public record GroupOps(int ships, boolean splitAvailable, String splitReason, Long reinforceOrderId,
                           boolean reinforceAvailable, String reinforceReason, List<ReinforceTarget> targets) {

        /** Lo menos que se puede separar al dividir. */
        public static final int MIN_SPLIT = com.microgames.fallenempire.battle.orders.SplitRules.MIN_SHIPS;

        /** Lo menos que se puede separar (para la plantilla). */
        public int splitMin() {
            return MIN_SPLIT;
        }

        /** Lo más que se puede separar: todas menos una (el grupo original no queda vacío). */
        public int splitMax() {
            return Math.max(MIN_SPLIT, ships - 1);
        }

        /** Valor inicial del selector: la mitad, redondeada hacia abajo, dentro de los límites. */
        public int splitDefault() {
            return Math.max(MIN_SPLIT, Math.min(splitMax(), ships / 2));
        }
    }

    /** Un grupo propio de la misma clase al que se puede unir: indicativo, naves y zona. */
    public record ReinforceTarget(Long id, String name, int ships, String zone) {
    }

    /**
     * Sensores en la tarjeta grande: nombre del sensor montado, modo elegido (código de SensorMode) y las lecturas de
     * cada modo con la potencia elegida (en el orden de los botones); potencia elegida (código de SensorPower) y las
     * lecturas de cada potencia en Activo (sus botones solo se pulsan en Activo); barrido elegido (código de
     * SensorSweep) y lo que da cada uno; y los valores que no cambian: techo de su frecuencia (y el nivel al que
     * llega), potencia del sensor (100 = referencia), emisión térmica del grupo (sus motores) y las dos
     * sensibilidades del sensor pasivo (emisión que oye a distancia 0; menos, mejor oído). contacts: los enemigos que detecta, de más a menos inteligencia.
     */
    public record SensorPanel(String name, String mode, List<SensorReading> modes, String power,
                              List<SensorReading> powers, String sweep, List<SweepOption> sweeps, int ceiling,
                              String ceilingLevel, int sensorPower, int thermal, int electronicSensitivity,
                              int thermalSensitivity, List<SensorContact> contacts) {

        /** Lo que da el barrido elegido (el primero si no está). */
        public SweepOption currentSweep() {
            return sweeps.stream().filter(w -> w.code().equals(sweep)).findFirst()
                    .orElse(sweeps.isEmpty() ? null : sweeps.get(0));
        }

        /** Si la potencia actúa (sus botones con el estilo normal): solo en Activo; en Pasivo se eligen, pero apagados. */
        public boolean powerActive() {
            return "ACTIVE".equals(mode);
        }

        /**
         * Potencia efectiva de la potencia elegida (la que tendría en Activo). En Pasivo se enseña igual, apagada: es
         * la que se usará al activar.
         */
        public int presetPower() {
            return powers.stream().filter(w -> w.code().equals(power)).findFirst()
                    .map(SensorReading::power).orElse(current() == null ? 0 : current().power());
        }

        /** Lecturas del modo elegido (las del primero si no está). */
        public SensorReading current() {
            return modes.stream().filter(m -> m.code().equals(mode)).findFirst()
                    .orElse(modes.isEmpty() ? null : modes.get(0));
        }

        /** Contactos cuya inteligencia recolecta este grupo (es su mejor observador). */
        public List<SensorContact> gathering() {
            return contacts.stream().filter(SensorContact::gathering).toList();
        }

        /** Contactos cuya inteligencia le llega de otros grupos del bando. */
        public List<SensorContact> sharing() {
            return contacts.stream().filter(k -> !k.gathering()).toList();
        }
    }

    /**
     * Un botón de los sensores (un modo o una potencia) con lo que da en este grupo: emisión electrónica del grupo
     * (Signatures.electronicEmission; 0 en Pasivo), firma de radar (Signatures.radarSignature, igual en todos) y
     * potencia efectiva (la del sensor × el ajuste, en la escala de 100).
     */
    public record SensorReading(String code, String label, String description, int emission, int signature,
                                int power) {
    }

    /**
     * Un botón del barrido del radar (SensorSweep) con lo que da en este grupo: velocidad de escaneo con señal 1 (% del
     * camino al objetivo por UT) y cono (firma que necesita a distancia 0, con la potencia de serie).
     */
    public record SweepOption(String code, String label, String description, int speedPercent, int cone) {
    }

    /**
     * Un enemigo que detectan los sensores del grupo: su código, la inteligencia (0-100), su nivel (IntelLevel) y su
     * tarjeta con lo que ese nivel deja ver (la del mapa; se abre al pulsar el contacto). id: el grupo enemigo (null en
     * las muestras); priority: es el blanco prioritario del grupo (se elige desde la tarjeta del contacto); gathering:
     * este grupo es quien recolecta su inteligencia (el mejor observador del bando: BattleVisibility.bestObserverId);
     * si no, la comparte de otro. signals: la señal bruta de cada canal en el último tick (SignalViews).
     */
    public record SensorContact(Long id, String name, int intel, Exposure level, UnitCard card, boolean priority,
                                boolean gathering, List<SignalView> signals) {
    }

    /**
     * Una fuente de señal de un contacto: el canal, la señal bruta ("×1,84" o "—"), si se capta y si es la que da el
     * objetivo más alto (lead).
     */
    public record SignalView(String label, String value, boolean heard, boolean lead) {
    }

    /**
     * Computadora de tiro del grupo en la tarjeta grande (TrackingFormulas): nombre de la pieza montada, número de
     * pistas, adquisición (lo que gana cada barra por tick), retención (% de la barra que conserva una pista cuyo
     * blanco se pierde), las pistas y el umbral de cada arma (marcas en las barras: dispara desde ahí).
     */
    public record FireControlPanel(String name, int channels, String acquisition, int retentionPercent,
                                   List<TrackView> tracks, List<WeaponMark> marks) {

        /** Estado de una pista: free (sin blanco), ready (alguna arma ya puede disparar) o tracking (rastreando). */
        public String state(TrackView t) {
            if (t.target() == null) {
                return "free";
            }
            return marks.stream().anyMatch(m -> t.percent() >= m.percent()) ? "ready" : "tracking";
        }
    }

    /**
     * Una pista: su nombre (Principal, Prioritaria, Oportunidad), el blanco (null si está libre) y su clase o tamaño,
     * la barra (0-100 %), los ticks que faltan para el umbral más bajo y si el blanco lo fijó el jugador.
     */
    public record TrackView(String channel, String target, String targetClass, int percent, String eta,
                            boolean requested) {
    }

    /**
     * Un arma en la tarjeta grande. kind: weapon (dispara), service (bahía de servicio) o flare (bengalas: no disparan,
     * desvían misiles); role: su papel en texto. stateKind da el color (fire, reload, aim, idle, dry, service, flare).
     * track: la pista a la que dispara (null si ninguna). info: una línea para las que no disparan. Munición por nave
     * (Ammo): magazine de magazineSize en el cargador y reserve de reserveMax en la reserva (reserveMax 0: sin reserva,
     * como las bengalas). reloadTicks: lo que tarda en rellenar el cargador al vaciarse (Weapon.cooldownTurns);
     * turnsToReady: lo que le queda de esa recarga. cadence: ticks entre disparo y disparo (Weapon.cadence).
     */
    public record PanelWeapon(int slot, String name, int mounts, String kind, String role, String state,
                              String stateKind, String target, int turnsToReady, String track, String info,
                              int magazine, int magazineSize, int reserve, int reserveMax, int reloadTicks,
                              double cadence) {

        /** Lleva munición que mostrar (las bahías de servicio no). */
        public boolean hasAmmo() {
            return !"service".equals(kind) && magazineSize > 0;
        }

        /** Munición que le queda en %: la reserva si la tiene; si no, el cargador. */
        public int ammoPercent() {
            if (!hasAmmo()) {
                return -1;
            }
            return reserveMax > 0 ? percentOf(reserve, reserveMax) : percentOf(magazine, magazineSize);
        }

        /** Color de la munición: ok, mid (menos del 30 %), low (menos del 10 %) o empty. */
        public String ammoLevel() {
            int p = ammoPercent();
            return p <= 0 && magazine <= 0 ? "empty" : p < 10 ? "low" : p < 30 ? "mid" : "ok";
        }

        /** La cadencia en texto: "2 por UT" (menor que 1), "1 por UT" o "1 cada 3 UT" (Ammo.shotsPerTurn). */
        public String cadenceLabel() {
            return cadenceLabel(cadence);
        }

        public static String cadenceLabel(double cadence) {
            double c = Math.max(0, Math.round(cadence * 100) / 100.0);
            if (c > 0 && c < 1) {
                return Math.max(1, (int) Math.floor(1 / c + 1e-9)) + " por UT";
            }
            if (c <= 1) {
                return "1 por UT";
            }
            String ticks = c == Math.rint(c) ? String.valueOf((long) c) : String.valueOf(c).replace('.', ',');
            return "1 cada " + ticks + " UT";
        }

        private static int percentOf(int value, int max) {
            return max <= 0 ? 0 : (int) Math.round(100.0 * Math.max(0, Math.min(value, max)) / max);
        }
    }

    /** Umbral de un arma (Weapon.lockThreshold) en % de la barra de pista: su marca en las barras. */
    public record WeaponMark(int slot, String weapon, int percent) {
    }

    /** Un modo de los sensores para elegir en la tarjeta grande. */
    public record SensorModeOption(String code, String label, String description) {
    }

    /**
     * Táctica del grupo: la activa (null si se canceló al elegir otra), la que se está activando con los ticks que le
     * faltan, y las que puede elegir su clase.
     */
    public record TacticView(String activeName, String activeDescription, String pendingName, int ticksLeft,
                             List<TacticOption> options) {
    }

    public record TacticOption(Long id, String name, String description, int activationTicks, boolean active,
                               boolean pending) {
    }

    /**
     * Datos ampliados de un grupo propio: casco y escudo en números (actual y máximo del grupo), regeneración del
     * escudo, blindaje, agilidad, firma, velocidad y sus sensores (tipo, descripción y potencia).
     */
    public record Details(long hull, long hullMax, long shield, long shieldMax, long shieldRegen,
                          int armor, String agility, int signature, int speed,
                          String size, String acquisition, int missileDefense, int shieldHardness,
                          int sensorCeiling,                 // techo de su frecuencia: hasta qué inteligencia llega
                          int sensorCone,                    // cono del radar: firma de grupo que necesita a distancia 0
                          String sensorFrequency,            // frecuencia y velocidad de escaneo (% por UT, Amplio)
                          int sensorEmission,                // emisión: % que sube su propia firma
                          List<SensorRange> sensorRanges,    // objetivo de inteligencia por distancia y tamaño
                          int fuelPercent,                   // combustible de los postquemadores, en %
                          String fuelTankCost,               // suministros que cuesta llenar el depósito del grupo
                          boolean emergencyAvailable,        // su propulsión permite las maniobras de emergencia
                          boolean emergencyOn) {             // las tiene encendidas
    }

    /** Objetivo de inteligencia que dan los sensores a una distancia de referencia, para blancos pequeño, mediano y grande. */
    public record SensorRange(String distance, List<SensorCap> caps) {
    }

    /** kind: nivel que alcanza ese objetivo (IntelLevel.kind), para colorearlo. */
    public record SensorCap(int value, String kind) {
    }

    /** Dato de la ficha de un componente o de una orden: nombre, valor y una explicación corta (puede ser null). */
    public record Fact(String label, String value, String hint) {
    }

    /** Eficacia de un arma a una distancia (0 = misma zona); percent -1 si no llega. */
    public record RangeCell(int distance, int percent) {
    }

    /**
     * Arma de una ranura del grupo propio: tipo, armas por nave, recarga y turnos que faltan para disparar.
     * state: Recargando, Disparando, Fijado, Apuntando o Sin blanco; stateKind: su color (reload, fire, locked, aim o
     * idle); target: nombre del blanco (null si no tiene); ammo: munición (marcador hasta que existan los suministros).
     */
    public record WeaponView(int slot, String name, int mounts, int cooldownTurns, int turnsToReady,
                             String state, String stateKind, String target, String ammo,
                             int damage, int penetration, boolean missile,
                             List<RangeCell> ranges,     // esquive por distancia (unidades, cada 400) contra un blanco de agilidad 1; vacío si no se muestra
                             List<Fact> facts,           // ficha completa del arma; vacía en los enemigos
                             boolean service,            // bahía de servicio: repara, no dispara
                             int ammoPercent,            // munición que le queda (cargador y reserva) en %; -1 si no se muestra
                             int aimPercent,             // fijación sobre su mejor blanco respecto a su umbral, en %; -1 si no apunta
                             List<ChannelView> channels, // pistas de la computadora del grupo y su fijación propia (vacío en enemigos y bahías)
                             List<TargetChoice> choices) {   // blancos que puede seguir, para fijar uno como prioritario (vacío si no se muestra)
    }

    /** Una pista de la computadora de tiro (o la fijación propia del arma): a quién sigue, su barra (% del umbral del arma) y los ticks que le faltan. */
    public record ChannelView(String channel, Long targetId, String target, String targetClass, int percent,
                              String eta) {
    }

    /**
     * Un blanco que el arma puede seguir: indicativo, clase o tamaño, distancia, la pista que ya lo sigue (null si
     * ninguna), su barra respecto al umbral del arma y los ticks que tardaría como prioritario; requested: es el
     * blanco prioritario del grupo.
     */
    public record TargetChoice(Long id, String name, String targetClass, String distance, String channel, int percent,
                               String eta, boolean requested) {
    }

    public record OrderOption(Long orderTypeId, String name, boolean available, String reason, String hint,
                              String targetKind, List<Integer> percents,
                              boolean selected,     // targetKind: null, "ALLY", "ENEMY" o "ZONE"; selected: marcada por defecto (Mantener posición)
                              List<String> missionScale,     // valor y riesgo por porcentaje (reconocimiento); vacío si no aplica
                              List<Fact> facts,              // datos de la orden: naves, destino, duración, enfriamiento...
                              String group,                  // tipo de orden en el menú: Ataque, Acciones, Reconocimiento, Movimiento u Otras
                              List<SpeedOption> speeds) {    // marchas que se pueden elegir (el avance); vacío si no aplica
    }

    /** Marcha que se puede elegir al dar la orden: value 50, 75, 100 o -1 (postquemadores). */
    public record SpeedOption(int value, String label, boolean preferred) {
    }

    /** preferred: opción marcada por defecto en su selector (el reconocimiento, a la zona más lejana). */
    public record TargetOption(Long id, String label, String kind, boolean preferred) {
        public TargetOption(Long id, String label, String kind) {
            this(id, label, kind, false);
        }
    }

    /**
     * Informe de una ronda (las más recientes primero): report = null si es de un formato anterior; live = la ronda en
     * curso, que se va llenando con cada UT.
     */
    public record ReportLine(int round, RoundReport report, boolean live) {
    }
}
