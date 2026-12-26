package com.microgames.fallenempire.colony.view;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyEconomy;
import com.microgames.fallenempire.colony.ColonyFlows;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.ColonyStocks;
import com.microgames.fallenempire.colony.ColonyStore;
import com.microgames.fallenempire.colony.rules.StorageLedger;
import com.microgames.fallenempire.colony.rules.Warehouse;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.economy.catalog.StorageType;

/**
 * El inventario de todo el dominio (storage-total.html), sus almacenes juntos: la suma de los de cada colonia, dónde está cada recurso y qué
 * colonias tienen algo lleno. El agua no sale: es de cada colonia. Solo se mira: el espacio se reparte en cada colonia ({@link StorageViewService}).
 */
@Service
public class StorageTotalViewService {

    private final ColonyRepository colonies;
    private final ColonyStocks stocks;
    private final ColonyEconomy economy;
    private final ColonyFlows flows;
    private final ResourceRepository resources;

    public StorageTotalViewService(ColonyRepository colonies, ColonyStocks stocks, ColonyEconomy economy,
                                   ColonyFlows flows, ResourceRepository resources) {
        this.colonies = colonies;
        this.stocks = stocks;
        this.economy = economy;
        this.flows = flows;
        this.resources = resources;
    }

    /** El almacén de una colonia (con sus lunas) y lo que gana o pierde por turno. */
    private record Store(Colony colony, ColonyStore open, Map<String, Double> net) {

        StorageLedger ledger() {
            return open.ledger();
        }

        Warehouse warehouse() {
            return open.warehouse();
        }
    }

    @Transactional(readOnly = true)
    public StorageView.Total page(DomainFrameService.Owner owner) {
        List<Colony> mine = colonies.findByOwnerIdOrderById(owner.player().getId());
        ColonyEconomy.Catalog catalog = economy.catalog();
        List<Store> stores = mine.stream().filter(c -> c.getParent() == null)
                .map(c -> new Store(c, stocks.open(c, catalog), flows.storeNet(c, catalog))).toList();
        List<Resource> goods = StorageViewService.goods(resources);
        List<StorageView.TotalGroup> groups = new ArrayList<>();
        for (StorageType type : StorageViewService.TYPES) {
            List<StorageView.TotalRow> rows = goods.stream().filter(r -> r.getStorageType() == type)
                    .filter(r -> !Warehouse.WATER_CODE.equals(r.getCode()))
                    .map(r -> row(stores, r)).filter(r -> !r.where().isEmpty()).toList();
            if (!rows.isEmpty()) {
                groups.add(new StorageView.TotalGroup(type.name(), type.getLabel(), rows));
            }
        }
        double stored = stores.stream().mapToDouble(s -> s.ledger().stored()).sum();
        long capacity = stores.stream().mapToLong(s -> s.warehouse().total()).sum();
        return new StorageView.Total(StorageViewService.space(stored, capacity),
                stores.stream().map(s -> colony(s, goods)).toList(), groups);
    }

    private static StorageView.ColonyRow colony(Store s, List<Resource> goods) {
        long full = goods.stream().filter(r -> StorageViewService.full(s.ledger(), r.getCode())).count();
        return new StorageView.ColonyRow(s.colony().getId(), s.colony().getName(),
                StorageViewService.space(s.ledger().stored(), s.warehouse().total()), (int) full);
    }

    /** Un recurso sumado; {@code where} vacío si no hay en ninguna colonia: entonces no se enseña. */
    private static StorageView.TotalRow row(List<Store> stores, Resource r) {
        String code = r.getCode();
        double amount = 0;
        double net = 0;
        List<StorageView.Share> where = new ArrayList<>();
        for (Store s : stores) {
            double here = s.ledger().amount(code);
            amount += here;
            net += s.net().getOrDefault(code, 0.0);
            if (here >= StorageViewService.ZERO) {
                where.add(new StorageView.Share(s.colony().getId(), s.colony().getName(),
                        StorageViewService.number(here), StorageViewService.full(s.ledger(), code)));
            }
        }
        return new StorageView.TotalRow(code, r.getName(), StorageViewService.number(amount), ColonyOverview.signed(net),
                StorageViewService.netState(net), where, r.getTier().ordinal());
    }
}
