package com.microgames.fallenempire.battle.dto;

import java.util.List;

public record StackView(
        Long id,
        String name,                 // nombre corto del grupo ("CL-3")
        String className,
        String zoneName,
        int ships,
        int hullPercent,
        int shieldPercent,
        String statusLabel,
        String statusKind,           // position, mission, transit, returning o retreat (color del estado)
        String missionLabel,         // null si no tiene misión
        List<WeaponView> weapons,    // arma 1 (corta distancia) y arma 2 (distancia)
        Exposure exposure,           // lo que el enemigo sabe de este grupo
        String givenOrder,          // orden ya dada para este turno (null si no hay)
        List<OrderOption> options,   // vacío si no se pueden dar órdenes
        List<TargetOption> targets,
        Details details,
        String silhouette,
        String throttle,             // marcha actual: "Crucero · 75 %", "Postquemadores"...
        int selectedThrottle,        // marcha elegida por el jugador (50, 75 o 100)
        String throttleNote,         // null, o por qué la marcha actual no es la elegida (una orden la fija)
        String sensorMode,           // modo de los sensores: ACTIVE o PASSIVE (SensorMode)
        List<SensorModeOption> sensorModes,
        TacticView tactic,           // táctica activa, la que se está activando y las de su clase
        GroupPanel panel) {          // la tarjeta grande del grupo (se abre al pulsarlo en el mapa)

    /** La misma vista con su tarjeta grande (se construye a partir de esta). */
    public StackView withPanel(GroupPanel p) {
        return new StackView(id, name, className, zoneName, ships, hullPercent, shieldPercent, statusLabel,
                statusKind, missionLabel, weapons, exposure, givenOrder, options, targets, details, silhouette,
                throttle, selectedThrottle, throttleNote, sensorMode, sensorModes, tactic, p);
    }
}
