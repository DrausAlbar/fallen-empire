/**
 * Piezas del motor estratégico que usan todos los paquetes del modo colonias (docs/plan-colonias.md 5.2): la cola de
 * eventos ({@link com.microgames.fallenempire.game.engine.GameEvent}, sus manejadores y quien los programa), las
 * etapas del pulso ({@link com.microgames.fallenempire.game.engine.PulseStep}) y el registro de sucesos de cada
 * imperio. Viven aquí, por debajo de todos, para que cada mecánica programe sus eventos y aporte su etapa; el motor
 * que los ejecuta en orden está en {@code strategic}.
 */
package com.microgames.fallenempire.game.engine;