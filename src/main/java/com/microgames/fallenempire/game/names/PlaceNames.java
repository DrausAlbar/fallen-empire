package com.microgames.fallenempire.game.names;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Nombres de lugares para las partidas y las batallas: sistemas solares ("Batalla espacial en Sistema Vela") y sectores
 * ("Sector Ardent"). Listas propias, cortas y fáciles de leer.
 */
public final class PlaceNames {

    public static final List<String> SYSTEMS = List.of(
            "Vela", "Kesra", "Orvane", "Talis", "Myrr", "Sardo", "Halcyra", "Ennix", "Corvan", "Ilyra",
            "Thessa", "Brannoc", "Zerith", "Ulmar", "Navis", "Quorra", "Velkan", "Aster", "Duvall", "Pyrrha",
            "Solenne", "Kaltos", "Meridia", "Ostrava", "Rhenar", "Tybris", "Calder", "Ishka", "Varn", "Oriel",
            "Lysa", "Morrow", "Zephra", "Hadrin", "Crell", "Amaris", "Bexar", "Noctis", "Selvar", "Ytra");

    public static final List<String> SECTORS = List.of(
            "Ardent", "Cinder", "Brume", "Halo", "Ember", "Gloam", "Riven", "Ashfall", "Kestrel", "Marrow",
            "Vortex", "Hollow", "Sable", "Tarn", "Umbra", "Flint", "Cairn", "Drift", "Pyre", "Shoal",
            "Nadir", "Talon", "Verge", "Wraith", "Zenit", "Bastion", "Corona", "Fathom", "Gale", "Ironwake",
            "Lumen", "Mire", "Onyx", "Quill", "Rime", "Scar", "Thorn", "Vigil", "Warden", "Yonder");

    private PlaceNames() {
    }

    /** "Sistema Vela". */
    public static String system(RandomGenerator rng) {
        return "Sistema " + SYSTEMS.get(rng.nextInt(SYSTEMS.size()));
    }

    /** "Sector Ardent". */
    public static String sector(RandomGenerator rng) {
        return "Sector " + SECTORS.get(rng.nextInt(SECTORS.size()));
    }

    /** Nombre de una partida: lo que se juega en un sistema al azar, por ejemplo "Batalla espacial en Sistema Vela". */
    public static String game(String what, RandomGenerator rng) {
        return what + " en " + system(rng);
    }
}
