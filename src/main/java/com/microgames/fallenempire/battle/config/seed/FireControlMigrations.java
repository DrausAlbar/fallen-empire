package com.microgames.fallenempire.battle.config.seed;

import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.combat.TrackingFormulas;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassEquipment;
import com.microgames.fallenempire.battle.entities.TrackingChannel;
import com.microgames.fallenempire.battle.repository.EquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;

/**
 * Pasos ensure* de la computadora de tiro: genérica por clase, de grupo, perfiles, tipos de pista y bombardeo.
 */
final class FireControlMigrations {

    private FireControlMigrations() {
    }

    static final int DEFAULT_CHANNELS = 3;

    /** Una computadora de tiro genérica: código, nombre y adquisición. */
    record GenericFireControl(String code, String name, double acquisition) {
    }

    /** Las 5 computadoras de tiro genéricas: código, nombre y adquisición (todas con 3 canales). */
    static final List<GenericFireControl> GENERIC_FIRE_CONTROLS = List.of(
            new GenericFireControl("FIRE_CONTROL_FIGHTER",   "Computadora de tiro de caza",    0.6),
            new GenericFireControl("FIRE_CONTROL_ESCORT",    "Computadora de tiro de escolta", 0.5),
            new GenericFireControl("FIRE_CONTROL_LINE",      "Computadora de tiro de línea",   0.4),
            new GenericFireControl("FIRE_CONTROL_AUXILIARY", "Computadora de tiro auxiliar",   0.3),
            new GenericFireControl("FIRE_CONTROL_HEAVY",     "Computadora de tiro pesada",     0.25));

    /** Computadora de bombardeo (ensureBombingFireControl): la monta el caza pesado, en vez de la de escolta. */
    static final String BOMBING_FIRE_CONTROL = "FIRE_CONTROL_BOMBING";

    /**
     * Computadoras de tiro actuales que no son de las cinco genéricas (las crean ensureFireControlProfiles y
     * ensureBombingFireControl): no se borran.
     */
    static final java.util.Set<String> CURRENT_FIRE_CONTROLS = java.util.Set.of("FIRE_CONTROL_COMMAND",
            BOMBING_FIRE_CONTROL);

    /** Genérica de cada clase (la de su antigua adquisición); las clases nuevas llevan la de línea. */
    static String genericFireControl(String classCode) {
        return switch (classCode) {
            case "LIGHT_FIGHTER" -> "FIRE_CONTROL_FIGHTER";
            case "HEAVY_FIGHTER", "DESTROYER" -> "FIRE_CONTROL_ESCORT";
            case "SUPPORT_SHIP" -> "FIRE_CONTROL_AUXILIARY";
            case "BATTLESHIP" -> "FIRE_CONTROL_HEAVY";
            case "CAPITAL" -> "FIRE_CONTROL_COMMAND";
            default -> "FIRE_CONTROL_LINE";
        };
    }

    /**
     * Cinco computadoras de tiro genéricas en vez de una por clase y ranura: las crea si faltan, pasa a la genérica de
     * su clase las ranuras que llevaban una de las antiguas (FIRE_CONTROL_<clase>_<ranura>) y borra estas.
     */
    static void ensureGenericFireControl(ShipClassRepository classes, EquipmentRepository equipment,
                                          ShipClassEquipmentRepository classEquipment) {
        java.util.Set<String> generic = new java.util.HashSet<>();
        for (GenericFireControl g : GENERIC_FIRE_CONTROLS) {
            String code = g.code();
            generic.add(code);
            if (equipment.findByCode(code).isEmpty()) {
                Equipment n = new Equipment();
                n.setCode(code);
                n.setName(g.name());
                n.setType(EquipmentType.FIRE_CONTROL);
                n.setTrackTypes(TrackingChannel.legacy(DEFAULT_CHANNELS));
                n.setAcquisition(g.acquisition());
                n.setDescription("Sigue hasta " + DEFAULT_CHANNELS + " pistas a la vez (principal, prioritaria y "
                        + "oportunidad) y gana rastreo sobre ellas cada tick.");
                equipment.save(n);
            }
        }
        List<Equipment> old = equipment.findAll().stream()
                .filter(e -> e.getType() == EquipmentType.FIRE_CONTROL && !generic.contains(e.getCode())
                        && !CURRENT_FIRE_CONTROLS.contains(e.getCode()) && e.getCode().startsWith("FIRE_CONTROL_"))
                .toList();
        if (old.isEmpty()) {
            return;
        }
        java.util.Set<Long> oldIds = new java.util.HashSet<>();
        old.forEach(e -> oldIds.add(e.getId()));
        // por id: las relaciones del montaje son perezosas y aquí no hay sesión abierta
        Map<Long, String> classCodes = new java.util.HashMap<>();
        classes.findAll().forEach(c -> classCodes.put(c.getId(), c.getCode()));
        for (ShipClassEquipment m : classEquipment.findAll()) {
            if (oldIds.contains(m.getEquipment().getId())) {
                equipment.findByCode(genericFireControl(classCodes.getOrDefault(m.getShipClass().getId(), ""))).ifPresent(g -> {
                    m.setEquipment(g);
                    classEquipment.save(m);
                });
            }
        }
        equipment.deleteAll(old);
    }

