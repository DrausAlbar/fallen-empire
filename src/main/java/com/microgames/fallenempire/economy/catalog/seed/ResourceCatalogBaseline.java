package com.microgames.fallenempire.economy.catalog.seed;

import static com.microgames.fallenempire.economy.catalog.Rating.HIGH;
import static com.microgames.fallenempire.economy.catalog.Rating.LOW;
import static com.microgames.fallenempire.economy.catalog.Rating.MEDIUM;
import static com.microgames.fallenempire.economy.catalog.Rating.SPECIAL;
import static com.microgames.fallenempire.economy.catalog.Rating.VERY_HIGH;
import static com.microgames.fallenempire.economy.catalog.ResourceGroup.COMPONENT;
import static com.microgames.fallenempire.economy.catalog.ResourceGroup.INFRASTRUCTURE;
import static com.microgames.fallenempire.economy.catalog.ResourceGroup.MANUFACTURED;
import static com.microgames.fallenempire.economy.catalog.ResourceGroup.PROGRESS;
import static com.microgames.fallenempire.economy.catalog.ResourceGroup.RAW_MATERIAL;
import static com.microgames.fallenempire.economy.catalog.ResourceGroup.REFINED;
import static com.microgames.fallenempire.economy.catalog.ResourceScope.COLONY;
import static com.microgames.fallenempire.economy.catalog.ResourceScope.GOOD;
import static com.microgames.fallenempire.economy.catalog.ResourceTier.T0;
import static com.microgames.fallenempire.economy.catalog.ResourceTier.T1;
import static com.microgames.fallenempire.economy.catalog.ResourceTier.T2;
import static com.microgames.fallenempire.economy.catalog.ResourceTier.T3;
import static com.microgames.fallenempire.economy.catalog.ResourceTier.T4;
import static com.microgames.fallenempire.economy.catalog.ResourceUnit.POINT;
import static com.microgames.fallenempire.economy.catalog.ResourceUnit.TON;
import static com.microgames.fallenempire.economy.catalog.ResourceUnit.UNIT;

import java.util.HashMap;
import java.util.Map;

import com.microgames.fallenempire.economy.catalog.MarketGroup;
import com.microgames.fallenempire.economy.catalog.MarketGroupRepository;
import com.microgames.fallenempire.economy.catalog.ProductionBuilding;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.economy.catalog.Rating;
import com.microgames.fallenempire.economy.catalog.Recipe;
import com.microgames.fallenempire.economy.catalog.RecipeInput;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.NeedTier;
import com.microgames.fallenempire.economy.catalog.ResourceFamily;
import com.microgames.fallenempire.economy.catalog.ResourceFamilyRepository;
import com.microgames.fallenempire.economy.catalog.ResourceGroup;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.economy.catalog.ResourceTier;
import com.microgames.fallenempire.economy.catalog.ResourceUnit;

/**
 * Catálogo de economía de una base de datos vacía: el diseño del usuario (docs/catalogo_economia_espacial_reparado.ods)
 * con las correcciones del 22-12-2026 (docs/plan-colonias.md, P5 y P5b): recurso propio para el módulo de guiado
 * (RES062) y su sitio en la receta de los misiles; receta grafito → carbono (REC045); cada receta en uno de los
 * edificios de la hoja Edificios (más la Fábrica civil, BLD017); energía de consumo de la colonia; el grupo de mercado
 * de cada recurso, el de su fila (la hoja GruposMercado solo da la demanda y la volatilidad de diez de ellos). Las
 * cantidades por lote quedan por definir (null). Después se edita en la herramienta: este seeder solo carga si la tabla
 * de recursos está vacía. Las familias de los recursos extraíbles (2.3) se cargan aparte y se asignan solo a los
 * recursos que aún no tienen.
 */
final class ResourceCatalogBaseline {

    private ResourceCatalogBaseline() {
    }

