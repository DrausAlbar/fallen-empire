package com.microgames.fallenempire.admin;

import static com.microgames.fallenempire.battle.core.doc.DocText.num;
import static com.microgames.fallenempire.battle.core.doc.DocText.pct;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;

/**
 * Tablas de las armas: ficha de cada arma, y probabilidad de impacto y daño de un arma contra cada clase
 * (pestaña Armas y simulador de tablas). Solo lee.
 */
final class WeaponTables {

    private final ShipClassRepository classes;
    private final WeaponRepository weapons;
    private final ShipClassWeaponRepository loadouts;

    WeaponTables(ShipClassRepository classes, WeaponRepository weapons, ShipClassWeaponRepository loadouts) {
        this.classes = classes;
        this.weapons = weapons;
        this.loadouts = loadouts;
    }

    /** Distancias que se muestran en las tablas (línea a línea son 4 zonas). */
    // Tabla de acierto por distancia: columnas cada HIT_TABLE_STEP unidades hasta HIT_TABLE_MAX
    private static final int HIT_TABLE_STEP = 400;
    private static final int HIT_TABLE_MAX = 1600;
    public List<AdminView.WeaponRow> weapons() {
        Map<Long, List<String>> usedBy = new HashMap<>();
        for (ShipClassWeapon l : loadouts.findAll()) {
            usedBy.computeIfAbsent(l.getWeapon().getId(), k -> new ArrayList<>())
                    .add(l.getShipClass().getName() + " ×" + l.getMounts() + " (arma " + l.getSlot() + ")");
        }
        List<AdminView.WeaponRow> rows = new ArrayList<>();
        for (Weapon w : sortedWeapons()) {
            rows.add(new AdminView.WeaponRow(w.getCode(), w.getName(), num(w.getValue()), num(w.getDamage()), num(w.getPenetration()),
                    num(w.getResolution()),
                    num(w.getProjectileSpeed()), num(w.getTrackingSpeed()), num(w.getMinSignature()),
                    w.isService() || w.isInterceptable() ? "—" : num(CombatFormulas.DISTANCE_STEP_UNITS
                            * CombatFormulas.idealDistance(w.getProjectileSpeed(), w.getTrackingSpeed())),
                    w.getRangeUnits(), w.isInterceptable() ? num(w.getMissileSpeed()) : "—",
                    w.getResupplyBudget() > 0 ? num(w.getResupplyBudget()) : "—", num(w.getLockThreshold()), w.getCooldownTurns(), w.isInterceptable(),
                    w.getInterceptCapacity(), IntelLevel.of(w.getMinIntel()).display(),
                    w.getPreferredSize() == null ? "—" : w.getPreferredSize().getLabel(),
                    num(w.getEmission()), w.getEmission() > 0 ? w.getEmissionType().getLabel() : "—", num(w.getRepairHull()), num(w.getRepairShield()),
                    w.getAmmoCapacity(), w.getMagazineSize(), num(w.getCadence()), num(w.getAmmoCost()), w.isService(), usedBy.getOrDefault(w.getId(), List.of())));
        }
        return rows;
    }

    /** Las armas que disparan con puntería (sin misiles ni bahías), para el selector. */
    public List<AdminView.Option> weaponOptions(String selected) {
        return sortedWeapons().stream().filter(w -> !w.isService())
                .map(w -> new AdminView.Option(w.getCode(), w.getName(), w.getCode().equals(selected))).toList();
    }

    public List<AdminView.Option> infoOptions(IntelLevel selected) {
        List<AdminView.Option> options = new ArrayList<>();
        for (IntelLevel l : IntelLevel.values()) {
            if (l != IntelLevel.STEALTH) {
                options.add(new AdminView.Option(l.name(), l.label() + " (" + num(l.threshold()) + ")", l == selected));
            }
        }
        return options;
    }

    public Weapon weapon(String code) {
        return weapons.findByCode(code).orElseGet(() -> sortedWeapons().stream()
                .filter(w -> !w.isService()).findFirst().orElse(null));
    }

    /** Probabilidad de impacto del arma contra cada clase, por distancia, con ese nivel de información. */
    public List<AdminView.HitRow> hitTable(Weapon w, IntelLevel level) {
        List<AdminView.HitRow> rows = new ArrayList<>();
        if (w == null) {
            return rows;
        }
        for (ShipClass c : sortedClasses()) {
            double sig = CombatFormulas.sizeFactor(c.getSignature(), w.getResolution());
            List<Integer> byDistance = new ArrayList<>();
            for (int d = 0; d <= HIT_TABLE_MAX; d += HIT_TABLE_STEP) {
                if (d > w.getRangeUnits()) {
                    byDistance.add(-1);
                    continue;
                }
                double p = w.isInterceptable() ? CombatFormulas.MISSILE_HIT_CHANCE : BalanceFormulas.hitAt(w, c, d, CombatFormulas.intelAccuracyFactor(level.threshold()));
                byDistance.add((int) Math.round(100 * p));
            }
            rows.add(new AdminView.HitRow(c.getName(), c.getSignature(), num(BalanceFormulas.agility(c)),
                    w.isInterceptable() ? "—" : pct(sig), byDistance));
        }
        return rows;
    }

    /**
     * Un impacto del arma (sin la variación del ±10 %) contra una nave de cada clase con el escudo lleno: lo que
     * absorbe el escudo y lo que llega al casco, y los impactos seguidos que hacen falta para destruirla (el escudo se
     * desgasta y deja pasar más), como en DamagePhase.
     */
    public List<AdminView.DamageRow> damageTable(Weapon w) {
        List<AdminView.DamageRow> rows = new ArrayList<>();
        if (w == null || w.isService()) {
            return rows;
        }
        double pen = w.getPenetration();
        for (ShipClass c : sortedClasses()) {
            double armor = CombatFormulas.armorFactor(pen, c.getArmor());
            CombatFormulas.Impact hit = CombatFormulas.impact(w.getDamage(), pen, c.getShieldHardness(), c.getShield(),
                    c.getShield(), armor, Double.MAX_VALUE);
            rows.add(new AdminView.DamageRow(c.getName(), c.getShield(), c.getHull(), (int) Math.round(c.getShieldHardness()),
                    c.getArmor(), c.getShield() > 0 ? pct(CombatFormulas.shieldHardnessFactor(pen, c.getShieldHardness(), 1.0)) : "—",
                    num(Math.round(hit.shield())), num(Math.round(hit.hull())),
                    BalanceFormulas.hitsToKill(w.getDamage(), pen, armor, c)));
        }
        return rows;
    }

    private List<ShipClass> sortedClasses() {
        return classes.findAll().stream().filter(c -> !c.isColoniesOnly())   // las del modo colonias no entran
                .sorted(Comparator.comparing(ShipClass::getId)).toList();
    }

    private List<Weapon> sortedWeapons() {
        return weapons.findAll().stream().sorted(Comparator.comparing(Weapon::getId)).toList();
    }
}
