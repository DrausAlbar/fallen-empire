package com.microgames.fallenempire.admin;

import static com.microgames.fallenempire.admin.EditFields.integer;
import static com.microgames.fallenempire.admin.EditFields.dec;
import static com.microgames.fallenempire.admin.EditFields.choice;
import static com.microgames.fallenempire.admin.EditFields.sizeChoices;
import static com.microgames.fallenempire.admin.EditFields.bool;

import java.util.List;

import com.microgames.fallenempire.admin.EditFields.Spec;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;

/**
 * Campos editables de una clase de nave (sin armas ni equipamiento, que tienen su propio formulario).
 */
final class ShipFields {

    private ShipFields() {
    }

    static final List<Spec<ShipClass>> ALL = List.of(
            choice("General", "size", "Tamaño", "lo que se ve de él con solo contacto",
                    sizeChoices(false), c -> c.getSize() == null ? "" : c.getSize().name(),
                    (c, v) -> c.setSize(ShipSize.valueOf(v))),
            integer("Valor y rol", "offenseShare", "Ataque %", "ataque + resistencia + utilidad = 100", 0, 100,
                    ShipClass::getOffenseShare, ShipClass::setOffenseShare),
            integer("Valor y rol", "defenseShare", "Resistencia %", null, 0, 100,
                    ShipClass::getDefenseShare, ShipClass::setDefenseShare),
            integer("Valor y rol", "utilityShare", "Utilidad %", null, 0, 100,
                    ShipClass::getUtilityShare, ShipClass::setUtilityShare),
            integer("Defensa", "hull", "Casco", "por nave", 1, 1_000_000, ShipClass::getHull, ShipClass::setHull),
            integer("Defensa", "shield", "Escudo", "por nave", 0, 1_000_000, ShipClass::getShield, ShipClass::setShield),
            integer("Defensa", "shieldRegen", "Regeneración", "por nave y turno", 0, 1_000_000,
                    ShipClass::getShieldRegen, ShipClass::setShieldRegen),
            dec("Defensa", "shieldHardness", "Dureza del escudo", "0-100: frena la penetración", 0, 100,
                    ShipClass::getShieldHardness, ShipClass::setShieldHardness),
            integer("Defensa", "armor", "Blindaje", null, 0, 10_000, ShipClass::getArmor, ShipClass::setArmor),
            dec("Movimiento y esquive", "maneuverability", "Maniobrabilidad", "agilidad = velocidad / 100 × maniobrabilidad",
                    0, 100, ShipClass::getManeuverability, ShipClass::setManeuverability),
            integer("Otros", "morale", "Moral", "0-100; valor de partida de cada grupo (aún no se usa)", 0, 100,
                    ShipClass::getMorale, ShipClass::setMorale),
            integer("Detección", "signature", "Firma", "por nave; la del grupo (detección) crece con sus naves", 1, 100_000,
                    ShipClass::getSignature, ShipClass::setSignature),
            integer("Otros", "commandRadius", "Radio de mando", null, 0, 100,
                    ShipClass::getCommandRadius, ShipClass::setCommandRadius),
            dec("Otros", "targetPriority", "Prioridad como blanco", "multiplica su valor para las computadoras de tiro"
                    + " enemigas cuando saben su clase (1 = normal)", 0, 10,
                    ShipClass::getTargetPriority, ShipClass::setTargetPriority),
            integer("Modo colonias", "cargoCapacity", "Carga", "lo que lleva cada nave; > 0 = de carga (civil)", 0,
                    1_000_000, ShipClass::getCargoCapacity, ShipClass::setCargoCapacity),
            bool("Modo colonias", "coloniesOnly", "Solo modo colonias", "no sale en las partidas tácticas ni en el "
                    + "equilibrio", ShipClass::isColoniesOnly, ShipClass::setColoniesOnly));
}
