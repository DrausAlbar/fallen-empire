package com.microgames.fallenempire.battle.dto;

import java.util.List;

/**
 * Táctica del grupo: la activa (null si se canceló al elegir otra), la que se está activando con los ticks que le
 * faltan, y las que puede elegir su clase.
 */
public record TacticView(String activeName, String activeDescription, String pendingName, int ticksLeft,
                         List<TacticOption> options) {
}
