package com.microgames.fallenempire.admin;

import static com.microgames.fallenempire.battle.core.doc.DocText.num;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;

/**
 * Simuladores de la herramienta: un arma contra una clase (WeaponSimulator) y un duelo entre dos grupos
 * (ShipDuelSimulator), con el catálogo real. Solo lee.
 */
final class Simulators {

    private final ShipClassRepository classes;
    private final WeaponRepository weapons;
    private final ShipClassWeaponRepository loadouts;

    Simulators(ShipClassRepository classes, WeaponRepository weapons, ShipClassWeaponRepository loadouts) {
        this.classes = classes;
        this.weapons = weapons;
        this.loadouts = loadouts;
    }

    /** Nivel de inteligencia de referencia del simulador (sin él, la puntería ×1 de las tablas de equilibrio). */
    public static final String SIM_REFERENCE_INTEL = "REFERENCE";

    /**
     * Blancos del simulador: cada clase con su firma y las naves de referencia de su tamaño (los valores por defecto
     * de los controles).
     */
    public List<AdminView.SimTarget> simulatorTargets() {
        return sortedClasses().stream().map(c -> new AdminView.SimTarget(c.getCode(), c.getName(), c.getSignature(),
                CombatFormulas.groupReference(c.getSize()))).toList();
    }

    /** Niveles de inteligencia del simulador: la referencia (×1) y los de IntelLevel con su factor de puntería. */
    public List<AdminView.Option> simulatorIntelOptions() {
        List<AdminView.Option> options = new ArrayList<>();
        options.add(new AdminView.Option(SIM_REFERENCE_INTEL, "Referencia (×" + num(BalanceFormulas.REFERENCE_INTEL_ACCURACY)
                + ", la de las tablas)", true));
        for (IntelLevel l : IntelLevel.values()) {
            if (l.threshold() >= IntelLevel.POSITIONING.threshold()) {
                options.add(new AdminView.Option(l.name(), l.label() + " (×"
                        + num(Math.round(CombatFormulas.intelAccuracyFactor(l.threshold()) * 100) / 100.0) + ")", false));
            }
        }
        return options;
    }

    /**
     * Una montura del arma dispara a una nave de la clase (WeaponSimulator): null si el arma o la clase no existen o
     * el arma no dispara (bahías y bengalas).
     */
    public WeaponSimulator.Result simulate(String weaponCode, String shipCode, int distance, double signature,
                                           int groupShips, String intel) {
        Weapon w = weapons.findByCode(weaponCode).orElse(null);
        ShipClass c = classes.findByCode(shipCode).orElse(null);
        if (w == null || c == null || w.isPassive()) {
            return null;
        }
        double flares = BalanceFormulas.flareChances(loadouts.findAll()).getOrDefault(c.getId(), 0.0);
        return WeaponSimulator.simulate(new WeaponSimulator.Input(w, c, signature > 0 ? signature : c.getSignature(),
                groupShips, Math.max(0, distance), simulatorIntelFactor(intel), flares));
    }

    /** Tope de naves de cada bando en el duelo. */
    public static final int DUEL_MAX_SHIPS = 500;

    /**
     * Duelo entre un grupo de la clase A y otro de la clase B a una distancia (ShipDuelSimulator); null si alguna clase
     * no existe.
     */
    public ShipDuelSimulator.Result simulateDuel(String codeA, int shipsA, String codeB, int shipsB, int distance,
                                                 String intel) {
        ShipClass a = classes.findByCode(codeA).orElse(null);
        ShipClass b = classes.findByCode(codeB).orElse(null);
        if (a == null || b == null) {
            return null;
        }
        return ShipDuelSimulator.simulate(new ShipDuelSimulator.Input(
                new ShipDuelSimulator.Side(a, loadoutOf(a), duelShips(shipsA)),
                new ShipDuelSimulator.Side(b, loadoutOf(b), duelShips(shipsB)),
                Math.max(0, distance), simulatorIntelFactor(intel)));
    }

    /** Alcance máximo de las armas montadas que disparan (tope del deslizador de distancia del duelo). */
    public int duelRange() {
        return loadouts.findAll().stream().map(ShipClassWeapon::getWeapon).filter(w -> !w.isPassive())
                .mapToInt(Weapon::getRangeUnits).max().orElse(0);
    }

    private List<ShipClassWeapon> loadoutOf(ShipClass c) {
        return loadouts.findByShipClassId(c.getId()).stream()
                .sorted(Comparator.comparingInt(ShipClassWeapon::getSlot)).toList();
    }

    private static int duelShips(int ships) {
        return Math.max(1, Math.min(DUEL_MAX_SHIPS, ships));
    }

    /** Factor de puntería del nivel elegido: la referencia (×1) o el de IntelLevel. */
    private static double simulatorIntelFactor(String intel) {
        if (intel == null || SIM_REFERENCE_INTEL.equals(intel)) {
            return BalanceFormulas.REFERENCE_INTEL_ACCURACY;
        }
        try {
            return CombatFormulas.intelAccuracyFactor(IntelLevel.valueOf(intel).threshold());
        } catch (IllegalArgumentException e) {
            return BalanceFormulas.REFERENCE_INTEL_ACCURACY;
        }
    }

    private List<ShipClass> sortedClasses() {
        return classes.findAll().stream().filter(c -> !c.isColoniesOnly())   // las del modo colonias no entran
                .sorted(Comparator.comparing(ShipClass::getId)).toList();
    }
}
