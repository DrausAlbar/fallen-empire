package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.economy.catalog.ResourceTier;
import com.microgames.fallenempire.factions.Markets;
import com.microgames.fallenempire.factions.catalog.Faction;
import com.microgames.fallenempire.factions.catalog.FactionRepository;
import com.microgames.fallenempire.factions.rules.MarketRules;

/**
 * Pestaña Mapa → Facciones (docs/plan-colonias.md 8.1): las facciones no jugadoras, dónde están, qué niveles de
 * recurso comercian y con qué margen, con la lista de precios que resulta.
 */
@Service
public class AdminFactionService {

    static final Pattern COLOR = Pattern.compile("^#[0-9A-Fa-f]{6}$");
    static final List<String> TIERS = Arrays.stream(ResourceTier.values()).map(Enum::name)
            .filter(n -> n.matches("T\\d")).toList();

    private final FactionRepository factions;
    private final Markets markets;

    public AdminFactionService(FactionRepository factions, Markets markets) {
        this.factions = factions;
        this.markets = markets;
    }

    public record Price(String code, String name, String tier, String reference, String buy, String sell) {
    }

    public record Row(String code, String name, String idea, String color, String place, List<String> tiers,
                      String spread, List<Price> prices) {
    }

    public record Page(List<Row> rows, List<String> tiers) {
    }

    @Transactional(readOnly = true)
    public Page page() {
        List<Row> rows = new ArrayList<>();
        for (Faction f : factions.findAllByOrderByCode()) {
            List<Price> prices = markets.quotes(f).stream().map(q -> new Price(q.code(), q.name(), q.tier(),
                    money(q.reference()), money(q.buy()), money(q.sell()))).toList();
            String place = f.role().getLabel() + (f.getZone() > 0 ? " " + f.getZone() : "");
            rows.add(new Row(f.getCode(), f.getName(), f.getIdea(), f.getColor(), place, f.tiers(),
                    plain(f.getSpreadPercent()), prices));
        }
        return new Page(rows, TIERS);
    }

    @Transactional
    public List<String> save(String code, Map<String, String> form) {
        Optional<Faction> found = factions.findByCode(code);
        if (found.isEmpty()) {
            return List.of("Esa facción no existe.");
        }
        Faction f = found.get();
        List<String> errors = new ArrayList<>();
        String name = form.getOrDefault("name", "").trim();
        if (name.isEmpty() || name.length() > Faction.MAX_NAME) {
            errors.add("El nombre tiene que tener entre 1 y " + Faction.MAX_NAME + " caracteres.");
        } else if (factions.findAllByOrderByCode().stream().anyMatch(o -> !o.getCode().equals(code)
                && o.getName().equalsIgnoreCase(name))) {
            errors.add("Ya hay otra facción con ese nombre.");
        }
        String idea = form.getOrDefault("idea", "").trim();
        if (idea.length() > Faction.MAX_IDEA) {
            errors.add("La idea tiene como mucho " + Faction.MAX_IDEA + " caracteres.");
        }
        String color = form.getOrDefault("color", "").trim();
        if (!COLOR.matcher(color).matches()) {
            errors.add("El color tiene que ser #RRGGBB.");
        }
        List<String> tiers = TIERS.stream().filter(t -> form.containsKey("tier_" + t)).toList();
        Double spread = number(form.get("spread"));
        if (spread == null || spread < 0 || spread > MarketRules.MAX_SPREAD_PERCENT) {
            errors.add("El margen tiene que estar entre 0 y " + plain(MarketRules.MAX_SPREAD_PERCENT) + " %.");
        }
        if (!errors.isEmpty()) {
            return errors;
        }
        f.setName(name);
        f.setIdea(idea);
        f.setColor(color.toUpperCase(Locale.ROOT));
        f.setTradeTiers(String.join(",", tiers));
        f.setSpreadPercent(spread);
        return List.of();
    }

    static Double number(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Double.parseDouble(raw.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static String money(double v) {
        return String.format(Locale.forLanguageTag("es"), "%,.2f", v);
    }

    static String plain(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}