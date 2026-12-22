package com.microgames.fallenempire.admin;

import com.microgames.fallenempire.battle.view.ShipIcons;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import com.microgames.fallenempire.battle.mechanics.signature.EmissionFormulas;
import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.services.GroupPanelBuilder;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.dto.Exposure;
import com.microgames.fallenempire.battle.dto.FireControlPanel;
import com.microgames.fallenempire.battle.dto.GroupOps;
import com.microgames.fallenempire.battle.dto.GroupPanel;
import com.microgames.fallenempire.battle.dto.OrderOption;
import com.microgames.fallenempire.battle.dto.OrderPanel;
import com.microgames.fallenempire.battle.dto.PanelOrder;
import com.microgames.fallenempire.battle.dto.PanelWeapon;
import com.microgames.fallenempire.battle.dto.ReinforceTarget;
import com.microgames.fallenempire.battle.dto.SensorContact;
import com.microgames.fallenempire.battle.dto.SensorPanel;
import com.microgames.fallenempire.battle.dto.SensorReading;
import com.microgames.fallenempire.battle.dto.TacticOption;
import com.microgames.fallenempire.battle.dto.TacticView;
import com.microgames.fallenempire.battle.dto.TrackView;
import com.microgames.fallenempire.battle.dto.UnitCard;
import com.microgames.fallenempire.battle.dto.WeaponMark;
import com.microgames.fallenempire.battle.dto.WeaponView;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.Tactic;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.SensorSweep;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.TrackingChannel;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.orders.SplitRules;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.TacticRepository;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.rules.GroupNames;
import com.microgames.fallenempire.battle.dto.OrderIcons;
import com.microgames.fallenempire.battle.services.BattleViewService;
import com.microgames.fallenempire.battle.view.OrderOptions;
import com.microgames.fallenempire.battle.mechanics.sensors.SensorPowerFormula;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Tarjetas de muestra para la herramienta de administración: las mismas que salen en el mapa de la batalla
 * (fragments/battle_cards.html), con las clases y las armas reales y datos inventados que recorren todos los estados
 * (estado del grupo, de cada arma, casco, munición y niveles de exposición o de información).
 */
@Service
public class AdminCardSamples {

    /** Estado del grupo (color del borde) y su texto. */
    private static final String[][] STATUSES = {
            { "position", "En posición" },
            { "ordered", "Orden dada: Avance" },
            { "mission", "En misión: Patrullar" },
            { "transit", "En tránsito: Avance" },
            { "returning", "Volviendo: Reconocimiento" },
            { "fallback", "Replegándose" },
            { "retreat", "En retirada" },
    };
    private static final int[] HULL = { 100, 72, 45, 22, 88, 60, 15 };
    private static final int[] SHIELD = { 100, 40, 0, 10, 90, 55, 0 };
    /** Estado de las armas, por turnos: disparando, apuntando, recargando, sin blanco y sin munición. */
    private static final String[] WEAPON_STATES = { "fire", "aim", "reload", "idle", "dry" };
    private static final int[] AMMO = { 100, 64, 28, 8, 0 };
    private static final String[] TARGETS = { "K07", "B42", "R15", null, null };

    /** Niveles de lo que se sabe de un grupo, de furtivo a completo (IntelLevel, como en BattleViewService). */
    private static final Exposure[] LEVELS = java.util.Arrays.stream(IntelLevel.values())
            .map(l -> new Exposure(l.label(), l.kind(), l.rank(), l.icon()))
            .toArray(Exposure[]::new);

