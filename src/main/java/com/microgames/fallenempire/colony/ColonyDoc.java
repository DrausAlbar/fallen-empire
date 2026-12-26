package com.microgames.fallenempire.colony;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.colony.rules.BuildCosts;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.colony.rules.ConsumptionSteps;
import com.microgames.fallenempire.colony.rules.PopulationRules;
import com.microgames.fallenempire.colony.rules.StabilityRules;
import com.microgames.fallenempire.colony.rules.SpecializationRules;
import com.microgames.fallenempire.colony.rules.ReserveGoal;
import com.microgames.fallenempire.colony.rules.Warehouse;
import com.microgames.fallenempire.colony.rules.Workforce;
import com.microgames.fallenempire.economy.catalog.NeedTier;
import com.microgames.fallenempire.economy.rules.BatchRates;
import com.microgames.fallenempire.colony.catalog.ConstructionCategory;
import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.DistrictSpecialization;
import com.microgames.fallenempire.colony.rules.DistrictBonus;
import com.microgames.fallenempire.map.catalog.DistrictRules;
import com.microgames.fallenempire.game.rules.ImperialCalendar;

/**
 * Ficha de la pestaña Mecánicas (modo colonias): edificios, obras, almacén y energía de las colonias. Lee sus
 * constantes en vivo; al cambiar estas reglas, cambiar aquí su texto.
 */
public final class ColonyDoc {

    private ColonyDoc() {
    }

