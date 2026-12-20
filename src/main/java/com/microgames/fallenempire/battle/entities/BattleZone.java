package com.microgames.fallenempire.battle.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Catálogo de las 9 zonas del mapa de batalla (eje absoluto compartido por ambos bandos).
 */
@Entity
@Table(name = "fe_battle_zone")
public class BattleZone {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Posición absoluta en el eje: 0 = reserva del atacante ... 8 = reserva del defensor. */
    @Column(nullable = false, unique = true)
    private int axisIndex;

    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false, length = 60)
    private String name;



    public Long getId() { return id; }
    public int getAxisIndex() { return axisIndex; }
    public void setAxisIndex(int axisIndex) { this.axisIndex = axisIndex; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