    /**
     * Tarjeta grande (rediseño): una por situación del grupo (en espera, en combate, en misión, en retirada y en
     * movimiento), con su marcha, combustible (lleno, medio, bajo, en reserva y vacío) y postquemadores y maniobras
     * encendidos o no, para ver todos los colores de los botones.
     */
    private static final String[][] PANEL_STATUSES = {
            { "position", "En espera" },
            { "combat", "En combate" },
            { "mission", "En misión: Patrullar" },
            { "retreat", "En retirada" },
            { "transit", "En movimiento: Avance" },
    };
    private static final int[] PANEL_THROTTLE = { 75, 100, 50, 100, 75 };
    /** Lo que hace cada muestra, bajo su situación (la lectura «Orden actual»). */
    private static final String[] PANEL_ORDER_DETAIL = {
            "Mantiene su zona", "Orden dada para la próxima UT: Patrulla", "Patrullar · hasta la UT 52",
            "Vuelve a la retaguardia · llega en la UT 41", "Avance · llega en la UT 38" };
    /** Código de la orden ya dada para la próxima UT (sale marcada); null: ninguna. */
    private static final String[] PANEL_GIVEN_ORDER = { null, "PATROL", null, null, null };
    /** Táctica activa y la que se está activando de cada muestra (índice en las de su clase; -1, ninguna). */
    private static final int[] PANEL_TACTIC = { 0, 0, -1, 0, 1 };
    private static final int[] PANEL_TACTIC_PENDING = { -1, 1, -1, -1, -1 };
    /** La que se está activando lleva hecha esta fracción: le falta la activación entre esto. */
    private static final int TACTIC_PENDING_SHARE = 3;
    private static final String BUSY_REASON = "Ocupado: mientras dura su orden solo puede retirarse.";
    /** Las órdenes van con el grupo entero: para mandar solo una parte, primero se divide. */
    private static final List<Integer> WHOLE_GROUP = List.of(100);
    /** Grupos de la misma clase a los que puede unirse cada muestra: naves de cada uno (vacío: ninguno). */
    private static final int[][] PANEL_REINFORCE = { { 5, 2 }, { 3 }, {}, { 6 }, {} };
    /** Zonas de esos grupos en las muestras. */
    private static final String[] REINFORCE_ZONES = { "Vanguardia", "Frente", "Retaguardia" };
    private static final String NO_REINFORCE_TARGET = "No hay otro grupo de su clase en esta zona, en posición y sin órdenes.";
    private static final String RETREAT_REASON = "Se está retirando: no admite órdenes hasta llegar.";
    private static final int[] PANEL_FUEL = { 100, 64, 30, 8, 0 };
    private static final boolean[] PANEL_AFTERBURNER = { false, true, false, true, false };
    private static final boolean[] PANEL_EMERGENCY = { false, false, true, true, false };
    private static final int[] PANEL_SHIELD = { 100, 35, 70, 0, 90 };
    private static final int[] PANEL_HULL = { 100, 58, 85, 22, 95 };
    /** Posición en el eje (0-3000) de cada tarjeta grande de muestra. */
    private static final Integer[] PANEL_POSITION = { 450, 1280, 1500, 2210, 2900 };
    /** Nivel de lo que el enemigo sabe de cada muestra (IntelLevel.rank): de contacto a completo. */
    private static final int[] PANEL_EXPOSURE = { 1, 5, 3, 6, 2 };
    /** En combate activo: el de combate y el que se retira bajo el fuego. */
    private static final boolean[] PANEL_COMBAT = { false, true, false, true, false };
    /** Modo de los sensores de cada muestra. */
    private static final SensorMode[] PANEL_SENSOR = { SensorMode.PASSIVE, SensorMode.ACTIVE, SensorMode.ACTIVE,
            SensorMode.PASSIVE, SensorMode.PASSIVE };
    /** Potencia de los sensores de cada muestra (solo cuenta en las que van en Activo). */
    private static final SensorPower[] PANEL_POWER = { SensorPower.NORMAL, SensorPower.HIGH, SensorPower.LOW,
            SensorPower.NORMAL, SensorPower.NORMAL };
    /** Orden de los botones de modo en la tarjeta: Pasivo | Activo. */
    private static final List<SensorMode> SENSOR_BUTTONS = List.of(SensorMode.PASSIVE, SensorMode.ACTIVE);

    private final ShipClassRepository classes;
    private final ShipClassWeaponRepository loadouts;
    private final ShipClassEquipmentRepository equipment;
    private final TacticRepository tactics;
    private final OrderTypeRepository orderTypes;
    private final BattleViewService battleView;

    public AdminCardSamples(ShipClassRepository classes, ShipClassWeaponRepository loadouts,
                            ShipClassEquipmentRepository equipment, TacticRepository tactics,
                            OrderTypeRepository orderTypes, BattleViewService battleView) {
        this.classes = classes;
        this.loadouts = loadouts;
        this.equipment = equipment;
        this.tactics = tactics;
        this.orderTypes = orderTypes;
        this.battleView = battleView;
    }