    /**
     * Una computadora de tiro por grupo (antes, una por arma): deja en cada clase una sola, sin ranura (la que tenía la
     * ranura 1 o, si no, la primera) y borra las demás; a la que no tiene ninguna le monta la genérica de su clase.
     */
    static void ensureGroupFireControl(ShipClassRepository classes, EquipmentRepository equipment,
                                        ShipClassEquipmentRepository classEquipment) {
        Map<Long, EquipmentType> typeById = new java.util.HashMap<>();
        equipment.findAll().forEach(e -> typeById.put(e.getId(), e.getType()));
        for (ShipClass c : classes.findAll()) {
            // por id: la pieza montada es perezosa y aquí no hay sesión abierta
            List<ShipClassEquipment> computers = classEquipment.findByShipClassId(c.getId()).stream()
                    .filter(m -> typeById.get(m.getEquipment().getId()) == EquipmentType.FIRE_CONTROL)
                    .sorted(java.util.Comparator.comparing((ShipClassEquipment m) -> m.getSlot() != null)
                            .thenComparing(m -> m.getSlot() == null ? 0 : m.getSlot()))
                    .toList();
            if (computers.isEmpty()) {
                Equipment e = equipment.findByCode(genericFireControl(c.getCode())).orElse(null);
                if (e != null) {
                    ShipClassEquipment m = new ShipClassEquipment();
                    m.setShipClass(c);
                    m.setEquipment(e);
                    classEquipment.save(m);
                }
                continue;
            }
            ShipClassEquipment kept = computers.get(0);
            if (kept.getSlot() != null) {
                kept.setSlot(null);
                classEquipment.save(kept);
            }
            if (computers.size() > 1) {
                classEquipment.deleteAll(computers.subList(1, computers.size()));
            }
        }
    }

    /**
     * Perfil de una computadora de tiro; la adquisición anterior es null en las que no existían (se crean y no se
     * comparan).
     */
    record FireControlProfile(String code, String name, int tracks, double acquisition, double retention,
                              double opportunityBonus, Double previousAcquisition) {
    }

    /**
     * Perfil de cada computadora de tiro (PROVISIONAL): { código, nombre, pistas, adquisición, retención, bonificación
     * de oportunidad, adquisición anterior }. Solo se aplica a las que siguen con los valores anteriores (3 pistas, su
     * adquisición anterior, retención 0,75 y oportunidad 1,5). La de mando es nueva y pasa a la capital al crearla.
     * Retención: barra que conserva por tick una pista perdida (0,6 → se suelta en unos 6 ticks; 0,85 → en unos 18).
     */
    static final List<FireControlProfile> FIRE_CONTROL_PROFILES = List.of(
            new FireControlProfile("FIRE_CONTROL_FIGHTER",   "Computadora de tiro de caza",    2, 0.7,  0.6,  2.0,  0.6),
            new FireControlProfile("FIRE_CONTROL_ESCORT",    "Computadora de tiro de escolta", 3, 0.5,  0.7,  1.75, 0.5),
            new FireControlProfile("FIRE_CONTROL_LINE",      "Computadora de tiro de línea",   2, 0.4,  0.75, 1.5,  0.4),
            new FireControlProfile("FIRE_CONTROL_COMMAND",   "Computadora de tiro de mando",   3, 0.45, 0.8,  1.5,  null),
            new FireControlProfile("FIRE_CONTROL_AUXILIARY", "Computadora de tiro auxiliar",   2, 0.35, 0.7,  1.25, 0.3),
            new FireControlProfile("FIRE_CONTROL_HEAVY",     "Computadora de tiro pesada",     2, 0.25, 0.85, 1.25, 0.25));

