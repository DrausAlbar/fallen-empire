/**
 * Qué ve cada jugador del mapa: los sistemas donde tiene colonia, base o flota (y luego sensores y tratados).
 * <p>
 * Modo colonias (docs/plan-colonias.md, sección 5.1). Las dependencias entre estos paquetes las vigila
 * ArchitectureTest (COLONY_LEVEL): cada paquete solo importa los de su nivel o de uno más bajo; los núcleos puros
 * (subpaquetes rules y generation) no usan base de datos ni Spring, y la vista (subpaquetes view) solo la usan los
 * controladores y la herramienta.
 */
package com.microgames.fallenempire.vision;
