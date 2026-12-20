package com.microgames.fallenempire.battle.services;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.combat.ActiveCombat;
import com.microgames.fallenempire.battle.combat.Ammo;
import com.microgames.fallenempire.battle.combat.CombatEngine;
import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.dto.OrderIcons;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.rules.GroupNames;

/**
 * Tarjeta grande de un grupo propio en la batalla (BattleView.GroupPanel), con sus datos reales. Junta piezas
 * separadas: cabecera y vida (de la StackView ya calculada), propulsores, sensores, computadora de tiro, armas y
 * órdenes. Lo que depende de toda la batalla (contactos, pistas, órdenes posibles) llega ya calculado de
 * BattleViewService.
 */
@Component
public class GroupPanelBuilder {

    /** Modos de los sensores, en el orden de sus botones: Pasivo | Activo. */
    static final List<SensorMode> SENSOR_BUTTONS = List.of(SensorMode.PASSIVE, SensorMode.ACTIVE);
    /** Tipo de destino de la orden Reforzar en las opciones del menú (BattleViewService.optionsFor). */
    static final String REINFORCE_TARGET_KIND = "ALLY";

    private final ShipClassWeaponRepository loadouts;
    private final ShipClassEquipmentRepository equipment;

    public GroupPanelBuilder(ShipClassWeaponRepository loadouts, ShipClassEquipmentRepository equipment) {
        this.loadouts = loadouts;
        this.equipment = equipment;
    }

    /** La tarjeta del grupo: v es su StackView; contactos, pistas y órdenes, ya calculados. */
    public BattleView.GroupPanel build(BattleStack s, BattleView.StackView v, int turn, StatResolver stats,
                                       List<BattleView.SensorContact> contacts, List<BattleView.TrackView> tracks,
                                       BattleView.OrderPanel orders) {
        ShipClass c = s.getShipClass();
        BattleView.Details d = v.details();
        List<ShipClassWeapon> slots = loadouts.findByShipClassId(c.getId()).stream()
                .sorted(Comparator.comparingInt(ShipClassWeapon::getSlot)).toList();
        BattleView.FireControlPanel fireControl = fireControl(c, tracks, slots);
        return new BattleView.GroupPanel(v.name(), v.className(), v.ships(), ShipIcons.insignia(c),
                v.statusKind(), v.statusLabel(), d.shield(), d.shieldMax(), d.hull(), d.hullMax(),
                StackManeuvers.positionAt(s, turn), v.exposure(),
                ActiveCombat.inCombat(s, turn), equipmentName(c, EquipmentType.PROPULSION, "Sin propulsión"),
                s.getThrottle(), StackManeuvers.speed(s), c.getAfterburnerSpeed() > 0,
                StackManeuvers.afterburnersOn(s), d.emergencyAvailable(), d.emergencyOn(), d.fuelPercent(),
                sensors(s, stats, contacts), fireControl, weapons(s, v.weapons(), slots, tracks), orders, s.getId());
    }

    // ---------- Sensores ----------

    /** Sensores del grupo: frecuencia, emisión y firma propia con cada modo, y los contactos del bando. */
    BattleView.SensorPanel sensors(BattleStack s, StatResolver stats, List<BattleView.SensorContact> contacts) {
        ShipClass c = s.getShipClass();
        List<BattleView.SensorReading> readings = SENSOR_BUTTONS.stream().map(m -> {
            double frequency = c.getSensorFrequency() * m.speed();
            double emission = Math.max(0, c.getSensorEmission()) * m.emission();
            return new BattleView.SensorReading(m.name(), m.getShortLabel(), m.getDescription(), decimal(frequency),
                    (int) Math.round(100 * frequency * IntelFormulas.FREQUENCY_SCALE), (int) Math.round(emission),
                    (int) Math.round(CombatEngine.detectionSignature(stats, s, m)));
        }).toList();
        return new BattleView.SensorPanel(equipmentName(c, EquipmentType.SENSOR, "Sin sensores"),
                s.getSensorMode().name(), readings, (int) Math.round(c.getSensorFocus()),
                (int) Math.round(c.getSensorAmplitude()), contacts);
    }

    // ---------- Computadora de tiro ----------

    /** Computadora de tiro: pistas, adquisición, retención, las pistas y el umbral de cada arma que dispara. */
    BattleView.FireControlPanel fireControl(ShipClass c, List<BattleView.TrackView> tracks, List<ShipClassWeapon> slots) {
        return new BattleView.FireControlPanel(equipmentName(c, EquipmentType.FIRE_CONTROL, "Computadora de tiro"),
                c.getTrackChannels(), "+" + decimal(c.getTrackAcquisition()),
                (int) Math.round(100 * c.getTrackRetention()), tracks, marks(slots));
    }

    /** Umbral de disparo de cada arma que dispara (las bahías y las bengalas no). */
    static List<BattleView.WeaponMark> marks(List<ShipClassWeapon> slots) {
        return slots.stream().filter(w -> !w.getWeapon().isPassive())
                .map(w -> new BattleView.WeaponMark(w.getSlot(), w.getWeapon().getName(),
                        (int) Math.round(100 * w.getWeapon().getLockThreshold())))
                .toList();
    }

    // ---------- Armas ----------

    /** Armas en el orden de sus ranuras, con su estado (de la StackView), munición, recarga y cadencia. */
    List<BattleView.PanelWeapon> weapons(BattleStack s, List<BattleView.WeaponView> views, List<ShipClassWeapon> slots,
                                         List<BattleView.TrackView> tracks) {
        List<BattleView.PanelWeapon> list = new ArrayList<>();
        for (ShipClassWeapon slot : slots) {
            BattleView.WeaponView wv = views.stream().filter(x -> x.slot() == slot.getSlot()).findFirst().orElse(null);
            if (wv != null) {
                list.add(weapon(s, slot, wv, tracks));
            }
        }
        return list;
    }