    static void ensureFireControlProfiles(ShipClassRepository classes, EquipmentRepository equipment,
                                           ShipClassEquipmentRepository classEquipment) {
        for (FireControlProfile p : FIRE_CONTROL_PROFILES) {
            String code = p.code();
            Equipment e = equipment.findByCode(code).orElse(null);
            boolean created = e == null;
            if (created) {
                e = new Equipment();
                e.setCode(code);
                e.setName(p.name());
                e.setType(EquipmentType.FIRE_CONTROL);
            } else if (p.previousAcquisition() == null || e.getChannels() != DEFAULT_CHANNELS
                    || Math.abs(e.getAcquisition() - p.previousAcquisition()) > 1e-9
                    || Math.abs(e.getRetention() - TrackingFormulas.DEFAULT_RETENTION) > 1e-9
                    || Math.abs(e.getOpportunityBonus() - TrackingFormulas.DEFAULT_OPPORTUNITY_BONUS) > 1e-9) {
                continue;   // ya ajustada (aquí o en la herramienta)
            }
            int tracks = p.tracks();
            e.setTrackTypes(TrackingChannel.legacy(tracks));
            e.setAcquisition(p.acquisition());
            e.setRetention(p.retention());
            e.setOpportunityBonus(p.opportunityBonus());
            e.setDescription("Sigue " + tracks + " pistas a la vez (" + (tracks >= 3
                    ? "principal, prioritaria y oportunidad" : "principal y prioritaria") + ") y gana rastreo sobre "
                    + "ellas cada tick.");
            Equipment saved = equipment.save(e);
            if (created && "FIRE_CONTROL_COMMAND".equals(code)) {
                mountOnClass(classes, equipment, classEquipment, "CAPITAL", "FIRE_CONTROL_LINE", saved);
            }
        }
    }

    /**
     * Tipos de pista (0.0.3g): las computadoras guardadas solo con su número de pistas pasan a guardar sus tipos, los
     * que ya tenían por ese número (TrackingChannel.legacy: principal, prioritaria y oportunidad, las primeras). Solo
     * las que aún no los tienen.
     */
    static void ensureTrackTypes(EquipmentRepository equipment) {
        for (Equipment e : equipment.findAll()) {
            if (e.getType() == EquipmentType.FIRE_CONTROL && !e.hasExplicitTrackTypes()) {
                e.setTrackTypes(TrackingChannel.legacy(e.getChannels()));
                equipment.save(e);
            }
        }
    }

    /**
     * Computadora de bombardeo (PROVISIONAL: adquisición, retención y oportunidad copiadas de la de escolta): pistas
     * Principal, Prioritaria y Objetivo (el blanco de su misión). Al crearla pasa al caza pesado si aún lleva la de
     * escolta. Solo la crea.
     */
    static void ensureBombingFireControl(ShipClassRepository classes, EquipmentRepository equipment,
                                          ShipClassEquipmentRepository classEquipment) {
        if (equipment.findByCode(BOMBING_FIRE_CONTROL).isPresent()) {
            return;
        }
        Equipment e = new Equipment();
        e.setCode(BOMBING_FIRE_CONTROL);
        e.setName("Computadora de bombardeo");
        e.setType(EquipmentType.FIRE_CONTROL);
        e.setTrackTypes(List.of(TrackingChannel.PRINCIPAL, TrackingChannel.PRIORITY, TrackingChannel.OBJECTIVE));
        e.setAcquisition(0.5);
        e.setRetention(0.7);
        e.setOpportunityBonus(1.75);
        e.setDescription("Sigue 3 pistas a la vez (principal, prioritaria y objetivo: el blanco de su misión) y gana "
                + "rastreo sobre ellas cada tick.");
        Equipment saved = equipment.save(e);
        mountOnClass(classes, equipment, classEquipment, "HEAVY_FIGHTER", "FIRE_CONTROL_ESCORT", saved);
    }

    /** Cambia la computadora de tiro de una clase si aún lleva la anterior (por id: el montaje es perezoso). */
    static void mountOnClass(ShipClassRepository classes, EquipmentRepository equipment,
                              ShipClassEquipmentRepository classEquipment, String classCode, String previousCode,
                              Equipment piece) {
        Long previousId = equipment.findByCode(previousCode).map(Equipment::getId).orElse(null);
        classes.findByCode(classCode).ifPresent(c -> classEquipment.findByShipClassId(c.getId()).stream()
                .filter(m -> m.getEquipment().getId().equals(previousId))
                .forEach(m -> {
                    m.setEquipment(piece);
                    classEquipment.save(m);
                }));
    }
}
