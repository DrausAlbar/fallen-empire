package com.microgames.fallenempire.game.names;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

class PlaceNamesTest {

    @Test
    void theListsHaveNoRepeatedNames() {
        assertEquals(PlaceNames.SYSTEMS.size(), new HashSet<>(PlaceNames.SYSTEMS).size());
        assertEquals(PlaceNames.SECTORS.size(), new HashSet<>(PlaceNames.SECTORS).size());
    }

    @Test
    void namesAreShortAndFitTheGameNameColumn() {
        for (String s : PlaceNames.SYSTEMS) {
            assertTrue(s.length() <= 12, s);
            assertTrue(("Batalla espacial en Sistema " + s).length() <= 60, s);
        }
        for (String s : PlaceNames.SECTORS) {
            assertTrue(("Sector " + s).length() <= 60, s);
        }
    }

    @Test
    void theGameNameIsWhatIsPlayedInASystem() {
        String name = PlaceNames.game("Batalla espacial", new Random(7));
        assertTrue(name.startsWith("Batalla espacial en Sistema "), name);
        assertTrue(PlaceNames.SYSTEMS.contains(name.substring("Batalla espacial en Sistema ".length())), name);
    }

    @Test
    void theSameSeedGivesTheSameSector() {
        assertEquals(PlaceNames.sector(new Random(42)), PlaceNames.sector(new Random(42)));
        assertTrue(List.copyOf(PlaceNames.SECTORS).contains(PlaceNames.sector(new Random(3)).substring(7)));
    }
}
