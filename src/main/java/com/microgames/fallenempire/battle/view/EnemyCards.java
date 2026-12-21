package com.microgames.fallenempire.battle.view;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.mechanics.intel.ContactMemory;
import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.dto.Exposure;
import com.microgames.fallenempire.battle.dto.SensorContact;
import com.microgames.fallenempire.battle.dto.SignalView;
import com.microgames.fallenempire.battle.dto.UnitCard;
import com.microgames.fallenempire.battle.dto.WeaponView;
import com.microgames.fallenempire.battle.entities.BattleContact;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.IntelChannel;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import com.microgames.fallenempire.battle.missions.common.MissionControls;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Tarjetas de los grupos enemigos según la inteligencia: los visibles, los últimos contactos (fantasmas) y los
 * contactos de los sensores del bando vistos desde cada grupo. Las armas enemigas se leen con slotsOfClass.
 */
public final class EnemyCards {

    private final java.util.function.Function<Long, List<ShipClassWeapon>> slotsOfClass;

    /** slotsOfClass: armas de una clase (ShipClassWeaponRepository.findByShipClassId). */
    public EnemyCards(java.util.function.Function<Long, List<ShipClassWeapon>> slotsOfClass) {
        this.slotsOfClass = slotsOfClass;
    }

    /**
     * Ficha de un grupo enemigo visible con lo que permite su inteligencia (IntelLevel) y, por herencia, lo que se
     * recuerda de él (contact): Contacto, la firma total aproximada; Posicionando, el tamaño y la firma; Analizando,
     * las naves (aproximadas hasta Evaluando) y la velocidad; Escaneando, la clase; Evaluando, casco y escudo;
     * Completado, el enfriamiento de sus armas. Con los sensores en dos canales (enemyIntelDetails): desde Contacto, por
     * qué canal se le detecta; desde Posicionando, si lleva el radar encendido; desde Analizando, su posición y la zona
     * hacia la que va. La clase recordada se mantiene; las naves, el casco y el escudo salen como
     * último dato, con su edad.
     */
    public UnitCard enemyCard(BattleStack e, String name, double info, double offset, int turn,
                                          BattleContact contact, int lastResolved, EnemyContext enemyCtx) {
        IntelLevel level = IntelLevel.of(info);
        boolean classKnown = level.atLeast(IntelLevel.SCANNING) || (contact != null && contact.getKnownClass() != null);
        boolean sizeKnown = level.atLeast(IntelLevel.POSITIONING) || (contact != null && contact.getSize() != null);
        String size = e.getShipClass().getSize() == null ? "?" : e.getShipClass().getSize().getLabel();
        String title = classKnown ? e.getShipClass().getName() : sizeKnown ? "Grupo " + size : "Contacto";

        List<String> details = new ArrayList<>();
        int[] signature = IntelFormulas.signatureRange((double) e.getShipClass().getSignature() * e.getShipCount(),
                info, offset);
        if (signature != null) {
            details.add(signature[0] == signature[1] ? "firma " + signature[0]
                    : "firma ≈ " + signature[0] + "–" + signature[1]);
        }
        int[] range = IntelFormulas.countRange(e.getShipCount(), info, offset);
        if (range != null) {
            details.add(shipsLabel(range));
            details.add("velocidad " + Throttle.travelSpeed(e));
        } else if (contact != null && contact.getCountSeen() != null
                && ContactMemory.fresh(contact.getCountTurn(), lastResolved)) {
            int[] old = IntelFormulas.countRange(contact.getCountSeen(), contact.getCountInfo(), offset);
            if (old != null) {
                details.add(shipsLabel(old) + " " + ago(lastResolved, contact.getCountTurn()));
            }
        }
        details.addAll(enemyIntelDetails(e, level, turn, enemyCtx));
        boolean status = level.atLeast(IntelLevel.EVALUATING);
        if (!status && contact != null && ContactMemory.fresh(contact.getStatusTurn(), lastResolved)) {
            details.add("casco " + contact.getHullPercent() + " %, escudo " + contact.getShieldPercent() + " % "
                    + ago(lastResolved, contact.getStatusTurn()));
        }
        List<WeaponView> weapons = level.atLeast(IntelLevel.COMPLETE) ? enemyWeapons(e, turn) : List.of();
        String icon = classKnown ? ShipIcons.insignia(e.getShipClass())
                : sizeKnown ? ShipIcons.contact(e.getShipClass()) : ShipIcons.UNKNOWN_CONTACT;
        return new UnitCard(null, name, title, 0,
                status ? Gauges.hullPercent(e) : -1, status ? Gauges.shieldPercent(e) : -1,
                Gauges.knowledgeLabel(info), details.isEmpty() ? null : String.join(" · ", details), true, classKnown, false,
                (int) Math.round(info), null, weapons,
                Gauges.knowledge(info), icon);
    }

