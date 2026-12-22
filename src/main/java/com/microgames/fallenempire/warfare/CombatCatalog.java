package com.microgames.fallenempire.warfare;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.fleet.MapFleetShip;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.fleet.ShipCosts;
import com.microgames.fallenempire.warfare.rules.AutoCombatFormulas;
import com.microgames.fallenempire.warfare.rules.CombatGun;
import com.microgames.fallenempire.warfare.rules.CombatShip;

/**
 * Las clases del catálogo de batalla como {@link CombatShip} para el combate automático (docs/plan-colonias.md 7.2):
 * defensas, firma, evasión, valor y las armas que disparan (sin las de servicio ni las bengalas).
 */
@Component
public class CombatCatalog {

    private final FleetShipClassRepository classes;
    private final CombatLoadoutRepository loadouts;

    public CombatCatalog(FleetShipClassRepository classes, CombatLoadoutRepository loadouts) {
        this.classes = classes;
        this.loadouts = loadouts;
    }

    /** Todas las clases por código, en orden de id. */
    public Map<String, CombatShip> load() {
        Map<Long, List<ShipClassWeapon>> byClass = new LinkedHashMap<>();
        for (ShipClassWeapon l : loadouts.findAllByOrderById()) {
            byClass.computeIfAbsent(l.getShipClass().getId(), k -> new ArrayList<>()).add(l);
        }
        Map<String, CombatShip> out = new LinkedHashMap<>();
        for (ShipClass c : classes.findAllByOrderById()) {
            out.put(c.getCode(), ship(c, byClass.getOrDefault(c.getId(), List.of())));
        }
        return out;
    }

    /** Una clase con sus armas (ranuras en orden). */
    /** Si unas naves de flota llevan alguna clase armada. */
    public static boolean armed(List<MapFleetShip> rows, Map<String, CombatShip> classes) {
        return rows.stream().anyMatch(s -> s.getCount() > 0 && classes.containsKey(s.getClassCode())
                && classes.get(s.getClassCode()).armed());
    }

    public static CombatShip ship(ShipClass c, List<ShipClassWeapon> loadout) {
        List<CombatGun> guns = new ArrayList<>();
        loadout.stream().sorted((a, b) -> Integer.compare(a.getSlot(), b.getSlot())).forEach(l -> {
            Weapon w = l.getWeapon();
            if (w != null && !w.isPassive() && w.getDamage() > 0 && l.getMounts() > 0) {
                guns.add(gun(w, l.getMounts()));
            }
        });
        return new CombatShip(c.getCode(), c.getName(), c.getHull(), c.getShield(), c.getShieldHardness(),
                c.getArmor(), c.getSignature(), c.getSize() == null ? null : c.getSize().name(),
                AutoCombatFormulas.evasion(c.getSpeed(), c.getManeuverability()), ShipCosts.value(c), guns);
    }

    /** Un arma con sus monturas. */
    public static CombatGun gun(Weapon w, int mounts) {
        double perMount = AutoCombatFormulas.sustainedShotsPerTick(w.getCadence(), w.getMagazineSize(),
                w.getCooldownTurns());
        return new CombatGun(w.getName(), w.getDamage(), w.getPenetration(), w.getResolution(), w.getMinSignature(),
                w.getTrackingSpeed(), w.getProjectileSpeed(), w.isInterceptable(), perMount * mounts,
                w.getPreferredSize() == null ? null : w.getPreferredSize().name());
    }
}