    public static DocSection doc() {
        return section("col-colonias", "fa-city", "Colonias: edificios, población y producción",
                "Cada colonia tiene su distrito orbital (la base del planeta) y los distritos naturales de su planeta. "
                        + "Las construcciones (Economía → Construcciones) dicen en qué terrenos van; las de extracción, "
                        + "solo en la ranura del yacimiento que sacan.",
                List.of(
                        rule("Ranuras", "las del terreno de cada distrito; " + DistrictRules.ORBITAL_SLOTS
                                + " en el orbital", "Los cupos de un distrito los da su terreno (Lugares → "
                                + "Terrenos) y algunas características los cambian; el orbital tiene siempre los mismos. Una ranura ocupada solo admite subir de "
                                + "nivel su edificio."),
                        rule("Yacimientos", "cada uno ocupa una ranura", "Un distrito puede tener varios, uno por ranura "
                                + "como mucho. El extractor de un recurso solo va en la ranura de su yacimiento (la mina, las "
                                + "menas; la cantera, los minerales; la gasífera, los gases); "
                                + "cualquier otro edificio del distrito también cabe ahí, pero lo tapa: no se saca nada "
                                + "hasta demolerlo. La desalinizadora es la excepción: saca el agua del mar en un "
                                + "distrito con costa, en una ranura sin yacimiento, y rinde como uno normal."),
                        rule("Categorías", categories(), "La función del edificio: en un espacio libre se elige "
                                + "primero la categoría y después el edificio (solo salen las que tienen algo que se "
                                + "pueda construir en ese distrito). Se cambia en la ficha del edificio (Economía → "
                                + "Construcciones); si no se elige ninguna, es la de su clase."),
                        rule("Coste de cada nivel", "× " + curve() + " el del nivel 1", "En créditos y en mercancías (1 "
                                + "por cada " + (long) BuildCosts.CREDITS_PER_GOOD + " cr), cada vez más avanzadas: metal, "
                                + "acero, "
                                + "placas metálicas, materiales estructurales, piezas mecánicas y componentes "
                                + "eléctricos. El tiempo, × " + BuildCosts.TIME_GROWTH + " por nivel. Se paga al encargar, "
                                + "del almacén de la colonia; cancelar lo devuelve (lo que quepa)."),
                        rule("Demoler", "un nivel cada vez, " + percent(BuildCosts.DEMOLITION_TIME)
                                + " % de lo que tardó ese nivel", "Va en la misma cola que las obras. No cuesta ni devuelve "
                                + "nada, y el edificio sigue funcionando hasta que termina. Sin niveles, su ranura queda "
                                + "libre. Por debajo del nivel " + SpecializationRules.MIN_LEVEL + " pierde la "
                                + "especialización. No se demuelen " + notDemolishable() + "."),
                        rule("Gobierno de distrito", "uno por distrito natural (no en capas de nubes), hasta nivel " + DistrictBonus.MIN_LEVEL, "Sube la producción "
                                + "(extracción y recetas, no la energía) de todos los edificios de su distrito en lo que "
                                + "diga su ficha a nivel máximo (de inicio, +20 %); a nivel 1, la mitad, y de ahí sube por igual con "
                                + "cada nivel (+10, +15 y +20 %)."),
                        rule("Especialización de distrito", "+" + DistrictBonus.SPECIALIZED_PERCENT + " %, desde el nivel "
                                + DistrictBonus.MIN_LEVEL + " de su gobierno de distrito", "Se elige una por distrito y se suma "
                                + "a lo anterior, solo en sus edificios: " + specializations() + ". La primera elección cuesta "
                                + DistrictBonus.FIRST_CREDITS + " créditos y es al momento; cambiarla es una obra de la cola con los créditos y el tiempo de la "
                                + "mejora a ese nivel, y la anterior vale hasta que termina."),
                        rule("Límite de nivel", "el del centro de gobierno local", "Ningún edificio de la colonia supera "
                                + "el nivel de su centro de gobierno."),
                        rule("Mantenimiento", percent(BuildCosts.UPKEEP_FRACTION) + " % del coste del nivel 1 por nivel y "
                                + "turno", "Todos los edificios menos el centro de gobierno; su ficha puede llevar "
                                + "otro. "
                                + "Sale de los créditos del imperio, que pueden quedar en negativo."),
                        rule("Especialización", "+" + percent(SpecializationRules.BASE_BONUS) + " % a nivel "
                                + SpecializationRules.MIN_LEVEL + ", +" + percent(SpecializationRules.BONUS_PER_LEVEL)
                                + " por nivel, hasta +" + percent(SpecializationRules.MAX_BONUS) + " %", "Un edificio que "
                                + "fabrica varias recetas elige una y hace más lotes de ella (gasta más ingredientes, no "
                                + "más energía ni trabajadores). La primera elección es gratis; cambiarla cuesta los "
                                + "créditos de la mejora a ese nivel."),
                        rule("Ritmo de las recetas", number(BatchRates.BASIC) + " / " + number(BatchRates.COMPONENT)
                                + " / " + number(BatchRates.FINAL) + " lotes por nivel y turno", "Materias primas y "
                                + "refinados, componentes y productos finales, entre los turnos por lote de la "
                                + "receta."),
                        rule("Cola de obras", ColonyLayout.MAX_QUEUE + " por colonia", "Una en marcha; al terminar "
                                + "(evento de fin) empieza la siguiente."),
                        rule("Almacén", "un límite por recurso", "Uno por colonia, compartido con su distrito orbital y "
                                + "las subcolonias de las lunas. Los edificios que usan un recurso le dan un depósito que "
                                + "siempre se suma a lo que ya tenía (+" + Warehouse.OUTPUT_PER_LEVEL + " por nivel si lo fabrican o extraen, +"
                                + Warehouse.INPUT_PER_LEVEL + " si solo lo gastan). El resto del límite lo pone el jugador "
                                + "asignándole espacio, de " + Warehouse.STEP + " en " + Warehouse.STEP
                                + ", sin bajar de lo guardado. Nada se asigna ni crece solo."),
                        rule("Espacio para repartir", "por tipo + general", "Cada recurso tiene su tipo de almacén "
                                + "(Economía → Recursos) y usa primero el espacio de ese tipo y después el general. «Repartir lo libre» "
                                + "divide a partes iguales el de un tipo entre los recursos que lo usan. El "
                                + "centro de gobierno reparte el suyo a partes iguales entre los tipos; los almacenes "
                                + "dan el del suyo."),
                        rule("Aviso de espacio nuevo", "al terminar un almacén", "La obra terminada dice en el registro "
                                + "cuánto espacio queda por repartir."),
                        rule("Quitar un recurso de la lista", "a 0 y sin que se espere", "Si no lo produce nadie, no lo "
                                + "trae una orden logística y no tiene parado a ningún edificio. Libera el espacio que "
                                + "tenía asignado; si vuelve a haber, sale otra vez."),
                        rule("Almacén lleno", "solo se fabrica lo que cabe", "Los lotes que no caben no se hacen ni "
                                + "gastan ingredientes. Lo extraído, los coproductos y lo devuelto al cancelar que no "
                                + "quepa se pierde; la carga de una flota sigue a bordo."),
                        rule("Aviso de producción parada", "falta un recurso o no cabe", "Va al registro con los edificios "
                                + "que se paran, y otro si a la población le falta algo básico. No se repite del mismo "
                                + "recurso hasta que pasa "
                                + ImperialCalendar.duration(StopNotices.QUIET_SECONDS) + " sin el problema. La tarjeta del "
                                + "edificio y la página del almacén lo enseñan mientras dura."),
                        rule("Reservas de infraestructura", "agua, alimentos y combustibles", "No se reparten: lo que "
                                + "entra las llena antes que el almacén, hasta el objetivo del jugador (de inicio, "
                                + ReserveGoal.START_CYCLES + " ciclos de lo que gasta la población; la estratégica, entera), y "
                                + "también con lo que ya no cabe en él. La población las gasta cuando se acaba lo del "
                                + "almacén. Los edificios no las gastan, salvo los que lo indiquen en su ficha; la "
                                + "logística, las obras y el astillero, tampoco."),
                        rule("Reserva de energía", "baterías y centro de gobierno", "Las baterías (y la parte de energía del centro de "
                                + "gobierno) se cargan con lo que sobra cada turno y cubren el déficit antes de que "
                                + "baje la producción."),
                        rule("Clima, terreno y características", "piden, excluyen y modifican", "Una construcción puede "
                                + "pedir alguno (la planta de deshielo, clima helado; la geotérmica, "
                                + "actividad geotérmica, un campo volcánico o géiseres; la cosechadora, atmósfera densa) o no ir con otros (la granja, en "
                                + "Irradiado). Los modificadores suman o restan un porcentaje a su producción, sus "
                                + "viviendas o la energía que genera (granja en clima árido −20 %, en suelo fértil +20 %); un clima "
                                + "suele dar ±10 % y una característica o un terreno, ±20 %. Los de un edificio se suman y salen "
                                + "en su ficha al construir (todos, en Economía → Construcciones). En el orbital no cuentan."),
                        rule("Urbanizabilidad", "clima ± terreno ± características", "Nula, baja, media o alta. Limita solo "
                                + "dónde vive y se gobierna la gente: viviendas, "
                                + minimum(ConstructionKind.HOUSING) + "; hábitats, " + minimum(ConstructionKind.HABITAT)
                                + "; edificios políticos, solo alta. La industria no la "
                                + "mira. Los climas de los planetas no habitables parten de baja o nula. Donde se "
                                + "permiten, las viviendas alojan al 100 %."),
                        rule("Al aire libre", "clima habitable",
                                "La granja da vegetal, ganado y productos agrícolas sin yacimiento, pero solo en los climas "
                                + "de un planeta habitable. Donde no se puede construir, y en el orbital, va la granja hidropónica: solo da "
                                + "vegetal y gasta agua y energía. En las capas de nubes no se cultiva."),
                        rule("Energía", "gobierno + geotérmicas + (plantas y satélites solares) × factor solar − consumida", "Las "
                                + "plantas solares rinden según la estrella, también en el orbital; no van en las "
                                + "capas de nubes de un gigante gaseoso, donde se construyen satélites solares: también "
                                + "dependen de la estrella, dan menos y cuestan más. La energía no se "
                                + "transporta; lo que sobra carga la reserva de energía y, si aun así falta, la "
                                + "producción rinde en proporción."),
                        rule("Centro de gobierno local", "uno por colonia, en el orbital", "Toda colonia nace con él "
                                + "a nivel 1 (la natal, la colonizada y la lunar). Da energía y créditos por nivel en "
                                + "cada turno de trabajo (Economía → Construcciones), aparte de los impuestos. "
                                + "También nace con un astillero orbital a nivel 1; ninguno de los dos se demuele. La "
                                + "natal nace "
                                + "además con un extractor por cada recurso distinto de sus yacimientos y " + ColonyStart.HOME_FARMS
                                + " granjas a nivel 1."),
                        rule("Producción", "nivel × espacios cubiertos × estabilidad × energía × clima y terreno × gobierno de distrito", "La extracción "
                                + "saca el yacimiento de su ranura según su riqueza (la desalinizadora, agua del mar); en los demás, cada grupo de "
                                + "trabajadores avanza una receta y cada lote tarda sus turnos (Economía → Producción y "
                                + "precios). Un "
                                + "lote terminado espera a tener sus ingredientes y, al salir, da también sus coproductos "
                                + "(el ácido del cobre, el oxígeno de la electrólisis)."),
                        rule("Producción, consumo y balance", "previsión del siguiente turno de trabajo", "Lo que "
                                + "enseña la tarjeta de cada recurso en la página del planeta, en sus edificios y en el "
                                + "almacén (ahí, con las lunas): lo que entra, lo que se gasta y la diferencia, de media. Una receta sin "
                                + "ingredientes en el almacén solo cuenta lo que puede fabricar. No cuenta la logística ni el "
                                + "comercio."),
                        rule("Grupos de población", "1 grupo = " + Workforce.GROUP_SIZE + " habitantes", "La población "
                                + "crece habitante a habitante, pero trabaja por grupos enteros (1327 habitantes, 13 "
                                + "grupos). Cada edificio tiene espacios de trabajo por nivel (Economía → Construcciones) y "
                                + "en cada uno cabe un grupo; con espacios vacíos rinde en proporción. Los que sobran están "
                                + "sin trabajo."),
                        rule("Asignación de trabajadores", "fijados → energía → uno a cada edificio", "Se asignan "
                                + "solos: primero se llenan los edificios que dan energía y luego se reparte un grupo a cada "
                                + "uno de los demás, y vuelta a empezar. El jugador puede fijar los grupos de un edificio, que "
                                + "se sirve antes que los automáticos. Una planta sin trabajadores no da energía."),
                        rule("Trabajadores por receta", "cada grupo, en una receta", "En un edificio con varias recetas el "
                                + "jugador pone o quita grupos en cada una, hasta los espacios de trabajo del edificio. Si "
                                + "no lo hace, van solos a las recetas cuyos ingredientes puede reunir la colonia: uno a "
                                + "cada una, primero la especializada y después lo que menos se fabrica y menos hay en el "
                                + "almacén."),
                        rule("Población", "capacidad = " + (long) PopulationRules.HOUSING_PER_DISTRICT
                                + " por distrito si el planeta es habitable + viviendas", "Con las básicas cubiertas "
                                + "crece hacia la capacidad, más deprisa cuanta más estabilidad. La natal empieza con "
                                + (long) PopulationRules.START_POPULATION + " habitantes y ninguna colonia baja de "
                                + (long) PopulationRules.MIN_POPULATION + ", aunque no quepan: por ahora no mueren."),
                        rule("Escalera de consumo", "según los grupos de la colonia", "Por cuánto se multiplica el "
                                + "consumo de cada recurso (Economía → Producción y precios). Básicas: "
                                + steps(NeedTier.BASIC) + ". Confort: " + steps(NeedTier.COMFORT) + ". Lujo: "
                                + steps(NeedTier.LUXURY) + "."),
                        rule("Estabilidad", "de 0 a " + number(StabilityRules.MAX) + "; básicas "
                                + number(StabilityRules.BASIC_POINTS) + " + confort " + number(StabilityRules.COMFORT_POINTS)
                                + " + lujo " + number(StabilityRules.LUXURY_POINTS), "Una colonia nace con "
                                + number(StabilityRules.START) + " y cada turno se acerca a esa suma: sube "
                                + number(StabilityRules.RISE_PER_PULSE) + " como mucho y baja "
                                + number(StabilityRules.FALL_PER_PULSE) + ". Si falta algo básico va hacia 0, más deprisa "
                                + "cuanto más falte. Con 0 / 50 / 80 / 100 la producción rinde " + stability(0) + " / "
                                + stability(50) + " / " + stability(80) + " / " + stability(100) + " %. Por debajo de "
                                + number(StabilityRules.GROWS_FROM) + " la población no crece; por debajo de "
                                + number(StabilityRules.LEAVING_BELOW) + ", si faltan básicas, se marcha hasta un "
                                + percent(StabilityRules.LEAVING_PER_PULSE) + " % por turno."),
                        rule("Necesidades", "básicas, confort y lujo", "Se consumen del almacén en cada turno de "
                                + "trabajo. Las básicas sostienen la estabilidad, el confort la sube y el lujo da la "
                                + "bonificación final y más impuestos."),
                        rule("Impuestos", (long) PopulationRules.TAX_PER_GROUP + " + " + (long) PopulationRules.LUXURY_TAX_PER_GROUP
                                + " × lujo cr por grupo de población y turno", "Van a los créditos del imperio.")),
                List.of("La natal empieza con " + (long) PopulationRules.START_METAL + " de metal y cada nave colonia "
                        + "deja algo en la colonia que funda."));
    }

