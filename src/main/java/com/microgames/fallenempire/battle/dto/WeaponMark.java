package com.microgames.fallenempire.battle.dto;

/** Umbral de un arma (Weapon.lockThreshold) en % de la barra de pista: su marca en las barras. */
public record WeaponMark(int slot, String weapon, int percent) {
}