    private static BattleView.PanelWeapon weapon(BattleStack s, ShipClassWeapon slot, BattleView.WeaponView wv,
                                                 List<BattleView.TrackView> tracks) {
        Weapon w = slot.getWeapon();
        int n = slot.getSlot();
        int magazineSize = Math.max(1, w.getMagazineSize());
        int reserveMax = Math.max(0, w.getAmmoCapacity());
        int magazine = counted(Ammo.magazine(s, n), magazineSize);
        int reserve = counted(Ammo.reserve(s, n), reserveMax);
        if (w.isService()) {
            return new BattleView.PanelWeapon(n, w.getName(), slot.getMounts(), "service", "Servicio", wv.state(),
                    wv.stateKind(), null, 0, null, "+" + decimal(w.getRepairHull()) + " casco y +"
                            + decimal(w.getRepairShield()) + " escudo por UT, fuera de combate",
                    0, 0, 0, 0, 0, 0);
        }
        if (w.isCountermeasure()) {
            return new BattleView.PanelWeapon(n, w.getName(), slot.getMounts(), "flare", "Bengalas",
                    "dry".equals(wv.stateKind()) ? "Sin bengalas" : "Contra misiles", wv.stateKind(), null, 0, null,
                    "Desvía el " + Math.round(100 * w.getSelfDefense()) + " % de los misiles que le lanzan",
                    magazine, magazineSize, reserve, reserveMax, w.getCooldownTurns(), w.getCadence());
        }
        return new BattleView.PanelWeapon(n, w.getName(), slot.getMounts(), "weapon",
                n == 1 ? "Corta distancia" : "Distancia", wv.state(), wv.stateKind(), wv.target(), wv.turnsToReady(),
                trackOf(wv.target(), tracks), null, magazine, magazineSize, reserve, reserveMax,
                w.getCooldownTurns(), w.getCadence());
    }

    /** Munición contada; -1 (aún sin contar) es el máximo. */
    static int counted(double value, int max) {
        return value < 0 ? max : (int) Math.round(value);
    }

    /** Pista que sigue al blanco del arma (la primera con ese blanco), o null. */
    static String trackOf(String target, List<BattleView.TrackView> tracks) {
        if (target == null) {
            return null;
        }
        return tracks.stream().filter(t -> target.equals(t.target())).map(BattleView.TrackView::channel)
                .findFirst().orElse(null);
    }

    // ---------- Órdenes ----------

    /**
     * Órdenes de la tarjeta: lo que hace ahora (current y detail), la táctica, las órdenes por sección (sin Reforzar,
     * que va en Grupos) y la sección Grupos (dividir con SplitRules y reforzar con su orden y sus candidatos).
     * open: se pueden dar órdenes ahora; si no, closedReason.
     */
    public static BattleView.OrderPanel orders(BattleView.StackView v, Map<Long, String> icons, boolean open,
                                               String closedReason, Optional<String> splitBlocked,
                                               List<BattleStack> reinforceCandidates, String zone) {
        List<BattleView.PanelOrder> list = new ArrayList<>();
        BattleView.OrderOption reinforce = null;
        for (BattleView.OrderOption o : v.options()) {
            if (REINFORCE_TARGET_KIND.equals(o.targetKind())) {
                reinforce = o;
                continue;
            }
            list.add(new BattleView.PanelOrder(icons.getOrDefault(o.orderTypeId(),
                    OrderIcons.DEFAULT), o));
        }
        return new BattleView.OrderPanel(v.statusLabel(), v.missionLabel(), open, open ? null : closedReason,
                v.tactic(), list, groups(v.ships(), open, closedReason, splitBlocked, reinforce, reinforceCandidates, zone));
    }

    /** Sección Grupos: dividir (si se puede ahora) y reforzar (la orden del menú y los grupos a los que unirse). */
    static BattleView.GroupOps groups(int ships, boolean open, String closedReason, Optional<String> splitBlocked,
                                      BattleView.OrderOption reinforce, List<BattleStack> candidates, String zone) {
        String splitReason = !open ? closedReason : splitBlocked.orElse(null);
        List<BattleView.ReinforceTarget> targets = candidates.stream()
                .map(c -> new BattleView.ReinforceTarget(c.getId(), GroupNames.own(c),
                        c.getShipCount(), zone))
                .toList();
        String reinforceReason = !open ? closedReason
                : reinforce == null ? "Reforzar no está disponible ahora."
                : !reinforce.available() ? reinforce.reason() : null;
        return new BattleView.GroupOps(ships, splitReason == null, splitReason,
                reinforce == null ? null : reinforce.orderTypeId(), reinforceReason == null, reinforceReason, targets);
    }

    // ---------- Utilidades ----------

    /** Nombre de la pieza de ese tipo montada en la clase (la primera), o none si no lleva. */
    String equipmentName(ShipClass c, EquipmentType type, String none) {
        return equipment.findByShipClassId(c.getId()).stream()
                .filter(m -> m.getEquipment().getType() == type)
                .map(m -> m.getEquipment().getName())
                .findFirst().orElse(none);
    }

    /** Número con hasta 2 decimales y coma, sin ceros de más. */
    static String decimal(double v) {
        return java.math.BigDecimal.valueOf(Math.round(v * 100) / 100.0).stripTrailingZeros().toPlainString()
                .replace('.', ',');
    }
}
