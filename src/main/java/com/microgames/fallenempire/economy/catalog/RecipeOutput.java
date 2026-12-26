package com.microgames.fallenempire.economy.catalog;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Coproducto de una receta (docs/diseno-distritos.md 7.3): otro recurso que sale en cada lote además del producto, en
 * menor cantidad (la hematita del aluminio, el oxígeno de la electrólisis). Su cantidad por lote es fija:
 * un coproducto sin cantidad no tendría sentido.
 */
@Entity
@Table(name = "fe_recipe_output")
public class RecipeOutput {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipe_id", nullable = false)
    private Recipe recipe;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resource_id", nullable = false)
    private Resource resource;

    /** Orden del coproducto en la receta (1, 2, 3…). */
    @Column(nullable = false)
    private int position;

    /** Cantidad por lote. */
    @Column(nullable = false)
    private double quantity;

    protected RecipeOutput() {
    }

    public RecipeOutput(Recipe recipe, Resource resource, int position, double quantity) {
        this.recipe = recipe;
        this.resource = resource;
        this.position = position;
        this.quantity = quantity;
    }

    /** Coproductos agrupados por id de receta, cada lista en su orden. */
    public static Map<Long, List<RecipeOutput>> byRecipe(Collection<RecipeOutput> all) {
        Map<Long, List<RecipeOutput>> out = new HashMap<>();
        all.forEach(o -> out.computeIfAbsent(o.getRecipe().getId(), k -> new ArrayList<>()).add(o));
        out.values().forEach(l -> l.sort(Comparator.comparingInt(RecipeOutput::getPosition)));
        return out;
    }

    public Long getId() { return id; }
    public Recipe getRecipe() { return recipe; }
    public Resource getResource() { return resource; }
    public int getPosition() { return position; }
    public double getQuantity() { return quantity; }
}
