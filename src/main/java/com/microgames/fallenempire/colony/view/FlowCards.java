package com.microgames.fallenempire.colony.view;

import java.util.HashMap;
import java.util.Map;

import com.microgames.fallenempire.colony.ColonyFlows;
import com.microgames.fallenempire.colony.rules.EnergyBalance;
import com.microgames.fallenempire.economy.ReferencePrices;
import com.microgames.fallenempire.economy.catalog.Resource;

/**
 * Las tarjetas flotantes de los recursos de una colonia: lo que se produce, lo que se consume y el balance por turno de
 * trabajo. Son las mismas en los recursos de la colonia, en las tarjetas de sus edificios y en su almacén
 * (fragments/flotantes_fr.html). Los créditos y la energía también tienen la suya.
 */
final class FlowCards {

    /** Los colores de los créditos y la energía: los de la infraestructura. */
    private static final int BASE_TIER = 0;

    private final Map<String, Resource> resources;
    private final Map<String, ColonyViews.FlowCard> cards = new HashMap<>();

    FlowCards(Map<String, ColonyFlows.Flow> flows, Map<String, Resource> resources) {
        this.resources = resources;
        flows.values().forEach(f -> cards.put(f.code(), good(f)));
    }

    FlowCards withCredits(double produced, double consumed) {
        cards.put(BuildingCards.CREDITS, card(BuildingCards.CREDITS, "Créditos", BASE_TIER, produced, consumed));
        return this;
    }

    FlowCards withEnergy(EnergyBalance e) {
        cards.put(ReferencePrices.ENERGY, energy(e.produced(), e.consumed()));
        return this;
    }

    /** La de ese recurso; a cero si la colonia ni lo produce ni lo gasta. */
    ColonyViews.FlowCard of(String code) {
        ColonyViews.FlowCard card = cards.get(code);
        return card != null ? card : good(new ColonyFlows.Flow(code, 0, 0, 0));
    }

    static ColonyViews.FlowCard energy(double produced, double consumed) {
        return card(ReferencePrices.ENERGY, "Energía", BASE_TIER, produced, consumed);
    }

    private ColonyViews.FlowCard good(ColonyFlows.Flow f) {
        Resource r = resources.get(f.code());
        return card(f.code(), r == null ? f.code() : r.getName(), r == null ? BASE_TIER : r.getTier().ordinal(),
                f.produced(), f.consumed());
    }

    private static ColonyViews.FlowCard card(String code, String name, int tier, double produced, double consumed) {
        double net = produced - consumed;
        return new ColonyViews.FlowCard(code, name, tier, ColonyOverview.amount(produced),
                ColonyOverview.amount(consumed), ColonyOverview.signed(net), ColonyOverview.state(net));
    }
}