    /** Tarjetas grandes de muestra (rediseño): una por situación, cada una de una clase distinta. */
    @Transactional(readOnly = true)
    public List<GroupPanel> panels() {
        List<ShipClass> all = sortedClasses();
        List<OrderType> menu = orderTypes.findAll().stream().filter(OrderType::isPlayerSelectable)
                .filter(BattleRules::orderEnabled).sorted(BattleRules.MENU_ORDER).toList();
        List<GroupPanel> panels = new ArrayList<>();
        for (int i = 0; i < PANEL_STATUSES.length && !all.isEmpty(); i++) {
            ShipClass c = all.get(i % all.size());
            int ships = 4 + 3 * i;
            long shieldMax = (long) c.getShield() * ships;
            long hullMax = (long) c.getHull() * ships;
            FireControlPanel fc = fireControl(c, PANEL_CONTACTS[i], i);
            panels.add(new GroupPanel(GroupNames.abbreviation(c) + "-" + (i + 1), c.getName(), ships,
                    ShipIcons.insignia(c), PANEL_STATUSES[i][0], PANEL_STATUSES[i][1],
                    shieldMax * PANEL_SHIELD[i] / 100, shieldMax, hullMax * PANEL_HULL[i] / 100, hullMax, PANEL_POSITION[i],
                    LEVELS[PANEL_EXPOSURE[i] % LEVELS.length], PANEL_COMBAT[i], engineName(c), PANEL_THROTTLE[i],
                    sampleSpeed(c, PANEL_THROTTLE[i], PANEL_AFTERBURNER[i] && PANEL_FUEL[i] > 0),
                    c.getAfterburnerSpeed() > 0, PANEL_AFTERBURNER[i], c.isEmergencyManeuvers(), PANEL_EMERGENCY[i],
                    PANEL_FUEL[i], sensors(c, PANEL_SENSOR[i], PANEL_POWER[i], PANEL_CONTACTS[i], ships,
                    PANEL_THROTTLE[i], PANEL_AFTERBURNER[i] && PANEL_FUEL[i] > 0),
                    fc, panelWeapons(c, fc, i), orders(c, i, ships, menu), null));
        }
        return panels;
    }

    /**
     * Órdenes de la muestra: las del menú que admite la clase. En espera y en combate se pueden dar todas; en misión
     * y en movimiento solo la retirada (las demás salen bloqueadas para ver por qué); en retirada, ninguna.
     */
    private OrderPanel orders(ShipClass c, int sample, int ships, List<OrderType> menu) {
        String status = PANEL_STATUSES[sample][0];
        boolean open = !"retreat".equals(status);
        boolean busy = !"position".equals(status) && !"combat".equals(status);
        String given = PANEL_GIVEN_ORDER[sample];
        List<PanelOrder> list = new ArrayList<>();
        for (OrderType type : menu) {
            if (!allows(type, c) || type.getBehavior() == OrderBehavior.REINFORCE) {   // reforzar va en Grupos
                continue;
            }
            boolean withdraw = type.getBehavior() == OrderBehavior.WITHDRAW;
            boolean available = !busy || withdraw;
            boolean selected = given != null ? given.equals(type.getCode())
                    : !busy && type.getBehavior() == OrderBehavior.HOLD;
            list.add(new PanelOrder(OrderIcons.of(type), new OrderOption(type.getId(),
                    type.getName(), available, available ? null : BUSY_REASON, sampleHint(type),
                    type.getBehavior() == OrderBehavior.FALL_BACK ? "ZONE" : null, WHOLE_GROUP, selected,
                    List.of(), battleView.orderFacts(type), OrderOptions.groupLabel(type), List.of())));
        }
        return new OrderPanel(PANEL_STATUSES[sample][1], PANEL_ORDER_DETAIL[sample], open,
                open ? null : RETREAT_REASON, tactic(c, sample), list, groups(c, sample, ships, open, busy, reinforceId(menu)));
    }

