package com.microgames.fallenempire.battle.combat;

import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import com.microgames.fallenempire.battle.missions.common.Retreat;
import com.microgames.fallenempire.battle.mechanics.propulsion.Afterburners;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.catalog;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.shipClass;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.side;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.slot;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.stack;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.weapon;
import static com.microgames.fallenempire.testsupport.GoldenFiles.decimals;
import static com.microgames.fallenempire.testsupport.GoldenFiles.num;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Random;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.EmissionType;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.MovementMode;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;
import com.microgames.fallenempire.battle.maneuvers.ManeuverEvent;
import com.microgames.fallenempire.battle.missions.common.MissionOutcome;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.rules.ZoneGeometry;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.report.BattleTurnLogData;

/**
 * La batalla de las huellas (reestructuración, fase 0): dos flotas fijas de 7 clases, con misiles, antiaéreos,
 * bengalas, bahías de servicio, munición limitada, un reconocimiento y un bombardeo. Se resuelve tick a tick con
 * CombatEngine y las secuelas puras de las misiones (lo que hace BattleTurnService tras el combate, sin BD); las líneas
 * de cada bando avanzan a mano cada ADVANCE_EVERY ticks. Cada instancia monta la batalla entera (las entidades son
 * mutables).
 *
 * run() devuelve el volcado de la huella del combate (CombatGoldenTest); run(listener) además entrega cada tick lo que
 * necesita el informe de la ronda (ReportGoldenTest): grupos tras el combate, naves antes, sucesos de maniobra y
 * órdenes efectivas.
 */
public final class GoldenBattle {

    /** Semilla de la batalla: el generador de cada tick es Random(SEED * 1_000_003 + tick), como BattleTurnService. */
    public static final long SEED = 20_261_221L;
    private static final int MAX_TICKS = 300;
    /** Cada cuántos ticks avanza una zona la línea de cada bando (hasta su frente). */
    private static final int ADVANCE_EVERY = 20;
    private static final int ATTACKER_FRONT = 4;
    private static final int DEFENDER_FRONT = 5;

    /**
     * Lo de un tick que necesita el informe. stacks: los grupos que entraron al combate (los destruidos siguen con 0
     * naves); shipsBefore y missions: naves y misión al empezar el tick; visibilities: tras el combate.
     */
    public record Tick(int turn, TurnReport report, List<BattleStack> stacks, Map<Long, Integer> shipsBefore,
                       Map<Long, String> missions, List<BattleVisibility> visibilities, List<ManeuverEvent> maneuvers,
                       List<BattleTurnLogData.OrderLine> orders, List<ShipClassWeapon> loadouts,
                       List<BattleAcquisition> acquisitions) {
    }

