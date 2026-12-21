package com.microgames.fallenempire.battle.dto;

import java.util.List;

public record OrderOption(Long orderTypeId, String name, boolean available, String reason, String hint,
                          String targetKind, List<Integer> percents,
                          boolean selected,     // targetKind: null, "ALLY", "ENEMY" o "ZONE"; selected: marcada por defecto (Mantener posición)
                          List<String> missionScale,     // valor y riesgo por porcentaje (reconocimiento); vacío si no aplica
                          List<Fact> facts,              // datos de la orden: naves, destino, duración, enfriamiento...
                          String group,                  // tipo de orden en el menú: Ataque, Acciones, Reconocimiento, Movimiento u Otras
                          List<SpeedOption> speeds) {    // marchas que se pueden elegir (el avance); vacío si no aplica
}