    /** "media o más": la urbanizabilidad mínima de una clase de edificio. */
    private static String minimum(ConstructionKind kind) {
        return kind.minUrbanizability().getLabel().toLowerCase(java.util.Locale.ROOT) + " o más";
    }

    /** Las clases de edificio que no se demuelen, en una frase. */
    private static String notDemolishable() {
        return Arrays.stream(ConstructionKind.values()).filter(k -> !k.demolishable())
                .map(k -> k.getLabel().toLowerCase(java.util.Locale.ROOT)).collect(Collectors.joining(", "));
    }

    /** "agrícola (granjas…, producción), extractiva (…)". */
    private static String specializations() {
        return Arrays.stream(DistrictSpecialization.values()).map(s -> s.getLabel().toLowerCase(java.util.Locale.ROOT)
                + " (" + s.getBuildings() + ")").collect(Collectors.joining("; "));
    }

    private static String categories() {
        return Arrays.stream(ConstructionCategory.values()).map(ConstructionCategory::getLabel)
                .collect(Collectors.joining(" · "));
    }

    private static String curve() {
        StringBuilder sb = new StringBuilder();
        for (int n = 1; n <= 5; n++) {
            sb.append(n == 1 ? "" : " / ").append(number(BuildCosts.costFactor(n)));
        }
        return sb.toString();
    }

    /** "desde 10 grupos × 0,75 · …". */
    private static String steps(NeedTier tier) {
        return ConsumptionSteps.of(tier).stream().map(s -> (s.fromGroups() == 0 ? "" : "desde " + s.fromGroups()
                + " grupos ") + "× " + number(s.factor())).collect(Collectors.joining(" · "));
    }

    /** Lo que rinde la producción con esa estabilidad, en %. */
    private static String stability(double value) {
        return percent(StabilityRules.production(value));
    }

    private static String percent(double fraction) {
        return number(fraction * 100);
    }

    private static String number(double v) {
        return new java.text.DecimalFormat("0.##", java.text.DecimalFormatSymbols.getInstance(java.util.Locale.of("es")))
                .format(v);
    }
}