    static void seed(ProductionBuildingRepository buildings, MarketGroupRepository groups, ResourceRepository resources,
                     RecipeRepository recipes, RecipeInputRepository inputs, ResourceFamilyRepository families) {
        if (resources.count() == 0) {
            if (buildings.count() == 0) {
                seedBuildings(buildings);
            }
            if (groups.count() == 0) {
                seedMarketGroups(groups);
            }
            Loader l = new Loader(buildings, groups, resources, recipes, inputs);
            seedResources(l);
            if (recipes.count() == 0) {
                seedRecipes(l);
            }
        }
        if (families.count() == 0) {
            seedFamilies(families);
        }
        ensureResourceFamilies(resources, families);
        ensureEconomyDrafts(resources, recipes);
    }

    static void seedFamilies(ResourceFamilyRepository repo) {
        // código, nombre, notas (de qué tipo de distrito salen: lo dice cada tipo de distrito del catálogo de lugares)
        family(repo, "FAM01", "Menas metálicas", "Hierro, aluminio y cobre: salen en los yacimientos.");
        family(repo, "FAM02", "Minerales", "Cuarzo, azufre y grafito: salen en los yacimientos.");
        family(repo, "FAM03", "Gases", "Salen en los yacimientos; abundan en los gigantes gaseosos.");
        family(repo, "FAM04", "Agua", "Hielo y acuíferos: sale en los yacimientos.");
        family(repo, "FAM05", "Agrícolas", "Cultivos y ganado: salen en los distritos fértiles.");
    }

    private static void family(ResourceFamilyRepository repo, String code, String name, String notes) {
        ResourceFamily f = new ResourceFamily(code, name);
        f.setNotes(notes);
        repo.save(f);
    }

    /** Recursos extraíbles y su familia (decidido el 22-12-2026, docs/plan-colonias.md 2.3). */
    static final Map<String, String> RESOURCE_FAMILIES = Map.ofEntries(
            Map.entry("RES002", "FAM01"), Map.entry("RES003", "FAM01"), Map.entry("RES004", "FAM01"),
            Map.entry("RES005", "FAM02"), Map.entry("RES006", "FAM02"), Map.entry("RES007", "FAM02"),
            Map.entry("RES008", "FAM03"), Map.entry("RES009", "FAM03"), Map.entry("RES010", "FAM03"),
            Map.entry("RES011", "FAM03"),
            Map.entry("RES000", "FAM04"),
            Map.entry("RES013", "FAM05"), Map.entry("RES014", "FAM05"), Map.entry("RES015", "FAM05"));

    /** Da su familia a los recursos extraíbles que aún no tienen (no toca los que ya tienen una). */
    static void ensureResourceFamilies(ResourceRepository resources, ResourceFamilyRepository families) {
        Map<String, ResourceFamily> byCode = new HashMap<>();
        families.findAll().forEach(f -> byCode.put(f.getCode(), f));
        for (Resource r : resources.findAll()) {
            ResourceFamily f = byCode.get(RESOURCE_FAMILIES.get(r.getCode()));
            if (r.getFamily() == null && f != null) {
                r.setFamily(f);
                resources.save(r);
            }
        }
    }

    /** Borrador de precios base de las materias primas (P5c): la energía y el agua, más baratas. */
    static final double RAW_BASE_PRICE = 1;
    static final Map<String, Double> CHEAP_BASE_PRICES = Map.of("RES000", 0.5, "RES001", 0.5);

    /** Borrador de necesidades de la población (P5f): recurso → nivel y consumo por 1000 habitantes y pulso. */
    record NeedDraft(NeedTier tier, double per1000) {
    }

    static final Map<String, NeedDraft> NEEDS = Map.of(
            "RES000", new NeedDraft(NeedTier.BASIC, 2), "RES027", new NeedDraft(NeedTier.BASIC, 2),
            "RES045", new NeedDraft(NeedTier.COMFORT, 1), "RES046", new NeedDraft(NeedTier.COMFORT, 0.5),
            "RES044", new NeedDraft(NeedTier.COMFORT, 0.5), "RES039", new NeedDraft(NeedTier.LUXURY, 0.3),
            "RES047", new NeedDraft(NeedTier.LUXURY, 0.05), "RES048", new NeedDraft(NeedTier.LUXURY, 0.2));