    /**
     * Dividir y reforzar de la muestra. Se puede dividir con 2 naves o más y sin otra orden en curso; reforzar, si
     * además hay grupos de su clase (PANEL_REINFORCE). Ocupado o en retirada, ninguna de las dos.
     */
    private static GroupOps groups(ShipClass c, int sample, int ships, boolean open, boolean busy,
                                              Long reinforceId) {
        String blocked = !open ? RETREAT_REASON : busy ? BUSY_REASON : null;
        List<ReinforceTarget> targets = new ArrayList<>();
        int[] others = PANEL_REINFORCE[sample];
        for (int k = 0; k < others.length; k++) {
            targets.add(new ReinforceTarget((long) (sample * 10 + k + 1),
                    GroupNames.abbreviation(c) + "-" + (PANEL_STATUSES.length + sample + k + 1), others[k],
                    REINFORCE_ZONES[sample % REINFORCE_ZONES.length]));   // reforzar: solo en su zona
        }
        String splitReason = blocked != null ? blocked
                : ships <= SplitRules.MIN_SHIPS ? SplitRules.TOO_SMALL : null;
        String reinforceReason = blocked != null ? blocked : targets.isEmpty() ? NO_REINFORCE_TARGET : null;
        return new GroupOps(ships, splitReason == null, splitReason, reinforceId, reinforceReason == null,
                reinforceReason, targets);
    }

    /** Id de la orden Reforzar en el menú (null si no se ofrece). */
    private static Long reinforceId(List<OrderType> menu) {
        return menu.stream().filter(t -> t.getBehavior() == OrderBehavior.REINFORCE).map(OrderType::getId)
                .findFirst().orElse(null);
    }

    /** La orden admite la clase (sin clases permitidas, todas). Por id: allowedClasses es perezosa. */
    private static boolean allows(OrderType type, ShipClass c) {
        return type.getAllowedClasses().isEmpty()
                || type.getAllowedClasses().stream().anyMatch(a -> a.getId().equals(c.getId()));
    }

    /**
     * Qué hace la orden, en corto. En la batalla el texto lo da BattleViewService con la posición real del grupo
     * (destino, tiempos de viaje); aquí no la hay.
     */
    private static String sampleHint(OrderType type) {
        return switch (type.getBehavior()) {
            case HOLD -> "Se queda en su zona y combate.";
            case FALL_BACK -> "Retrocede a la zona elegida a velocidad normal, combatiendo. No se puede cancelar.";
            case WITHDRAW -> "Cancela lo que esté haciendo y vuelve a la retaguardia.";
            case REINFORCE -> "Se une a otro grupo de su clase en esta zona: suman naves, casco y escudo.";
            default -> type.isSpeedChoice() ? "Avanza hacia el enemigo, combatiendo por el camino."
                    : "Misión: sale con la parte del grupo elegida y vuelve al terminar.";
        };
    }

    /**
     * Táctica de la muestra: las de su clase; según la muestra, la primera activa, la segunda activándose o ninguna
     * (PANEL_TACTIC: índice de la activa, -1 ninguna; PANEL_TACTIC_PENDING: índice de la que se activa, -1 ninguna).
     */
    private TacticView tactic(ShipClass c, int sample) {
        List<Tactic> ofClass = tactics.findByShipClassIdOrderByIdAsc(c.getId());
        int active = PANEL_TACTIC[sample] < ofClass.size() ? PANEL_TACTIC[sample] : -1;
        int pending = PANEL_TACTIC_PENDING[sample] < ofClass.size() ? PANEL_TACTIC_PENDING[sample] : -1;
        List<TacticOption> options = new ArrayList<>();
        for (int k = 0; k < ofClass.size(); k++) {
            Tactic t = ofClass.get(k);
            options.add(new TacticOption(t.getId(), t.getName(), t.getDescription(), t.getActivationTicks(),
                    k == active, k == pending));
        }
        Tactic on = active >= 0 ? ofClass.get(active) : null;
        Tactic next = pending >= 0 ? ofClass.get(pending) : null;
        return new TacticView(on == null ? null : on.getName(), on == null ? null : on.getDescription(),
                next == null ? null : next.getName(),
                next == null ? 0 : Math.max(1, next.getActivationTicks() / TACTIC_PENDING_SHARE), options);
    }

    /**
     * Velocidad de la muestra, como MissionLifecycle sin modificadores: la de los postquemadores si van encendidos (y
     * la clase los tiene); si no, la de la clase por su marcha.
     */
    private static int sampleSpeed(ShipClass c, int throttle, boolean afterburner) {
        if (afterburner && c.getAfterburnerSpeed() > 0) {
            return c.getAfterburnerSpeed();
        }
        return Math.max(1, (int) Math.floor(c.getSpeed() * throttle / 100.0));
    }

    /** Emisión térmica de la muestra, como Signatures.thermalEmission sin modificadores ni tránsito. */
    private static double sampleThermal(ShipClass c, int ships, int throttle, boolean afterburner) {
        double motion = afterburner && c.getAfterburnerSpeed() > 0 ? c.getAfterburnerThermal()
                : EmissionFormulas.throttleFactor(throttle, Throttle.CRUISE_THROTTLE);
        return EmissionFormulas.groupThermal(c.getThermalEmission(), motion, 1.0, ships);
    }

