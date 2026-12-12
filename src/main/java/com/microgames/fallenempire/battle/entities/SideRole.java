package com.microgames.fallenempire.battle.entities;

/** Bando dentro de una batalla. El eje de zonas es absoluto; el defensor lo recorre al revés. */
public enum SideRole {
    ATTACKER,   // ocupa el extremo bajo del eje de zonas (índice 0)
    DEFENDER   // ocupa el extremo alto del eje de zonas (índice 8)
}
