package com.microgames.fallenempire.map.catalog;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Reglas de los distritos de un planeta (docs/diseno-distritos.md), sin base de datos ni azar: si el planeta es
 * habitable, cuántos distritos tiene, con qué clima, terreno y características, cuántos cupos y yacimientos y cuánto se
 * puede urbanizar cada uno (el orbital tiene siempre
 * {@value #ORBITAL_SLOTS} cupos). El generador tira el azar con estas partes y {@link PlaceOdds} las cuenta en promedio,
 * así los dos siguen la misma regla. La zona orbital y la estrella son opcionales (null): sin ellas no cambian nada.
 */
public final class DistrictRules {

    /** Cupos del distrito orbital de toda colonia, sea cual sea el planeta. */
    public static final int ORBITAL_SLOTS = 8;
    /** Distritos mínimos de un planeta. */
    public static final int MIN_DISTRICTS = 1;
    /** Puntos de un rasgo con los que un planeta no es habitable nunca, por mucho que sumen los demás. */
    public static final int NEVER_HABITABLE = -100;
    /** Características que puede tener un distrito como mucho (sin contar el clima). */
    public static final int MAX_FEATURES = 2;
    /** Cupos mínimos de un distrito, por mucho que le resten sus características. */
    public static final int MIN_SLOTS = 1;
    /** Distritos desde los que un planeta tiene polos: al menos uno con un clima polar, si puede salir en él. */
    public static final int POLAR_DISTRICTS = 5;

    private DistrictRules() {
    }

    // ---------- El planeta ----------

    /**
     * Probabilidad (0..1) de que un planeta sea habitable: la de su tipo por el factor de su zona orbital, más los puntos
     * de cada rasgo que la cambia. Un tipo que nunca lo es (rocoso, gaseoso, luna) no lo es con ningún rasgo, y un rasgo
     * de {@value #NEVER_HABITABLE} puntos (Radiactivo) lo impide del todo.
     */
    public static double habitableChance(PlanetType type, OrbitBand band, List<Integer> traitPoints) {
        if (type.getHabitableChancePercent() <= 0 || traitPoints.stream().anyMatch(p -> p <= NEVER_HABITABLE)) {
            return 0;
        }
        double percent = type.getHabitableChancePercent() * (band == null ? 100 : band.getHabitableFactorPercent()) / 100.0
                + traitPoints.stream().mapToInt(Integer::intValue).sum();
        return Math.max(0, Math.min(1, percent / 100));
    }

    /** Distritos: los del tamaño por el factor del tipo y por el % de los rasgos (al menos {@value #MIN_DISTRICTS}). */
    public static int districtCount(PlanetSize size, PlanetType type, int traitPercent) {
        double n = size.getDistricts() * type.getDistrictFactorPercent() / 100.0 * (100 + traitPercent) / 100.0;
        return Math.max(MIN_DISTRICTS, (int) Math.round(n));
    }

    /** Distritos medios sin rasgos (para las probabilidades): sin redondear. */
    public static double districtAverage(PlanetSize size, PlanetType type) {
        return Math.max(MIN_DISTRICTS, size.getDistricts() * type.getDistrictFactorPercent() / 100.0);
    }

    /** Si en un distrito con ese clima (y esas características) se vive y se cultiva al aire libre. */
    public static boolean openAir(PlaceCatalog c, List<String> zones) {
        return present(c, zones).anyMatch(z -> z.isClimate() && z.isHabitable());
    }

    // ---------- Terreno ----------

    /**
     * Parte de cada terreno en un distrito con ese clima (suman 1). Los planetas sin superficie (gaseoso, cinturón) usan
     * sus terrenos propios; en los demás, los pesos del clima por lo típico que es cada terreno en ese tipo de planeta. Sin
     * pesos, el primer terreno del catálogo.
     */
    public static Map<String, Double> terrains(PlaceCatalog c, String planet, String climate) {
        Map<String, Double> own = PlaceOdds.shares(c, WeightTable.PLANET_DISTRICTS, planet);
        if (!own.isEmpty()) {
            return own;
        }
        Map<String, Double> raw = new LinkedHashMap<>();
        for (DistrictKind k : c.districts()) {
            raw.put(k.getCode(), Math.max(0, c.weight(WeightTable.CLIMATE_TERRAINS, climate, k.getCode()))
                    * c.factor(WeightTable.PLANET_TERRAINS, planet, k.getCode()));
        }
        Map<String, Double> out = normalized(raw);
        if (out.isEmpty() && !c.districts().isEmpty()) {
            out.put(c.districts().get(0).getCode(), 1.0);
        }
        return out;
    }

    /** El clima de un distrito: el fijo de su terreno (Asteroides: Sin atmósfera) o, si no tiene, el que le salió. */
    public static String climateOf(DistrictKind terrain, String rolled) {
        return terrain.getFixedClimate().isEmpty() ? rolled : terrain.getFixedClimate();
    }

    // ---------- Yacimientos ----------

    /** Yacimientos que trae como poco un distrito con ese terreno y esos cupos (nunca más que cupos). */
    public static int minDeposits(DistrictKind terrain, int slots) {
        return Math.max(0, Math.min(terrain.getMinDeposits(), slots));
    }

    /** Y como mucho. */
    public static int maxDeposits(DistrictKind terrain, int slots) {
        return Math.max(minDeposits(terrain, slots), Math.min(terrain.getMaxDeposits(), slots));
    }

    /** Yacimientos medios de un distrito de ese terreno, sin contar los que imponen sus características. */
    public static double averageDeposits(DistrictKind terrain) {
        return (minDeposits(terrain, terrain.getSlots()) + maxDeposits(terrain, terrain.getSlots())) / 2.0;
    }

    /** Si los yacimientos de ese terreno pueden ser de esa familia. */
    public static boolean carries(PlaceCatalog c, DistrictKind terrain, String family) {
        return terrain.getMaxDeposits() > 0
                && c.weight(WeightTable.TERRAIN_FAMILIES, terrain.getCode(), family) > 0;
    }

    /**
     * Parte de cada familia entre los yacimientos de un distrito (suman 1): los pesos de su terreno sin las que no salen
     * con su clima o sus características (en Abrasador no hay agua), que se reparten entre las demás.
     */
    public static Map<String, Double> families(PlaceCatalog c, String terrain, List<String> zones) {
        Map<String, Double> raw = PlaceOdds.shares(c, WeightTable.TERRAIN_FAMILIES, terrain);
        raw.keySet().removeIf(family -> blocks(c, zones, family));
        return normalized(raw);
    }

    /** Si con ese clima y esas características no hay yacimientos de esa familia. */
    public static boolean blocks(PlaceCatalog c, List<String> zones, String family) {
        return present(c, zones).anyMatch(z -> z.getBlockedFamily().equals(family));
    }

    /** El recurso del que sus características imponen al menos un yacimiento (Costa: agua), o vacío. */
    public static String fixedDeposit(PlaceCatalog c, List<String> zones) {
        return present(c, zones).map(DistrictZone::getDepositResource).filter(r -> !r.isEmpty()).findFirst().orElse("");
    }

    /** Cupos de un distrito: los de su terreno más lo que cambian sus características (0 si el terreno no existe). */
    public static int slots(PlaceCatalog c, String terrain, List<String> zones) {
        return c.district(terrain).map(k -> Math.max(MIN_SLOTS, k.getSlots()
                + present(c, zones).mapToInt(DistrictZone::getSlotsDelta).sum())).orElse(0);
    }

    // ---------- Urbanizabilidad ----------

    /** La de un distrito del catálogo: {@link #urbanizability(DistrictKind, List)} con sus códigos. */
    public static Urbanizability urbanizability(PlaceCatalog c, String terrain, List<String> zones) {
        return urbanizability(c.district(terrain).orElse(null), present(c, zones).toList());
    }

    /**
     * Cuánto se puede urbanizar un distrito: la de su clima (sin clima conocido, media), más lo que cambian el terreno y
     * las características. Los climas de los planetas no habitables ya parten de baja o nula.
     */
    public static Urbanizability urbanizability(DistrictKind terrain, List<DistrictZone> zones) {
        Urbanizability base = zones.stream().filter(DistrictZone::isClimate).findFirst()
                .map(DistrictZone::getUrbanizability).orElse(Urbanizability.MEDIUM);
        int steps = (terrain == null ? 0 : terrain.getUrbanSteps())
                + zones.stream().filter(z -> !z.isClimate()).mapToInt(DistrictZone::getUrbanSteps).sum();
        return base.shifted(steps);
    }

    // ---------- Climas y características ----------

    /** El clima de los polos, si el planeta los tiene: bastantes distritos y un clima polar que pueda salir en él. */
    public static Optional<String> polarClimate(PlaceCatalog c, String planet, boolean habitable, int districts) {
        if (districts < POLAR_DISTRICTS) {
            return Optional.empty();
        }
        return climatesFor(c, habitable).filter(DistrictZone::isPolar).map(DistrictZone::getCode)
                .filter(z -> c.weight(WeightTable.PLANET_CLIMATES, planet, z) > 0).findFirst();
    }

    /** Si una característica puede salir en ese terreno con lo que el distrito ya tiene (clima el primero). */
    public static boolean fits(PlaceCatalog c, String feature, String terrain, List<String> chosen) {
        return !clashes(c, feature, chosen)
                && c.district(terrain).map(k -> !k.blockedZoneCodes().contains(feature)).orElse(true);
    }

    /**
     * Parte de cada clima en un distrito (suman 1; vacío si el tipo de planeta no tiene pesos): los pesos del tipo de
     * planeta, solo entre los climas habitables si el planeta lo es o entre los demás si no, por los factores de la zona
     * orbital y de la estrella.
     */
    public static Map<String, Double> climates(PlaceCatalog c, String planet, boolean habitable, String orbit,
                                               String star) {
        Map<String, Double> raw = new LinkedHashMap<>();
        for (DistrictZone z : climatesFor(c, habitable).toList()) {
            double w = Math.max(0, c.weight(WeightTable.PLANET_CLIMATES, planet, z.getCode()))
                    * modifiers(c, z.getCode(), orbit, star);
            raw.put(z.getCode(), w);
        }
        return normalized(raw);
    }

    /** Probabilidad (0..1) de una característica: su % en el tipo de planeta por los factores. */
    public static double zoneChance(PlaceCatalog c, String zone, String planet, String orbit, String star) {
        double p = Math.max(0, c.weight(WeightTable.PLANET_ZONES, planet, zone)) / 100.0
                * modifiers(c, zone, orbit, star);
        return Math.max(0, Math.min(1, p));
    }

    /** Si una zona choca con alguna de las ya elegidas (exclusiones, en cualquier sentido). */
    public static boolean clashes(PlaceCatalog c, String zone, List<String> chosen) {
        DistrictZone z = c.zone(zone).orElse(null);
        if (z == null) {
            return false;
        }
        return present(c, chosen).anyMatch(other -> DistrictZone.clash(z, other));
    }

    // ---------- Piezas ----------

    /** Los climas de los planetas habitables, o los de los que no lo son. */
    private static Stream<DistrictZone> climatesFor(PlaceCatalog c, boolean habitable) {
        return c.zones(true).stream().filter(z -> z.isHabitable() == habitable);
    }

    private static Stream<DistrictZone> present(PlaceCatalog c, List<String> zones) {
        return zones.stream().map(c::zone).flatMap(Optional::stream);
    }

    private static double modifiers(PlaceCatalog c, String zone, String orbit, String star) {
        double f = 1;
        if (orbit != null) {
            f *= c.factor(WeightTable.ORBIT_ZONES, orbit, zone);
        }
        if (star != null) {
            f *= c.factor(WeightTable.STAR_ZONES, star, zone);
        }
        return f;
    }

    private static Map<String, Double> normalized(Map<String, Double> raw) {
        double total = raw.values().stream().mapToDouble(Double::doubleValue).sum();
        Map<String, Double> out = new LinkedHashMap<>();
        if (total <= 0) {
            return out;
        }
        raw.forEach((k, v) -> {
            if (v > 0) {
                out.put(k, v / total);
            }
        });
        return out;
    }
}
