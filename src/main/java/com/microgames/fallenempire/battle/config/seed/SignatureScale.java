package com.microgames.fallenempire.battle.config.seed;

import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;
import java.util.function.DoubleConsumer;

import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.repository.EquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;

/**
 * Reequilibrio sobre la escala de firmas nueva (caza ligero 120, pesado 600, destructor 2400, crucero 4800, nave de
 * apoyo 8000, acorazado 14600 y capital 15000): todo lo que depende de la firma pasa a sus unidades.
 * <ul>
 * <li>Valor (coste) proporcional a la firma: 1,15 × firma (los cazas conservan el que se les puso a mano, 135 y 696).</li>
 * <li>Resolución de cada arma = firma del blanco para el que está hecha (75 % de puntería base contra él).</li>
 * <li>Propulsores con empuje en unidades de firma: medio 720 y pesado 2000 (el ligero ya estaba en 300), así las
 *     velocidades vuelven a las de antes (destructor 77, crucero 55, acorazado 37).</li>
 * <li>Antiaéreo y autocañón: velocidad del proyectil y giro ×2, para seguir al caza ligero con maniobrabilidad 10
 *     (misma distancia ideal).</li>
 * <li>Casco, escudo, regeneración y daño de cada clase escalados para que todas queden al 100 % de su valor en la
 *     tabla de equilibrio de la herramienta (daño contra su tamaño preferido y vida frente a las armas hechas para su
 *     tamaño).</li>
 * </ul>
 * Cada valor solo cambia si sigue siendo uno de los anteriores (el de la cadena de pasos o el que tenía la BD), así no
 * pisa ajustes hechos a mano en la herramienta y es idempotente.
 */
final class SignatureScale {

    private SignatureScale() {
    }

    /** Un cambio: valores anteriores admitidos y valor nuevo. */
    private record Step(double[] from, double to) {
        static Step of(double to, double... from) {
            return new Step(from, to);
        }

        boolean apply(DoubleSupplier get, DoubleConsumer set) {
            double current = get.getAsDouble();
            for (double f : from) {
                if (Math.abs(current - f) < 1e-9 && Math.abs(current - to) > 1e-9) {
                    set.accept(to);
                    return true;
                }
            }
            return false;
        }
    }

    /** Por clase: firma, casco, escudo, regeneración, valor y maniobrabilidad (null = sin cambio). */
    private record ClassScale(Step signature, Step hull, Step shield, Step regen, Step value, Step maneuverability) {
    }

    static final Map<String, ClassScale> CLASSES = Map.of(
            "LIGHT_FIGHTER", new ClassScale(Step.of(120, 8, 6), Step.of(39, 60, 130), Step.of(62, 20, 40, 200),
                    Step.of(3, 4, 10), Step.of(135, 5.3), Step.of(10, 5)),
            "HEAVY_FIGHTER", new ClassScale(Step.of(600, 12), Step.of(1100, 110, 320), Step.of(120, 35),
                    Step.of(17, 5), Step.of(696, 7.3), null),
            "DESTROYER", new ClassScale(Step.of(2400, 25), Step.of(2800, 430), Step.of(1200, 180),
                    Step.of(160, 25), Step.of(2760, 13.1), null),
            "CRUISER", new ClassScale(Step.of(4800, 40), Step.of(8300, 800), Step.of(3700, 360),
                    Step.of(410, 40), Step.of(5520, 19.1), null),
            "BATTLESHIP", new ClassScale(Step.of(14600, 100), Step.of(45000, 3500), Step.of(17000, 1350),
                    Step.of(580, 45), Step.of(16790, 39.8), null),
            "CAPITAL", new ClassScale(Step.of(15000, 150), Step.of(24000, 2600), Step.of(29000, 3100),
                    Step.of(1600, 175), Step.of(17250, 55.1), null),
            "SUPPORT_SHIP", new ClassScale(Step.of(8000, 80), Step.of(16000, 1560), Step.of(9200, 900),
                    Step.of(1100, 105), Step.of(9200, 33.3), null));

    /** Por arma: daño, resolución, velocidad del proyectil y reparación (null = sin cambio; el giro se quitó). */
    private record WeaponScale(Step damage, Step resolution, Step projectileSpeed, Step repair) {
    }

