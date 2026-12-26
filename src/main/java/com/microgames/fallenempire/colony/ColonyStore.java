package com.microgames.fallenempire.colony;

import java.util.Map;

import com.microgames.fallenempire.colony.catalog.ReserveKind;
import com.microgames.fallenempire.colony.rules.EnergyBalance;
import com.microgames.fallenempire.colony.rules.ReserveGoal;
import com.microgames.fallenempire.colony.rules.StorageLedger;
import com.microgames.fallenempire.colony.rules.Warehouse;

/**
 * El almacén de una colonia, abierto para trabajar con él ({@link ColonyStocks#open}): su capacidad se calcula una vez y
 * vale mientras no cambien sus edificios. Junta el reparto por recursos y sus reservas ({@link StorageLedger}) y la reserva
 * de energía, que está en la colonia dueña del almacén.
 */
public final class ColonyStore {

    private static final double EPSILON = 1e-9;

    private final Colony root;
    private final StorageLedger ledger;

    ColonyStore(Colony root, StorageLedger ledger) {
        this.root = root;
        this.ledger = ledger;
    }

    public StorageLedger ledger() {
        return ledger;
    }

    public Warehouse warehouse() {
        return ledger.warehouse();
    }

    /** Lo que hay en el almacén; la reserva no cuenta. */
    public double amount(String code) {
        return ledger.amount(code);
    }

    /** Lo que cabe ahora de un recurso, con su reserva. */
    public double room(String code) {
        return ledger.room(code);
    }

    /** Todo lo que puede llegar a caber, con su reserva: 0 si el jugador no le ha dado sitio. */
    public long capacity(String code) {
        return ledger.limit(code) + warehouse().reserve(code);
    }

    /** Guarda lo que quepa y devuelve lo guardado. */
    public double add(String code, double amount) {
        return ledger.store(code, amount);
    }

    /** Lotes enteros de una receta cuyo producto cabe: los demás no se hacen ni gastan ingredientes. */
    double batchesThatFit(ColonyEconomy.Line line) {
        return !line.storedOutput() || line.outputQuantity() <= 0 ? Double.MAX_VALUE
                : Math.floor((room(line.productCode()) + EPSILON) / line.outputQuantity());
    }

    /** Lotes enteros para los que hay de un ingrediente (la energía no se guarda: no cuenta); {@code reserves}: si el
     * edificio puede gastar las reservas de infraestructura. */
    double batchesWith(ColonyEconomy.Ingredient i, boolean reserves) {
        return !i.stored() || i.quantity() <= 0 ? Double.MAX_VALUE
                : Math.floor((amount(i.code()) + (reserves ? ledger.reserved(i.code()) : 0) + EPSILON) / i.quantity());
    }

    /** Lo que gasta un edificio; las reservas, solo si puede. */
    void use(String code, double amount, boolean reserves) {
        if (reserves) {
            ledger.takeWithReserve(code, amount);
        } else {
            ledger.takeUpTo(code, amount);
        }
    }

    /** La línea guardada de un recurso, nueva si aún no tenía. */
    ColonyStock line(String code) {
        return (ColonyStock) ledger.line(code);
    }

    /** Si sale en la página del almacén: hay, se espera ({@link ExpectedGoods}) o tiene sitio y no se ha quitado. */
    public boolean listed(String code, boolean awaited) {
        return awaited || amount(code) >= StorageService.EMPTY || ledger.limit(code) > 0 && !unlisted(code);
    }

    /** El objetivo de la reserva de ese recurso (colony.rules.ReserveGoal). */
    public int goal(ReserveKind kind, String code) {
        return ledger.lines().stream().filter(l -> l.getResourceCode().equals(code)).findFirst()
                .map(l -> ((ColonyStock) l).reserveGoal(kind)).orElse(ReserveGoal.initial(kind));
    }

    /** Si el jugador ha quitado ese recurso de la lista. */
    public boolean unlisted(String code) {
        return ledger.lines().stream().filter(l -> l.getResourceCode().equals(code))
                .anyMatch(l -> ((ColonyStock) l).isUnlisted());
    }

    /** Lo que se perdería de esas mercancías si volvieran ahora al almacén. */
    public Map<String, Double> lost(Map<String, Double> goods) {
        return ledger.lost(goods);
    }

    /** Carga la reserva de energía con lo que sobra en el turno o gasta de ella lo que falta. */
    public void settleEnergy(EnergyBalance balance) {
        double after = root.getEnergyReserve() + balance.net();
        root.setEnergyReserve(Math.max(0, Math.min(warehouse().energyReserve(), after)));
    }
}