    /**
     * Da el borrador de precio base a las materias primas sin precio (las que no tienen receta y no son de progreso)
     * y su necesidad a los recursos del borrador que aún no tienen ninguna.
     */
    static void ensureEconomyDrafts(ResourceRepository resources, RecipeRepository recipes) {
        java.util.Set<Long> withRecipe = new java.util.HashSet<>();
        recipes.findAll().forEach(r -> withRecipe.add(r.getProduct().getId()));
        for (Resource r : resources.findAll()) {
            boolean changed = false;
            if (r.getBasePrice() == null && !withRecipe.contains(r.getId()) && r.getScope() != ResourceScope.PROGRESS) {
                r.setBasePrice(CHEAP_BASE_PRICES.getOrDefault(r.getCode(), RAW_BASE_PRICE));
                changed = true;
            }
            NeedDraft need = NEEDS.get(r.getCode());
            if (need != null && r.getNeedTier() == null) {
                r.setNeedTier(need.tier());
                r.setNeedPer1000(need.per1000());
                changed = true;
            }
            if (changed) {
                resources.save(r);
            }
        }
    }

    static void seedBuildings(ProductionBuildingRepository repo) {
        // código, nombre, función
        repo.save(new ProductionBuilding("BLD001", "Pozo / planta de tratamiento", "Extracción/servicio"));
        repo.save(new ProductionBuilding("BLD002", "Planta eléctrica", "Generación"));
        repo.save(new ProductionBuilding("BLD003", "Mina", "Extracción"));
        repo.save(new ProductionBuilding("BLD004", "Cantera", "Extracción"));
        repo.save(new ProductionBuilding("BLD005", "Gasífera", "Extracción"));
        repo.save(new ProductionBuilding("BLD006", "Granja / biofábrica", "Producción primaria"));
        repo.save(new ProductionBuilding("BLD007", "Refinería metalúrgica", "Refinado"));
        repo.save(new ProductionBuilding("BLD008", "Planta química", "Procesamiento químico"));
        repo.save(new ProductionBuilding("BLD009", "Refinería tecnológica", "Tecnología"));
        repo.save(new ProductionBuilding("BLD010", "Planta de polímeros", "Materiales"));
        repo.save(new ProductionBuilding("BLD011", "Planta alimentaria", "Alimentos"));
        repo.save(new ProductionBuilding("BLD012", "Taller mecánico", "Componentes"));
        repo.save(new ProductionBuilding("BLD013", "Fábrica electrónica", "Tecnología"));
        repo.save(new ProductionBuilding("BLD014", "Astillero civil", "Producto final"));
        repo.save(new ProductionBuilding("BLD015", "Fábrica militar", "Producto final"));
        repo.save(new ProductionBuilding("BLD016", "Refinería espacial", "Producto final"));
        repo.save(new ProductionBuilding("BLD017", "Fábrica civil", "Producto final"));
    }

    static void seedMarketGroups(MarketGroupRepository repo) {
        // código, nombre, demanda principal, volatilidad orientativa (GM11-GM18: los usa la hoja Recursos, sin datos)
        repo.save(new MarketGroup("GM01", "Metales básicos", "Construcción, metalurgia", "Media"));
        repo.save(new MarketGroup("GM02", "Minerales tecnológicos", "Semiconductores, óptica", "Alta"));
        repo.save(new MarketGroup("GM03", "Gases industriales", "Química, combustible, industria", "Media/Alta"));
        repo.save(new MarketGroup("GM04", "Químicos procesados", "Industria química, medicina, militar", "Alta"));
        repo.save(new MarketGroup("GM05", "Alimentos", "Consumo, población, raciones", "Baja/Media"));
        repo.save(new MarketGroup("GM06", "Metales procesados", "Construcción y fabricación", "Media"));
        repo.save(new MarketGroup("GM07", "Tecnología", "Electrónica y armamento", "Alta/Muy alta"));
        repo.save(new MarketGroup("GM08", "Industria espacial", "Naves y logística", "Alta"));
        repo.save(new MarketGroup("GM09", "Militar", "Conflictos y defensa", "Alta/Muy alta"));
        repo.save(new MarketGroup("GM10", "Consumo civil", "Población y economía civil", "Media/Alta"));
        repo.save(new MarketGroup("GM11", "Básicos", "", ""));
        repo.save(new MarketGroup("GM12", "Químicos básicos", "", ""));
        repo.save(new MarketGroup("GM13", "Materiales sintéticos", "", ""));
        repo.save(new MarketGroup("GM14", "Construcción", "", ""));
        repo.save(new MarketGroup("GM15", "Maquinaria", "", ""));
        repo.save(new MarketGroup("GM16", "Electrónica", "", ""));
        repo.save(new MarketGroup("GM17", "Medicina", "", ""));
        repo.save(new MarketGroup("GM18", "Energía y combustible", "", ""));
    }

