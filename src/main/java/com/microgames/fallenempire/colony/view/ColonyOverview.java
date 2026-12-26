package com.microgames.fallenempire.colony.view;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.microgames.fallenempire.colony.ColonyEconomy;
import com.microgames.fallenempire.colony.ColonyFlows;
import com.microgames.fallenempire.colony.rules.EnergyBalance;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.colony.rules.StorageLedger;
import com.microgames.fallenempire.economy.ReferencePrices;
import com.microgames.fallenempire.economy.catalog.NeedTier;
import com.microgames.fallenempire.game.rules.ImperialCalendar;

/**
 * La parte de arriba de la página de la colonia: necesidades coloniales, producción (lo que hay y lo que cabe de cada recurso),
 * edificios construidos y totales del planeta. Puras; {@link ColonyViewService} les da los datos.
 */
final class ColonyOverview {

    static final String STARVED = "faltan ingredientes";
    /** Menos de esto se enseña con un decimal; por debajo de {@link #TINY}, con dos. */
    private static final double DECIMALS_BELOW = 100;
    private static final double TINY = 0.1;
    private static final double ZERO = 0.005;

    private ColonyOverview() {
    }

    /** Lo que hay que saber de la colonia para sus recursos; {@code cards}: sus tarjetas flotantes. */
    record Numbers(Map<String, ColonyFlows.Flow> flows, StorageLedger ledger, FlowCards cards, int pulseSeconds) {
    }

    // ---------- Necesidades ----------

    /** La energía de la colonia: su balance y lo que hay y cabe en la reserva de energía. */
    record Power(EnergyBalance balance, double stored, long capacity) {
    }

    /** Las necesidades por nivel; en las básicas van primero los créditos ({@code credits}: los del jugador) y la energía.
     * {@code met}: % cubierto en el último pulso. */
    static List<ColonyViews.NeedGroup> needs(List<ColonyEconomy.Need> needs, long credits, Power power, Numbers n,
                                             Map<NeedTier, Integer> met) {
        List<ColonyViews.NeedGroup> out = new ArrayList<>();
        for (NeedTier tier : NeedTier.values()) {
            List<ColonyViews.FlowRow> rows = new ArrayList<>();
            if (tier == NeedTier.BASIC) {
                rows.add(new ColonyViews.FlowRow(n.cards().of(BuildingCards.CREDITS), DomainText.number(credits), "", ""));
                rows.add(energy(power, n));
            }
            needs.stream().filter(x -> x.tier() == tier).map(x -> row(flow(x.code(), n), n)).forEach(rows::add);
            if (!rows.isEmpty()) {
                out.add(new ColonyViews.NeedGroup(tier == NeedTier.BASIC ? "Básicas" : tier.getLabel(),
                        met.getOrDefault(tier, 0), rows));
            }
        }
        return out;
    }

    private static ColonyViews.FlowRow energy(Power p, Numbers n) {
        EnergyBalance e = p.balance();
        return new ColonyViews.FlowRow(n.cards().of(ReferencePrices.ENERGY), StorageViewService.number(p.stored()),
                DomainText.number(p.capacity()),
                e.net() < 0 ? "cubre el " + Math.round(e.coverage() * 100) + " %" : "");
    }

    private static ColonyFlows.Flow flow(String code, Numbers n) {
        return n.flows().getOrDefault(code, new ColonyFlows.Flow(code, 0, 0, 0));
    }

    // ---------- Producción ----------

    /** Las demás mercancías que la colonia produce o gasta, por código (de materias primas a productos finales). */
    static List<ColonyViews.FlowRow> production(List<ColonyEconomy.Need> needs, Numbers n) {
        List<String> needed = needs.stream().map(ColonyEconomy.Need::code).toList();
        return n.flows().values().stream().filter(f -> !needed.contains(f.code())).map(f -> row(f, n)).toList();
    }

    /** Una mercancía: lo que hay, lo que cabe y aviso si se agota o se para. */
    private static ColonyViews.FlowRow row(ColonyFlows.Flow f, Numbers n) {
        return new ColonyViews.FlowRow(n.cards().of(f.code()), StorageViewService.number(StorageViewService.stock(n.ledger(), f.code())),
                DomainText.number(StorageViewService.capacity(n.ledger(), f.code())), note(f, n));
    }

    private static String note(ColonyFlows.Flow f, Numbers n) {
        if (f.starved()) {
            return STARVED;
        }
        if (f.net() > -ZERO) {
            return "";
        }
        double stock = StorageViewService.stock(n.ledger(), f.code());
        return stock < 0.5 ? "agotado"
                : "se agota en " + ImperialCalendar.duration((long) (stock / -f.net() * n.pulseSeconds()));
    }

    // ---------- Edificios y totales ----------

    /** Los edificios construidos, en el orden de sus distritos. */
    static List<ColonyViews.BuildingChip> buildings(List<ColonyViews.SiteView> sites) {
        List<ColonyViews.BuildingChip> out = new ArrayList<>();
        for (ColonyViews.SiteView s : sites) {
            s.slots().stream().filter(sl -> !sl.building().isEmpty()).forEach(sl -> out.add(
                    new ColonyViews.BuildingChip(s.position(), s.title(), sl.building(), sl.level(), sl.maxLevel(),
                            !sl.queued().isEmpty(), sl.icon(), sl.balance(), sl.stops())));
        }
        return out;
    }

    /** Edificios y cupos de toda la colonia, y distritos naturales en uso y totales (el orbital siempre está). */
    static ColonyViews.Totals totals(List<ColonyViews.SiteView> sites) {
        int built = sites.stream().mapToInt(ColonyViews.SiteView::built).sum();
        int slots = sites.stream().mapToInt(s -> s.slots().size()).sum();
        List<ColonyViews.SiteView> natural = sites.stream()
                .filter(s -> s.position() != ColonyLayout.ORBITAL_POSITION).toList();
        return new ColonyViews.Totals(built, slots, (int) natural.stream().filter(s -> s.built() > 0).count(),
                natural.size());
    }

    // ---------- Texto ----------

    /** 0,02 · 0,6 · 18 · 36,5 · 1250. */
    static String amount(double v) {
        double abs = Math.abs(v);
        if (abs >= ZERO && abs < TINY) {
            return String.format(Locale.ROOT, "%.2f", abs).replace('.', ',');
        }
        double rounded = Math.round(abs * 10) / 10.0;
        if (abs >= DECIMALS_BELOW || rounded == Math.rint(rounded)) {
            return DomainText.number(Math.round(abs));
        }
        return String.format(Locale.ROOT, "%.1f", rounded).replace('.', ',');
    }

    static String signed(double v) {
        return Math.abs(v) < ZERO ? "0" : (v > 0 ? "+" : "−") + amount(v);
    }

    /** La clase del balance: si gana, si pierde o ninguna. */
    static String state(double net) {
        return net <= -ZERO ? "mal" : net >= ZERO ? "bien" : "";
    }
}