    static final Map<String, WeaponScale> WEAPONS = Map.ofEntries(
            Map.entry("AUTOCANNON", new WeaponScale(Step.of(13, 22, 20), Step.of(130, 6), Step.of(20, 10), null)),
            Map.entry("ANTI_AIR", new WeaponScale(Step.of(20, 18, 10), Step.of(135, 6), Step.of(20, 10, 12), null)),
            Map.entry("LIGHT_MISSILE", new WeaponScale(Step.of(65, 80, 100), Step.of(2400, 25), null, null)),
            Map.entry("ASSAULT_CANNON", new WeaponScale(Step.of(77, 33, 50), Step.of(2000, 12), null, null)),
            Map.entry("TORPEDO", new WeaponScale(Step.of(1400, 150, 900), Step.of(4800, 40), null, null)),
            Map.entry("HEAVY_MISSILE", new WeaponScale(null, Step.of(3600, 32), null, null)),
            Map.entry("HEAVY_CANNON", new WeaponScale(Step.of(300, 120, 150), Step.of(2500, 25), null, null)),
            Map.entry("MEDIUM_CANNON", new WeaponScale(Step.of(180, 45), Step.of(1600, 25, 20), null, null)),
            Map.entry("SECONDARY_BATTERY", new WeaponScale(Step.of(310, 80), Step.of(1600, 15, 40), null, null)),
            Map.entry("MAIN_BATTERY", new WeaponScale(Step.of(1900, 200), Step.of(6400, 80, 60), null, null)),
            Map.entry("HEAVY_BATTERY", new WeaponScale(Step.of(1200, 300), Step.of(8000, 60, 80), null, null)),
            Map.entry("SERVICE_BAY", new WeaponScale(null, null, null, Step.of(500, 50))));

    /** Armas cuyo tamaño preferido pasa de pequeño a mediano: su resolución apunta a naves medianas. */
    static final List<String> PREFER_MEDIUM = List.of("ASSAULT_CANNON", "SECONDARY_BATTERY");

    /** Empuje de un propulsor: código, empuje anterior y nuevo. */
    private record ThrustChange(String code, double from, double to) {
    }

    private static final List<ThrustChange> THRUSTERS = List.of(
            new ThrustChange("THRUSTER_LIGHT", 9.0, 300.0),
            new ThrustChange("THRUSTER_MEDIUM", 7.5, 720.0),
            new ThrustChange("THRUSTER_HEAVY", 17.0, 2000.0));

    static void apply(ShipClassRepository classes, WeaponRepository weapons, ShipClassWeaponRepository loadouts,
                      EquipmentRepository equipment) {
        CLASSES.forEach((code, s) -> classes.findByCode(code).ifPresent(c -> {
            boolean changed = false;
            changed |= step(s.signature(), () -> c.getSignature(), v -> c.setSignature((int) Math.round(v)));
            changed |= step(s.hull(), () -> c.getHull(), v -> c.setHull((int) Math.round(v)));
            changed |= step(s.shield(), () -> c.getShield(), v -> c.setShield((int) Math.round(v)));
            changed |= step(s.regen(), () -> c.getShieldRegen(), v -> c.setShieldRegen((int) Math.round(v)));
            changed |= step(s.value(), c::getValue, c::setValue);
            changed |= step(s.maneuverability(), c::getManeuverability, c::setManeuverability);
            if (changed) {
                classes.save(c);
            }
        }));
        WEAPONS.forEach((code, s) -> weapons.findByCode(code).ifPresent(w -> {
            boolean changed = false;
            changed |= step(s.damage(), w::getDamage, w::setDamage);
            changed |= step(s.resolution(), w::getResolution, w::setResolution);
            changed |= step(s.projectileSpeed(), w::getProjectileSpeed, w::setProjectileSpeed);
            if (s.repair() != null) {
                changed |= step(s.repair(), w::getRepairHull, w::setRepairHull);
                changed |= step(s.repair(), w::getRepairShield, w::setRepairShield);
            }
            if (PREFER_MEDIUM.contains(code) && w.getPreferredSize() == ShipSize.SMALL) {
                w.setPreferredSize(ShipSize.MEDIUM);
                changed = true;
            }
            if (changed) {
                weapons.save(w);
            }
        }));
        // Nave de apoyo: vuelve a 2 antiaéreos (con 4 era la mejor plataforma anticazas a igual valor)
        Long antiAirId = weapons.findByCode("ANTI_AIR").map(w -> w.getId()).orElse(null);
        classes.findByCode("SUPPORT_SHIP").ifPresent(c -> {
            for (ShipClassWeapon l : loadouts.findByShipClassId(c.getId())) {
                // por id: el arma de la ranura es perezosa y aquí no hay sesión abierta
                if (l.getWeapon().getId().equals(antiAirId) && l.getMounts() == 4) {
                    l.setMounts(2);
                    loadouts.save(l);
                }
            }
        });
        for (ThrustChange t : THRUSTERS) {
            double from = t.from();
            double to = t.to();
            equipment.findByCode(t.code()).filter(e -> Math.abs(e.getThrust() - from) < 1e-9).ifPresent(e -> {
                e.setThrust(to);
                e.setDescription("Empuje " + (long) to + " por propulsor.");
                equipment.save(e);
            });
        }
    }

    private static boolean step(Step s, DoubleSupplier get, DoubleConsumer set) {
        return s != null && s.apply(get, set);
    }
}
