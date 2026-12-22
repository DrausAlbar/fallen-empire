package com.microgames.fallenempire.economy.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Grupo de mercado: recursos que se mueven juntos en el mercado (la misma demanda principal, una volatilidad
 * parecida). Cada mercancía pertenece a uno ({@link Resource#getMarketGroup}); los que no se comercian, a ninguno.
 */
@Entity
@Table(name = "fe_market_group")
public class MarketGroup {

    public static final String CODE_PREFIX = "GM";
    public static final int MAX_NAME = 60;
    public static final int MAX_DEMAND = 120;
    public static final int MAX_VOLATILITY = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** GM01, GM02…; no cambia. */
    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(nullable = false, unique = true, length = MAX_NAME)
    private String name;

    /** Quién lo demanda sobre todo (texto libre: "Construcción, metalurgia"). */
    @Column(nullable = false, length = MAX_DEMAND)
    private String demand = "";

    /** Volatilidad orientativa del grupo (texto libre: "Media/Alta"). */
    @Column(nullable = false, length = MAX_VOLATILITY)
    private String volatility = "";

    protected MarketGroup() {
    }

    public MarketGroup(String code, String name, String demand, String volatility) {
        this.code = code;
        this.name = name;
        this.demand = demand;
        this.volatility = volatility;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDemand() { return demand; }
    public void setDemand(String demand) { this.demand = demand; }
    public String getVolatility() { return volatility; }
    public void setVolatility(String volatility) { this.volatility = volatility; }
}
