package com.microgames.fallenempire.economy.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Ingrediente de una receta, en su orden; la cantidad por lote es null mientras esté por definir (P5c). */
@Entity
@Table(name = "fe_recipe_input")
public class RecipeInput {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipe_id", nullable = false)
    private Recipe recipe;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resource_id", nullable = false)
    private Resource resource;

    /** Orden del ingrediente en la receta (1, 2, 3…). */
    @Column(nullable = false)
    private int position;

    /** Cantidad por lote; null = por definir. */
    @Column
    private Double quantity;

    protected RecipeInput() {
    }

    public RecipeInput(Recipe recipe, Resource resource, int position, Double quantity) {
        this.recipe = recipe;
        this.resource = resource;
        this.position = position;
        this.quantity = quantity;
    }

    public Long getId() { return id; }
    public Recipe getRecipe() { return recipe; }
    public Resource getResource() { return resource; }
    public int getPosition() { return position; }
    public Double getQuantity() { return quantity; }
}
