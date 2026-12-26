package com.microgames.fallenempire.colony.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.ReserveKind;
import com.microgames.fallenempire.colony.catalog.StorageSpace;
import com.microgames.fallenempire.economy.catalog.StorageType;

/** Capacidad del almacén y reparto por recursos: depósitos, tipos, límites, reparto de lo libre y reservas. */
class StorageLedgerTest {

    private static final String IRON = "HIERRO";
    private static final String COAL = "CARBON";
    private static final String STEEL = "ACERO";
    private static final String WATER = Warehouse.WATER_CODE;

    private static final class Line implements StoredLine {

        final String code;
        double amount;
        double reserved;
        double blocked;
        int assigned;

        Line(String code) {
            this.code = code;
        }

        @Override
        public String getResourceCode() { return code; }
        @Override
        public double getAmount() { return amount; }
        @Override
        public void setAmount(double v) { amount = v; }
        @Override
        public int getAssigned() { return assigned; }
        @Override
        public void setAssigned(int v) { assigned = v; }
        @Override
        public double getReserved() { return reserved; }
        @Override
        public void setReserved(double v) { reserved = v; }
        @Override
        public double getBlocked() { return blocked; }
        @Override
        public void setBlocked(double v) { blocked = v; }
    }

    private static StorageLedger ledger(Warehouse w) {
        return ledger(w, Map.of());
    }

    private static StorageLedger ledger(Warehouse w, Map<String, Double> goals) {
        return new StorageLedger(w, code -> code.equals(STEEL) ? StorageType.INDUSTRIAL : StorageType.MATERIAL, goals,
                List.of(), Line::new);
    }

    private static Warehouse warehouse(long material, long general) {
        return Warehouse.builder().space(StorageSpace.MATERIAL, material).space(StorageSpace.GENERAL, general).build();
    }

    @Test
    void theGovernmentSplitsItsSpaceAmongTheTypes() {
        Warehouse w = Warehouse.builder().space(StorageSpace.ALL_TYPES, 5000).build();
        assertEquals(500, w.pool(StorageType.MATERIAL));
        assertEquals(500, w.energyReserve(), "la parte de energía es reserva");
        assertEquals(500, w.reserve(WATER), "y la de agua");
        assertEquals(0, w.general());
        assertEquals(4000, w.total());
    }

    @Test
    void theDepositOfAProductionBuildingCountsEachResourceOnce() {
        Warehouse w = Warehouse.builder().production(3, Set.of(STEEL, IRON), Set.of(IRON, COAL)).build();
        assertEquals(300, w.own(STEEL));
        assertEquals(300, w.own(IRON), "se fabrica y se gasta: vale el mayor");
        assertEquals(60, w.own(COAL));
    }

    @Test
    void theStrategicReserveIsSharedByItsFuels() {
        Warehouse w = Warehouse.builder().space(StorageSpace.STRATEGIC, 1000).space(StorageSpace.FOOD, 1000).build();
        ReserveKind.STRATEGIC.getCodes().forEach(code -> assertEquals(500, w.reserve(code)));
        assertEquals(1000, w.reserve(ReserveKind.FOOD.getCodes().get(0)));
        assertEquals(0, w.reserve(WATER));
        assertEquals(0, w.total(), "las reservas no se reparten");
    }

    @Test
    void nothingIsStoredBeyondTheLimitEvenIfThereIsFreeSpace() {
        StorageLedger l = ledger(warehouse(500, 500));
        assertEquals(0, l.store(IRON, 100), 1e-9, "sin espacio asignado");
        l.increase(IRON, 100);
        assertEquals(100, l.store(IRON, 400), 1e-9);
        assertEquals(100, l.limit(IRON), "el límite no sube solo");
        assertEquals(400, l.unassigned(StorageType.MATERIAL));
    }

    @Test
    void theDepositOfTheBuildingsAddsToWhatIsAssigned() {
        StorageLedger l = ledger(Warehouse.builder().space(StorageSpace.MATERIAL, 500)
                .production(1, Set.of(), Set.of(COAL)).build());
        assertEquals(20, l.room(COAL), 1e-9, "su depósito");
        l.increase(COAL, 100);
        assertEquals(120, l.room(COAL), 1e-9);
        assertEquals(0, l.room(IRON), 1e-9, "el depósito es solo suyo");
        assertEquals(400, l.unassigned(StorageType.MATERIAL), "el depósito no gasta espacio del tipo");
    }

    @Test
    void aLimitTakesItsTypeFirstAndThenTheGeneralSpace() {
        StorageLedger l = ledger(warehouse(100, 50));
        assertTrue(l.increase(IRON, 1000), "sube lo que se pueda");
        assertEquals(150, l.limit(IRON));
        assertEquals(50, l.generalUsed());
        assertFalse(l.increase(STEEL, 10), "el general ya está repartido");
        l.store(IRON, 65);
        assertTrue(l.decrease(IRON, 1000));
        assertEquals(70, l.limit(IRON), "de 10 en 10, por encima de los 65 guardados");
        assertFalse(l.decrease(IRON, 10), "no baja de lo guardado");
        assertTrue(l.increase(STEEL, 50));
        assertEquals(50, l.limit(STEEL));
    }

