package com.microgames.fallenempire.colony.view;

import java.util.List;
import java.util.stream.Stream;

/** Lo que enseñan la pantalla de colonia y el resumen del imperio (docs/plan-colonias.md 4.7). */
public final class ColonyViews {

    private ColonyViews() {
    }

    /** Cabecera común: la partida, la fecha imperial y los créditos del imperio. */
    public record EmpireHead(long gameId, String gameName, String date, long credits, long points, boolean running) {
    }

    /** Pantalla de una colonia. */
    public record ColonyPage(EmpireHead head, long colonyId, String name, String planet, String planetType,
                             String size, String system, String star, int solarPercent, boolean habitable,
                             ColonyLink parent, List<ColonyLink> moons, Population population, Energy energy, Store store,
                             List<SiteView> sites, List<QueueView> queue, int queueMax,
                             boolean blockaded, Overview overview) {
    }

    /** La parte de arriba: necesidades, producción, edificios construidos, totales y el dibujo del planeta. */
    public record Overview(List<NeedGroup> needs, List<FlowRow> production, List<BuildingChip> buildings, Totals totals,
                           PlanetModel model, String income, boolean losing) {

        /** Los recursos con aviso (se agota, faltan ingredientes…), en el orden en que se ven. */
        public List<FlowRow> notices() {
            return Stream.concat(needs.stream().flatMap(g -> g.rows().stream()), production.stream())
                    .filter(r -> !r.note().isEmpty()).toList();
        }
    }

    /** Un nivel de necesidades (básicas, confort, lujo) y el % que se cubrió en el último pulso. */
    public record NeedGroup(String label, int metPercent, List<FlowRow> rows) {
    }

    /**
     * Un recurso de la colonia: lo que hay y lo que cabe ({@code capacity}, vacío si no se guarda en el almacén: los créditos).
     * {@code flow}: su tarjeta flotante; {@code note}: aviso, o vacío.
     */
    public record FlowRow(FlowCard flow, String amount, String capacity, String note) {
    }

    /**
     * La tarjeta flotante de un recurso ({@link FlowCards}): lo que se produce y se consume por pulso y el balance.
     * {@code code}: el de su icono; {@code tier}: el de sus colores; {@code state}: bien, mal o vacío.
     */
    public record FlowCard(String code, String name, int tier, String produced, String consumed, String balance,
                           String state) {
    }

    /** Un edificio construido, para la lista de edificios y su tarjeta flotante; {@code position}: su distrito;
     * {@code icon} y {@code balance}: los de su tarjeta ({@link SlotView}). */
    public record BuildingChip(int position, String where, String name, int level, int maxLevel, boolean upgrading,
                               String icon, Balance balance, List<String> stops) {
    }

    /** Edificios y cupos, distritos naturales en uso y totales. */
    public record Totals(int buildings, int slots, int districtsUsed, int districts) {
    }

    /** El planeta en 3D (planeta-3d.js): tipo de dibujo, semilla, estrella que lo ilumina y clave de su brillo. */
    public record PlanetModel(String model, long seed, String star, String glow) {
    }

    /** Enlace a otra colonia del mismo jugador. */
    public record ColonyLink(long id, String name) {
    }

    /** Población: habitantes y capacidad, los mismos en grupos (rules.Workforce), grupos con trabajo y sin él, espacios
     * de trabajo, habitantes que faltan para otro grupo, necesidades cubiertas, estabilidad e impuestos;
     * {@code buildings}: lo que dan los edificios menos su mantenimiento, por pulso. */
    public record Population(long people, long capacity, int groups, int maxGroups, int workers, int idle, int spaces,
                             int nextGroupIn, int basicPercent, int comfortPercent, int luxuryPercent, Stability stability,
                             String taxesPerPulse, String buildings) {
    }

    /** Estabilidad, de 0 a 100, lo que hace y hacia dónde va ({@code note}) y si es baja (la población no crece). */
    public record Stability(int value, String note, boolean low) {
    }

    /** Balance de energía: lo generado, lo consumido y el % de la demanda cubierta. */
    public record Energy(int produced, int consumed, int net, int coveragePercent) {
    }

    /** Almacén (el de la colonia del planeta, si es una subcolonia) y sus existencias. */
    public record Store(long stored, long capacity, boolean shared, List<StockLine> lines) {
    }

    /** Un recurso guardado: lo que hay, lo que cabe y su tarjeta flotante. */
    public record StockLine(String amount, String capacity, FlowCard flow) {
    }

    /** Un distrito (el orbital en la posición 0) con sus ranuras; {@code kinds}: clima, terreno y lo
     * demás; {@code climate} y {@code terrain}: sus códigos, los de sus colores y su dibujo (css/terrenos.css), o vacíos (el orbital no
     * tiene clima, y su terreno es ORB); {@code menus}: lo que se puede construir en sus espacios libres, un menú por extractor de sus yacimientos y otro
     * para los que no tienen ({@link SlotView#menu}), o vacío si no le queda ninguno. */
    public record SiteView(int position, String title, List<String> kinds, String climate, String terrain,
                           List<SlotView> slots, List<Menu> menus) {

        /** Sus yacimientos, por ranura. */
        public List<Deposit> deposits() {
            return slots.stream().map(SlotView::deposit).filter(java.util.Objects::nonNull).toList();
        }

        /** Si en esa ranura libre se puede construir algo. */
        public boolean buildable(SlotView slot) {
            return menus.stream().anyMatch(m -> m.key().equals(slot.menu()));
        }

        /** Edificios construidos. */
        public int built() {
            return (int) slots.stream().filter(s -> !s.building().isEmpty()).count();
        }

        /** Obras encargadas en sus ranuras. */
        public int working() {
            return (int) slots.stream().filter(s -> !s.queued().isEmpty()).count();
        }
    }

