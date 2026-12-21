package com.microgames.fallenempire.admin;

import static com.microgames.fallenempire.admin.EditFields.integer;
import static com.microgames.fallenempire.admin.EditFields.dec;
import static com.microgames.fallenempire.admin.EditFields.bool;
import static com.microgames.fallenempire.admin.EditFields.choice;
import static com.microgames.fallenempire.admin.EditFields.sizeChoices;
import static com.microgames.fallenempire.admin.EditFields.intelChoices;
import static com.microgames.fallenempire.admin.EditFields.emissionChoices;

import java.util.List;

import com.microgames.fallenempire.admin.EditFields.Spec;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.Weapon;

/**
 * Campos editables de un arma.
 */
final class WeaponFields {

    private WeaponFields() {
    }

    static final List<Spec<Weapon>> ALL = List.of(
            dec("General", "value", "Valor", "coste futuro, para el equilibrio", 0, 1_000_000,
                    Weapon::getValue, Weapon::setValue),
            choice("General", "preferredSize", "Tamaño preferido", "más peso al elegir blanco",
                    sizeChoices(true), w -> w.getPreferredSize() == null ? "" : w.getPreferredSize().name(),
                    (w, v) -> w.setPreferredSize(v.isEmpty() ? null : ShipSize.valueOf(v))),
            dec("Daño", "damage", "Daño", "por impacto", 0, 1_000_000, Weapon::getDamage, Weapon::setDamage),
            dec("Daño", "penetration", "Penetración", "contra la dureza del escudo y el blindaje", 0, 10_000,
                    Weapon::getPenetration, Weapon::setPenetration),
            dec("Puntería", "resolution", "Resolución", "firma contra la que acierta el 75 %", 0, 100_000,
                    Weapon::getResolution, Weapon::setResolution),
            dec("Puntería", "projectileSpeed", "Velocidad del proyectil", "V", 0, 1000,
                    Weapon::getProjectileSpeed, Weapon::setProjectileSpeed),
            dec("Puntería", "trackingSpeed", "Seguimiento", "T: de cerca; distancia ideal = √(V/T) - 1 pasos", 0, 1000, Weapon::getTrackingSpeed, Weapon::setTrackingSpeed),
            dec("Puntería", "minSignature", "Firma mínima", "firma del grupo blanco que necesita: con más acierta más,"
                    + " con menos, menos (0 = no cuenta)", 0, 1_000_000, Weapon::getMinSignature, Weapon::setMinSignature),
            integer("Puntería", "rangeUnits", "Alcance máximo", "unidades del mapa (el eje mide 3000)", 0, 3000,
                    Weapon::getRangeUnits, Weapon::setRangeUnits),
            dec("Misiles", "missileSpeed", "Velocidad del misil", "frente a las defensas: más rápido, más difícil de"
                    + " derribar (referencia 100)", 0, 1000, Weapon::getMissileSpeed, Weapon::setMissileSpeed),
            dec("Servicio", "resupplyBudget", "Suministros por nave", "lo que reparte cada bahía por nave al"
                    + " reabastecer (0 = no reabastece)", 0, 100_000, Weapon::getResupplyBudget, Weapon::setResupplyBudget),
            dec("Puntería", "lockThreshold", "Umbral de pista", "barra de la pista del grupo con la que dispara (0-1)",
                    0, 1, Weapon::getLockThreshold, Weapon::setLockThreshold),
            dec("Puntería", "lockTicks", "Fijación propia", "ticks para fijar el blanco con la pista completa antes de"
                    + " cada disparo; se gasta al disparar (0 = no la necesita)", 0, 100,
                    Weapon::getLockTicks, Weapon::setLockTicks),
            choice("Puntería", "minIntel", "Inteligencia mínima", "nivel de inteligencia sobre el blanco para seguirlo y"
                    + " dispararle", intelChoices(), w -> IntelLevel.of(w.getMinIntel()).name(),
                    (w, v) -> w.setMinIntel(IntelLevel.valueOf(v).threshold())),
            bool("Misiles e intercepción", "interceptable", "Interceptable", "misil: lo atacan las defensas antimisil",
                    Weapon::isInterceptable, Weapon::setInterceptable),
            integer("Misiles e intercepción", "interceptCapacity", "Intercepta misiles", "más de 0: es antiaéreo; los misiles que atiende por tick salen de su cadencia",
                    0, 1000, Weapon::getInterceptCapacity, Weapon::setInterceptCapacity),
            dec("Emisión", "emission", "Emisión por disparo", "la andanada emite esto × disparos^0,68; si el pasivo"
                    + " enemigo la oye, su inteligencia salta la mitad del camino (0 = no delata)", 0, 100_000,
                    Weapon::getEmission, Weapon::setEmission),
            choice("Emisión", "emissionType", "Canal", "térmica (cañones, torpedos) o electrónica (radar de tiro,"
                    + " guiado)", emissionChoices(), w -> w.getEmissionType().name(),
                    (w, v) -> w.setEmissionType(com.microgames.fallenempire.battle.entities.EmissionType.valueOf(v))),
            dec("Servicio y suministros", "repairHull", "Reparación de casco", "por montura; > 0 = no dispara", 0, 100_000,
                    Weapon::getRepairHull, Weapon::setRepairHull),
            dec("Servicio y suministros", "repairShield", "Reparación de escudo", "por montura", 0, 100_000,
                    Weapon::getRepairShield, Weapon::setRepairShield),
            integer("Munición", "ammoCapacity", "Munición en reserva", "por nave; cada disparo gasta 1", 0, 1_000_000,
                    Weapon::getAmmoCapacity, Weapon::setAmmoCapacity),
            integer("Munición", "magazineSize", "Cargador", "disparos seguidos antes de recargar", 1, 10_000,
                    Weapon::getMagazineSize, Weapon::setMagazineSize),
            integer("Munición", "cooldownTurns", "Recarga del cargador", "turnos sin disparar al vaciar el cargador (0 = sin pausa)",
                    0, 100, Weapon::getCooldownTurns, Weapon::setCooldownTurns),
            dec("Munición", "cadence", "Cadencia", "turnos entre disparos con cargador: 0,5 = 2 por turno", 0.05, 100,
                    Weapon::getCadence, Weapon::setCadence),
            dec("Munición", "ammoCost", "Coste de reponer", "suministros por cada munición repuesta", 0, 100_000,
                    Weapon::getAmmoCost, Weapon::setAmmoCost));
}