    private final CombatEngine engine = new CombatEngine();
    private final ZoneGeometry geometry = ZoneGeometry.STANDARD;
    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);
    private final List<ShipClassWeapon> loadouts = new ArrayList<>();
    private final List<BattleStack> stacks = new ArrayList<>();
    private List<BattleVisibility> visibilities = new ArrayList<>();
    private List<BattleAcquisition> acquisitions = new ArrayList<>();
    private final StringBuilder out = new StringBuilder();

    /** Huella del combate. */
    public String run() {
        run(t -> { });
        return out.toString();
    }

    /** Resuelve la batalla entregando cada tick al oyente (y dejando la huella del combate en run()). */
    public void run(Consumer<Tick> listener) {
        setUp();
        CombatCatalog cat = catalog(loadouts);
        for (int turn = 1; turn <= MAX_TICKS; turn++) {
            List<BattleStack> fighting = List.copyOf(stacks);
            Map<Long, Integer> shipsBefore = new LinkedHashMap<>();
            Map<Long, String> missions = new HashMap<>();
            for (BattleStack s : fighting) {
                shipsBefore.put(s.getId(), s.getShipCount());
                if (s.getMissionOrder() != null) {
                    missions.put(s.getId(), s.getMissionOrder().getName());
                }
            }
            List<BattleTurnLogData.OrderLine> orders = orderLines(turn);
            List<ManeuverEvent> maneuvers = new ArrayList<>();
            if (turn == 1) {
                for (BattleStack s : fighting) {
                    if (s.getMissionOrder() != null) {
                        maneuvers.add(new ManeuverEvent(ManeuverEvent.Type.MISSION_STARTED, s.getId(), null));
                    }
                }
            }

            Random rng = new Random(SEED * 1_000_003L + turn);
            CombatState st = new CombatState(turn, BattleRules.TICKS_PER_PHASE, List.of(attacker, defender),
                    stacks, visibilities, acquisitions, List.of());
            TurnReport report = engine.resolve(st, cat, rng);
            visibilities = new ArrayList<>(st.visibilities());
            acquisitions = new ArrayList<>(st.acquisitions());
            List<BattleVisibility> seen = List.copyOf(visibilities);
            removeDestroyed(st);
            maneuvers.addAll(aftermath(report, turn));
            scriptedAdvance(turn);
            dump(report);
            listener.accept(new Tick(turn, report, fighting, shipsBefore, missions, seen, maneuvers, orders,
                    List.copyOf(loadouts), List.copyOf(acquisitions)));
            if (report.finished()) {
                break;
            }
        }
    }

    /**
     * Órdenes efectivas al empezar el tick, como las anota BattleTurnService: las misiones del tick 1 las pidió el
     * jugador; después, el que sigue en misión continúa y el resto mantiene posición.
     */
    private List<BattleTurnLogData.OrderLine> orderLines(int turn) {
        List<BattleTurnLogData.OrderLine> lines = new ArrayList<>();
        for (BattleStack s : stacks) {
            boolean onMission = s.getMissionPhase() != MissionPhase.NONE;
            if (turn == 1 && onMission) {
                lines.add(new BattleTurnLogData.OrderLine(s.getId(), s.getMissionOrder().getCode(), 100, "PLAYER",
                        null, s.getMissionTargetId()));
            } else if (onMission) {
                lines.add(new BattleTurnLogData.OrderLine(s.getId(), "CONTINUE", 100, "DEFAULT", null, null));
            } else {
                lines.add(new BattleTurnLogData.OrderLine(s.getId(), "HOLD", 100, "DEFAULT", null, null));
            }
        }
        return lines;
    }

    // ---------- Flotas ----------

    /** Las dos flotas de la huella, sin misiones lanzadas (TurnGoldenTest las lanza con órdenes). */
    public record Fleet(BattleSide attacker, BattleSide defender, List<ShipClassWeapon> loadouts,
                        List<BattleStack> stacks) {
    }

    /** Flotas nuevas (las entidades son mutables: cada llamada crea las suyas). */
    public static Fleet fleet() {
        GoldenBattle b = new GoldenBattle();
        b.buildFleet();
        return new Fleet(b.attacker, b.defender, b.loadouts, b.stacks);
    }

    private void setUp() {
        buildFleet();
        BattleStack scout = byId(15L);
        BattleStack bomber = byId(11L);
        BattleStack target = byId(23L);
        launch(scout, reconnaissance(), 6);
        bomber.setMissionTargetId(target.getId());
        launch(bomber, bombing(), Bombing.destination(bomber, target.getZoneIndex()));
    }

    private BattleStack byId(long id) {
        return stacks.stream().filter(s -> s.getId() == id).findFirst().orElseThrow();
    }

    private void buildFleet() {
        attacker.setSupplies(2000);
        defender.setSupplies(2000);

        Weapon autocannon = gun(1L, "AUTOCANNON", 21, 4, 1, 6, 10, 20, ShipSize.SMALL);
        Weapon lightMissile = missile(2L, "LIGHT_MISSILE", 89, 30, 2, 25, ShipSize.MEDIUM);
        Weapon assault = gun(3L, "ASSAULT_CANNON", 34, 10, 1, 12, 8, 16, ShipSize.SMALL);
        Weapon torpedo = missile(4L, Bombing.STRIKE_WEAPON_CODE, 377, 90, 1, 40, ShipSize.LARGE);
        torpedo.setAmmoCapacity(2);
        Weapon antiAir = gun(5L, "ANTI_AIR", 21, 5, 1, 6, 12, 24, ShipSize.SMALL);
        antiAir.setInterceptCapacity(1);
        Weapon heavyCannon = gun(6L, "HEAVY_CANNON", 144, 40, 2, 25, 5, 2.5, ShipSize.MEDIUM);
        heavyCannon.setCooldownTurns(1);
        Weapon mediumCannon = gun(7L, "MEDIUM_CANNON", 55, 25, 2, 25, 6, 3, ShipSize.MEDIUM);
        Weapon secondary = gun(8L, "SECONDARY_BATTERY", 55, 25, 2, 15, 6, 3, ShipSize.SMALL);
        Weapon mainBattery = gun(9L, "MAIN_BATTERY", 610, 120, 4, 80, 2, 1, ShipSize.LARGE);
        mainBattery.setCooldownTurns(2);
        mainBattery.setAmmoCapacity(30);
        Weapon heavyBattery = gun(10L, "HEAVY_BATTERY", 233, 70, 4, 60, 2, 1, ShipSize.LARGE);
        heavyBattery.setCooldownTurns(1);
        Weapon flares = flares(11L, 0.5, 3);
        Weapon bay = serviceBay(12L);

        ShipClass light = ship(1L, "LIGHT_FIGHTER", 120, 60, 5, 10, 1000, 2.0, 150, 3.0, ShipSize.SMALL);
        ShipClass heavy = ship(2L, "HEAVY_FIGHTER", 240, 120, 10, 15, 1000, 1.5, 120, 3.0, ShipSize.SMALL);
        ShipClass destroyer = ship(3L, "DESTROYER", 960, 600, 30, 30, 1500, 1.0, 80, 2.0, ShipSize.MEDIUM);
        ShipClass cruiser = ship(4L, "CRUISER", 1560, 1000, 50, 50, 2000, 0.8, 60, 1.0, ShipSize.MEDIUM);
        ShipClass battleship = ship(5L, "BATTLESHIP", 4080, 1800, 90, 100, 2500, 0.6, 40, 0.75, ShipSize.LARGE);
        ShipClass capital = ship(6L, "CAPITAL", 2520, 3600, 60, 80, 3000, 0.6, 50, 0.8, ShipSize.LARGE);
        ShipClass support = ship(7L, "SUPPORT_SHIP", 1200, 800, 20, 60, 1200, 0.6, 60, 1.2, ShipSize.MEDIUM);
        capital.setShieldRegen(40);
        support.setSensorElectronicSensitivity(40);
        support.setSensorThermalSensitivity(40);

        loadouts.addAll(List.of(
                slot(light, 1, autocannon, 2), slot(light, 2, lightMissile, 1), slot(light, 3, flares, 1),
                slot(heavy, 1, assault, 2), slot(heavy, 2, torpedo, 1), slot(heavy, 3, flares, 1),
                slot(destroyer, 1, antiAir, 4), slot(destroyer, 2, heavyCannon, 2),
                slot(cruiser, 1, mediumCannon, 2), slot(cruiser, 2, mainBattery, 2),
                slot(battleship, 1, secondary, 4), slot(battleship, 2, mainBattery, 3),
                slot(capital, 1, secondary, 4), slot(capital, 2, heavyBattery, 2), slot(capital, 3, bay, 1),
                slot(support, 1, antiAir, 2), slot(support, 2, bay, 2)));

        // Atacante (sube el índice): línea en 1-2.
        stacks.add(stack(10L, attacker, light, 2, 16));
        BattleStack bomber = stack(11L, attacker, heavy, 1, 10);
        stacks.add(bomber);
        stacks.add(stack(12L, attacker, destroyer, 2, 5));
        stacks.add(stack(13L, attacker, battleship, 1, 2));
        BattleStack tender = stack(14L, attacker, support, 1, 2);
        tender.setHullPool(tender.getHullPool() * 0.7);
        stacks.add(tender);
        BattleStack scout = stack(15L, attacker, light, 2, 2);
        stacks.add(scout);
        // Defensor (baja el índice): línea en 6-8.
        stacks.add(stack(20L, defender, cruiser, 6, 3));
        stacks.add(stack(21L, defender, destroyer, 6, 4));
        BattleStack screen = stack(22L, defender, light, 6, 10);
        screen.setShieldPool(screen.getShieldPool() * 0.5);
        stacks.add(screen);
        BattleStack target = stack(23L, defender, battleship, 7, 1);
        stacks.add(target);
        stacks.add(stack(24L, defender, capital, 8, 1));
    }

    /** Como OrderExecutionService.launch, sin los modificadores de la orden (no los tiene ninguna de estas). */
    private void launch(BattleStack s, OrderType type, int destination) {
        s.setAfterburners(false);
        s.setEmergencyManeuvers(false);
        int travel = geometry.travelTurnsFrom(Movement.position(s, geometry), destination,
                Throttle.missionSpeed(s, type, null));
        MissionLifecycle.startMission(s, type, destination, travel, 1);
    }

    private static OrderType reconnaissance() {
        OrderType o = mission(Reconnaissance.ORDER_CODE, OrderBehavior.RECONNAISSANCE, Reconnaissance.STATION_TICKS,
                Reconnaissance.MISSION_THROTTLE);
        o.setCooldownTurns(Reconnaissance.COOLDOWN_TICKS);
        return o;
    }

    private static OrderType bombing() {
        OrderType o = mission(Bombing.ORDER_CODE, OrderBehavior.BOMBING, Bombing.STRIKE_TICKS,
                Bombing.MISSION_THROTTLE);
        o.setCooldownTurns(Bombing.COOLDOWN_TICKS);
        return o;
    }

    private static OrderType mission(String code, OrderBehavior behavior, int duration, int throttle) {
        OrderType o = new OrderType();
        o.setCode(code);
        o.setName(code);
        o.setBehavior(behavior);
        o.setMovementMode(MovementMode.TRANSIT);
        o.setDurationTurns(duration);
        o.setAutoReturn(true);
        o.setThrottle(throttle);
        return o;
    }

    private static ShipClass ship(long id, String code, int hull, int shield, int armor, int signature,
                                  int sensors, double acquisition, int speed, double maneuverability,
                                  ShipSize size) {
        ShipClass c = shipClass(id, code, hull, shield, armor, signature, sensors, acquisition);
        c.setSpeed(speed);
        c.setManeuverability(maneuverability);
        c.setSize(size);
        c.setThermalEmission(signature * 2.0);
        c.setSensorEmission(30);
        c.setSensorPower(100);
        c.setSensorElectronicSensitivity(20);
        c.setSensorThermalSensitivity(20);
        return c;
    }

    /** Cañón con perfil de puntería: resolución, velocidad del proyectil y giro (como WEAPON_PROFILES). */
    private static Weapon gun(long id, String code, double damage, double penetration, int range,
                              double resolution, double projectileSpeed, double turnRate, ShipSize preferred) {
        Weapon w = weapon(id, code, damage, penetration, range);
        w.setResolution(resolution);
        w.setProjectileSpeed(projectileSpeed);
        w.setTrackingSpeed(turnRate);
        w.setLockThreshold(0.6);
        w.setPreferredSize(preferred);
        w.setMinIntel(IntelLevel.ANALYZING.threshold());
        w.setEmission(10);
        w.setEmissionType(EmissionType.THERMAL);
        w.setAmmoCapacity(200);
        return w;
    }

    private static Weapon missile(long id, String code, double damage, double penetration, int range,
                                  double resolution, ShipSize preferred) {
        Weapon w = weapon(id, code, damage, penetration, range);
        w.setInterceptable(true);
        w.setResolution(resolution);
        w.setMissileSpeed(4);
        w.setLockTicks(2);
        w.setLockThreshold(0.7);
        w.setPreferredSize(preferred);
        w.setMinIntel(IntelLevel.ANALYZING.threshold());
        w.setEmission(20);
        w.setEmissionType(EmissionType.ELECTRONIC);
        w.setAmmoCapacity(12);
        w.setCooldownTurns(1);
        return w;
    }

    private static Weapon flares(long id, double chance, int magazine) {
        Weapon w = weapon(id, "FLARES", 0, 0, 0);
        w.setSelfDefense(chance);
        w.setMagazineSize(magazine);
        w.setAmmoCapacity(0);
        return w;
    }

    private static Weapon serviceBay(long id) {
        Weapon w = weapon(id, "SERVICE_BAY", 0, 0, 0);
        w.setRepairHull(60);
        w.setRepairShield(60);
        w.setRangeUnits(450);
        return w;
    }

    // ---------- Entre ticks (lo puro de BattleTurnService, pasos 5 y 6) ----------

    /** Los grupos destruidos y lo que cuelga de ellos desaparecen (BattleTurnService.persistCombat). */
    private void removeDestroyed(CombatState st) {
        Set<BattleStack> dead = new HashSet<>(st.destroyedStacks());
        stacks.removeIf(s -> dead.contains(s) || s.getShipCount() <= 0);
        visibilities.removeIf(v -> !stacks.contains(v.getTargetStack()));
        acquisitions.removeIf(a -> !stacks.contains(a.getAttackerStack()) || !stacks.contains(a.getTargetStack()));
    }

    /**
     * Secuelas de las misiones, en el orden de BattleTurnService (sin enfriamientos ni modificadores). Devuelve los
     * sucesos que anotaría OrderExecutionService para el informe.
     */
    private List<ManeuverEvent> aftermath(TurnReport report, int turn) {
        List<ManeuverEvent> events = new ArrayList<>();
        for (BattleStack s : stacks) {
            Long id = s.getId();
            if (report.failedMissionStackIds().contains(id) && s.getMissionPhase() != MissionPhase.NONE) {
                Retreat.cancelMission(s, turn, geometry);
                events.add(new ManeuverEvent(ManeuverEvent.Type.MISSION_FAILED, id, null));
            }
        }
        for (BattleStack s : stacks) {
            if (report.cancelledMissionStackIds().contains(s.getId()) && MissionLifecycle.canCancelMission(s)) {
                MissionLifecycle.cancelToOrigin(s, turn, geometry);
                events.add(new ManeuverEvent(ManeuverEvent.Type.MISSION_ABORTED, s.getId(), null));
            }
        }
        for (BattleStack s : stacks) {
            if (report.afterburnerReturnStackIds().contains(s.getId())) {
                Afterburners.igniteAfterburners(s, turn, geometry);
            }
        }
        for (BattleStack s : stacks) {
            if (report.detectedMissionStackIds().contains(s.getId()) && Bombing.outbound(s)
                    && !Bombing.detected(s)) {
                Bombing.onDetected(s, turn, geometry);
                events.add(new ManeuverEvent(ManeuverEvent.Type.BOMBING_DETECTED, s.getId(), null));
            }
        }
        for (BattleStack s : stacks) {
            if (Bombing.striking(s)) {
                events.add(new ManeuverEvent(report.struckMissionStackIds().contains(s.getId())
                        ? ManeuverEvent.Type.BOMBING_STRUCK : ManeuverEvent.Type.BOMBING_MISSED, s.getId(), null));
            }
        }
        for (BattleStack s : stacks) {
            Afterburners.burnFuel(s, turn, geometry);
        }
        for (BattleStack s : stacks) {
            if (s.getMissionPhase() == MissionPhase.NONE) {
                continue;
            }
            MissionOutcome outcome = MissionLifecycle.advance(s, turn + 1, geometry);
            switch (outcome.kind()) {
                case ARRIVED -> events.add(new ManeuverEvent(ManeuverEvent.Type.ARRIVED, s.getId(), null));
                case RETURN_STARTED -> {
                    if (Reconnaissance.is(s.getMissionOrder())) {
                        Reconnaissance.startReturn(s);
                    } else if (Bombing.is(s.getMissionOrder())) {
                        Bombing.startReturn(s);
                    }
                    events.add(new ManeuverEvent(ManeuverEvent.Type.RETURN_STARTED, s.getId(), null));
                }
                case FINISHED -> events.add(new ManeuverEvent(ManeuverEvent.Type.MISSION_ENDED, s.getId(), null));
                default -> { }
            }
        }
        return events;
    }

    /** La línea de cada bando avanza una zona cada ADVANCE_EVERY ticks hasta su frente (sin misiones). */
    private void scriptedAdvance(int turn) {
        if (turn % ADVANCE_EVERY != 0) {
            return;
        }
        for (BattleStack s : stacks) {
            if (s.getMissionPhase() != MissionPhase.NONE || Movement.traveling(s)) {
                continue;
            }
            if (s.getSide() == attacker && s.getZoneIndex() < ATTACKER_FRONT) {
                s.setZoneIndex(s.getZoneIndex() + 1);
            } else if (s.getSide() == defender && s.getZoneIndex() > DEFENDER_FRONT) {
                s.setZoneIndex(s.getZoneIndex() - 1);
            }
        }
    }

    // ---------- Volcado ----------

    private void dump(TurnReport report) {
        out.append("T").append(report.turn()).append(' ').append(oneItemPerLine(decimals(report.toString())))
                .append('\n');
        for (BattleStack s : stacks.stream().sorted(Comparator.comparing(BattleStack::getId)).toList()) {
            out.append("  S").append(s.getId())
                    .append(" n=").append(s.getShipCount())
                    .append(" hull=").append(num(s.getHullPool()))
                    .append(" sh=").append(num(s.getShieldPool()))
                    .append(" z=").append(s.getZoneIndex())
                    .append(" pos=").append(Movement.position(s, geometry))
                    .append(" st=").append(s.getStatus())
                    .append(" ph=").append(s.getMissionPhase())
                    .append(" fuel=").append(num(s.getFuel()))
                    .append(" ab=").append(s.isAfterburners())
                    .append(" thr=").append(Throttle.throttle(s));
            for (int slot = 1; slot <= BattleStack.SLOTS; slot++) {
                out.append(" w").append(slot).append('=').append(num(s.magazine(slot))).append('/')
                        .append(num(s.ammo(slot)));
            }
            out.append('\n');
        }
        for (BattleVisibility v : visibilities.stream()
                .sorted(Comparator.comparing((BattleVisibility v) -> v.getObserverSide().getId())
                        .thenComparing(v -> v.getTargetStack().getId())).toList()) {
            out.append("  V").append(v.getObserverSide().getId()).append("->").append(v.getTargetStack().getId())
                    .append(" intel=").append(num(v.getIntel()))
                    .append(" by=").append(v.getDetectedBy())
                    .append(" radar=").append(num(v.getRadarSignal()))
                    .append(" elec=").append(num(v.getElectronicSignal()))
                    .append(" therm=").append(num(v.getThermalSignal()))
                    .append(" fire=").append(num(v.getFireSignal()))
                    .append('\n');
        }
        for (BattleAcquisition a : acquisitions.stream()
                .sorted(Comparator.comparing((BattleAcquisition a) -> a.getAttackerStack().getId())
                        .thenComparing(BattleAcquisition::getSlot)
                        .thenComparing(a -> a.getTargetStack().getId())).toList()) {
            out.append("  A").append(a.getAttackerStack().getId()).append('/').append(a.getSlot())
                    .append("->").append(a.getTargetStack().getId())
                    .append(' ').append(a.getChannel())
                    .append(" p=").append(num(a.getProgress()))
                    .append('\n');
        }
    }

    /** Cada elemento del informe en su línea, para que el diff de la huella se lea bien. */
    private static String oneItemPerLine(String text) {
        return text.replaceAll("(VolleyReport|StackLoss|RepairReport|SideStatus|AmmoWarning|ObjectiveReport)\\[",
                "\n    $1[");
    }
}