    /** Lo que se sabe de un grupo enemigo para la ficha: canales que lo delatan, zonas por su nombre visto por quien mira. */
    public record EnemyContext(Map<Long, IntelChannel> channels, Map<Integer, String> zoneNames) {
        String zone(int index) {
            return zoneNames.getOrDefault(index, "Zona " + index);
        }
    }

    /**
     * Lo nuevo de cada nivel con los sensores en dos canales: Contacto, el canal que lo delata (radar, electrónica,
     * térmica, zona o disparos); Posicionando, si su radar está encendido (su emisión electrónica lo dice); Analizando,
     * su posición en el eje y, si viaja, la zona hacia la que va.
     */
    public static List<String> enemyIntelDetails(BattleStack e, IntelLevel level, int turn, EnemyContext ctx) {
        List<String> details = new ArrayList<>();
        IntelChannel channel = ctx == null ? null : ctx.channels().get(e.getId());
        if (level.atLeast(IntelLevel.CONTACT) && channel != null) {
            details.add("detectado por " + channel.getLabel().toLowerCase(java.util.Locale.ROOT));
        }
        if (level.atLeast(IntelLevel.POSITIONING)) {
            details.add(MissionControls.sensorMode(e).radarOn() ? "radar encendido" : "radar apagado");
        }
        if (level.atLeast(IntelLevel.ANALYZING) && ctx != null) {
            int position = Movement.positionAt(e, turn);
            details.add("posición " + position + " (" + ctx.zone(Movement.zoneAt(e, turn)) + ")");
            Integer heading = Movement.heading(e);
            if (heading != null) {
                details.add("rumbo a " + ctx.zone(heading));
            }
        }
        return details;
    }

    /**
     * Último contacto de un grupo que se ha vuelto furtivo: donde se le vio por última vez, con lo que se recuerda de
     * él (tamaño y clase si se supieron y el último número de naves, si no ha caducado) y hace cuántos UT se perdió. Sale
     * de un BattleContact (el grupo sigue furtivo) o de un BattleGhost (el grupo reapareció con otro indicativo).
     */
    public UnitCard ghostCard(ShipClass known, ShipSize sizeSeen, int lastSeenTurn, Integer countSeen,
                                          Double countInfo, Integer countTurn, String name, double offset,
                                          int lastResolved) {
        List<String> details = new ArrayList<>();
        int turns = Math.max(1, lastResolved - lastSeenTurn);
        details.add("Último contacto: hace " + BattleRules.ut(turns));
        if (countSeen != null && ContactMemory.fresh(countTurn, lastResolved)) {
            int[] old = IntelFormulas.countRange(countSeen, countInfo, offset);
            if (old != null) {
                details.add(shipsLabel(old) + " " + ago(lastResolved, countTurn));
            }
        }
        String icon = known != null ? ShipIcons.insignia(known)
                : sizeSeen != null ? "contacto-" + sizeSeen.name().toLowerCase(java.util.Locale.ROOT)
                : ShipIcons.UNKNOWN_CONTACT;
        String title = known != null ? known.getName() : sizeSeen != null ? "Grupo " + sizeSeen.getLabel() : "Contacto";
        return new UnitCard(null, name, title, 0, -1, -1,
                "Contacto perdido", String.join(" · ", details), true, false, false, -1, null, List.of(),
                new Exposure("Contacto perdido", "lost", 0, "fa-ghost"), icon);
    }