    @Test
    void theFreeSpaceOfATypeIsSharedInEqualParts() {
        StorageLedger l = ledger(warehouse(200, 300));
        l.increase(IRON, 100);
        assertTrue(l.share(StorageType.MATERIAL, List.of(COAL, IRON, "COBRE")));
        assertEquals(40, l.limit(COAL), "lo que no es exacto, a los primeros");
        assertEquals(130, l.limit(IRON), "se suma a lo que tenía");
        assertEquals(30, l.limit("COBRE"));
        assertEquals(0, l.unassigned(StorageType.MATERIAL));
        assertEquals(300, l.unassignedGeneral(), "el general no se toca");
        assertFalse(l.share(StorageType.MATERIAL, List.of(COAL)), "ya no queda");
        assertFalse(ledger(warehouse(200, 0)).share(StorageType.MATERIAL, List.of()));
    }

    @Test
    void theReserveFillsFirstUpToItsGoalAndThenWithWhatIsLeft() {
        StorageLedger l = ledger(Warehouse.builder().space(StorageSpace.WATER, 1000).space(StorageSpace.MATERIAL, 500)
                .build(), Map.of(WATER, 300.0));
        l.increase(WATER, 200);
        assertEquals(1200, l.room(WATER), 1e-9);
        l.store(WATER, 250);
        assertEquals(250, l.reserved(WATER), 1e-9, "primero la reserva");
        assertEquals(0, l.amount(WATER), 1e-9);
        l.store(WATER, 150);
        assertEquals(300, l.reserved(WATER), 1e-9, "hasta el objetivo");
        assertEquals(100, l.amount(WATER), 1e-9);
        assertEquals(800, l.store(WATER, 5000), 1e-9);
        assertEquals(1000, l.reserved(WATER), 1e-9, "lo que ya no cabe en el almacén, a la reserva");
        assertEquals(200, l.amount(WATER), 1e-9);
        assertEquals(200, l.stored(), 1e-9, "la reserva no cuenta en lo guardado");
    }

    @Test
    void takingNeverTouchesTheReserveUnlessItIsAllowed() {
        StorageLedger l = ledger(Warehouse.builder().space(StorageSpace.WATER, 100).space(StorageSpace.MATERIAL, 100)
                .build(), Map.of(WATER, 100.0));
        l.increase(WATER, 50);
        l.store(WATER, 150);
        assertEquals(50, l.takeUpTo(WATER, 80), 1e-9);
        assertEquals(100, l.reserved(WATER), 1e-9);
        assertEquals(30, l.takeWithReserve(WATER, 30), 1e-9);
        assertEquals(70, l.reserved(WATER), 1e-9);
        assertEquals(70, l.takeWithReserve(WATER, 500), 1e-9);
    }

    @Test
    void theTrialOfWhatWouldBeLostChangesNothing() {
        StorageLedger l = ledger(warehouse(100, 0));
        l.increase(COAL, 100);
        assertEquals(Map.of(COAL, 30.0), l.lost(Map.of(COAL, 130.0)));
        assertEquals(Map.of(), l.lost(Map.of(COAL, 100.0)));
        assertEquals(0, l.stored(), 1e-9);
    }

    @Test
    void theGoalIsInCyclesAndNeverPassesTheCapacity() {
        assertEquals(150, ReserveGoal.units(3, 50, 1000), 1e-9);
        assertEquals(1000, ReserveGoal.units(3, 5000, 1000), 1e-9);
        assertEquals(1000, ReserveGoal.units(ReserveGoal.FULL, 0, 1000), 1e-9);
        assertEquals(0, ReserveGoal.units(ReserveGoal.NONE, 50, 1000), 1e-9);
        for (ReserveKind kind : ReserveKind.values()) {
            assertTrue(ReserveGoal.options(kind).contains(ReserveGoal.initial(kind)));
        }
    }

    @Test
    void whatIsOnItsWayKeepsItsPlace() {
        StorageLedger l = ledger(warehouse(500, 0));
        l.increase(IRON, 100);
        assertFalse(l.block(IRON, 101), "no cabe");
        assertTrue(l.block(IRON, 60));
        assertEquals(40, l.store(IRON, 100), 1e-9);
        assertFalse(l.decrease(IRON, 10), "todo el límite está ocupado o bloqueado");
        assertEquals(Map.of(IRON, 5.0), l.lost(Map.of(IRON, 5.0)));
        l.deliver(IRON, 60);
        assertEquals(100, l.amount(IRON), 1e-9);
        assertEquals(0, l.blocked(IRON), 1e-9);
    }
}
