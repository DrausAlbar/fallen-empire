package com.microgames.fallenempire.economy.catalog.seed;

import static com.microgames.fallenempire.economy.catalog.StorageType.AGRICULTURAL;
import static com.microgames.fallenempire.economy.catalog.StorageType.COMPONENT;
import static com.microgames.fallenempire.economy.catalog.StorageType.ENERGY;
import static com.microgames.fallenempire.economy.catalog.StorageType.GAS;
import static com.microgames.fallenempire.economy.catalog.StorageType.GOODS;
import static com.microgames.fallenempire.economy.catalog.StorageType.INDUSTRIAL;
import static com.microgames.fallenempire.economy.catalog.StorageType.LIQUID;
import static com.microgames.fallenempire.economy.catalog.StorageType.MATERIAL;
import static com.microgames.fallenempire.economy.catalog.StorageType.MILITARY;
import static com.microgames.fallenempire.economy.catalog.StorageType.WATER;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.StorageType;

/**
 * En qué tipo de almacén se guarda cada recurso (docs/almacenes.md, aprobado por el usuario el 25-12-2026). Solo se pone en
 * los recursos que aún no tienen ninguno elegido, y el agua pasa de su tipo antiguo a los líquidos; después manda la herramienta.
 */
final class StorageTypeBaseline {

    /** Los códigos de cada tipo, separados por espacios. */
    private static final Map<StorageType, String> CODES = Map.of(
            ENERGY, "RES001",
            // vegetal, animal, productos agrícolas
            AGRICULTURAL, "RES013 RES014 RES015",
            // hidrógeno, nitrógeno, helio, oxígeno
            GAS, "RES008 RES009 RES010 RES011",
            // hematita, bauxita, calcopirita, cuarzo, azufre, grafito
            MATERIAL, "RES002 RES003 RES004 RES005 RES006 RES007",
            // agua, ácidos químicos, amoniaco, refrigerantes, combustible, combustible espacial
            LIQUID, "RES000 RES019 RES020 RES043 RES042 RES055",
            // metal, acero, aluminio, cobre, aleaciones, carbono, nitratos, silicio, obleas, polímeros, sintéticos
            INDUSTRIAL, "RES063 RES016 RES017 RES018 RES028 RES012 RES021 RES022 RES023 RES024 RES025 RES026",
            // placas, estructurales, placas de naves, piezas, eléctricos, electrónicos, circuitos, procesadores, fibra,
            // superconductores, propulsores, sensores, computadoras
            COMPONENT, "RES029 RES030 RES031 RES032 RES033 RES034 RES035 RES036 RES037 RES038 RES056 RES057 RES058",
            // alimentos procesados y enriquecidos, raciones, bienes de consumo, químicos médicos, medicamentos, drogas,
            // vehículos civiles
            GOODS, "RES027 RES039 RES044 RES045 RES040 RES046 RES048 RES047",
            // explosivos, municiones, misiles, láser, armas de naves, escudos, blindajes, módulo de guiado
            MILITARY, "RES041 RES049 RES050 RES051 RES052 RES053 RES054 RES062");

    private StorageTypeBaseline() {
    }

    static Map<String, StorageType> byResource() {
        Map<String, StorageType> out = new HashMap<>();
        CODES.forEach((type, codes) -> List.of(codes.split(" ")).forEach(code -> out.put(code, type)));
        return out;
    }

    static void ensure(ResourceRepository resources) {
        Map<String, StorageType> draft = byResource();
        for (Resource r : resources.findAll()) {
            StorageType chosen = r.getChosenStorageType();
            if ((chosen == null || chosen == WATER) && draft.containsKey(r.getCode())) {
                r.setStorageType(draft.get(r.getCode()));
                resources.save(r);
            }
        }
    }
}