    /** Alias del indicativo de un grupo enemigo (0 si aún no hay contacto). */
    public static int aliasOf(BattleContact c) {
        return c == null ? 0 : c.getAlias();
    }

    private static String shipsLabel(int[] range) {
        return range[0] == range[1] ? range[0] + " naves" : "≈ " + range[0] + "–" + range[1] + " naves";
    }

    /** Antigüedad de un dato recordado: "(hace 3 UT)". */
    private static String ago(int lastResolved, Integer seenTurn) {
        int turns = seenTurn == null ? 0 : Math.max(0, lastResolved - seenTurn);
        return turns == 0 ? "(esta UT)" : "(hace " + turns + " UT)";
    }

    /** Armas de un grupo enemigo con información completa: solo el tipo y los turnos que le faltan para disparar. */
    private List<WeaponView> enemyWeapons(BattleStack e, int turn) {
        List<WeaponView> result = new ArrayList<>();
        for (ShipClassWeapon slot : slotsOfClass.apply(e.getShipClass().getId())) {
            int readyAt = e.readyAt(slot.getSlot());
            result.add(new WeaponView(slot.getSlot(), slot.getWeapon().getName(), slot.getMounts(),
                    slot.getWeapon().getCooldownTurns(), Math.max(0, readyAt - turn), null, null, null, null,
                    0, 0, slot.getWeapon().isInterceptable(), List.of(), List.of(), slot.getWeapon().isService(), -1, -1,
                    List.of(), List.of()));
        }
        result.sort(Comparator.comparingInt(WeaponView::slot));
        return result;
    }

    /**
     * Contactos de los sensores del bando (lo mismo para todos sus grupos): los enemigos que se ven, con su
     * inteligencia, su nivel y su tarjeta, de más a menos inteligencia.
     */
    public List<SensorContact> sensorContacts(List<BattleStack> enemies, Map<Long, Double> infoByStack,
                                                          Map<Long, BattleContact> contactByStack,
                                                          java.util.function.Function<Long, String> enemyName,
                                                          long seed, Long ownSideId, int turn, int lastResolved,
                                                          EnemyContext enemyCtx,
                                                          Map<Long, List<SignalView>> signalsByStack) {
        List<SensorContact> list = new ArrayList<>();
        for (BattleStack e : enemies) {
            Double info = infoByStack.get(e.getId());
            if (info == null || !ContactMemory.visible(info) || e.getShipCount() <= 0) {
                continue;
            }
            String name = enemyName.apply(e.getId());
            list.add(new SensorContact(e.getId(), name, (int) Math.round(info), Gauges.knowledge(info),
                    enemyCard(e, name, info, IntelFormulas.stableOffset(seed, ownSideId, e.getId()), turn,
                            contactByStack.get(e.getId()), lastResolved, enemyCtx), false, false,
                    signalsByStack.getOrDefault(e.getId(), List.of())));
        }
        list.sort(Comparator.comparingInt(SensorContact::intel).reversed()
                .thenComparing(SensorContact::name));
        return list;
    }

    /**
     * Los contactos del bando vistos desde un grupo: con su blanco prioritario marcado y los que recolecta él
     * (gathererByStack: enemigo -> grupo que recolecta su inteligencia).
     */
    public static List<SensorContact> forStack(List<SensorContact> contacts, Long stackId,
                                                   Long priority, Map<Long, Long> gathererByStack) {
        return contacts.stream().map(k -> new SensorContact(k.id(), k.name(), k.intel(), k.level(), k.card(),
                k.id() != null && k.id().equals(priority),
                k.id() != null && stackId != null && stackId.equals(gathererByStack.get(k.id())), k.signals())).toList();
    }
}