    /** Emisión electrónica de la muestra con ese modo y potencia, como Signatures.electronicEmission sin modificadores. */
    private static double sampleElectronic(ShipClass c, int ships, SensorMode mode, SensorPower power) {
        return EmissionFormulas.groupElectronic(c.getSensorEmission(), mode.emission(),
                SensorPowerFormula.effective(c, mode, power), 1.0, ships);
    }

    /**
     * Sensores de la muestra: los de la clase, con las lecturas de cada modo (con la potencia de la muestra) y de cada
     * potencia en Activo (GroupPanelBuilder.reading) con su emisión electrónica, la firma de radar y la térmica.
     */
    private SensorPanel sensors(ShipClass c, SensorMode mode, SensorPower power, int contacts, int ships,
                                           int throttle, boolean afterburner) {
        double signature = c.getSignature() * IntelFormulas.groupFactor(ships);
        List<SensorReading> modes = SENSOR_BUTTONS.stream()
                .map(m -> GroupPanelBuilder.reading(c, m, power, m.name(), m.getShortLabel(), m.getDescription(),
                        signature, sampleElectronic(c, ships, m, power)))
                .toList();
        List<SensorReading> powers = GroupPanelBuilder.POWER_BUTTONS.stream()
                .map(p -> GroupPanelBuilder.reading(c, SensorMode.ACTIVE, p, p.name(), p.getLabel(), p.getDescription(),
                        signature, sampleElectronic(c, ships, SensorMode.ACTIVE, p)))
                .toList();
        return GroupPanelBuilder.sensorPanel(equipmentName(c, EquipmentType.SENSOR, "Sin sensores"), c, mode, modes,
                power, powers, SensorSweep.WIDE,
                sampleThermal(c, ships, throttle, afterburner), contacts(contacts));
    }

    /** Barra de cada pista de muestra (Principal, Prioritaria, Oportunidad), según la muestra. */
    private static final int[][] TRACK_BARS = { { 0, 0, 0 }, { 100, 62, 35 }, { 78, 20, 0 }, { 45, 90, 12 }, { 30, 0, 0 } };
    /** Ticks de pista por cada punto que falta (para el texto de lo que tarda, aproximado). */
    private static final double TRACK_TICKS_PER_PERCENT = 0.12;

    /**
     * Computadora de tiro de la muestra: la de la clase (pistas, adquisición y retención), sus pistas con los primeros
     * contactos como blancos (libres si no hay) y el umbral de cada arma como marca.
     */
    private FireControlPanel fireControl(ShipClass c, int contacts, int sample) {
        List<WeaponMark> marks = slots(c).stream().filter(w -> !w.getWeapon().isPassive())
                .map(w -> new WeaponMark(w.getSlot(), w.getWeapon().getName(),
                        (int) Math.round(100 * w.getWeapon().getLockThreshold())))
                .toList();
        int lowest = marks.stream().mapToInt(WeaponMark::percent).min().orElse(100);
        List<TrackView> tracks = new ArrayList<>();
        List<TrackingChannel> pool = c.getTrackTypes();   // las de su computadora de tiro (al menos una en la muestra)
        if (pool.isEmpty()) {
            pool = List.of(TrackingChannel.PRINCIPAL);
        }
        int[] bars = TRACK_BARS[sample % TRACK_BARS.length];
        for (int k = 0; k < pool.size(); k++) {
            int bar = k < bars.length ? bars[k] : 0;
            boolean free = k >= contacts || bar == 0;
            int left = Math.max(0, lowest - bar);
            tracks.add(new TrackView(pool.get(k).getLabel(), free ? null : CONTACT_TAGS[k % CONTACT_TAGS.length],
                    free ? null : (k == 0 ? "Crucero" : k == 1 ? "Grupo mediano" : "Caza ligero"), free ? 0 : bar,
                    free || left == 0 ? "" : Math.max(1, (int) Math.ceil(left * TRACK_TICKS_PER_PERCENT)) + " t",
                    !free && k == 1 && sample == 3));
        }
        return new FireControlPanel(equipmentName(c, EquipmentType.FIRE_CONTROL, "Computadora de tiro"),
                c.getTrackChannels(), "+" + decimal(c.getTrackAcquisition()),
                (int) Math.round(100 * c.getTrackRetention()), tracks, marks);
    }

