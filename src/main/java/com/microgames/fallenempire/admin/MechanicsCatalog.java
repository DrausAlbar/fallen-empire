package com.microgames.fallenempire.admin;

import java.util.List;
import java.util.function.Supplier;

import com.microgames.fallenempire.battle.core.doc.DocRule;
import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.battle.mechanics.ammo.AmmoDoc;
import com.microgames.fallenempire.battle.mechanics.damage.DamageDoc;
import com.microgames.fallenempire.battle.mechanics.gunnery.GunneryDoc;
import com.microgames.fallenempire.battle.mechanics.intel.IntelDoc;
import com.microgames.fallenempire.battle.mechanics.missiles.MissilesDoc;
import com.microgames.fallenempire.battle.mechanics.movement.MovementDoc;
import com.microgames.fallenempire.battle.mechanics.sensors.SensorsDoc;
import com.microgames.fallenempire.battle.mechanics.service.ServiceDoc;
import com.microgames.fallenempire.battle.mechanics.signature.SignatureDoc;
import com.microgames.fallenempire.battle.mechanics.tracking.TrackingDoc;
import com.microgames.fallenempire.battle.missions.bombing.BombingDoc;
import com.microgames.fallenempire.battle.missions.reconnaissance.ReconnaissanceDoc;
import com.microgames.fallenempire.battle.objective.ObjectiveDoc;
import com.microgames.fallenempire.battle.objective.end.BattleEndDoc;
import com.microgames.fallenempire.battle.orders.OrdersDoc;
import com.microgames.fallenempire.battle.rules.TimeDoc;
import com.microgames.fallenempire.battle.turn.TurnDoc;
import com.microgames.fallenempire.factions.FactionsDoc;
import com.microgames.fallenempire.factions.MarketDoc;
import com.microgames.fallenempire.factions.TradeRouteDoc;
import com.microgames.fallenempire.colony.ColonyDoc;
import com.microgames.fallenempire.diplomacy.DiplomacyDoc;
import com.microgames.fallenempire.fleet.ColonizationDoc;
import com.microgames.fallenempire.fleet.FleetDoc;
import com.microgames.fallenempire.fleet.InactivityDoc;
import com.microgames.fallenempire.logistics.LogisticsDoc;
import com.microgames.fallenempire.warfare.EncounterDoc;
import com.microgames.fallenempire.strategic.StrategicDoc;
import com.microgames.fallenempire.victory.ControlDoc;
import com.microgames.fallenempire.victory.VictoryDoc;
import com.microgames.fallenempire.warfare.AutoCombatDoc;
import com.microgames.fallenempire.warfare.BattleResolverDoc;
import com.microgames.fallenempire.warfare.DefenseDoc;
import com.microgames.fallenempire.warfare.ProtectionDoc;
import com.microgames.fallenempire.warfare.SiegeDoc;

/**
 * Pestaña Mecánicas: junta las fichas (DocSection) que cada mecánica y misión escribe en su clase *Doc, junto a su
 * código, en el orden en que conviene leerlas. Para una mecánica nueva: su *Doc en su paquete y una línea aquí (en
 * DOCS si es de la batalla, en COLONY_DOCS si es del modo colonias).
 */
final class MechanicsCatalog {

    /** Las fichas, en orden de lectura. */
    static final List<Supplier<DocSection>> DOCS = List.of(
            TimeDoc::doc,
            TurnDoc::doc,
            SignatureDoc::doc,
            MovementDoc::doc,
            IntelDoc::doc,
            SensorsDoc::doc,
            TrackingDoc::doc,
            GunneryDoc::doc,
            DamageDoc::doc,
            MissilesDoc::doc,
            AmmoDoc::doc,
            ServiceDoc::doc,
            OrdersDoc::doc,
            ReconnaissanceDoc::doc,
            BombingDoc::doc,
            ObjectiveDoc::doc,
            BattleEndDoc::doc);

    /** Las fichas del modo colonias: el tiempo y el motor, y sus piezas intercambiables (docs/plan-colonias.md 5.3). */
    static final List<Supplier<DocSection>> COLONY_DOCS = List.of(
            StrategicDoc::doc,
            ColonyDoc::doc,
            ColonizationDoc::doc,
            FleetDoc::doc,
            LogisticsDoc::doc,
            DiplomacyDoc::doc,
            EncounterDoc::doc,
            AutoCombatDoc::doc,
            DefenseDoc::doc,
            ControlDoc::doc,
            VictoryDoc::doc,
            BattleResolverDoc::doc,
            ProtectionDoc::doc,
            InactivityDoc::doc,
            SiegeDoc::doc,
            FactionsDoc::doc,
            MarketDoc::doc,
            TradeRouteDoc::doc);

    private MechanicsCatalog() {
    }

    /** Las fichas de la batalla para la vista de la herramienta. */
    static List<AdminView.Section> sections() {
        return views(DOCS);
    }

    /** Las fichas del modo colonias para la vista de la herramienta. */
    static List<AdminView.Section> colonySections() {
        return views(COLONY_DOCS);
    }

    private static List<AdminView.Section> views(List<Supplier<DocSection>> docs) {
        return docs.stream().map(d -> view(d.get())).toList();
    }

    private static AdminView.Section view(DocSection d) {
        return new AdminView.Section(d.id(), d.icon(), d.title(), d.text(),
                d.rules().stream().map(MechanicsCatalog::view).toList(), d.steps());
    }

    private static AdminView.Rule view(DocRule r) {
        return new AdminView.Rule(r.name(), r.value(), r.note());
    }
}
