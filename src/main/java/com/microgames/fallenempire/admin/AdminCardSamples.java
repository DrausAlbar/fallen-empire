package com.microgames.fallenempire.admin;

import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.rules.GroupNames;
import com.microgames.fallenempire.battle.services.ShipIcons;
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
            { "mission", "En misión: Bombardeo" },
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

    /** Niveles de lo que se sabe de un grupo, de furtivo a información completa (los de BattleViewService). */
    private static final BattleView.Exposure[] LEVELS = {
            new BattleView.Exposure("Furtivo", "stealth", 0, "fa-user-secret"),
            new BattleView.Exposure("Solo contacto", "contact", 1, "fa-eye-slash"),
            new BattleView.Exposure("Posición fijada", "position", 2, "fa-location-crosshairs"),
            new BattleView.Exposure("Identificado", "identified", 3, "fa-eye"),
            new BattleView.Exposure("Estado", "status", 4, "fa-magnifying-glass"),
            new BattleView.Exposure("Información completa", "full", 5, "fa-bullseye"),
    };

    private final ShipClassRepository classes;
    private final ShipClassWeaponRepository loadouts;

    public AdminCardSamples(ShipClassRepository classes, ShipClassWeaponRepository loadouts) {
        this.classes = classes;
        this.loadouts = loadouts;
    }

    /** Un grupo propio de cada clase, cada uno en un estado distinto. */
    @Transactional(readOnly = true)
    public List<BattleView.UnitCard> own() {
        List<BattleView.UnitCard> cards = new ArrayList<>();
        int i = 0;
        for (ShipClass c : sortedClasses()) {
            String[] status = STATUSES[i % STATUSES.length];
            List<BattleView.WeaponView> weapons = new ArrayList<>();
            for (ShipClassWeapon slot : slots(c)) {
                int k = (i + slot.getSlot() - 1) % WEAPON_STATES.length;
                weapons.add(ownWeapon(slot, k));
            }
            cards.add(new BattleView.UnitCard((long) -(i + 1), GroupNames.abbreviation(c) + "-" + (i + 1), c.getName(),
                    2 + 3 * i, HULL[i % HULL.length], SHIELD[i % SHIELD.length], status[1], null, false, true,
                    "ordered".equals(status[0]), -1, status[0], weapons, LEVELS[i % LEVELS.length],
                    ShipIcons.insignia(c)));
            i++;
        }
        return cards;
    }

    /** Un grupo enemigo por nivel de información, de solo contacto a información completa, y un contacto perdido. */
    @Transactional(readOnly = true)
    public List<BattleView.UnitCard> enemy() {
        List<ShipClass> all = sortedClasses();
        List<BattleView.UnitCard> cards = new ArrayList<>();
        if (all.isEmpty()) {
            return cards;
        }
        String[] tags = { "K07", "B42", "R15", "M03", "T88" };
        int[] info = { 18, 34, 63, 79, 93 };
        String[] details = { null, "≈ 7–12 naves", "≈ 9–12 naves", "10 naves", "10 naves" };
        for (int level = 1; level <= 5; level++) {
            ShipClass c = all.get((level * 2) % all.size());
            boolean classKnown = level >= 3;
            boolean status = level >= 4;
            List<BattleView.WeaponView> weapons = new ArrayList<>();
            if (level == 5) {
                for (ShipClassWeapon slot : slots(c)) {
                    weapons.add(new BattleView.WeaponView(slot.getSlot(), slot.getWeapon().getName(), slot.getMounts(),
                            slot.getWeapon().getCooldownTurns(), slot.getSlot() == 1 ? 0 : 2, null, null, null, null,
                            0, 0, slot.getWeapon().isInterceptable(), List.of(), List.of(),
                            slot.getWeapon().isService(), -1, -1, List.of(), List.of()));
                }
            }
            String size = c.getSize() == null ? "?" : c.getSize().getLabel();
            cards.add(new BattleView.UnitCard(null, tags[level - 1], classKnown ? c.getName() : "Grupo " + size, 0,
                    status ? 64 : -1, status ? 35 : -1, LEVELS[level].label(), details[level - 1], true,
                    classKnown, false, info[level - 1], null, weapons, LEVELS[level],
                    classKnown ? ShipIcons.insignia(c) : ShipIcons.contact(c)));
        }
        ShipClass ghost = all.get(0);
        cards.add(new BattleView.UnitCard(null, "Z51", ghost.getName(), 0, -1, -1, "Contacto perdido",
                "Último contacto: hace 3 turnos · ≈ 30–40 naves (hace 5 t)", true, false, false, -1, null, List.of(),
                new BattleView.Exposure("Contacto perdido", "lost", 0, "fa-ghost"), ShipIcons.insignia(ghost)));
        return cards;
    }

    private BattleView.WeaponView ownWeapon(ShipClassWeapon slot, int k) {
        boolean service = slot.getWeapon().isService();
        String kind = service ? (k == 4 ? "dry" : "service") : WEAPON_STATES[k];
        int turnsToReady = "reload".equals(kind) ? Math.max(1, slot.getWeapon().getCooldownTurns()) : 0;
        String state = switch (kind) {
            case "fire" -> "Disparando";
            case "aim" -> "Apuntando 60 %";
            case "reload" -> "Recargando";
            case "dry" -> "Sin munición";
            case "service" -> "Repara tras el combate";
            default -> "Sin blanco";
        };
        String target = service ? null : TARGETS[k];
        int ammo = AMMO[k];
        int capacity = slot.getWeapon().getAmmoCapacity();
        String ammoLabel = (ammo == 0 ? 0 : 1) + "/" + Math.max(1, slot.getWeapon().getMagazineSize()) + " · "
                + Math.round(capacity * ammo / 100.0);
        return new BattleView.WeaponView(slot.getSlot(), slot.getWeapon().getName(), slot.getMounts(),
                slot.getWeapon().getCooldownTurns(), turnsToReady, state, kind, target, ammoLabel, 0, 0,
                slot.getWeapon().isInterceptable(), List.of(), List.of(), service, ammo, "aim".equals(kind) ? 60 : -1,
                List.of(), List.of());
    }

    private List<ShipClass> sortedClasses() {
        return classes.findAll().stream().sorted(Comparator.comparing(ShipClass::getId)).toList();
    }

    private List<ShipClassWeapon> slots(ShipClass c) {
        return loadouts.findByShipClassId(c.getId()).stream()
                .sorted(Comparator.comparingInt(ShipClassWeapon::getSlot)).toList();
    }
}
