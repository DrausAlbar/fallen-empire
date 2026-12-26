package com.microgames.fallenempire.admin;

import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.DistrictRules;
import com.microgames.fallenempire.map.catalog.DistrictZone;
import com.microgames.fallenempire.map.catalog.GalaxyShape;
import com.microgames.fallenempire.map.catalog.GalaxyTemplate;
import com.microgames.fallenempire.map.catalog.OrbitBand;
import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.map.catalog.PlanetSize;
import com.microgames.fallenempire.map.catalog.PlanetType;
import com.microgames.fallenempire.map.catalog.RichnessLevel;
import com.microgames.fallenempire.map.catalog.SectorRole;
import com.microgames.fallenempire.map.catalog.SectorType;
import com.microgames.fallenempire.map.catalog.StarType;
import com.microgames.fallenempire.map.catalog.TraitTarget;
import com.microgames.fallenempire.map.catalog.TraitType;
import com.microgames.fallenempire.map.catalog.Urbanizability;

/**
 * Campos de cada ficha del catálogo de lugares para el editor de la herramienta (pestaña Lugares): qué se pide, cómo
 * se valida y dónde se guarda. El nombre y las notas los tienen todas y no van aquí. Los pares mínimo-máximo se
 * comprueban con {@link Range}.
 */
final class PlaceFields {

    private PlaceFields() {
    }

    enum Type { TEXT, NUMBER, BOOL, SELECT, CODES, COLOR }

    record Option(String value, String label) {
    }

    /**
     * Un campo: clave del formulario, etiqueta, tipo, ayuda, límites (números), si puede quedar vacío (listas), el
     * catálogo del que salen sus opciones (o unas fijas) y cómo se lee y se escribe en la ficha, como texto.
     */
    record Field<T>(String key, String label, Type type, String help, int min, int max, boolean optional,
                    PlaceKind ref, List<Option> fixed, Function<T, String> get, BiConsumer<T, String> set) {
    }

    /** Dos campos numéricos que forman un intervalo: el mínimo no puede pasar del máximo. */
    record Range(String minKey, String maxKey, String label) {
    }

    static final int MAX_COUNT = 50;
    static final int MAX_PERCENT = 1000;
    static final int MAX_URBAN_STEPS = 3;

    // ---------- Fichas ----------

    static final List<Field<GalaxyTemplate>> GALAXY = List.of(
            choice("shape", "Forma", "Cómo se colocan los sectores al generar el mapa.", GalaxyShape.values(),
                    GalaxyShape::getLabel, GalaxyTemplate::getShape, GalaxyTemplate::setShape, GalaxyShape.class),
            number("minPlayers", "Jugadores (mín.)", "", 1, MAX_COUNT, GalaxyTemplate::getMinPlayers,
                    GalaxyTemplate::setMinPlayers),
            number("maxPlayers", "Jugadores (máx.)", "Un sector inicial por jugador.", 1, MAX_COUNT,
                    GalaxyTemplate::getMaxPlayers, GalaxyTemplate::setMaxPlayers),
            number("minNeutralSectors", "Sectores neutrales (mín.)", "", 0, MAX_COUNT,
                    GalaxyTemplate::getMinNeutralSectors, GalaxyTemplate::setMinNeutralSectors),
            number("maxNeutralSectors", "Sectores neutrales (máx.)", "Su tipo sale de la mezcla de abajo.", 0,
                    MAX_COUNT, GalaxyTemplate::getMaxNeutralSectors, GalaxyTemplate::setMaxNeutralSectors),
            number("factionZones", "Zonas de facción", "Una por facción del Imperio.", 0, 10,
                    GalaxyTemplate::getFactionZones, GalaxyTemplate::setFactionZones),
            bool("imperialCore", "Núcleo imperial", "Sector central neutral de comercio.",
                    GalaxyTemplate::isImperialCore, GalaxyTemplate::setImperialCore),
            number("extraRoutesPercent", "Rutas extra (%)", "Rutas añadidas al árbol mínimo que une los sistemas.",
                    0, 100, GalaxyTemplate::getExtraRoutesPercent, GalaxyTemplate::setExtraRoutesPercent),
            number("minInterSectorRoutes", "Rutas entre sectores vecinos (mín.)", "", 1, 10,
                    GalaxyTemplate::getMinInterSectorRoutes, GalaxyTemplate::setMinInterSectorRoutes),
            number("maxInterSectorRoutes", "Rutas entre sectores vecinos (máx.)", "", 1, 10,
                    GalaxyTemplate::getMaxInterSectorRoutes, GalaxyTemplate::setMaxInterSectorRoutes),
            select("homePlanetType", "Planeta natal: tipo", "Va en la zona orbital templada, sin rasgos ni lunas.",
                    PlaceKind.PLANET, false, GalaxyTemplate::getHomePlanetType, GalaxyTemplate::setHomePlanetType),
            select("homePlanetSize", "Planeta natal: tamaño", "", PlaceKind.SIZE, false,
                    GalaxyTemplate::getHomePlanetSize, GalaxyTemplate::setHomePlanetSize),
            select("homeRichness", "Planeta natal: riqueza", "Riqueza de los yacimientos que no dicen otra.",
                    PlaceKind.RICHNESS, false, GalaxyTemplate::getHomeRichness, GalaxyTemplate::setHomeRichness),
            text("homeDistricts", "Planeta natal: distritos", "Uno por distrito, separados por ;. Cada uno "
                    + "terreno/clima y características/yacimientos con códigos separados por comas (el clima, primero). "
                    + "Cada yacimiento es un recurso, o recurso:riqueza si no es la de arriba, y ocupa un cupo. Ej.: "
                    + "TER03/ZON02/RES004,RES003:RIQ2.", GalaxyTemplate.MAX_HOME_DISTRICTS,
                    GalaxyTemplate::getHomeDistricts, GalaxyTemplate::setHomeDistricts));

