package com.microgames.fallenempire.economy.catalog.seed;

import com.microgames.fallenempire.economy.catalog.MarketGroup;
import com.microgames.fallenempire.economy.catalog.MarketGroupRepository;
import com.microgames.fallenempire.economy.catalog.ProductionBuilding;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.economy.catalog.Recipe;
import com.microgames.fallenempire.economy.catalog.RecipeInput;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceFamily;
import com.microgames.fallenempire.economy.catalog.ResourceFamilyRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** El catálogo de economía inicial en tablas de memoria, para los tests de otros paquetes (lugares, herramienta). */
public final class ResourceCatalogFixture {

    public final MemoryTable<ProductionBuilding> buildings = new MemoryTable<>("fe_production_building", 1);
    public final MemoryTable<MarketGroup> groups = new MemoryTable<>("fe_market_group", 1);
    public final MemoryTable<Resource> resources = new MemoryTable<>("fe_resource", 1);
    public final MemoryTable<Recipe> recipes = new MemoryTable<>("fe_recipe", 1);
    public final MemoryTable<RecipeInput> inputs = new MemoryTable<>("fe_recipe_input", 1);
    public final MemoryTable<ResourceFamily> families = new MemoryTable<>("fe_resource_family", 1);

    /** Tablas sembradas con el catálogo inicial. */
    public static ResourceCatalogFixture seeded() {
        ResourceCatalogFixture f = new ResourceCatalogFixture();
        ResourceCatalogBaseline.seed(f.buildings.repository(ProductionBuildingRepository.class),
                f.groups.repository(MarketGroupRepository.class), f.resources.repository(ResourceRepository.class),
                f.recipes.repository(RecipeRepository.class), f.inputs.repository(RecipeInputRepository.class),
                f.families.repository(ResourceFamilyRepository.class));
        return f;
    }
}
