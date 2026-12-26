package com.microgames.fallenempire.colony.catalog.seed;

import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.catalog.StorageSpace;

/**
 * Edificios de almacén (docs/almacenes.md): uno por tipo, los de las reservas de infraestructura (agua, alimentos,
 * combustibles y energía), el almacén general y el espacio del centro de gobierno. Pasos idempotentes: solo añaden lo que falta y cambian lo que sigue con los
 * valores del borrador anterior.
 */
final class StorageBaseline {

    /** Espacio por nivel de un almacén de un solo tipo, del general (sirve para todo, rinde menos) y de una reserva. */
    static final int TYPED = 5000;
    static final int GENERAL = 2000;
    static final int RESERVE = 1000;
    /** Lo del centro de gobierno, a partes iguales entre los tipos. */
    static final int GOVERNMENT = 5000;

    private static final String GENERAL_CODE = "CON03";
    private static final String GENERAL_NAME = "Almacén general";
    private static final String OLD_GENERAL_NAME = "Almacén";
    private static final int OLD_GENERAL = 5000;

    private static final int LEVELS = 5;
    private static final int COST = 1000;

    /** Un edificio del borrador. */
    private record Draft(String code, String name, StorageSpace space, int storage, int energy, String notes) {
    }

    private static final List<Draft> DRAFTS = List.of(
            typed("CON35", "Almacén agrícola", StorageSpace.AGRICULTURAL, "cosechas y ganado"),
            typed("CON36", "Depósito de gas", StorageSpace.GAS, "gases"),
            typed("CON37", "Depósito de materiales", StorageSpace.MATERIAL, "menas y minerales sin procesar"),
            typed("CON38", "Almacén de líquidos", StorageSpace.LIQUID, "agua, químicos líquidos y combustibles"),
            typed("CON39", "Almacén industrial", StorageSpace.INDUSTRIAL, "metales y materiales refinados"),
            typed("CON40", "Almacén de componentes", StorageSpace.COMPONENT, "piezas, electrónica y partes de naves"),
            typed("CON41", "Almacén de mercancías", StorageSpace.GOODS, "alimentos elaborados y bienes de la población"),
            typed("CON42", "Almacén militar", StorageSpace.MILITARY, "explosivos, munición, armas y defensas"),
            new Draft("CON43", "Depósito de agua", StorageSpace.WATER, RESERVE, -1, "Reserva de infraestructura: se llena "
                    + "antes que el almacén. Solo la gasta la población, cuando se acaba el agua del almacén."),
            new Draft("CON44", "Banco de baterías", StorageSpace.ENERGY, RESERVE, 0, "Reserva de emergencia: se carga con la "
                    + "energía que sobra en cada turno de trabajo y se gasta sola cuando falta."),
            new Draft("CON45", "Almacén de alimentos", StorageSpace.FOOD, RESERVE, -1, "Reserva de infraestructura: se llena "
                    + "antes que el almacén. Solo la gasta la población, cuando se acaban los alimentos del almacén."),
            new Draft("CON46", "Depósito estratégico", StorageSpace.STRATEGIC, RESERVE, -1, "Reserva de infraestructura de "
                    + "combustible y combustible espacial, a partes iguales. Se llena antes que el almacén y los edificios no "
                    + "la gastan."));

    /** Notas de borradores anteriores: el código del edificio y el texto que se cambia por el de ahora. */
    private static final Map<String, String> OLD_NOTES = Map.of(
            "CON38", "Espacio solo para químicos líquidos y combustibles.",
            "CON43", "Reserva de emergencia: se llena con el agua que ya no cabe y solo la gasta la población cuando se "
                    + "acaba la del almacén.");

    private StorageBaseline() {
    }

    private static Draft typed(String code, String name, StorageSpace space, String what) {
        return new Draft(code, name, space, TYPED, -1, "Espacio solo para " + what + ".");
    }

    static void ensure(ConstructionTypeRepository repo) {
        repo.findByCode(GENERAL_CODE).filter(StorageBaseline::oldGeneral).ifPresent(t -> {
            t.setName(GENERAL_NAME);
            t.setStorage(GENERAL);
            t.setNotes("Espacio para cualquier recurso; cabe menos que en un almacén de un solo tipo.");
            repo.save(t);
        });
        repo.findAll().stream().filter(StorageBaseline::emptyGovernment).toList().forEach(t -> {
            t.setStorage(GOVERNMENT);
            t.setStorageSpace(StorageSpace.ALL_TYPES);
            repo.save(t);
        });
        DRAFTS.stream().filter(d -> missing(repo, d.space())).forEach(d -> add(repo, d));
        DRAFTS.stream().filter(d -> OLD_NOTES.containsKey(d.code())).forEach(d -> renote(repo, d));
    }

    private static void renote(ConstructionTypeRepository repo, Draft d) {
        repo.findByCode(d.code()).filter(t -> OLD_NOTES.get(d.code()).equals(t.getNotes())).ifPresent(t -> {
            t.setNotes(d.notes());
            repo.save(t);
        });
    }

    private static boolean oldGeneral(ConstructionType t) {
        return t.getKind() == ConstructionKind.STORAGE && t.getStorage() == OLD_GENERAL
                && t.getStorageSpace() == StorageSpace.GENERAL && OLD_GENERAL_NAME.equals(t.getName());
    }

    private static boolean emptyGovernment(ConstructionType t) {
        return t.getKind() == ConstructionKind.LOCAL_GOVERNMENT && t.getStorage() == 0;
    }

    private static boolean missing(ConstructionTypeRepository repo, StorageSpace space) {
        return repo.findAll().stream()
                .noneMatch(t -> t.getKind() == ConstructionKind.STORAGE && t.getStorageSpace() == space);
    }

    private static void add(ConstructionTypeRepository repo, Draft d) {
        ConstructionType t = new ConstructionType(ConstructionCatalogBaseline.free(repo, d.code()), d.name(),
                ConstructionKind.STORAGE);
        t.setDistricts(ConstructionCatalogBaseline.ANY_ORBITAL);
        t.setExcludedZones(ConstructionVariantsBaseline.DENSE_ATMOSPHERE);
        t.setMaxLevel(LEVELS);
        t.setBuildSeconds(ConstructionCatalogBaseline.SHORT);
        t.setCostCredits(COST);
        t.setEnergy(d.energy());
        t.setStorage(d.storage());
        t.setStorageSpace(d.space());
        t.setNotes(d.notes());
        repo.save(t);
    }
}
