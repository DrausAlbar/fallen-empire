package com.microgames.fallenempire.colony.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.catalog.ConstructionCategory;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.map.catalog.PlaceEntry;

/** Los dibujos de los edificios y de los terrenos: existen todos y ningún edificio comparte el suyo con otro. */
class BuildingIconsTest {

    private static final Path STATIC = Path.of("src/main/resources/static");

    private final ColonyFixture f = new ColonyFixture(2);

    private static boolean exists(String icon) {
        String[] parts = icon.split("#");
        try {
            return Files.readString(STATIC.resolve("images/icons").resolve(parts[0]))
                    .contains("<symbol id=\"" + parts[1] + "\"");
        } catch (IOException e) {
            return false;
        }
    }

    @Test
    void cadaEdificioTieneSuPropioIconoYExiste() {
        assertEquals(47, f.types.rows().size());
        Map<String, List<String>> byIcon = f.types.rows().stream().collect(Collectors.groupingBy(BuildingIcons::of,
                TreeMap::new, Collectors.mapping(ConstructionType::getCode, Collectors.toList())));
        assertEquals(List.of(), byIcon.keySet().stream().filter(i -> !exists(i)).toList(), "sin dibujo");
        assertEquals(Map.of(), byIcon.entrySet().stream().filter(e -> e.getValue().size() > 1)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)), "compartidos");
        assertTrue(f.types.rows().stream().noneMatch(t -> BuildingIcons.of(t).equals(BuildingIcons.DEFAULT)));
        assertTrue(Arrays.stream(ConstructionCategory.values()).allMatch(c -> exists(BuildingIcons.of(c))));
    }

    @Test
    void cadaTerrenoYElOrbitalTienenSuPaisajeYSuColor() throws IOException {
        String css = Files.readString(STATIC.resolve("css/terrenos.css"));
        List<String> terrains = Stream.concat(f.catalog.catalog().districts().stream().map(PlaceEntry::getCode),
                Stream.of(ConstructionType.ORBITAL)).toList();
        assertEquals(List.of(), terrains.stream().filter(t -> !Files.exists(STATIC.resolve("images/terrains/" + t + ".svg"))
                || !css.contains("[data-terreno=\"" + t + "\"]")).toList());
        assertEquals(List.of(), f.catalog.catalog().zones().stream().filter(z -> z.isClimate()).map(PlaceEntry::getCode)
                .filter(z -> !css.contains("[data-clima=\"" + z + "\"]")).toList());
    }
}
