package com.microgames.fallenempire.game.names;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Nombres de lugares para las partidas y las batallas: sistemas solares ("Batalla espacial en Sistema Vela") y sectores
 * ("Sector Ardent"), y los del mapa de las partidas de colonias (GalaxyService). Listas propias, fáciles de leer, sin
 * repetidos; si un mapa necesita más, el generador numera los que sobran.
 */
public final class PlaceNames {

    public static final List<String> SYSTEMS = List.of(
            "Vela", "Kesra", "Orvane", "Talis", "Myrr", "Sardo", "Halcyra", "Ennix", "Corvan", "Ilyra",
            "Thessa", "Brannoc", "Zerith", "Ulmar", "Navis", "Quorra", "Velkan", "Aster", "Duvall", "Pyrrha",
            "Solenne", "Kaltos", "Meridia", "Ostrava", "Rhenar", "Tybris", "Calder", "Ishka", "Varn", "Oriel",
            "Lysa", "Morrow", "Zephra", "Hadrin", "Crell", "Amaris", "Bexar", "Noctis", "Selvar", "Ytra",
            "Abrax", "Aldra", "Anvara", "Arden", "Arvel", "Ashkar", "Avalis", "Belcor", "Berun", "Bryss",
            "Caelo", "Carvos", "Cendra", "Corin", "Cyrene", "Dalmor", "Davren", "Delos", "Dorvan", "Drazen",
            "Dunmar", "Ebrin", "Edris", "Elvann", "Emrys", "Eskar", "Faelen", "Farrow", "Felis", "Fenra",
            "Galvor", "Garrat", "Gelion", "Gorran", "Halvek", "Harrow", "Helix", "Hesper", "Idris", "Ilmen",
            "Irvane", "Ithra", "Jarrow", "Javel", "Jorran", "Kaelis", "Kavar", "Keld", "Korrin", "Kyvos",
            "Laris", "Lethe", "Lorvan", "Lucan", "Maelis", "Marrek", "Mirev", "Mordan", "Nalis", "Nemra",
            "Nerun", "Norvel", "Obren", "Olvar", "Orrin", "Ossar", "Pallas", "Peregar", "Phaedra", "Pryce",
            "Quellan", "Quintar", "Ravel", "Rennick", "Rhossa", "Rovan", "Salvar", "Serrin", "Silvan", "Sorell",
            "Tabor", "Tarvos", "Teren", "Torvald", "Ulric", "Undra", "Ustar", "Valcor", "Varesh", "Venn",
            "Verrin", "Vossar", "Wendar", "Xandor", "Yarrow", "Yselde", "Zalen", "Zarvos", "Zyrin", "Brenna",
            "Calyx", "Dravos", "Esmer", "Gallow", "Hylas", "Isvel", "Kethra", "Lunara", "Mavren", "Nyssa",
            "Orsk", "Pellam", "Rask", "Sevra", "Thalor", "Ulven", "Vireo", "Wexley", "Aubrin", "Cassor");

    public static final List<String> SECTORS = List.of(
            "Ardent", "Cinder", "Brume", "Halo", "Ember", "Gloam", "Riven", "Ashfall", "Kestrel", "Marrow",
            "Vortex", "Hollow", "Sable", "Tarn", "Umbra", "Flint", "Cairn", "Drift", "Pyre", "Shoal",
            "Nadir", "Talon", "Verge", "Wraith", "Zenit", "Bastion", "Corona", "Fathom", "Gale", "Ironwake",
            "Lumen", "Mire", "Onyx", "Quill", "Rime", "Scar", "Thorn", "Vigil", "Warden", "Yonder",
            "Aegis", "Bramble", "Cascade", "Dusk", "Eclipse", "Frost", "Glimmer", "Harbor", "Ivory", "Jade",
            "Kindle", "Lattice", "Nimbus", "Obsidian", "Pinnacle", "Quarry", "Reach", "Spire", "Tempest", "Vale",
            "Anvil", "Breach", "Crucible", "Expanse", "Fallow", "Gauntlet", "Haven", "Keystone", "Lantern", "Monolith");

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