    static void seedResources(Loader l) {
        // código, nombre, nivel, grupo, subcategoría, unidad, ámbito, grupo de mercado, volatilidad, valor estratégico,
        // edificio que lo extrae o genera, observaciones
        l.resource("RES000", "Agua", T0, INFRASTRUCTURE, "Soporte vital", UNIT, GOOD, "GM11", LOW, HIGH, "BLD001", "");
        l.resource("RES001", "Energía", T0, INFRASTRUCTURE, "Energía", UNIT, COLONY, null, null, HIGH, "BLD002",
                "De consumo de la colonia: ni se comercia ni se transporta.");
        l.resource("RES002", "Hematita", T1, RAW_MATERIAL, "Mena metálica", TON, GOOD, "GM01", MEDIUM, MEDIUM, "BLD003", "");
        l.resource("RES003", "Bauxita", T1, RAW_MATERIAL, "Mena metálica", TON, GOOD, "GM01", MEDIUM, MEDIUM, "BLD003", "");
        l.resource("RES004", "Calcopirita", T1, RAW_MATERIAL, "Mena metálica", TON, GOOD, "GM01", MEDIUM, MEDIUM, "BLD003", "");
        l.resource("RES005", "Cuarzo", T1, RAW_MATERIAL, "Mineral no metálico", TON, GOOD, "GM02", MEDIUM, HIGH, "BLD004", "");
        l.resource("RES006", "Azufre", T1, RAW_MATERIAL, "Mineral no metálico", TON, GOOD, "GM12", MEDIUM, MEDIUM, "BLD003", "");
        l.resource("RES007", "Grafito", T1, RAW_MATERIAL, "Mineral no metálico", TON, GOOD, "GM02", MEDIUM, MEDIUM, "BLD003",
                "Se refina en carbono (REC045).");
        l.resource("RES008", "Hidrógeno", T1, RAW_MATERIAL, "Gas", UNIT, GOOD, "GM03", HIGH, HIGH, "BLD005", "");
        l.resource("RES009", "Nitrógeno", T1, RAW_MATERIAL, "Gas", UNIT, GOOD, "GM03", LOW, MEDIUM, "BLD005", "");
        l.resource("RES010", "Helio", T1, RAW_MATERIAL, "Gas", UNIT, GOOD, "GM03", HIGH, HIGH, "BLD005", "");
        l.resource("RES011", "Oxígeno", T1, RAW_MATERIAL, "Gas", UNIT, GOOD, "GM03", MEDIUM, HIGH, "BLD005", "");
        l.resource("RES012", "Carbono", T2, REFINED, "Elemento industrial", TON, GOOD, "GM12", MEDIUM, MEDIUM, null,
                "Se obtiene del grafito (REC045).");
        l.resource("RES013", "Vegetal", T1, RAW_MATERIAL, "Agricultura", TON, GOOD, "GM05", MEDIUM, LOW, "BLD006", "");
        l.resource("RES014", "Animal", T1, RAW_MATERIAL, "Ganadería", TON, GOOD, "GM05", MEDIUM, LOW, "BLD006", "");
        l.resource("RES015", "Productos agrícolas", T1, RAW_MATERIAL, "Agricultura", TON, GOOD, "GM05", LOW, LOW, "BLD006",
                "Cosechas e insumos agrícolas.");
        l.resource("RES016", "Acero", T2, REFINED, "Metal", TON, GOOD, "GM06", MEDIUM, HIGH, null, "");
        l.resource("RES017", "Aluminio", T2, REFINED, "Metal", TON, GOOD, "GM06", MEDIUM, HIGH, null, "");
        l.resource("RES018", "Cobre", T2, REFINED, "Metal", TON, GOOD, "GM06", MEDIUM, HIGH, null, "");
        l.resource("RES019", "Ácidos químicos", T2, REFINED, "Químico", UNIT, GOOD, "GM04", HIGH, HIGH, null, "");
        l.resource("RES020", "Amoniaco", T2, REFINED, "Químico", UNIT, GOOD, "GM04", MEDIUM, HIGH, null, "");
        l.resource("RES021", "Nitratos", T2, REFINED, "Químico", UNIT, GOOD, "GM04", HIGH, HIGH, null,
                "Pendiente: su uso como fertilizante (P5d).");
        l.resource("RES022", "Silicio refinado", T2, REFINED, "Mineral tecnológico", UNIT, GOOD, "GM07", HIGH, HIGH, null, "");
        l.resource("RES023", "Obleas de cuarzo", T2, REFINED, "Material óptico", UNIT, GOOD, "GM07", HIGH, HIGH, null,
                "Uso óptico.");
        l.resource("RES024", "Obleas de silicio", T2, REFINED, "Semiconductor", UNIT, GOOD, "GM07", HIGH, VERY_HIGH, null, "");
        l.resource("RES025", "Polímeros", T2, REFINED, "Material sintético", UNIT, GOOD, "GM13", MEDIUM, MEDIUM, null, "");
        l.resource("RES026", "Productos sintéticos", T2, REFINED, "Material sintético", UNIT, GOOD, "GM13", MEDIUM, MEDIUM,
                null, "Compuestos y plásticos.");
        l.resource("RES027", "Alimentos procesados", T2, REFINED, "Alimento", TON, GOOD, "GM05", LOW, MEDIUM, null, "");
        l.resource("RES028", "Aleaciones metálicas", T2, REFINED, "Metal avanzado", TON, GOOD, "GM06", HIGH, HIGH, null, "");
        l.resource("RES029", "Placas metálicas", T3, COMPONENT, "Material estructural", UNIT, GOOD, "GM14", MEDIUM, HIGH,
                null, "");
        l.resource("RES030", "Materiales estructurales", T3, COMPONENT, "Material estructural", UNIT, GOOD, "GM14", MEDIUM,
                HIGH, null, "");
        l.resource("RES031", "Placas de naves", T3, COMPONENT, "Estructura espacial", UNIT, GOOD, "GM08", HIGH, HIGH, null, "");
        l.resource("RES032", "Piezas mecánicas", T3, COMPONENT, "Mecánico", UNIT, GOOD, "GM15", MEDIUM, HIGH, null, "");
        l.resource("RES033", "Componentes eléctricos", T3, COMPONENT, "Eléctrico", UNIT, GOOD, "GM16", MEDIUM, HIGH, null, "");
        l.resource("RES034", "Componentes electrónicos", T3, COMPONENT, "Electrónico", UNIT, GOOD, "GM16", HIGH, HIGH, null, "");
        l.resource("RES035", "Circuitos integrados", T3, COMPONENT, "Semiconductor", UNIT, GOOD, "GM07", HIGH, VERY_HIGH,
                null, "");
        l.resource("RES036", "Procesadores", T3, COMPONENT, "Computación", UNIT, GOOD, "GM07", HIGH, VERY_HIGH, null, "");
        l.resource("RES037", "Fibra óptica", T3, COMPONENT, "Comunicaciones", UNIT, GOOD, "GM07", MEDIUM, HIGH, null, "");
        l.resource("RES038", "Superconductores", T3, COMPONENT, "Material avanzado", UNIT, GOOD, "GM07", VERY_HIGH,
                VERY_HIGH, null, "");
        l.resource("RES039", "Alimentos enriquecidos", T3, COMPONENT, "Alimento", TON, GOOD, "GM05", MEDIUM, MEDIUM, null,
                "Los nitratos van a fertilizantes y a la producción agrícola, no a los alimentos.");
        l.resource("RES040", "Químicos médicos", T3, COMPONENT, "Químico especializado", UNIT, GOOD, "GM17", HIGH, HIGH,
                null, "");
        l.resource("RES041", "Explosivos", T3, COMPONENT, "Químico especializado", UNIT, GOOD, "GM09", HIGH, HIGH, null, "");
        l.resource("RES042", "Combustible", T3, COMPONENT, "Combustible", UNIT, GOOD, "GM18", HIGH, HIGH, null, "");
        l.resource("RES043", "Refrigerantes", T3, COMPONENT, "Químico especializado", UNIT, GOOD, "GM04", MEDIUM, HIGH,
                null, "");
        l.resource("RES044", "Raciones", T4, MANUFACTURED, "Alimento militar", UNIT, GOOD, "GM05", MEDIUM, HIGH, null, "");
        l.resource("RES045", "Bienes de consumo", T4, MANUFACTURED, "Civil", UNIT, GOOD, "GM10", MEDIUM, MEDIUM, null, "");
        l.resource("RES046", "Medicamentos", T4, MANUFACTURED, "Médico", UNIT, GOOD, "GM17", HIGH, HIGH, null, "");
        l.resource("RES047", "Naves y vehículos civiles", T4, MANUFACTURED, "Vehículo", UNIT, GOOD, "GM08", HIGH, HIGH,
                null, "Bien de consumo de la población.");
        l.resource("RES048", "Drogas recreativas", T4, MANUFACTURED, "Químico civil", UNIT, GOOD, "GM10", HIGH, LOW, null, "");
        l.resource("RES049", "Municiones", T4, MANUFACTURED, "Militar", UNIT, GOOD, "GM09", HIGH, HIGH, null, "");
        l.resource("RES050", "Misiles", T4, MANUFACTURED, "Armamento espacial", UNIT, GOOD, "GM09", VERY_HIGH, VERY_HIGH,
                null, "Receta simplificada con el módulo de guiado (RES062).");
        l.resource("RES051", "Sistemas de láser", T4, MANUFACTURED, "Armamento espacial", UNIT, GOOD, "GM09", HIGH, HIGH,
                null, "");
        l.resource("RES052", "Armas de naves", T4, MANUFACTURED, "Armamento espacial", UNIT, GOOD, "GM09", HIGH, VERY_HIGH,
                null, "");
        l.resource("RES053", "Emisores de escudo", T4, MANUFACTURED, "Defensa espacial", UNIT, GOOD, "GM09", HIGH,
                VERY_HIGH, null, "");
        l.resource("RES054", "Blindajes", T4, MANUFACTURED, "Defensa espacial", UNIT, GOOD, "GM08", MEDIUM, HIGH, null, "");
        l.resource("RES055", "Combustible espacial", T4, MANUFACTURED, "Combustible espacial", UNIT, GOOD, "GM18", HIGH,
                VERY_HIGH, null, "");
        l.resource("RES056", "Propulsores", T4, MANUFACTURED, "Propulsión", UNIT, GOOD, "GM08", HIGH, VERY_HIGH, null, "");
        l.resource("RES057", "Sensores", T4, MANUFACTURED, "Electrónica espacial", UNIT, GOOD, "GM07", HIGH, VERY_HIGH,
                null, "");
        l.resource("RES058", "Computadoras", T4, MANUFACTURED, "Computación", UNIT, GOOD, "GM07", HIGH, HIGH, null, "");
        l.resource("RES059", "Puntos de investigación", ResourceTier.SPECIAL, PROGRESS, "Investigación", POINT,
                ResourceScope.PROGRESS, null, null, SPECIAL, null, "Alimenta el árbol de tecnologías.");
        l.resource("RES060", "Control político", ResourceTier.SPECIAL, PROGRESS, "Política", POINT, ResourceScope.PROGRESS, null,
                null, SPECIAL, null, "Alimenta el árbol de políticas.");
        l.resource("RES061", "Influencia diplomática", ResourceTier.SPECIAL, PROGRESS, "Diplomacia", POINT, ResourceScope.PROGRESS,
                null, null, SPECIAL, null, "Alimenta la diplomacia.");
        l.resource("RES062", "Módulo de guiado", T4, MANUFACTURED, "Electrónica militar", UNIT, GOOD, "GM09", VERY_HIGH,
                VERY_HIGH, null, "Intermedio de los misiles, para no alargar su receta.");
    }