    /** Un yacimiento en su ranura: su recurso (el de su icono), su riqueza y si un edificio que no lo saca lo tapa. */
    public record Deposit(String code, String resource, String richness, int stars, boolean covered) {
    }

    /**
     * Lo que se puede construir en las ranuras libres con el mismo yacimiento: {@code key}, el edificio que lo saca
     * (vacío: ranuras sin yacimiento), y sus edificios por categorías.
     */
    public record Menu(String key, List<BuildCategory> categories) {
    }

    /** Demoler el último nivel de un edificio: el nivel en el que queda (0 = desaparece) y lo que tarda. */
    public record Demolition(int level, String time) {
    }

    /**
     * Una ranura: lo que hay (nombre vacío = libre), si tiene obra en cola y, en una ocupada, la obra de subirla de nivel
     * (lo que se puede construir en una libre está en el menú de su distrito). {@code limit}: por qué no se ofrece subirlo (el centro de gobierno), o vacío;
     * {@code specialization}: nulo si el edificio no se especializa; {@code workers}: nulo si no tiene espacios de trabajo;
     * {@code icon}: su icono ({@link BuildingIcons}); {@code balance}: lo que produce y consume, nulo si está libre;
     * {@code stops}: lo que no puede sacar y por qué ("Acero: falta Carbono"), vacío si nada; {@code note}: una línea más
     * de la tarjeta (defensas en servicio, lo que suma a su distrito), o vacía; {@code deposit}: su yacimiento, o nulo;
     * {@code menu}: el menú que le toca si está libre; {@code demolition}: nulo si no se puede demoler ahora.
     */
    public record SlotView(int slot, long buildingId, String building, int level, int maxLevel, String queued,
                           List<BuildOption> options, List<RecipeCrew> recipes, String note, String limit,
                           Specialization specialization, Workers workers, String icon, Balance balance,
                           List<String> stops, Deposit deposit, String menu, Demolition demolition) {
    }

    /** Lo que produce y consume un edificio por turno de trabajo. */
    public record Balance(List<Item> produces, List<Item> consumes) {

        /** Si algo de lo que consume no llega. */
        public boolean lacking() {
            return consumes.stream().anyMatch(i -> !i.state().isEmpty());
        }
    }

    /**
     * Una cantidad con su icono: el del recurso {@code code} o, si está vacío, el icono general {@code icon}.
     * {@code name}: qué es; {@code state}: mal si falta, o vacío; {@code note}: la frase entera, para quien no conoce el icono;
     * {@code flow}: la tarjeta flotante con lo de toda la colonia, o nulo si no la lleva (costes y lo que no es un recurso).
     */
    public record Item(String code, String icon, String name, String amount, String state, String note, FlowCard flow) {
    }

    /** Los grupos de trabajadores de un edificio, sus espacios y si se asignan solos (no los ha fijado el jugador,
     * ni en el edificio ni en sus recetas). */
    public record Workers(int assigned, int spaces, boolean automatic) {
    }

    /**
     * Especialización de un edificio: la receta elegida (vacía = ninguna) y su producto o, en un gobierno de distrito, la de su
     * distrito; si ya se puede elegir, el texto con la bonificación y lo que cuesta, y lo que se puede elegir.
     */
    public record Specialization(String chosen, String label, boolean open, String note, List<Choice> choices) {
    }

    /** Una especialización que se puede elegir: su código y su nombre. */
    public record Choice(String code, String label) {
    }

    /**
     * Una producción de un edificio: el recurso que da, los grupos que trabajan en ella y lo hecho del lote en curso (%).
     * {@code code}: el de su receta, o vacío si no la tiene (extracción, energía).
     */
    public record RecipeCrew(String code, String productCode, String product, int groups, int batchPercent) {
    }

    /**
     * Una obra que se puede encargar: el edificio ({@code icon}, {@link BuildingIcons}) o "Subir a nivel N", lo que cuesta,
     * lo que tarda y lo que las zonas del distrito le suman o le quitan ({@code effects}, o vacío).
     */
    public record BuildOption(String code, String name, String icon, int level, List<Item> costs, String time,
                              String effects) {
    }

    /** Una categoría del menú de construir con sus edificios ({@link BuildMenu}). */
    public record BuildCategory(String code, String label, String icon, List<BuildOption> options) {
    }

    /** Una obra de la cola; {@code cost}: lo que se devuelve al cancelarla, vacío si es una demolición (no costó nada). */
    public record QueueView(long id, String label, String where, boolean running, String remaining, String cost,
                            String loss) {
    }
}