package com.microgames.fallenempire.admin;

import java.util.List;

/** Datos de la pestaña Recursos de la herramienta (catálogo de economía): listado, ficha con su cadena y formularios. */
public final class ResourceViews {

    private ResourceViews() {
    }

    /** Recurso enlazable dentro de una cadena: detail es la cantidad, el edificio o lo que toque en cada lista. */
    public record Link(String code, String name, String tier, int depth, String detail) {
    }

    /** Fila del listado. */
    public record Row(String code, String name, String tier, String group, String subcategory, String scope,
                      String market, String origin, int depth, int uses, boolean warning) {
    }

    /** Recursos de un nivel. */
    public record TierSection(String tier, String label, List<Row> rows) {
    }

    /** Aviso del catálogo (un recurso sin origen, un ciclo…); code es null si no es de un recurso. */
    public record Warning(String code, String name, String text) {
    }

    public record Index(List<TierSection> sections, List<Warning> warnings, int resources, int recipes,
                        int buildings, int marketGroups, int maxDepth, int inputs, int inputsWithoutQuantity) {
    }

    /** Recursos de una misma profundidad en una cadena. */
    public record Layer(int depth, List<Link> items) {
    }

    /**
     * Cadena de un recurso: ingredientes → recurso → recetas donde se usa, y la cadena completa a cada lado;
     * {@code coproducts}: lo que su receta da además; {@code alsoFrom}: recetas que lo dan como coproducto.
     */
    public record Chain(List<Link> inputs, String recipeCode, String building, String recipeNotes, String extractedBy,
                        List<Link> uses, List<Layer> upstream, List<Link> raw, List<Layer> downstream,
                        List<Link> coproducts, List<Link> alsoFrom) {
    }

    public record Detail(String code, String name, String tier, String scope, int depth, List<AdminView.Stat> facts,
                         String notes, Chain chain) {
    }

    /** Fila de ingrediente del formulario: código del recurso y cantidad por lote (texto tal cual). */
    public record IngredientRow(String resource, String quantity) {
    }

    /** Formulario de un recurso (nuevo o existente), con los valores como texto. */
    public record Form(String code, boolean isNew, String name, String tier, String group, String subcategory,
                       String unit, String scope, String marketGroup, String volatility, String strategicValue,
                       String extractionBuilding, String family, String storageType, boolean hasRecipe, String recipeCode,
                       String building,
                       String recipeNotes, String notes, List<IngredientRow> ingredients,
                       List<IngredientRow> coproducts) {
    }

    /** Opción de un selector. */
    public record Choice(String value, String label) {
    }

    /** Opciones agrupadas (optgroup). */
    public record ChoiceGroup(String label, List<Choice> choices) {
    }

    /** Listas de opciones del formulario. */
    public record Choices(List<Choice> tiers, List<Choice> groups, List<Choice> units, List<Choice> scopes,
                          List<Choice> marketGroups, List<Choice> volatilities, List<Choice> strategicValues,
                          List<Choice> buildings, List<Choice> families, List<Choice> storageTypes, List<ChoiceGroup> resources,
                          int maxIngredients, int maxCoproducts) {
    }

    /** Edificio de producción con lo que extrae o genera y lo que fabrica (sale de recursos y recetas). */
    public record BuildingRow(String code, String name, String function, List<Link> extracts, List<Link> makes) {
    }

    /** Grupo de mercado con sus recursos. */
    public record MarketGroupRow(String code, String name, String demand, String volatility, List<Link> members) {
    }
}