    /**
     * Armas de la muestra, en el orden de sus ranuras: las que disparan van a una pista con blanco (repartidas según la
     * muestra) y su estado sale de esa pista (lista: disparando o recargando; si no, apuntando); sin pista, sin blanco.
     * Las bahías de servicio y las bengalas no disparan: llevan una línea de información.
     */
    private List<PanelWeapon> panelWeapons(ShipClass c, FireControlPanel fc, int sample) {
        List<TrackView> targeted = fc.tracks().stream().filter(t -> t.target() != null).toList();
        List<PanelWeapon> list = new ArrayList<>();
        int k = 0;
        for (ShipClassWeapon slot : slots(c)) {
            Weapon w = slot.getWeapon();
            int ammo = AMMO[(slot.getSlot() + sample) % AMMO.length];   // % de munición de la muestra
            int magazineSize = Math.max(1, w.getMagazineSize());
            int reserveMax = Math.max(0, w.getAmmoCapacity());
            int reserve = reserveMax * ammo / 100;
            // con reserva, el cargador va lleno salvo cuando todo se acaba; sin reserva (bengalas), es lo que queda
            int magazine = reserveMax > 0 ? (ammo == 0 ? 0 : Math.max(1, magazineSize - sample % magazineSize))
                    : magazineSize * ammo / 100;
            if (w.isService()) {
                list.add(new PanelWeapon(slot.getSlot(), w.getName(), slot.getMounts(), "service",
                        "Servicio", "Repara y reabastece tras el combate", "service", null, 0, null,
                        "+" + decimal(w.getRepairHull()) + " casco y +" + decimal(w.getRepairShield())
                                + " escudo por tick, fuera de combate", 0, 0, 0, 0, 0, 0));
                continue;
            }
            if (w.isCountermeasure()) {
                list.add(new PanelWeapon(slot.getSlot(), w.getName(), slot.getMounts(), "flare",
                        "Bengalas", magazine == 0 ? "Sin bengalas" : "Contra misiles", magazine == 0 ? "dry" : "flare",
                        null, 0, null,
                        "Desvía el " + Math.round(100 * w.getSelfDefense()) + " % de los misiles que le lanzan",
                        magazine, magazineSize, reserve, reserveMax, w.getCooldownTurns(), w.getCadence()));
                continue;
            }
            String role = slot.getSlot() == 1 ? "Corta distancia" : "Distancia";
            TrackView t = targeted.isEmpty() ? null : targeted.get((k + sample) % targeted.size());
            k++;
            int threshold = (int) Math.round(100 * w.getLockThreshold());
            String state;
            String kind;
            int toReady = 0;
            if (ammo == 0) {
                state = "Sin munición";
                kind = "dry";
            } else if (t == null) {
                state = "Sin blanco";
                kind = "idle";
            } else if (t.percent() >= threshold) {
                boolean reloading = (slot.getSlot() + sample) % 2 == 0;
                toReady = reloading ? Math.max(1, w.getCooldownTurns() / 2) : 0;
                state = reloading ? "Recargando" : "Disparando";
                kind = reloading ? "reload" : "fire";
                if (reloading) {
                    magazine = 0;   // recargando: el cargador se está llenando desde la reserva
                }
            } else {
                state = "Apuntando " + Math.round(100.0 * t.percent() / Math.max(1, threshold)) + " %";
                kind = "aim";
            }
            list.add(new PanelWeapon(slot.getSlot(), w.getName(), slot.getMounts(), "weapon", role, state,
                    kind, t == null ? null : t.target(), toReady, t == null ? null : t.channel(), null,
                    magazine, magazineSize, reserve, reserveMax, w.getCooldownTurns(), w.getCadence()));
        }
        return list;
    }

    /** Contactos de cada muestra: distinto número para ver cómo pasan a la fila siguiente. */
    private static final int[] PANEL_CONTACTS = { 0, 3, 6, 9, 2 };
    /** Inteligencia de los contactos de muestra, de más a menos (recorre todos los niveles). */
    private static final int[] CONTACT_INTEL = { 97, 91, 84, 72, 63, 48, 41, 27, 21 };
    private static final String[] CONTACT_TAGS = { "K07", "B42", "R15", "M03", "T88", "Q21", "Z51", "H19", "V64" };

