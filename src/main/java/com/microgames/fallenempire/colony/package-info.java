/**
 * Colonias y subcolonias (lunas), distrito orbital, bases estelares de sistema, edificios en los distritos y
 * población.
 * <p>
 * Modo colonias (docs/plan-colonias.md, sección 5.1). Las dependencias entre estos paquetes las vigila
 * ArchitectureTest (COLONY_LEVEL): cada paquete solo importa los de su nivel o de uno más bajo; los núcleos puros
 * (subpaquetes rules y generation) no usan base de datos ni Spring, y la vista (subpaquetes view) solo la usan los
 * controladores y la herramienta.
 */
package com.microgames.fallenempire.colony;
