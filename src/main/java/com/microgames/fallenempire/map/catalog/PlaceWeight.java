package com.microgames.fallenempire.map.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Una celda de una tabla de porcentajes ({@link WeightTable}): fila, columna (por código) y valor. Sin fila = 0. */
@Entity
@Table(name = "fe_place_weight", uniqueConstraints = @UniqueConstraint(columnNames = { "weight_table", "row_code",
        "column_code" }))
public class PlaceWeight {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "weight_table", nullable = false, columnDefinition = "VARCHAR(20) NOT NULL")
    private WeightTable table;

    @Column(name = "row_code", nullable = false, length = 10)
    private String rowCode;

    @Column(name = "column_code", nullable = false, length = 10)
    private String columnCode;

    @Column(name = "weight_value", nullable = false)
    private double value;

    protected PlaceWeight() {
    }

    public PlaceWeight(WeightTable table, String rowCode, String columnCode, double value) {
        this.table = table;
        this.rowCode = rowCode;
        this.columnCode = columnCode;
        this.value = value;
    }

    public Long getId() { return id; }
    public WeightTable getTable() { return table; }
    public String getRowCode() { return rowCode; }
    public String getColumnCode() { return columnCode; }
    public double getValue() { return value; }
    public void setValue(double value) { this.value = value; }
}