    static final List<Field<SectorType>> SECTOR = List.of(
            choice("role", "Papel", "Los especiales los coloca la plantilla de galaxia; los normales salen de su mezcla.",
                    SectorRole.values(), SectorRole::getLabel, SectorType::getRole, SectorType::setRole,
                    SectorRole.class),
            number("minSystems", "Sistemas (mín.)", "", 1, MAX_COUNT, SectorType::getMinSystems,
                    SectorType::setMinSystems),
            number("maxSystems", "Sistemas (máx.)", "", 1, MAX_COUNT, SectorType::getMaxSystems,
                    SectorType::setMaxSystems),
            number("richnessVariationPercent", "Variación de la riqueza (± %)",
                    "Cada sector concreto varía al azar la riqueza de su tipo, hasta este %.", 0, 100,
                    SectorType::getRichnessVariationPercent, SectorType::setRichnessVariationPercent));

    static final List<Field<StarType>> STAR = List.of(
            number("minPlanets", "Planetas (mín.)", "Sin contar las lunas.", 0, MAX_COUNT, StarType::getMinPlanets,
                    StarType::setMinPlanets),
            number("maxPlanets", "Planetas (máx.)", "", 0, MAX_COUNT, StarType::getMaxPlanets,
                    StarType::setMaxPlanets),
            number("solarEnergyPercent", "Energía solar (%)", "Rendimiento de las plantas eléctricas (100 = normal).",
                    0, MAX_PERCENT, StarType::getSolarEnergyPercent, StarType::setSolarEnergyPercent),
            number("habitableFrom", "Franja habitable: desde la órbita", "Primera órbita templada (0 = sin franja: "
                    + "las órbitas de dentro, la zona más caliente; las de fuera, la más fría).", 0, MAX_COUNT,
                    StarType::getHabitableFrom, StarType::setHabitableFrom),
            number("habitableTo", "Franja habitable: hasta la órbita", "Última órbita templada.", 0, MAX_COUNT,
                    StarType::getHabitableTo, StarType::setHabitableTo),
            color("color", "Color", "Color en el mapa.", StarType::getColor, StarType::setColor));

    static final List<Field<OrbitBand>> ORBIT = List.of(
            number("offset", "Distancia a la franja", "Órbitas desde la franja habitable: 0 dentro, negativo hacia "
                    + "la estrella, positivo hacia fuera. Si una órbita pasa de la última zona, se queda en ella.",
                    -MAX_COUNT, MAX_COUNT, OrbitBand::getOffset, OrbitBand::setOffset),
            number("habitableFactorPercent", "Planetas habitables (%)", "Multiplica la probabilidad de que un planeta de "
                    + "esta zona sea habitable (100 = la de su tipo).", 0, MAX_PERCENT,
                    OrbitBand::getHabitableFactorPercent, OrbitBand::setHabitableFactorPercent));

    static final List<Field<PlanetType>> PLANET = List.of(
            number("habitableChancePercent", "Probabilidad de ser habitable (%)", "Por la de su zona orbital y más los "
                    + "puntos de sus rasgos. Un planeta es habitable o no: decide qué climas salen. 0 = nunca.", 0, 100,
                    PlanetType::getHabitableChancePercent, PlanetType::setHabitableChancePercent),
            number("districtFactorPercent", "Factor de distritos (%)", "Multiplica la base de distritos de su "
                    + "tamaño.", 1, MAX_PERCENT, PlanetType::getDistrictFactorPercent,
                    PlanetType::setDistrictFactorPercent),
            number("moonChancePercent", "Probabilidad de lunas", "%", 0, 100,
                    PlanetType::getMoonChancePercent, PlanetType::setMoonChancePercent),
            number("minMoons", "Lunas (mín.)", "", 0, 10, PlanetType::getMinMoons, PlanetType::setMinMoons),
            number("maxMoons", "Lunas (máx.)", "", 0, 10, PlanetType::getMaxMoons, PlanetType::setMaxMoons),
            bool("moon", "Es una luna", "Las lunas no salen alrededor de la estrella: cuelgan de un planeta.",
                    PlanetType::isMoon, PlanetType::setMoon),
            color("color", "Color", "Color en el mapa.", PlanetType::getColor, PlanetType::setColor));