    /**
     * Los n primeros contactos de muestra, con el nivel que da su inteligencia (IntelLevel.of) y la tarjeta con lo
     * que ese nivel deja ver de él (enemySample).
     */
    /** En las muestras, uno de cada tantos contactos lo recolecta el propio grupo; los demás son compartidos. */
    private static final int CONTACT_GATHERING_EVERY = 3;

    private List<SensorContact> contacts(int n) {
        List<ShipClass> all = sortedClasses();
        List<SensorContact> list = new ArrayList<>();
        for (int i = 0; i < n && !all.isEmpty(); i++) {
            IntelLevel l = IntelLevel.of(CONTACT_INTEL[i]);
            list.add(new SensorContact(null, CONTACT_TAGS[i], CONTACT_INTEL[i],
                    new Exposure(l.label(), l.kind(), l.rank(), l.icon()),
                    enemySample(all.get((i * 3 + 1) % all.size()), l.rank(), CONTACT_TAGS[i], CONTACT_INTEL[i]), false,
                    i % CONTACT_GATHERING_EVERY == 0, com.microgames.fallenempire.battle.services.SignalViews.sample()));
        }
        return list;
    }

    /** Número con hasta 2 decimales y coma, sin ceros de más (3 → "3", 1,5 → "1,5"). */
    private static String decimal(double v) {
        return java.math.BigDecimal.valueOf(Math.round(v * 100) / 100.0).stripTrailingZeros().toPlainString()
                .replace('.', ',');
    }

    /** Nombre de la propulsión montada en la clase. */
    private String engineName(ShipClass c) {
        return equipmentName(c, EquipmentType.PROPULSION, "Sin propulsión");
    }

    /** Nombre de la pieza de ese tipo montada en la clase (la primera, si lleva varias), o none si no lleva. */
    private String equipmentName(ShipClass c, EquipmentType type, String none) {
        return equipment.findByShipClassId(c.getId()).stream()
                .filter(m -> m.getEquipment().getType() == type)
                .map(m -> m.getEquipment().getName())
                .findFirst().orElse(none);
    }

    /** Un grupo propio de cada clase, cada uno en un estado distinto. */
    @Transactional(readOnly = true)
    public List<UnitCard> own() {
        List<UnitCard> cards = new ArrayList<>();
        int i = 0;
        for (ShipClass c : sortedClasses()) {
            String[] status = STATUSES[i % STATUSES.length];
            List<WeaponView> weapons = new ArrayList<>();
            for (ShipClassWeapon slot : slots(c)) {
                int k = (i + slot.getSlot() - 1) % WEAPON_STATES.length;
                weapons.add(ownWeapon(slot, k));
            }
            cards.add(new UnitCard((long) -(i + 1), GroupNames.abbreviation(c) + "-" + (i + 1), c.getName(),
                    2 + 3 * i, HULL[i % HULL.length], SHIELD[i % SHIELD.length], status[1], null, false, true,
                    "ordered".equals(status[0]), -1, status[0], weapons, LEVELS[i % LEVELS.length],
                    ShipIcons.insignia(c), 450 + 137 * i));
            i++;
        }
        return cards;
    }

    /** Un grupo enemigo por nivel de información, de solo contacto a información completa, y un contacto perdido. */
    @Transactional(readOnly = true)
    public List<UnitCard> enemy() {
        List<ShipClass> all = sortedClasses();
        List<UnitCard> cards = new ArrayList<>();
        if (all.isEmpty()) {
            return cards;
        }
        String[] tags = { "K07", "B42", "R15", "M03", "T88", "Q21" };
        int[] info = { 24, 47, 66, 84, 92, 97 };
        for (int level = 1; level <= IntelLevel.maxRank(); level++) {
            cards.add(enemySample(all.get((level * 2) % all.size()), level, tags[level - 1], info[level - 1]));
        }
        ShipClass ghost = all.get(0);
        cards.add(new UnitCard(null, "Z51", ghost.getName(), 0, -1, -1, "Contacto perdido",
                "Último contacto: hace 3 turnos · ≈ 30–40 naves (hace 5 t)", true, false, false, -1, null, List.of(),
                new Exposure("Contacto perdido", "lost", 0, "fa-ghost"), ShipIcons.insignia(ghost)));
        return cards;
    }

