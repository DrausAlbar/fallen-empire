package com.microgames.fallenempire.factions.catalog.seed;

import com.microgames.fallenempire.factions.catalog.Faction;
import com.microgames.fallenempire.factions.catalog.FactionRepository;
import com.microgames.fallenempire.factions.rules.FactionBehaviors;
import com.microgames.fallenempire.factions.rules.MarketRules;
import com.microgames.fallenempire.map.catalog.SectorRole;

/**
 * Las cuatro facciones iniciales (docs/plan-colonias.md 8.1, decisión del usuario del 22-12-2026): el Imperio Caído
 * en el núcleo, que comercia T1–T4, y las tres facciones en sus zonas, que comercian T1–T2; todas a ±13 % del precio
 * de referencia. Solo si la tabla está vacía; después manda la herramienta.
 */
public final class FactionCatalogBaseline {

    public static final String EMPIRE = "FAC01";
    static final String CORE_TIERS = "T1,T2,T3,T4";
    static final String ZONE_TIERS = "T1,T2";

    private FactionCatalogBaseline() {
    }

    public static void seed(FactionRepository repo) {
        if (repo.count() > 0) {
            return;
        }
        double spread = MarketRules.DEFAULT_SPREAD_PERCENT;
        String trader = FactionBehaviors.TRADER;
        repo.save(new Faction(EMPIRE, "El Imperio Caído", "Lo que queda del Imperio: el mercado principal de la galaxia",
                "#FACC15", SectorRole.IMPERIAL_CORE, 0, CORE_TIERS, spread, trader));
        repo.save(new Faction("FAC02", "Los Legitimistas", "La continuidad imperial", "#60A5FA",
                SectorRole.FACTION_ZONE, 1, ZONE_TIERS, spread, trader));
        repo.save(new Faction("FAC03", "Los Constitucionalistas", "La reforma del Imperio", "#34D399",
                SectorRole.FACTION_ZONE, 2, ZONE_TIERS, spread, trader));
        repo.save(new Faction("FAC04", "Los Autonomistas Económicos", "La libertad institucional", "#F472B6",
                SectorRole.FACTION_ZONE, 3, ZONE_TIERS, spread, trader));
    }
}