    static final List<Field<PlanetSize>> SIZE = List.of(
            number("districts", "Distritos (base)", "Por el factor de distritos del tipo de planeta.", 1, MAX_COUNT,
                    PlanetSize::getDistricts, PlanetSize::setDistricts));

    static final List<Field<DistrictKind>> DISTRICT = List.of(
            number("slots", "Cupos", "Ranuras de edificio de los distritos de este terreno.", 1, MAX_COUNT,
                    DistrictKind::getSlots, DistrictKind::setSlots),
            number("urbanSteps", "Urbanizabilidad (±)", "Niveles que suma o resta a la del clima.", -MAX_URBAN_STEPS,
                    MAX_URBAN_STEPS, DistrictKind::getUrbanSteps, DistrictKind::setUrbanSteps),
            select("fixedClimate", "Clima fijo", "El que tiene siempre este terreno; vacío: el que salga del planeta.",
                    PlaceKind.ZONE, true, DistrictKind::getFixedClimate, DistrictKind::setFixedClimate),
            codes("blockedZones", "Características que no salen", "Nunca aparecen en este terreno.", PlaceKind.ZONE,
                    DistrictKind::getBlockedZones, DistrictKind::setBlockedZones),
            select("fixedFeature", "Característica fija", "La que tiene siempre este terreno (Archipiélago: Costa).",
                    PlaceKind.ZONE, true, DistrictKind::getFixedFeature, DistrictKind::setFixedFeature),
            number("minDeposits", "Yacimientos (mín.)", "Cada uno ocupa un cupo al azar del distrito, uno por cupo como "
                    + "mucho.", 0, MAX_COUNT, DistrictKind::getMinDeposits, DistrictKind::setMinDeposits),
            number("maxDeposits", "Yacimientos (máx.)", "De qué familias: la tabla de abajo.", 0, MAX_COUNT,
                    DistrictKind::getMaxDeposits, DistrictKind::setMaxDeposits));

    static final List<Field<DistrictZone>> ZONE = List.of(
            bool("climate", "Es un clima", "Cada distrito tiene un clima; lo demás son características.",
                    DistrictZone::isClimate, DistrictZone::setClimate),
            bool("habitable", "Clima habitable", "Solo los climas: sale en los planetas habitables y se puede cultivar al "
                    + "aire libre; los demás salen en los no habitables.", DistrictZone::isHabitable,
                    DistrictZone::setHabitable),
            choice("urbanizability", "Urbanizabilidad", "Solo los climas: la de partida del distrito. Alta: viviendas y "
                    + "edificios políticos; media: viviendas; baja: solo hábitats; nula: solo industria.",
                    Urbanizability.values(), Urbanizability::getLabel, DistrictZone::getUrbanizability,
                    DistrictZone::setUrbanizability, Urbanizability.class),
            bool("polar", "Clima de los polos", "Los planetas con " + DistrictRules.POLAR_DISTRICTS + " distritos o más "
                    + "tienen al menos uno con él, si puede salir en ellos.", DistrictZone::isPolar,
                    DistrictZone::setPolar),
            number("urbanSteps", "Urbanizabilidad (±)", "Solo las características: niveles que suma o resta.",
                    -MAX_URBAN_STEPS, MAX_URBAN_STEPS, DistrictZone::getUrbanSteps, DistrictZone::setUrbanSteps),
            number("slotsDelta", "Cupos (±)", "Los que suma o resta a los del terreno.", -MAX_COUNT, MAX_COUNT,
                    DistrictZone::getSlotsDelta, DistrictZone::setSlotsDelta),
            select("depositResource", "Yacimiento seguro", "El recurso que siempre trae el distrito (Costa: agua).",
                    PlaceKind.RESOURCE, true, DistrictZone::getDepositResource, DistrictZone::setDepositResource),
            select("blockedFamily", "Sin yacimientos de", "Familia que no sale en los distritos que lo tienen (Abrasador: "
                    + "agua); su parte se reparte entre las demás del terreno.", PlaceKind.FAMILY, true,
                    DistrictZone::getBlockedFamily, DistrictZone::setBlockedFamily),
            codes("excludes", "Excluye a", "Climas y características que no pueden ir en el mismo distrito.",
                    PlaceKind.ZONE, DistrictZone::getExcludes, DistrictZone::setExcludes));