    static void seedRecipes(Loader l) {
        // código, producto, edificio, notas de diseño, ingredientes en orden (cantidades por definir)
        l.recipe("REC001", "RES016", "BLD007", "Receta de juego simplificada.", "RES002", "RES012", "RES001");
        l.recipe("REC002", "RES017", "BLD007", "Azufre e hidrógeno no son necesarios en la receta base.", "RES003", "RES001");
        l.recipe("REC003", "RES018", "BLD007", "", "RES004", "RES001");
        l.recipe("REC004", "RES019", "BLD008", "Receta ficticia/abstracta para el juego.",
                "RES006", "RES008", "RES000", "RES001");
        l.recipe("REC005", "RES020", "BLD008", "Corregida: no depende de nitratos.", "RES008", "RES009", "RES001");
        l.recipe("REC006", "RES021", "BLD008", "Receta simplificada; también puede alimentar la rama de fertilizantes.",
                "RES020", "RES019", "RES011");
        l.recipe("REC007", "RES022", "BLD009", "Conversión ficticia del cuarzo en silicio utilizable.",
                "RES005", "RES012", "RES001");
        l.recipe("REC008", "RES024", "BLD009", "", "RES022", "RES019", "RES001");
        l.recipe("REC009", "RES023", "BLD009", "Reservar para óptica y sensores.", "RES005", "RES019", "RES001");
        l.recipe("REC010", "RES025", "BLD010", "", "RES012", "RES008", "RES001");
        l.recipe("REC011", "RES026", "BLD010", "Materiales sintéticos y compuestos.", "RES025", "RES015", "RES001");
        l.recipe("REC012", "RES027", "BLD011", "", "RES013", "RES014", "RES000", "RES001");
        l.recipe("REC013", "RES028", "BLD007", "", "RES016", "RES017", "RES001");
        l.recipe("REC014", "RES029", "BLD012", "", "RES016", "RES001");
        l.recipe("REC015", "RES030", "BLD012", "", "RES016", "RES017", "RES018");
        l.recipe("REC016", "RES031", "BLD012", "", "RES028", "RES016", "RES018");
        l.recipe("REC017", "RES032", "BLD012", "", "RES016", "RES018", "RES017", "RES001");
        l.recipe("REC018", "RES033", "BLD013", "", "RES018", "RES025", "RES019", "RES001");
        l.recipe("REC019", "RES034", "BLD013", "", "RES024", "RES018", "RES025", "RES001");
        l.recipe("REC020", "RES035", "BLD009", "", "RES024", "RES018", "RES019", "RES001");
        l.recipe("REC021", "RES036", "BLD009", "", "RES035", "RES034", "RES038", "RES001");
        l.recipe("REC022", "RES037", "BLD009", "", "RES005", "RES019", "RES025", "RES001");
        l.recipe("REC023", "RES038", "BLD009", "", "RES028", "RES010", "RES001");
        l.recipe("REC024", "RES039", "BLD011",
                "Nitratos pasan a fertilizantes/producción agrícola, no se consumen directamente en alimentos.",
                "RES027", "RES015", "RES001");
        l.recipe("REC025", "RES040", "BLD008", "", "RES020", "RES019", "RES021", "RES001");
        l.recipe("REC026", "RES041", "BLD008", "", "RES021", "RES019", "RES008", "RES001");
        l.recipe("REC027", "RES042", "BLD016", "Modelo abstracto de combustible energético.",
                "RES008", "RES012", "RES011", "RES001");
        l.recipe("REC028", "RES043", "BLD008", "", "RES009", "RES010", "RES001");
        l.recipe("REC029", "RES044", "BLD011", "", "RES027", "RES025", "RES001");
        l.recipe("REC030", "RES045", "BLD017", "", "RES033", "RES026", "RES032", "RES001");
        l.recipe("REC031", "RES046", "BLD017", "", "RES040", "RES039", "RES001");
        l.recipe("REC032", "RES047", "BLD014", "", "RES031", "RES043", "RES033", "RES034", "RES032");
        l.recipe("REC033", "RES048", "BLD017", "", "RES040", "RES010", "RES020", "RES001");
        l.recipe("REC034", "RES049", "BLD015", "", "RES016", "RES041", "RES018", "RES001");
        l.recipe("REC035", "RES062", "BLD013", "Intermedio nuevo para evitar recetas excesivamente largas.",
                "RES057", "RES058", "RES034", "RES001");
        l.recipe("REC036", "RES050", "BLD015", "", "RES017", "RES041", "RES062", "RES056", "RES055");
        l.recipe("REC037", "RES051", "BLD015", "", "RES023", "RES033", "RES034", "RES043", "RES001");
        l.recipe("REC038", "RES052", "BLD015", "", "RES031", "RES057", "RES043", "RES036", "RES032");
        l.recipe("REC039", "RES053", "BLD015", "", "RES017", "RES018", "RES033", "RES034", "RES057");
        l.recipe("REC040", "RES054", "BLD015", "", "RES029", "RES030", "RES001");
        l.recipe("REC041", "RES055", "BLD016", "", "RES042", "RES043", "RES001");
        l.recipe("REC042", "RES056", "BLD016", "", "RES031", "RES033", "RES032", "RES055", "RES001");
        l.recipe("REC043", "RES057", "BLD013", "Se elimina la repetición de Computadoras de la receta original.",
                "RES058", "RES023", "RES043", "RES034", "RES037");
        l.recipe("REC044", "RES058", "BLD013", "", "RES036", "RES034", "RES043", "RES026", "RES010");
        l.recipe("REC045", "RES012", "BLD008", "Añadida: el carbono se refina del grafito.", "RES007", "RES001");
    }