    /** Lo que se sabe de un grupo enemigo de muestra en cada nivel de inteligencia (por nivel, desde Contacto). */
    private static final String[] ENEMY_DETAILS = { "firma ≈ 3100–6200", "firma 4800",
            "firma 4800 · ≈ 9–12 naves · velocidad 55", "firma 4800 · ≈ 10–11 naves · velocidad 55",
            "firma 4800 · 10 naves · velocidad 55", "firma 4800 · 10 naves · velocidad 55" };

    /**
     * Tarjeta de un grupo enemigo de muestra con lo que deja ver su nivel de inteligencia (IntelLevel.rank, desde 1):
     * el tamaño desde Posicionando, la clase desde Escaneando, casco y escudo desde Evaluando y las armas en Completado.
     */
    private UnitCard enemySample(ShipClass c, int level, String tag, int info) {
        int last = IntelLevel.maxRank();
        level = Math.max(1, Math.min(level, last));
        boolean sizeKnown = level >= IntelLevel.POSITIONING.rank();
        boolean classKnown = level >= IntelLevel.SCANNING.rank();
        boolean status = level >= IntelLevel.EVALUATING.rank();
        List<WeaponView> weapons = new ArrayList<>();
        if (level == last) {
            for (ShipClassWeapon slot : slots(c)) {
                weapons.add(new WeaponView(slot.getSlot(), slot.getWeapon().getName(), slot.getMounts(),
                        slot.getWeapon().getCooldownTurns(), slot.getSlot() == 1 ? 0 : 2, null, null, null, null,
                        0, 0, slot.getWeapon().isInterceptable(), List.of(), List.of(),
                        slot.getWeapon().isService(), -1, -1, List.of(), List.of()));
            }
        }
        String size = c.getSize() == null ? "?" : c.getSize().getLabel();
        return new UnitCard(null, tag, classKnown ? c.getName() : sizeKnown ? "Grupo " + size : "Contacto",
                0, status ? 64 : -1, status ? 35 : -1, LEVELS[level].label(),
                ENEMY_DETAILS[Math.min(level, ENEMY_DETAILS.length) - 1], true, classKnown, false, info, null, weapons,
                LEVELS[level],
                classKnown ? ShipIcons.insignia(c) : sizeKnown ? ShipIcons.contact(c) : ShipIcons.UNKNOWN_CONTACT);
    }

    private WeaponView ownWeapon(ShipClassWeapon slot, int k) {
        boolean service = slot.getWeapon().isService();
        boolean flare = slot.getWeapon().isCountermeasure();
        String kind = service ? (k == 4 ? "dry" : "service") : flare ? (k == 4 ? "dry" : "flare") : WEAPON_STATES[k];
        int turnsToReady = "reload".equals(kind) ? Math.max(1, slot.getWeapon().getCooldownTurns()) : 0;
        String state = switch (kind) {
            case "fire" -> "Disparando";
            case "aim" -> "Apuntando 60 %";
            case "reload" -> "Recargando";
            case "dry" -> "Sin munición";
            case "service" -> "Repara tras el combate";
            case "flare" -> "Contra misiles: desvía " + Math.round(100 * slot.getWeapon().getSelfDefense()) + " %";
            default -> "Sin blanco";
        };
        String target = service || flare ? null : TARGETS[k];
        int ammo = AMMO[k];
        int capacity = slot.getWeapon().getAmmoCapacity();
        String ammoLabel = (ammo == 0 ? 0 : 1) + "/" + Math.max(1, slot.getWeapon().getMagazineSize()) + " · "
                + Math.round(capacity * ammo / 100.0);
        return new WeaponView(slot.getSlot(), slot.getWeapon().getName(), slot.getMounts(),
                slot.getWeapon().getCooldownTurns(), turnsToReady, state, kind, target, ammoLabel, 0, 0,
                slot.getWeapon().isInterceptable(), List.of(), List.of(), service, ammo, "aim".equals(kind) ? 60 : -1,
                List.of(), List.of());
    }

    private List<ShipClass> sortedClasses() {
        return classes.findAll().stream().filter(c -> !c.isColoniesOnly())   // las del modo colonias no entran
                .sorted(Comparator.comparing(ShipClass::getId)).toList();
    }

    private List<ShipClassWeapon> slots(ShipClass c) {
        return loadouts.findByShipClassId(c.getId()).stream()
                .sorted(Comparator.comparingInt(ShipClassWeapon::getSlot)).toList();
    }
}
