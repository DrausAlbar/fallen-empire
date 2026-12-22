/**
 * Galaxia estática de cada partida: sectores, sistemas, rutas, planetas, lunas, distritos naturales y sus fuentes. El
 * catálogo de lugares en map.catalog, el generador puro en map.generation y la pantalla del mapa en map.view.
 * <p>
 * Modo colonias (docs/plan-colonias.md, sección 5.1). Las dependencias entre estos paquetes las vigila
 * ArchitectureTest (COLONY_LEVEL): cada paquete solo importa los de su nivel o de uno más bajo; los núcleos puros
 * (subpaquetes rules y generation) no usan base de datos ni Spring, y la vista (subpaquetes view) solo la usan los
 * controladores y la herramienta.
 */
package com.microgames.fallenempire.map;
