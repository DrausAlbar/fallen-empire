package com.microgames.fallenempire.colony.view;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.colony.catalog.ConstructionCategory;
import com.microgames.fallenempire.colony.catalog.ConstructionType;

/**
 * El menú de construir en los espacios libres de un distrito: lo que se puede construir en él, por categorías. Es el
 * mismo para todos los que tienen el mismo yacimiento (o ninguno). Puro.
 */
final class BuildMenu {

    private BuildMenu() {
    }

    /** Las categorías con algo que construir, en su orden, y sus edificios en el orden en que llegan. */
    static List<ColonyViews.BuildCategory> of(List<ColonyViews.BuildOption> options,
                                              Map<String, ConstructionType> byCode) {
        return Arrays.stream(ConstructionCategory.values())
                .map(c -> new ColonyViews.BuildCategory(c.name(), c.getLabel(), BuildingIcons.of(c),
                        options.stream().filter(o -> byCode.get(o.code()).getCategory() == c).toList()))
                .filter(c -> !c.options().isEmpty()).toList();
    }
}
