package com.microgames.fallenempire.admin;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.core.doc.DocText;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.EquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;

/**
 * Fichas de la herramienta de administración: el catálogo de naves, armas y equipamiento tal como está en la BD, y
 * las mecánicas del combate con sus constantes y tablas calculadas con las mismas fórmulas que el motor. Solo lee.
 * Junta las piezas (cada una en su clase) y abre la transacción de lectura:
 * <ul>
 *   <li>BalanceTables + BalanceFormulas: resumen de valor y matrices (equilibrio a igual valor).</li>
 *   <li>WeaponTables: fichas de las armas y tablas de impacto y daño.</li>
 *   <li>Simulators: simulador de un arma y duelo entre grupos.</li>
 *   <li>EquipmentCatalog: equipamiento y sus pestañas.</li>
 *   <li>MechanicsCatalog: pestaña Mecánicas (las fichas *Doc de cada mecánica).</li>
 * </ul>
 */
@Service
public class AdminCatalogService {

    private final BalanceTables balance;
    private final WeaponTables weaponTables;
    private final Simulators simulators;
    private final EquipmentCatalog equipmentCatalog;

    public AdminCatalogService(ShipClassRepository classes, WeaponRepository weapons,
                               ShipClassWeaponRepository loadouts, EquipmentRepository equipment,
                               ShipClassEquipmentRepository classEquipment) {
        this.balance = new BalanceTables(classes, weapons, loadouts);
        this.weaponTables = new WeaponTables(classes, weapons, loadouts);
        this.simulators = new Simulators(classes, weapons, loadouts);
        this.equipmentCatalog = new EquipmentCatalog(classes, equipment, classEquipment);
    }

    // ---------- Equilibrio ----------

    @Transactional(readOnly = true)
    public List<AdminView.ValueRow> values() {
        return balance.values();
    }

    @Transactional(readOnly = true)
    public List<AdminView.MatrixRow> hitMatrix() {
        return balance.hitMatrix();
    }

    @Transactional(readOnly = true)
    public List<AdminView.MatrixRow> killMatrix() {
        return balance.killMatrix();
    }

    @Transactional(readOnly = true)
    public List<AdminView.Option> classColumns() {
        return balance.classColumns();
    }

    // ---------- Armas ----------

    @Transactional(readOnly = true)
    public List<AdminView.WeaponRow> weapons() {
        return weaponTables.weapons();
    }

    @Transactional(readOnly = true)
    public List<AdminView.Option> weaponOptions(String selected) {
        return weaponTables.weaponOptions(selected);
    }

    public List<AdminView.Option> infoOptions(IntelLevel selected) {
        return weaponTables.infoOptions(selected);
    }

    @Transactional(readOnly = true)
    public Weapon weapon(String code) {
        return weaponTables.weapon(code);
    }

    @Transactional(readOnly = true)
    public List<AdminView.HitRow> hitTable(Weapon w, IntelLevel level) {
        return weaponTables.hitTable(w, level);
    }

    @Transactional(readOnly = true)
    public List<AdminView.DamageRow> damageTable(Weapon w) {
        return weaponTables.damageTable(w);
    }

    // ---------- Simuladores ----------

    @Transactional(readOnly = true)
    public List<AdminView.SimTarget> simulatorTargets() {
        return simulators.simulatorTargets();
    }

    public List<AdminView.Option> simulatorIntelOptions() {
        return simulators.simulatorIntelOptions();
    }

    @Transactional(readOnly = true)
    public WeaponSimulator.Result simulate(String weaponCode, String shipCode, int distance, double signature,
                                           int groupShips, String intel) {
        return simulators.simulate(weaponCode, shipCode, distance, signature, groupShips, intel);
    }

    @Transactional(readOnly = true)
    public ShipDuelSimulator.Result simulateDuel(String codeA, int shipsA, String codeB, int shipsB, int distance,
                                                 String intel) {
        return simulators.simulateDuel(codeA, shipsA, codeB, shipsB, distance, intel);
    }

    @Transactional(readOnly = true)
    public int duelRange() {
        return simulators.duelRange();
    }

    // ---------- Equipamiento ----------

    @Transactional(readOnly = true)
    public List<AdminView.EquipmentRow> equipment() {
        return equipmentCatalog.equipment();
    }

    @Transactional(readOnly = true)
    public List<AdminView.TypeTab> equipmentTabs(String selected) {
        return equipmentCatalog.equipmentTabs(selected);
    }

    // ---------- Mecánicas ----------

    /**
     * Todas las mecánicas de la batalla con sus constantes actuales, en el orden en que conviene leerlas. Cada ficha
     * la escribe su mecánica o misión en su clase *Doc (MechanicsCatalog las junta).
     */
    public List<AdminView.Section> mechanics() {
        return MechanicsCatalog.sections();
    }

    /** Las fichas del modo colonias, igual que las de la batalla (MechanicsCatalog.COLONY_DOCS). */
    public List<AdminView.Section> colonyMechanics() {
        return MechanicsCatalog.colonySections();
    }

    // ---------- Formato ----------

    /** Número con hasta dos decimales y coma decimal (DocText.num, compartido con las fichas de mecánicas). */
    static String num(double v) {
        return DocText.num(v);
    }

    static String pct(double fraction) {
        return DocText.pct(fraction);
    }
}