    /** Guarda las filas resolviendo las referencias por código (las que falten se omiten: nunca rompe el arranque). */
    static final class Loader {

        private final ResourceRepository resources;
        private final RecipeRepository recipes;
        private final RecipeInputRepository inputs;
        private final Map<String, ProductionBuilding> buildingsByCode = new HashMap<>();
        private final Map<String, MarketGroup> groupsByCode = new HashMap<>();
        private final Map<String, Resource> resourcesByCode = new HashMap<>();

        Loader(ProductionBuildingRepository buildings, MarketGroupRepository groups, ResourceRepository resources,
               RecipeRepository recipes, RecipeInputRepository inputs) {
            this.resources = resources;
            this.recipes = recipes;
            this.inputs = inputs;
            buildings.findAll().forEach(b -> buildingsByCode.put(b.getCode(), b));
            groups.findAll().forEach(g -> groupsByCode.put(g.getCode(), g));
        }

        void resource(String code, String name, ResourceTier tier, ResourceGroup group, String subcategory,
                      ResourceUnit unit, ResourceScope scope, String marketGroup, Rating volatility,
                      Rating strategicValue, String extractionBuilding, String notes) {
            Resource r = new Resource(code);
            r.setName(name);
            r.setTier(tier);
            r.setGroup(group);
            r.setSubcategory(subcategory);
            r.setUnit(unit);
            r.setScope(scope);
            r.setMarketGroup(marketGroup == null ? null : groupsByCode.get(marketGroup));
            r.setVolatility(volatility);
            r.setStrategicValue(strategicValue);
            r.setExtractionBuilding(extractionBuilding == null ? null : buildingsByCode.get(extractionBuilding));
            r.setNotes(notes);
            resourcesByCode.put(code, resources.save(r));
        }

        void recipe(String code, String product, String building, String notes, String... ingredients) {
            Resource p = resourcesByCode.get(product);
            ProductionBuilding b = buildingsByCode.get(building);
            if (p == null || b == null) {
                return;
            }
            Recipe recipe = new Recipe(code, p);
            recipe.setBuilding(b);
            recipe.setNotes(notes);
            recipe = recipes.save(recipe);
            int position = 1;
            for (String ingredient : ingredients) {
                Resource in = resourcesByCode.get(ingredient);
                if (in != null) {
                    inputs.save(new RecipeInput(recipe, in, position++, null));
                }
            }
        }
    }
}