    static final List<Field<TraitType>> TRAIT = List.of(
            choice("target", "Efecto sobre", "", TraitTarget.values(), TraitTarget::getLabel, TraitType::getTarget,
                    TraitType::setTarget, TraitTarget.class),
            select("family", "Familia", "Solo si cambia la riqueza de una familia.", PlaceKind.FAMILY, true,
                    TraitType::getFamily, TraitType::setFamily),
            select("zone", "Característica", "Solo si cambia la probabilidad de una característica.", PlaceKind.ZONE,
                    true, TraitType::getZone, TraitType::setZone),
            number("modifierPercent", "Modificador (%)", "Positivo o negativo.", -100, MAX_PERCENT,
                    TraitType::getModifierPercent, TraitType::setModifierPercent),
            bool("negative", "Es negativo", "El planeta natal nunca lleva rasgos negativos.", TraitType::isNegative,
                    TraitType::setNegative));

    static final List<Field<RichnessLevel>> RICHNESS = List.of(
            number("stars", "Estrellas", "Lo que ve el jugador.", 1, 10, RichnessLevel::getStars,
                    RichnessLevel::setStars),
            number("yieldPercent", "Rendimiento (%)", "Multiplica lo que sale de la fuente (nunca 0).", 1,
                    MAX_PERCENT, RichnessLevel::getYieldPercent, RichnessLevel::setYieldPercent));

    static final List<Range> GALAXY_RANGES = List.of(new Range("minPlayers", "maxPlayers", "jugadores"),
            new Range("minNeutralSectors", "maxNeutralSectors", "sectores neutrales"),
            new Range("minInterSectorRoutes", "maxInterSectorRoutes", "rutas entre sectores"));
    static final List<Range> SECTOR_RANGES = List.of(new Range("minSystems", "maxSystems", "sistemas"));
    static final List<Range> STAR_RANGES = List.of(new Range("minPlanets", "maxPlanets", "planetas"));
    static final List<Range> DISTRICT_RANGES = List.of(new Range("minDeposits", "maxDeposits", "yacimientos"));
    static final List<Range> PLANET_RANGES = List.of(new Range("minMoons", "maxMoons", "lunas"));

    // ---------- Piezas ----------

    static <T> Field<T> number(String key, String label, String help, int min, int max, Function<T, Integer> get,
                               BiConsumer<T, Integer> set) {
        return new Field<>(key, label, Type.NUMBER, help, min, max, false, null, List.of(),
                e -> String.valueOf(get.apply(e)), (e, v) -> set.accept(e, Integer.parseInt(v)));
    }

    static <T> Field<T> bool(String key, String label, String help, Function<T, Boolean> get,
                             BiConsumer<T, Boolean> set) {
        return new Field<>(key, label, Type.BOOL, help, 0, 0, false, null, List.of(),
                e -> String.valueOf(get.apply(e)), (e, v) -> set.accept(e, Boolean.parseBoolean(v)));
    }

    static <T> Field<T> select(String key, String label, String help, PlaceKind ref, boolean optional,
                               Function<T, String> get, BiConsumer<T, String> set) {
        return new Field<>(key, label, Type.SELECT, help, 0, 0, optional, ref, List.of(), get, set);
    }

    static <T> Field<T> codes(String key, String label, String help, PlaceKind ref, Function<T, String> get,
                              BiConsumer<T, String> set) {
        return new Field<>(key, label, Type.CODES, help, 0, 0, true, ref, List.of(), get, set);
    }

    static <T> Field<T> text(String key, String label, String help, int maxLength, Function<T, String> get,
                             BiConsumer<T, String> set) {
        return new Field<>(key, label, Type.TEXT, help, 0, maxLength, true, null, List.of(), get, set);
    }

    static <T> Field<T> color(String key, String label, String help, Function<T, String> get,
                              BiConsumer<T, String> set) {
        return new Field<>(key, label, Type.COLOR, help, 0, 0, false, null, List.of(), get, set);
    }

    static <T, E extends Enum<E>> Field<T> choice(String key, String label, String help, E[] values,
                                                  Function<E, String> names, Function<T, E> get,
                                                  BiConsumer<T, E> set, Class<E> type) {
        List<Option> options = Arrays.stream(values).map(v -> new Option(v.name(), names.apply(v))).toList();
        return new Field<>(key, label, Type.SELECT, help, 0, 0, false, null, options,
                e -> get.apply(e).name(), (e, v) -> set.accept(e, Enum.valueOf(type, v)));
    }
}
