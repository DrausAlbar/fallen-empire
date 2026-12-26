# Modo Colonias: plan del proyecto

Planificación del juego estratégico de Fallen Empire (galaxia, sectores, planetas, colonias, economía, comercio,
facciones, diplomacia), redactada el 22-12-2026 sobre `27a1f9b` (0.0.4h). **Documento vivo**: al terminar un paso se
marca `[x]` y se apunta en el [Registro](#registro). Para retomar, ver [Cómo retomar](#cómo-retomar).

Es solo planificación: los números que aparecen son de ejemplo, no valores de equilibrio. Lo que queda por decidir está
en la [sección 8](#8-preguntas-abiertas), con la fase antes de la que hay que resolverlo.

---

## 1. Visión

Partidas de 2–6 jugadores de unas 2 semanas reales (más adelante, un par de opciones más grandes). Cada jugador elige un
sector, recibe un planeta natal y crece: coloniza planetas y sus lunas, levanta bases estelares que controlan sistemas,
desarrolla cada colonia según sus distritos
naturales, produce mercancías y las mueve con cargueros, comercia en el núcleo del Imperio Caído, con las tres facciones
que se lo disputan y con otros jugadores, construye flotas con las clases de nave que ya tiene el juego y pelea por el
control de los sectores. En el primer modo gana quien sume más **puntos de sector**.

- **El Imperio Caído**: un núcleo neutral de comercio, el mercado principal de la galaxia.
- **Tres facciones** que quieren controlar el Imperio (Legitimistas, Constitucionalistas y Autonomistas Económicos): ni
  atacan ni se expanden; son zonas donde se comercia y se ganan beneficios y puntos de distintos tipos.
- **Piratas** con IA: la amenaza NPC activa (rutas, cargueros, colonias débiles).
- Más adelante: facciones NPC que controlan sectores e intentan expandirse.

## 2. Decisiones tomadas

### 2.1 Diseño general (22-12-2026)

| Tema | Decisión |
|---|---|
| Mapa | Galaxia > sectores > sistemas > planetas > lunas (detalle en 2.3). Los sistemas se unen por **rutas de salto** (grafo). |
| Escala | Empezar con 2–6 jugadores y 2 semanas; añadir un par de opciones más grandes y escalar según crezcan los jugadores. |
| Combate | **Automático** en el modo colonias. La batalla táctica actual se conserva como secundaria, para un tipo de partida especial. |
| Victoria | Varias formas; la principal, **puntos por sectores**. Se crea una y se añaden otras (conquista, economía/prestigio) como **módulos y opciones**. |
| Recursos | **Muchas mercancías** con precios distintos según el lugar. Catálogo del usuario en `docs/catalogo_economia_espacial_reparado.ods` (ver P5). |
| Comercio | Mercado NPC con precios dinámicos, comercio entre jugadores y **cargueros físicos** (la mercancía viaja de verdad). |
| Colonias | Según los **distritos naturales** del planeta (ver P6 en 2.2), más edificios (p. ej. el diplomático). |
| Naves | Las **clases actuales** del catálogo, construidas en astilleros. |
| NPC | Imperio Caído + 3 facciones (comercio, beneficios, puntos; ni atacan ni se expanden). Piratas con IA. NPC expansionistas en el futuro. |
| Diplomacia | Tratados entre jugadores (lista en P14). El **tipo de alianza** fija si sus miembros pueden firmar tratados por su cuenta. |
| Alianzas | Existen dentro de la partida, y también fuera: sirven para crear partidas para alianzas o reservar cupos al crearlas (ver P15). |
| Defensa sin conexión | Capas: flotas que combaten solas con su **postura** (retirarse en inferioridad total, luchar a muerte, combatir con prudencia…); **asedio por objetivos** según la intención del atacante (conquistar, saquear, bloquear); **defensas planetarias y orbitales**; **protección imperial**. |
| Protección imperial | En el primer modo es lo que impide perder una colonia. Cambia en otros modos (en la lucha de facciones puede generarse tras un ataque). También protege a los nuevos y permite periodos de paz. |
| Tecnología | Árbol de tecnologías, tecnologías que se consiguen por otras vías y **árbol de políticas** (parecido al de tecnologías). |
| Inicio | El jugador **elige sector** al unirse y se le asigna el planeta natal. |
| Cargueros | **Órdenes logísticas**: se fija la mercancía y unas reglas, se asignan cargueros y estos intentan cumplirlas (p. ej. "transferir 500.000 menas de hierro al día al destino X"). |

### 2.2 Preguntas resueltas (22-12-2026)

| # | Tema | Decisión |
|---|---|---|
| P1 | Combate automático | **Modelo propio por rondas**: fórmulas puras con las estadísticas del catálogo (armas, escudos, blindaje, firmas, valor) y la postura de cada flota; se calibra en la herramienta contra el combate táctico a igual valor. Las **rondas se reparten en el tiempo** hasta que un bando se retira o cae; las flotas trabadas solo pueden moverse para retirarse. Las fórmulas concretas se consultan al hacer el paso 7.2. |
| P2 | Protección imperial (primer modo) | Una colonia protegida **se puede bloquear**, pero **no saquear ni conquistar**. Las flotas en su órbita y sus defensas combaten con normalidad; el bloqueo corta la salida de mercancías y la logística. |
| P3 | Control de sector | **Poder político por sistema**: las colonias (población, distritos) y las flotas presentes suman poder político; el sector es de quien tenga mayoría clara del poder político del sector. (Se eligió como "influencia"; se llama **poder político**, decidido por el usuario, para no confundirlo con el recurso *Influencia diplomática*.) |
| P4 | Almacenes | **Por colonia**, con un límite por recurso y espacio por tipos ([almacenes.md](almacenes.md), 25-12-2026); los **créditos** son globales del imperio. |
| P5 | Árbol de recursos | Base: el catálogo del usuario `docs/catalogo_economia_espacial_reparado.ods` (recursos T0–T4 y especiales, recetas de 2–5 ingredientes sin ciclos, 16 edificios, grupos y eventos de mercado). Decidido además: **precio global de referencia + precio local** en cada mercado (los eventos mueven el de referencia; la oferta, la demanda, la facción y la zona, el local). La **energía** es de consumo de la colonia: ni se comercia ni se transporta. El **agua** es una mercancía normal. **Cada edificio produce todas sus recetas** según el reparto que configure el jugador (una barra, o la población asignada a cada receta). **Receta del carbono**: del grafito. Las **drogas recreativas** son un bien normal. Se conservan las recetas aunque sean profundas, y la herramienta **calcula la profundidad real** (el nivel T es solo una etiqueta). Los **nitratos** se venden como mercancía; su uso como fertilizante, pendiente (P5d). **Naves y vehículos civiles** es un bien de consumo de la población. Los puntos de investigación, el control político y la influencia diplomática no son mercancías: alimentan los árboles de tecnologías y políticas y la diplomacia. |
| P5b | Correcciones del catálogo | **Corregidas al pasarlo a la base de datos** (decidido por el usuario: "reparar todos los errores"); la hoja `.ods` queda como diseño original y ya no manda: **el catálogo se edita en la herramienta** (pestaña Economía → Recursos y recetas). Correcciones: (1) **Módulo de guiado** con recurso propio, RES062 (T4, militar); (2) la receta de los **misiles** (REC036) lo usa en lugar de los circuitos integrados; (3) **REC045 grafito + energía → carbono** en la planta química, y el carbono pasa a T2 refinado (ya no se extrae); (4) un edificio para cada receta que no lo tenía: placas de naves, placas metálicas y materiales estructurales → taller mecánico (BLD012); fibra óptica y superconductores → refinería tecnológica (BLD009); combustible → refinería espacial (BLD016); refrigerantes → planta química (BLD008); sistemas de láser → fábrica militar (BLD015); módulo de guiado → fábrica electrónica (BLD013); bienes de consumo, medicamentos y drogas recreativas → **Fábrica civil, BLD017, edificio nuevo**; (5) la columna "Instalación sugerida" desaparece: cada receta apunta al ID de su edificio; (6) energía de ámbito **colonia**; (8) los nitratos siguen pendientes de P5d; (7 y 9) "T5" de la hoja Notas y la "Rama" de EventosMercado se aplican al pasar los eventos de mercado, en el paso 8.2 (las notas de diseño ya dicen "Especial"). Además: el grupo de mercado de cada recurso es el de su fila en la hoja Recursos, aunque la hoja GruposMercado los reparta distinto; los ocho grupos que solo aparecen en Recursos (GM11–GM18: Básicos, Químicos básicos, Materiales sintéticos, Construcción, Maquinaria, Electrónica, Medicina, Energía y combustible) quedan **sin demanda ni volatilidad**, para rellenar en la herramienta. Profundidad real resultante: sensores 7, armas de naves y emisores de escudo 8, misiles 9 (la máxima). |
| P6 | Planetas y distritos | 9 tipos de planeta: continental, oceánico, desértico, helado, volcánico, rocoso, gaseoso, cinturón y luna. El tipo fija la **habitabilidad** y qué distritos puede generar. Cada planeta genera N **distritos naturales**; cada distrito tiene uno o varios tipos (**Habitable, Fértil, Yacimiento, Yermo**), algunos excluyentes entre sí. El jugador construye en cada distrito lo que sus tipos permitan. Habrá una lista de **rasgos** posibles. |
| P7 | Niebla de guerra | Del mapa se conocen **solo las estrellas y los sectores**. Los planetas, las naves y lo demás dependen de la **visión**. |
| P8 | Tiempo | **Calendario imperial**: jornada (unidad base) y ciclo (24 jornadas), p. ej. "Ciclo 3 · Jornada 12". A velocidad estándar, 1 jornada ≈ 1 hora real y una partida ≈ 14 ciclos. Por dentro todo sigue en segundos de juego; la UI nunca muestra horas reales ni "pulso" ("UT" queda para la batalla). |
| P9 | Facciones | **Los Legitimistas** (la continuidad imperial), **los Constitucionalistas** (la reforma del Imperio) y **los Autonomistas Económicos** (la libertad institucional). El Imperio Caído es un **núcleo neutral de comercio**: zona central sin guardianes, con el mercado principal de la galaxia. **P9c** (22-12-2026): son **cuatro facciones**, el Imperio Caído y las tres. El núcleo sigue siendo un sector (sus demás sistemas no se colonizan) con un **sistema imperial** en el centro; las tres zonas de facción se mantienen. Todas comercian **T1 y T2**; **T3 y T4 solo el núcleo**; el agua (T0) y la energía no se comercian. Por ahora compran y venden todo a **precio fijo: referencia + 13 % al vender la facción y − 13 % al comprar**. |
| P10 | Colonización | La **nave colonia llega al planeta y crea su distrito orbital**, que es la base de ese planeta: así se coloniza. Aparte, cada sistema tiene una **base estelar de sistema**, mayor, cerca de la estrella, que controla todo el sistema (ver 2.3 y P10b). *Cambiado el 22-12-2026: antes la nave colonia fundaba la base estelar del sistema.* |
| P11 | Suministro | **No en el MVP**: las flotas solo pagan mantenimiento. El suministro queda como posible opción de modo. |
| P12 | Cargueros | **Clases de carga nuevas** en el catálogo (sin armas o con armas mínimas, de varios tamaños). |
| P13 | Jugador inactivo | Primero su imperio **pasa a postura defensiva**; si no vuelve, **pasa a ser pirata**. |
| P14 | Tratados y alianzas | Tratados: guerra, paz, alianza, derecho de paso, comercio (con depósitos en un distrito o edificio diplomático), **intercambio de visión, no agresión con plazo, protectorado/vasallaje y defensa mutua**. Tipos de alianza: **Coalición** (cada miembro firma tratados libres), **Federación** (la alianza vota los tratados con terceros), **Hegemonía** (un líder decide la diplomacia) y **Pacto de comercio** (solo comercio y paso entre miembros, sin obligaciones militares). **P14b** (22-12-2026): sin tratado, dos jugadores son **neutrales** (no combaten ni se asedian); para atacar hay que **declarar la guerra**, que vale tras un aviso. Los tratados se pueden **romper por cuenta propia, con aviso y avisando a todos**; la no agresión con plazo no se rompe antes de su fin. **Dos niveles**: la **alianza** es un grupo de jugadores (no se combaten, comparten visión, paso libre, se defienden y **ganan juntos**: sus puntos se suman); la alianza decide si sus miembros firman tratados por su cuenta (**tratados libres**) o los firma el líder por todos. Por encima, **bloques de alianzas** de cuatro tipos (Coalición, Federación, Hegemonía, Pacto de comercio), en el paso 11c. Queda **8 tratados** entre jugadores (alianza ya no es un tratado). **Protectorado**: el vasallo paga un % de sus impuestos en cada pulso, el protector lo defiende y el vasallo no declara guerras. **Derecho de paso**: sin él se puede atravesar un sistema controlado por otro jugador, pero no detenerse en él. |
| P10b | Base estelar de sistema | **Una por sistema**, cerca de la estrella. Da **poder político** y el control del sistema; ese control se va sumando para **dominar el sector** (puntos de sector). La construye un jugador con colonia en el sistema. Defensa y cómo se disputa: fases 7 y 9. |
| P10c | Colonia en una luna | Se muestra como una **sección extra del planeta** y **funciona como un edificio**: se construye desde la colonia del planeta, sin nave colonia, y usa su distrito orbital. Coste y tiempo, en el borrador de números. |
| P15 | Alianzas fuera de partida | Serán **grupos de la web**, que sirven **solo para unirse a partidas** (partidas de alianza, reserva de cupos); la diplomacia dentro de la partida es otra, propia del juego (fase 11). Comprobado el 22-12-2026: la web aún no tiene grupos ni clanes (solo `social_friendship` y `social_message`), así que primero hay que crearlos en el proyecto de la web. El juego los leerá **solo con SQL directo de lectura**, como el avatar y el tema, lo que exige ampliar la regla de la base de datos compartida en CLAUDE.md cuando se haga la fase 11. |

### 2.3 Lugares, planetas y recursos (22-12-2026)

Jerarquía: **Galaxia → Sector → Sistema → Planeta → Luna**. Sobre cada planeta colonizado: **Colonia → Distritos →
Edificios**. Cada nivel decide los porcentajes del siguiente.

| Tema | Decisión |
|---|---|
| Galaxia | **Plantilla de galaxia**, un catálogo editable: forma, número de sectores, mezcla de tipos de sector, densidad de rutas y sitio de los sectores especiales (iniciales de jugador, núcleo imperial en el centro, 3 zonas de facción). La **semilla** se sortea al crear la partida y se guarda por dentro, para que el mapa sea reproducible en los tests y al investigar errores, pero **nunca se muestra ni se elige**. |
| Sector | Su **tipo** fija los % de cada tipo de estrella, **cuántos sistemas** tiene y la **riqueza por familia de recursos**, con una **variación al azar** en cada sector concreto. En todos los sectores hay de todo; cambia cuánto. Efectos especiales (nebulosas que reducen la visión, peligros), más adelante. |
| Sistema | Su **tipo de estrella** fija los % de cada tipo de planeta, **cuántos planetas** tiene y un **factor de energía solar** (las plantas eléctricas rinden según la estrella). **Cada sistema tiene todos los recursos extraíbles**, repartidos entre sus planetas y lunas: el generador lo garantiza. Una **base estelar de sistema**, mayor y cerca de la estrella, controla todo el sistema: da **poder político** y el control del sistema, que se va sumando para dominar el sector (P10b). |
| Planeta | Los 9 tipos de P6 y **5 tamaños**: diminuto, pequeño, mediano, grande y enorme. El tipo da la probabilidad de cada tamaño. El tamaño fija cuántos distritos naturales genera (borrador: 3, 5, 8, 11 y 14). El tipo fija la habitabilidad, los % de cada tipo de distrito y qué recursos pueden salir en sus fuentes. Un planeta **no tiene de todo**: solo algunas fuentes. |
| Luna | **Satélite de un planeta** (su tipo es "luna"). Por ahora, un planeta tiene un **10 % de probabilidad de tener una luna** y nunca más de una (los cinturones, ninguna); se ajusta por tipo de planeta en la herramienta. Es una **subcolonia propia**: tiene sus distritos, sus edificios y su población, y comparte almacén y recursos con la colonia de su planeta. Siempre tiene el mismo dueño que el planeta. En la pantalla aparece como una **sección extra de su planeta**, y se funda **como un edificio**: se construye desde la colonia del planeta (P10c). |
| Planeta natal | **Plantilla fija**, igual para todos: continental grande, con una fuente de cada recurso extraíble de riqueza normal y sin rasgos negativos. Es el único planeta que lo tiene todo. |
| Fuentes | Cada distrito **Yacimiento** o **Fértil** lleva una **fuente**: un recurso con su **nivel de riqueza**. El recurso sale de los pesos del tipo de planeta y la riqueza, del sector (con su variación). El jugador ve **niveles**: Escaso, Pobre, Normal, Rico y Muy rico, con estrellas. Por dentro, cada nivel es un **% de rendimiento** editable en la herramienta; nunca es 0. |
| Familias | Campo nuevo **familia** en la ficha de cada recurso, editable. Para empezar, cinco: **menas metálicas** (hematita, bauxita, calcopirita), **minerales** (cuarzo, azufre, grafito), **gases** (hidrógeno, nitrógeno, helio, oxígeno), **agua** y **agrícolas** (vegetal, animal, productos agrícolas). La riqueza de los sectores va por familia. |
| Colonia | **Un dueño por planeta**, con sus lunas. En un mismo sistema puede haber varios jugadores. La nave colonia crea el **distrito orbital** del planeta, que es su base: admite población y algunos edificios. En los gigantes gaseosos y los cinturones, que no tienen habitabilidad, la población vive sobre todo en el distrito orbital, y el planeta suma un poco más con **edificios de hábitat**. |
| Distritos y edificios | Cada distrito tiene **ranuras** (borrador: 3) y cada edificio **sube de nivel**. Los tipos del distrito deciden qué se construye: minas, canteras, gasíferas y pozos en Yacimiento; granjas en Fértil; viviendas en Habitable; industria y plantas eléctricas en Yermo o Habitable; hábitats en cualquiera. Un **edificio de extracción saca solo la fuente de su distrito**; las fábricas y refinerías reparten su producción entre sus recetas. |
| Primeros números | **Borrador de Claude**, que el usuario edita en la herramienta: tipos de estrella, tipos de sector, tipos y tamaños de planeta, tipos de distrito y sus exclusiones (Yermo excluye Habitable y Fértil), 12–15 rasgos con sus efectos, niveles de riqueza y la plantilla "Galaxia pequeña (2–6 jugadores)". Resuelve P6b y P6c. |

## 3. Punto de partida (lo que ya existe)

- `Game` con reloj en segundos de juego y `speedFactor`; `GameType` → `Game` copia reglas (`ObjectiveSettings`): el
  mismo camino servirá para las reglas del modo colonias.
- `GameTickScheduler` (cada 15 s reales) → `GameTickService` → `GameTickProcessor.process`, con el hueco ya marcado:
  *"otros eventos vencidos… comprobación de condiciones de victoria"*.
- `map/Galaxy`: una por partida, con semilla, ancho y alto; su javadoc ya dice que el estado cambiante (colonias,
  control) va en otras entidades. Aún no se genera.
- `VictoryType.SECTOR_POINTS` existe (lo usa el tipo `TEST` de `DevTestGameSeeder`).
- `GameService`: marcas "Fase 2" en `create` (llamar al generador del mapa) y en `join` (recibir el sector elegido y
  asignar el planeta inicial).
- `PlaceNames`: nombres de sistemas y sectores (40 de cada; habrá que ampliarlos para mapas grandes).
- Catálogo de batalla: `ShipClass`, `Weapon`, `Equipment`, `ShipValue`, `ShipComponents`; plantillas de flota en
  `battle/fleet`.
- `CombatEngine.resolve` es puro (sin repositorios): referencia para calibrar el combate automático.
- Herramientas: `ArchitectureTest` (dependencias entre paquetes), `MechanicsCatalog` + `*Doc` (pestaña Mecánicas),
  seeders con `ensure*` y huella `SeederGoldenTest`, `GameDeletionService`, `BattleSchemaCleanup`.
- `docs/catalogo_economia_espacial_reparado.ods` (del usuario): el diseño original del árbol de recursos. Ya está en
  la base de datos (paso 4.1) y se edita en la herramienta, que es la referencia; la hoja solo queda como diseño.
- Tablas de la web (22-12-2026): `authority`, `login_token`, `persistent_logins`, `security_audit_log`,
  `social_friendship`, `social_message`, `user_authority`, `user_data`, `user_profile`, `user_security`,
  `web_dashboard`. No hay grupos.

## 4. Reglas para cada paso

1. **Módulos y opciones.** Toda regla que pueda variar entre modos va en la cadena tipo → partida (`ColonyRules`, como
   `ObjectiveSettings`), nunca como constante global. Las piezas intercambiables (condición de victoria, protección,
   resolución de combates…) son interfaces con varias implementaciones elegidas por esas reglas.
2. **Siempre modular** (CLAUDE.md): cada pieza de una mecánica en su función o clase, y una que las junte.
   Fórmulas puras, sin base de datos, con tests unitarios puros.
3. **Determinismo**: el generador del mapa usa la semilla de `Galaxy`; cada pulso estratégico usa un único
   `Random(seed * K + pulso)` compartido por sus etapas. Iterar siempre en orden (por id).
4. **Tiempo en segundos de juego** por dentro; el jugador ve el calendario imperial (ciclos y jornadas).
5. **Base de datos compartida** (CLAUDE.md): solo tablas `fe_*`; enums nuevos como `VARCHAR`; columnas quitadas a
   `BattleSchemaCleanup`; catálogos con `ensure*` y huella; **cada tabla que cuelgue de una partida, a
   `GameDeletionService`**. Los grupos de la web (fase 11) se leerán solo con SQL directo, nunca con entidades.
6. **Dependencias**: la capa estratégica puede leer el catálogo de naves de `battle/`; `battle/` nunca depende de la
   estratégica. Niveles nuevos en `ArchitectureTest`.
7. **Cada mecánica nueva lleva su `*Doc`** y una línea en `MechanicsCatalog`.
8. **UI** como la de batalla: CSS y JS en `static/`, la página sondea el estado y sustituye trozos, sin recargar.
   Todo lo que ve el jugador del mapa pasa por la visión (P7); la herramienta del personal lo ve todo.
9. Antes de cada fase, resolver las preguntas abiertas que la bloquean (sección 8).
10. Commits `<versión> - <descripción>`, solo cuando se pidan.
11. **Nombres sin choques**: "sector" es siempre el del mapa (el "sector" de los eventos de mercado es una **rama
    económica**); el control de sistemas y sectores es **poder político** (la *influencia diplomática* es un recurso de
    progreso).

## 5. Arquitectura objetivo

### 5.1 Paquetes (propuesta)

```
com.microgames.fallenempire
├── map/          galaxia estática: generador, sectores, sistemas, planetas, distritos naturales, rutas
├── strategic/    motor estratégico: cola de eventos, pulso y sus etapas, azar del pulso, calendario imperial
├── vision/       qué ve cada jugador del mapa (planetas, naves, bases)
├── colony/       colonias y subcolonias, distrito orbital, bases estelares de sistema, edificios en distritos, población
├── economy/      mercancías, recetas, edificios de producción, almacenes, energía, precios (fórmulas puras)
├── fleet/        flotas en el mapa, astilleros, movimiento, posturas   (no confundir con battle/fleet)
├── logistics/    órdenes logísticas y cargueros
├── warfare/      encuentros, combate automático, asedio, defensas, protección
├── factions/     núcleo del Imperio Caído, las 3 facciones, mercados NPC, reputación, piratas (IA)
├── diplomacy/    alianzas, tratados, lectura de los grupos de la web
├── trade/        comercio entre jugadores (ofertas, contratos, depósitos)
├── research/     árboles de tecnologías y de políticas
└── victory/      condiciones de victoria como módulos
```

Cada paquete con su núcleo puro (reglas, fórmulas) separado de servicios y repositorios, como las mecánicas de batalla.

Reglas de dependencia (`ArchitectureTest`, paso 0.3): niveles `COLONY_LEVEL` (economy 0 · map 1 · colony y research 2 ·
fleet y diplomacy 3 · vision, logistics y trade 4 · warfare 5 · factions 6 · victory 7 · strategic 8): cada paquete solo
importa los de su nivel o de uno más bajo. Los núcleos puros son los subpaquetes `rules` y `generation` (sin Spring ni
base de datos). La vista (subpaquetes `view`) solo la usan los controladores y la herramienta. La batalla táctica no
importa nada del modo colonias, y el modo colonias solo usa de ella `battle.entities` y `battle.core`. Las reglas de
partida (`ColonyRules`, `ProtectionMode`) viven en `game.rules`.

### 5.2 Motor estratégico

Dos mecanismos, ambos dentro de `GameTickProcessor` (una transacción por partida):

- **Cola de eventos** (`fe_game_event`): cosas que pasan en un instante concreto (fin de una construcción, llegada de
  una flota, siguiente ronda de un combate, fin de un asedio). Se procesan en orden (instante, id).
- **Pulso estratégico** cada `ColonyRules.pulseSeconds` de juego (una fracción de jornada; el valor se fija en 3.2): lo
  continuo, en etapas fijas como el turno de batalla (`TurnStep`): producción → consumo y población → logística →
  mercados → facciones y piratas → visión → control y puntos → victoria. Si el servidor estuvo parado, se recuperan los
  pulsos pendientes con un tope por tic.

### 5.3 Módulos intercambiables (interfaces)

| Interfaz | Primera implementación | Después |
|---|---|---|
| `VictoryCondition` | Puntos de sector | Conquista, economía/prestigio |
| `BattleResolver` | Combate automático por rondas | Batalla táctica (tipo de partida especial) |
| `ProtectionPolicy` | Protección imperial: las colonias no se pierden (bloqueo sí) | Protección tras un ataque (lucha de facciones), novatos, periodos de paz |
| `SiegeObjective` | Bloquear | Saquear, conquistar |
| `FactionBehavior` | Facción comerciante (no ataca ni se expande) | Piratas (IA), facción expansionista |

## 6. Modelo de juego (borrador por sistema)

### 6.1 Galaxia, sectores y sistemas
Decisiones en 2.3. El mapa se genera **en cascada**, y cada nivel tiene su catálogo editable en la herramienta:

1. **Plantilla de galaxia**: forma, número de sectores (la pequeña, 10–12 para 2–6 jugadores), sectores especiales y
   su sitio, mezcla de tipos de sector y rutas: muchas dentro del sector y pocas entre sectores, cuellos de botella que
   se pueden bloquear.
2. **Tipo de sector**: cuántos sistemas tiene, los % de cada tipo de estrella y la riqueza base por familia de
   recursos. Cada sector concreto varía esa riqueza un poco al azar.
3. **Tipo de estrella**: cuántos planetas tiene el sistema, los % de cada tipo de planeta y el factor de energía solar.
4. **Tipo de planeta**: los % de cada tamaño, la habitabilidad, cuántas lunas, los % de cada tipo de distrito, los pesos
   de cada recurso en sus fuentes y los % de cada rasgo.
5. **Garantías**: cada sistema tiene todos los recursos extraíbles (si falta uno, se añade una fuente en el planeta o la
   luna más afín); los sectores iniciales son equivalentes y tienen el planeta natal de plantilla; el grafo de rutas es
   conexo.

Borrador de catálogos (los números, en la herramienta):
- **Tipos de estrella**: enana roja, naranja, amarilla, blanca, gigante azul, gigante roja, enana blanca y púlsar.
- **Tipos de sector**: brazo espiral, núcleo denso, nebulosa, marca minera y periferia. Especiales, que coloca la
  plantilla: inicial de jugador, núcleo imperial (centro, comercio) y zona de facción (×3).

Entidades: `Galaxy` (ya existe: plantilla + semilla oculta), `Sector`, `StarSystem`, `SystemBase` (base estelar del
sistema), `Planet` (las lunas apuntan a su planeta), `PlanetDistrict`, `PlanetTrait`, `Hyperlane`. Catálogos:
`GalaxyTemplate`, `SectorType` (con su riqueza por familia), `StarType`, `PlanetType`, `PlanetSize`, `DistrictKind`,
`TraitType`, `RichnessLevel` y `ResourceFamily` (familia de cada recurso).

### 6.2 Planetas, distritos naturales y colonias
El tipo de planeta (continental, oceánico, desértico, helado, volcánico, rocoso, gaseoso, cinturón, luna) y su tamaño
fijan cuántos distritos naturales genera y de qué tipos (Habitable, Fértil, Yacimiento, Yermo; Yermo excluye Habitable y
Fértil). Cada distrito Yacimiento o Fértil lleva una **fuente**: un recurso y su nivel de riqueza. Los rasgos modifican
el planeta, sus distritos o sus fuentes. Las lunas cuelgan de su planeta y son subcolonias propias del mismo dueño.

Una **colonia** es un planeta con dueño. Empieza cuando la nave colonia crea su **distrito orbital**, la base del
planeta, que admite población y algunos edificios. Cada distrito tiene **ranuras** y cada edificio sube de nivel. Los
tipos del distrito deciden qué se construye (lista en 2.3), más edificios especiales como el diplomático. Los edificios
de extracción sacan la fuente de su distrito. La población crece en los distritos habitables, en el distrito orbital y
en los hábitats, aporta mano de obra y consume. Entidades: `Colony` (también las subcolonias de las lunas),
`OrbitalDistrict`, `DistrictBuilding` (edificio en una ranura, con nivel) y `DistrictConstruction` (cola); catálogo
`ConstructionType`.

### 6.3 Mercancías y producción
Catálogo en la base de datos (`economy/catalog`, paso 4.1), editable en la herramienta (Economía → Recursos y recetas);
el diseño original es `docs/catalogo_economia_espacial_reparado.ods`. Niveles: T0 infraestructura (agua, energía), T1
materias primas (menas, minerales, gases, agricultura y ganadería), T2 materiales refinados, T3 componentes
industriales, T4 productos manufacturados; aparte, tres recursos de progreso que no se comercian (puntos de
investigación, control político, influencia diplomática). Recetas de 2–5 ingredientes, sin ciclos. Cada recurso
extraíble tendrá su **familia** (2.3).

- **Edificios de producción** (17, con la Fábrica civil): las fábricas y refinerías producen todas sus recetas según los
  grupos de trabajadores que haya en cada receta (automáticos o puestos por el jugador); los de extracción sacan la fuente
  de su distrito.
- **Energía**: balance de la colonia; las plantas eléctricas la generan y los edificios la consumen. Ni se comercia ni
  se transporta. Todo lo demás (agua incluida) se guarda en el almacén de la colonia y se mueve con cargueros.
- **Precios**: un precio global de referencia por recurso, que mueven los eventos de mercado (guerra, plaga, crisis
  energética…), y en cada mercado un factor local por su oferta y demanda, su facción y su zona. Los NPC aportan oferta y
  demanda para que no haya mercados vacíos.
- **Profundidad**: la herramienta calcula la profundidad real de cada recurso (sensores 7, armas de naves y emisores
  de escudo 8, misiles 9); el nivel T es una etiqueta.

Catálogos hechos: `Resource`, `Recipe` + `RecipeInput`, `ProductionBuilding`, `MarketGroup`. Estado previsto:
`Stockpile`, `ProductionAllocation`.

### 6.4 Flotas y movimiento
Se construyen en astilleros las clases del catálogo, con coste en mercancías y tiempo. Una flota (`MapFleet`) está en
un sistema o en trayecto; se mueve por la ruta más corta a la velocidad de su nave más lenta; la llegada es un evento.
Cada flota tiene una **postura** que usa el combate automático. Paga mantenimiento por pulso; sin suministro en el MVP.

### 6.5 Logística y cargueros
Clases de carga nuevas en el catálogo. Una **orden logística** = mercancía + reglas (cantidad por día, mínimo que dejar
en origen, destino, prioridad) + cargueros asignados. En cada pulso los cargueros planifican viajes para cumplirla. El
jugador ve el grado de cumplimiento y por qué falla (faltan naves, falta mercancía, ruta bloqueada, piratas). Los
cargueros viajan de verdad: se pueden interceptar y escoltar.

### 6.6 Combate automático, asedio y defensas
Flotas hostiles en un mismo sistema → encuentro → `BattleResolver`: combate por rondas repartidas en el tiempo (cada
ronda es un evento), hasta que un bando se retira o cae; mientras, las flotas trabadas solo pueden retirarse, y se
pueden mandar refuerzos o cambiar la postura. Cada bando actúa según su postura (retirarse en inferioridad total, luchar
a muerte, combatir con prudencia…). Las defensas planetarias y orbitales combaten solas. Atacar una colonia exige
declarar una **intención** (bloquear, saquear, conquistar), cada una con sus objetivos y su duración.

### 6.7 Protección imperial
Primer modo: una colonia protegida no se puede saquear ni conquistar, pero sí bloquear. Además: protección de novatos y
periodos de paz. Otros modos: protección que se genera tras un ataque (lucha de facciones). Todo detrás de
`ProtectionPolicy` y elegido por las reglas de la partida.

### 6.8 Control de sectores y victoria
Cada sistema suma el poder político de las colonias (población, distritos) y de las flotas presentes de cada
jugador; el sector es de quien tenga mayoría clara del poder político del sector. Cada pulso, los sectores controlados dan puntos; gana
quien llegue a la meta o vaya primero al terminar. Fin de partida, clasificación e historial (`PlayerStatsService`).

### 6.9 El Imperio Caído y las facciones
El **núcleo del Imperio Caído** es una zona neutral en el centro del mapa con el mercado principal de la galaxia. Las
tres facciones (**Legitimistas**, **Constitucionalistas**, **Autonomistas Económicos**) tienen sus zonas, generadas con
el mapa, con estaciones de mercado de precios dinámicos (oferta y demanda, reposición en el pulso). La reputación por
jugador y facción sube al comerciar y con encargos, y da precios mejores, beneficios, tecnologías y puntos de distintos
tipos. Qué compra, vende y da cada una: P9c.

### 6.10 Piratas
Facción con IA: aparecen y crecen en zonas sin control ni patrullas, asaltan cargueros y colonias débiles. Los imperios
de jugadores que no vuelven pasan a ser piratas. Su comportamiento es un `FactionBehavior`, pensado para que luego sirva
de base a las facciones expansionistas.

### 6.11 Diplomacia y alianzas
Tratados entre jugadores, con propuesta y aceptación: guerra, paz, alianza, derecho de paso, comercio (con depósitos),
intercambio de visión, no agresión con plazo, protectorado/vasallaje y defensa mutua. Alianzas dentro de la partida de
cuatro tipos (Coalición, Federación, Hegemonía, Pacto de comercio), que fijan quién firma los tratados con terceros.
Fuera de las partidas, las alianzas son grupos de la web, que sirven para crear partidas de alianza y reservar cupos.

### 6.12 Comercio entre jugadores
Ofertas y contratos (venta, intercambio, entrega). Con tratado de comercio, depósitos de mercancías en el distrito o
edificio diplomático del otro jugador. La entrega física la hacen los cargueros (órdenes logísticas).

### 6.13 Tecnología y políticas
Árbol de tecnologías (desbloquea construcciones, clases de nave, mejoras), tecnologías por otras vías (facciones,
comercio, núcleo imperial) y árbol de políticas con la misma estructura. Los desbloqueos son modificadores con nombre,
como en batalla.

### 6.14 Visión
Todos conocen las estrellas, los sectores y las rutas. Los planetas, sus distritos, las bases, las flotas y los cargueros
de un sistema solo se ven con visión: la dan las colonias, las bases estelares y las flotas propias (y, más adelante,
sensores y el tratado de intercambio de visión). Lo que se dejó de ver puede quedar con la última información conocida
(fase 15).

## 7. Plan por fases

Tamaños: S (una sesión), M (2–3), L (varias). Hitos: **A** mapa jugable · **B** imperio que crece · **C** flotas y
guerra · **D** primera partida completa (MVP, para jugar con 2–6 jugadores).

### Fase 0 — Cimientos
- [x] 0.1 Tipo de partida `COLONIES` ("Colonias") en el seeder de tipos, con `SECTOR_POINTS`; solo visible para el
  personal hasta el hito D. (S)
- [x] 0.2 `ColonyRules` en la cadena tipo → partida: tamaño de mapa, duración, intervalo del pulso, protección y
  condición de victoria con sus parámetros. Opciones al crear la partida, solo las que el tipo permita. (M)
- [x] 0.3 Paquetes de la sección 5.1 y sus reglas en `ArchitectureTest`. (S)
- [x] 0.4 Interfaces de la sección 5.3 con su registro, y sección "Colonias" en la pestaña Mecánicas. (S)

### Fase 1 — Galaxia · hito A
- [x] 1.1 Catálogo de lugares (2.3 y 6.1), con el borrador de Claude en un seeder: plantillas de galaxia, tipos de
  sector (con riqueza por familia), tipos de estrella, tipos y tamaños de planeta, tipos de distrito y sus exclusiones,
  rasgos (12–15) y niveles de riqueza; familias de recursos y el campo familia en cada recurso (paso `ensure*` para el
  catálogo ya cargado). Tests puros: los % de cada tabla suman 100 y ningún recurso extraíble se queda sin sitio donde
  salir. (M)
- [x] 1.2 Herramienta, pestaña **Lugares**: crear, editar y borrar todo lo de 1.1, validado, y la cascada a la vista
  (galaxia → sector → estrella → planeta → distritos y fuentes) con las probabilidades que resultan (p. ej. "% de
  planetas continentales en un brazo espiral", "riqueza media de gases por tipo de sector"). (M)
- [x] 1.3 Entidades `Sector`, `StarSystem`, `SystemBase`, `Planet` (las lunas apuntan a su planeta), `PlanetDistrict`
  (con su fuente), `PlanetTrait` y `Hyperlane`; `Galaxy` con plantilla y semilla oculta; todas a
  `GameDeletionService`. (M)
- [x] 1.4 `GalaxyGenerator` puro y determinista, en cascada: sectores y su sitio, sistemas, rutas (grafo conexo, cuellos
  de botella entre sectores), estrellas, planetas y lunas, distritos con sus fuentes, rasgos; garantías de 6.1 (cada
  sistema con todos los recursos, sectores iniciales equivalentes con el planeta natal de plantilla). Tests: la misma
  semilla da el mismo mapa (huella), el grafo es conexo, cada sistema tiene todo y los inicios son equivalentes. (L)
- [x] 1.5 Generar el mapa al crear la partida, con semilla al azar que no se muestra (marca "Fase 2" de
  `GameService.create`); ampliar `PlaceNames`. (S)
- [x] 1.6 Herramienta: vista previa de mapas de muestra (al azar, por plantilla), con métricas de equidad y de reparto
  de recursos. (M)
- [x] 1.7 Pantalla del mapa: galaxia → sector → sistema → planeta y sus lunas (SVG; `galaxy.html`, `static/css`,
  `static/js`). El jugador solo ve estrellas, sectores y rutas hasta que haya visión (2.4). (L)

### Fase 2 — Jugadores en el mapa · hito A
- [x] 2.1 `Empire`: estado del jugador en la partida (créditos, puntos; luego reputación y tecnología). (S)
- [x] 2.2 Elegir sector al unirse (marca de `GameService.join`): pantalla de elección, planeta natal, colonia inicial
  y flota inicial (plantilla del tipo de partida). (M) La flota inicial queda para 5.3 (aún no hay flotas en el mapa).
- [x] 2.3 Arranque LOBBY → RUNNING por fecha o cupo; los sectores no elegidos quedan neutrales. (S)
- [x] 2.4 Visión básica: cada jugador ve los planetas, bases y naves de los sistemas donde tiene colonia, base o flota.
  Núcleo puro en `vision/`. (M)

### Fase 3 — Motor estratégico · hito B
- [x] 3.1 Cola `fe_game_event` y despachador por tipo, dentro de `GameTickProcessor`. (M)
- [x] 3.2 Pulso estratégico con etapas fijas y recuperación de pulsos atrasados con tope; fijar el intervalo por
  defecto. (L)
- [x] 3.3 Azar determinista por pulso compartido por sus etapas. (S)
- [x] 3.4 Registro de sucesos del imperio: informes y avisos al jugador. (M)
- [x] 3.5 Calendario imperial puro (segundos de juego → ciclo y jornada; duraciones "en 1 ciclo y 3 jornadas") y su
  uso en la UI. (S)

### Fase 4 — Colonias y economía · hito B
- [x] 4.1 Pasar el catálogo a la base de datos con las correcciones de P5b: tablas `fe_resource`, `fe_recipe`,
  `fe_recipe_input`, `fe_production_building` y `fe_market_group` (paquete `economy/catalog`), cadena pura
  `ResourceGraph` y seeder `ResourceCatalogSeeder` → `ResourceCatalogBaseline`, que **solo carga si no hay recursos**
  (después manda la herramienta; un cambio futuro a datos ya cargados iría en un paso `ensure*`). Tests puros
  (`ResourceGraphTest`, `ResourceCatalogBaselineTest`): sin ciclos, todo con origen, toda receta con edificio, las
  correcciones y la profundidad. Sin huella dorada todavía. (M)
- [x] 4.2 Almacenes por colonia (compartidos con sus subcolonias) y balance de energía (factor solar de la estrella).
  (M)
- [x] 4.3 Edificios en las ranuras de los distritos y del distrito orbital, según los tipos del distrito (lista en
  2.3; más viviendas, hábitats y edificios especiales), con niveles; construir con coste, cola y evento de fin; la
  extracción saca la fuente de su distrito. (M)
- [x] 4.4 Población: crecimiento en distritos habitables, distrito orbital y hábitats; necesidades y mano de obra. (L)
- [x] 4.5 Producción en el pulso: reparto de cada edificio entre sus recetas (barra o población asignada), consumo de
  ingredientes y de energía; fórmulas puras con tests. (L) Los fertilizantes (P5d) se añadirán como un modificador más.
- [x] 4.6a Herramienta, pestaña Economía → **Recursos y recetas** (`/admin/resources`: `AdminResourceController`,
  `AdminResourceService`, `ResourceForms`, `ResourceCatalogViews`, `fragments/admin_resources.html`): listado por nivel
  con búsqueda y avisos; ficha de cada recurso con su cadena (**ingredientes → recurso → recetas donde se usa**, y la
  cadena completa hacia arriba hasta las materias primas y hacia abajo); crear, editar y borrar recursos con todos sus
  datos y su receta (edificio, hasta 8 ingredientes con cantidad por lote, notas), validado (nombre único, mercancía con
  grupo de mercado, sin ciclos, sin ingredientes de progreso) y sin borrar nada que se use; edificios de producción y
  grupos de mercado (crear, editar, borrar si no se usan). Test: `AdminResourceServiceTest`. (M)
- [x] 4.6b Herramienta: equilibrio de cantidades por lote, tiempos y precios de referencia. (M)
- [x] 4.7 Pantalla de colonia y resumen del imperio. (L) Población y producción se añadirán a la pantalla con 4.4 y 4.5.

### Fase 5 — Flotas y movimiento · hito C
- [x] 5.1 Coste estratégico (mercancías + tiempo) en las clases de nave, editable en la herramienta (Flotas → Coste de naves). (M)
- [x] 5.2 Astilleros y cola de construcción de naves. (M)
- [x] 5.3 `MapFleet`: naves por clase, ubicación o trayecto, postura; dividir y unir. (M)
- [x] 5.4 Movimiento por rutas (camino más corto, nave más lenta, llegada como evento), trayectos en el mapa. (L)
- [x] 5.5 Mantenimiento de flotas por pulso. (S)

### Fase 6 — Logística y cargueros · hito C
- [x] 6.1 Clases de carga nuevas en el catálogo (capacidad, varios tamaños). (S)
- [x] 6.2 Órdenes logísticas con reglas y cargueros asignados; planificación de viajes en el pulso. (L)
- [x] 6.3 Cumplimiento visible (porcentaje y motivos) y postura de los cargueros ante amenazas. (M) Los motivos "ruta bloqueada" y "piratas" llegan con 7.5 y 10.

### Fase 7 — Combate automático y defensa · hito C
- [x] 7.1 Encuentros: flotas hostiles en el mismo sistema (hasta la fase 11 todos los jugadores son hostiles entre sí,
  salvo protección). (M)
- [x] 7.2 Combate automático por rondas repartidas en el tiempo, detrás de `BattleResolver`, con informe y calibración
  en la herramienta contra el combate táctico. Consultar las fórmulas antes de escribirlas. (L)
- [x] 7.3 Posturas de flota con sus reglas (catálogo); retirada de flotas trabadas; refuerzos que se unen al combate.
  (M)
- [x] 7.4 Defensas planetarias y orbitales: catálogo, construcción y combate propio. (M)
- [x] 7.5 Intención del atacante y asedio por objetivos: bloquear (corta la salida de mercancías y la logística);
  saquear y conquistar quedan detrás de la protección. (L)
- [x] 7.6 `ProtectionPolicy` del primer modo (bloqueo sí, saqueo y conquista no), protección de novatos y periodos de
  paz. (M)

### Fase 8 — El Imperio Caído, las facciones y el mercado NPC · hito D
- [x] 8.1 Catálogo de facciones: el Imperio Caído (núcleo) y las tres facciones (Legitimistas, Constitucionalistas,
  Autonomistas Económicos), cada una en su zona del mapa, con su estación de mercado. (S)
- [x] 8.2 Estaciones de mercado a precio fijo: referencia ± 13 %; el Imperio comercia T1–T4 y las facciones T1–T2;
  compraventa con la bodega de una flota parada en la estación. (M)
- [x] 8.2c Rutas comerciales, primera versión: comprar y vender al Imperio Caído desde una colonia, con un viaje simulado
  (`TradeRouteRules`): 3 rutas por jugador, un recurso y hasta 1000 unidades por ruta, 1 jornada, sin cancelar. (M)
- [ ] 8.2b Mercado dinámico: factor local (oferta, demanda, facción, zona), reposición y demanda NPC en el pulso,
  eventos de mercado del catálogo. Cuando el usuario lo decida ("por ahora" el precio es fijo). (L)
- [ ] 8.3 Reputación por jugador y facción, con sus beneficios y puntos. En pausa por decisión del usuario (22-12-2026):
  por ahora no hay reputación. (M)
- [ ] 8.4 Encargos de facción (entregas, escoltas). En pausa con 8.3. (M)

### Fase 9 — Colonización, control y victoria · hito D (MVP)
- [x] 9.1 Colonización: la nave colonia crea el distrito orbital del planeta; subcolonias en las lunas; base estelar de
  sistema cerca de la estrella (P10b, P10c). (M)
- [x] 9.2 Poder político por sistema y control de sector. (M)
- [x] 9.3 Puntos de sector en el pulso: primera `VictoryCondition`. (M)
- [x] 9.4 Fin de partida, clasificación e historial; jugador inactivo a postura defensiva; abrir el tipo `COLONIES` a
  los jugadores. (M)
- [ ] 9.5 Partida de prueba completa con 2–6 jugadores y ajuste de equilibrio. (L)

### Después del MVP (en este orden, salvo cambio)
- [ ] 10 Piratas con IA (`FactionBehavior`): amenaza a cargueros y colonias débiles; los imperios inactivos que no
  vuelven pasan a piratas. (L)
- [x] 11 Diplomacia dentro de la partida (P14b): los 8 tratados entre jugadores (guerra declarada, paz, derecho de
  paso, comercio, intercambio de visión, no agresión con plazo, protectorado y defensa mutua) y las alianzas de
  jugadores (con líder y tratados libres o no). Propia del juego, no depende de la web. (L)
- [ ] 11c Bloques de alianzas: Coalición, Federación, Hegemonía y Pacto de comercio. (M) **Siguiente: lo pidió el
  usuario para la próxima sesión.** Modelo decidido: el bloque agrupa alianzas; Coalición = cada alianza firma con
  terceros; Federación = el bloque vota los tratados con terceros; Hegemonía = decide la alianza líder; Pacto de
  comercio = solo comercio y paso entre ellas. Los bloques militares no se combaten y se defienden; la victoria
  sigue siendo de cada alianza.
- [ ] 11b Grupos de la web, solo para unirse a partidas (partidas de alianza y reserva de cupos): crearlos en la web,
  leerlos con SQL directo, ampliar la regla de CLAUDE.md. Bloquea: P15b. (M)
- [ ] 12 Comercio entre jugadores: ofertas, contratos, depósitos en el distrito o edificio diplomático. (L)
- [ ] 13 Tecnología y políticas: los dos árboles y las tecnologías por otras vías. (L)
- [ ] 14 Más victorias y modos: conquista, economía/prestigio, lucha de facciones con su protección, suministro como
  opción. (L)
- [ ] 15 Inteligencia estratégica: sensores y alcance, última información conocida, intercambio de visión. (L)
- [ ] 16 Escala: tipos con más jugadores, rendimiento del pulso, pruebas de carga. (M)
- [ ] 17 Modo táctico: tipo de partida especial en el que los encuentros usan la batalla actual (puente `MapFleet` ↔
  `BattleStack` y vuelta de supervivientes y daños). (L)
- [ ] 18 Facciones NPC que controlan sectores y se expanden. (L)

## 8. Preguntas abiertas

| # | Pregunta | Antes de | Recomendación |
|---|---|---|---|
| P9d | Reputación con cada facción (cómo sube y baja) y qué da: beneficios, puntos, encargos. En pausa: no se aplica todavía. Las facciones tienen una tregua entre ellas, así que de momento no hay rivalidad. | 8.3, 8.4 (en pausa) | Por afinidad: Legitimistas → prestigio y protección imperial; Constitucionalistas → políticas y estabilidad; Autonomistas Económicos → precios, contratos y logística; el Imperio, tecnología. |
| P15b | Grupos de la web (solo para unirse a partidas): qué necesita la web (crear, unirse, roles) y cuánto dura una reserva de cupos. | 11b | Reserva de 24 h reales. |

Las correcciones del catálogo (P5b) están hechas: ver la sección 2.2. Quedan dos para el paso 8.2, al pasar los
eventos de mercado: su columna "Sector" se llama **Rama** (rama económica, no sector del mapa), y "T5" de la hoja
Notas es el nivel **Especial**. Los nitratos como fertilizante siguen en P5d.

## Cómo retomar

1. Leer este archivo: secciones 2 (decisiones), 4 (reglas) y el **Registro** de abajo.
2. Buscar el primer `[ ]` de la sección 7. Si lo bloquea una pregunta de la sección 8, hacerla antes de empezar.
3. `git status` y `./mvnw test` (deben estar en verde) antes de tocar nada.
4. Al terminar: tests, marcar `[x]`, añadir una línea al Registro, apuntar las decisiones nuevas en la sección 2.2
   (y quitar la pregunta de la 8) y proponer el commit.

**Próxima sesión:** empezar por 11c (bloques de alianzas), antes que el primer `[ ]` de la lista, y recoger los
resultados de la partida de prueba del usuario (9.5) si los trae.

Prompt sugerido para una sesión nueva: *"Continúa el modo colonias según docs/plan-colonias.md: siguiente paso
pendiente."*

## Registro

| Fecha | Paso | Estado | Commit | Notas |
|---|---|---|---|---|
| 2026-12-22 | Plan | Redactado | — | Decisiones de la sección 2.1 tomadas con el usuario. |
| 2026-12-22 | Preguntas | Resueltas P1–P4, P6–P15 | — | P5 en pausa (árbol de recursos); quedan P6b, P9c, P10b, P15b (sección 8). |
| 2026-12-22 | P5 | Resuelta | — | Árbol de recursos: catálogo del usuario (`docs/catalogo_economia_espacial_reparado.ods`) + decisiones de mercado, energía, producción y carbono. Abre P5b–P5f y P6c. "Influencia" de control pasa a llamarse "poder político". |
| 2026-12-22 | 4.1, 4.6a, P5b | Hechos | `89ef194` (0.0.5a) | Catálogo de economía en la base de datos con las correcciones de P5b (63 recursos, 45 recetas, 17 edificios, 18 grupos de mercado) y herramienta para consultarlo y editarlo (Economía → Recursos y recetas). 461 tests en verde. 4.6b (equilibrio) espera a P5c. |
| 2026-12-22 | Lugares | Decididos (sección 2.3) | — | Jerarquía galaxia → sector → sistema → planeta → luna y colonia → distritos → edificios; recursos garantizados por sistema, cantidad por sector, fuentes por distrito; luna como subcolonia; distrito orbital al colonizar y base estelar de sistema (cambia P10). Resuelve P6b y P6c (borrador de Claude, editable); abre P10c. Fase 1 rehecha (1.1–1.7). |
| 2026-12-22 | P10b, P10c | Resueltas | — | Base estelar: una por sistema, da poder político y control que suma para dominar el sector. Luna: sección extra del planeta, se funda como un edificio. |
| 2026-12-22 | 1.1, 1.2 | Hechos | — | Catálogo de lugares (`map/catalog`: 9 tablas `fe_*` y `fe_place_weight` para todos los %) con el borrador de 2.3 en `PlaceCatalogSeeder`; familias de recursos (`fe_resource_family`, FAM01–FAM05) con paso `ensure` y campo familia en la ficha del recurso. Pestaña Mapa → Lugares: resumen con avisos y cascada, una página por catálogo (fichas y tablas de %). Exclusiones: gana el tipo de código menor. 482 tests en verde. |
| 2026-12-22 | 1.3 | Hecho | — | Entidades del mapa de cada partida en `map` (`fe_sector`, `fe_star_system`, `fe_hyperlane`, `fe_planet` con lunas por `parent`, `fe_planet_district`, `fe_district_source`, `fe_planet_trait`) y `colony/SystemBase`; borrado en `GameDeletionService` vigilado por `GameDeletionCoverageTest`. 483 tests en verde. |
| 2026-12-22 | 1.4 | Hecho | — | `map/generation`: `GalaxyGenerator` puro y determinista que devuelve `GeneratedGalaxy` (sin base de datos); sector inicial generado una vez y copiado girado en cada inicio; garantía de recursos por sistema; rutas sin cruces (árbol mínimo + extras cortas, vecinos de sector por grafo de Gabriel). GAL01: ~52 sistemas con 2 jugadores, ~72 con 6, en < 100 ms. 492 tests en verde. |
| 2026-12-22 | Lunas | Ajustadas | — | Decisión del usuario: 10 % de probabilidad de una luna por planeta, como mucho una (campo nuevo "probabilidad de lunas" del tipo de planeta; paso `ensureMoonChance` para el borrador anterior). 495 tests en verde. |
| 2026-12-22 | 0.1, 1.5 | Hechos | — | Tipo `COLONIES` ("Colonias", 2–6 jugadores, x1, `SECTOR_POINTS`, solo personal) con campo nuevo `galaxyTemplateCode` en el tipo de partida (GAL01; vacío = sin mapa; en 0.2 pasará a ser opción al crear). `GalaxyService` genera el mapa al crear la partida para todas sus plazas, con semilla al azar, y `GalaxyStore` lo guarda; `validate` avisa si falta la plantilla o las plazas no caben. `PlaceNames` ampliado (160 sistemas, 70 sectores). 500 tests en verde. |
| 2026-12-22 | 1.6 | Hecho | — | Lugares → Vista previa de mapas: genera un mapa de muestra al azar por plantilla y plazas, con recuento, dibujo SVG (sectores por papel, rutas, estrellas, planetas natales; planetas al pasar el ratón) y tablas de equidad de los inicios (`MapMetrics`: territorio por saltos, fuentes, vecinos, saltos al natal, núcleo y facción), reparto de recursos, sectores, estrellas y planetas. La equidad de fuera de los inicios varía bastante: anotado en `docs/revisiones-pendientes.txt` (7). 505 tests en verde. |
| 2026-12-22 | 1.7 | Hecho | — | Pantalla del mapa `/games/{id}/map` (`MapController`, `map/view/GalaxyViewService`, `galaxy.html`, `galaxy.css`, `galaxy.js`): galaxia en SVG con zoom (rueda), arrastre, entrar en un sector y elegir un sistema (también con teclado); el detalle del sistema llega por JSON (planetas, lunas, rasgos, distritos y fuentes con estrellas). Sin visión solo se ven estrella, sector y rutas; el personal lo ve todo. `MapSight` decide qué sistemas ve cada jugador (vacío hasta 2.4). Botón Mapa en la partida. 509 tests en verde. Hito A pendiente de la fase 2. |
| 2026-12-22 | 0.2 | Hecho | — | `strategic/ColonyRules` (embebido en `GameType` y `Game`, se copia al crear): plantilla de galaxia (sustituye al campo suelto de 0.1, misma columna), duración en ciclos (14; elegible de 3 a 42 al crear), pulso (600 s de juego, provisional hasta 3.2), protección (`ProtectionMode.IMPERIAL`) y meta de puntos (0 = gana quien más tenga al acabar). El formulario de nueva partida enseña las reglas del tipo y la duración solo en los tipos de colonias. 516 tests en verde. |
| 2026-12-22 | 0.3 | Hecho | — | Paquetes de 5.1 con su `package-info`; `ColonyRules` y `ProtectionMode` pasan a `game.rules`. `ArchitectureTest`: niveles `COLONY_LEVEL`, núcleos puros (`rules`, `generation`), vista solo para controladores y herramienta, y batalla táctica separada del modo colonias (reglas en 5.1). 521 tests en verde. |
| 2026-12-22 | 0.4 | Hecho | — | `game.rules.ColonyModule` (código, nombre, descripción y paso pendiente) y `ModuleRegistry` (lista fija, sin Spring). Familias en sus núcleos puros: `VictoryCondition` + `SectorPointsVictory` (meta o más puntos al acabar; empate compartido; se conecta en 9.3), `ProtectionPolicy` (imperial y sin protección; decide por los `SiegeEffects` del objetivo, así uno nuevo queda cubierto), `SiegeObjective` (bloquear, saquear, conquistar), `BattleResolver` (automático 7.2, táctico 17) y `FactionBehavior` (comerciante 8.1, piratas 10, expansionista 18); las que aún no funcionan dicen su paso. Pestaña Mecánicas: sección «Modo colonias» con una ficha por familia (`MechanicsCatalog.COLONY_DOCS`). 535 tests en verde. |
| 2026-12-22 | 2.1–2.3 | Hecho | — | `colony/Empire` (`fe_empire`: jugador, sector y planeta natal, créditos, puntos) y `colony/Colony` (`fe_colony`: un dueño por cuerpo; las subcolonias apuntan a la colonia del planeta), ambas en `GameDeletionService`. Créditos iniciales en `ColonyRules` (1000, provisional hasta P5c). Al unirse a una partida de colonias se va al mapa a elegir sector inicial (`EmpireService.chooseSector`, con la partida bloqueada y restricción única por sector); el planeta natal pasa a ser la primera colonia. Arranque por cupo cuando todas las plazas tienen imperio; al empezar por fecha, `EmpireFounding.assignRemaining` da sector libre a quien no eligió (reglas puras en `colony/rules/StartSectors`). Los sectores iniciales sin dueño quedan neutrales. La flota inicial queda para 5.3. 544 tests en verde. |
| 2026-12-22 | 2.4 | Hecho | — | `map/MapSight` pasa a interfaz (la pantalla del mapa no conoce colonias); la implementa `vision/VisionService`: sistemas con colonia propia (también de luna) o base estelar propia, unión pura en `vision/rules/SystemSight`. El personal lo ve todo (lo decide la vista). Las flotas se suman en 5.3; sensores y última información conocida, en el paso 15. |
| 2026-12-22 | 3.1–3.5 | Hecho | — | Piezas comunes en `game/engine` (por debajo de todos los paquetes): `GameEvent` (`fe_game_event`) con `GameEventHandler` por tipo y `GameEventQueue`; `PulseStage` (orden fijo de 5.2), `PulseStep` y `PulseContext`; registro `EmpireLog` (`fe_empire_log`, informes, avisos y alertas; al leerlo quedan vistos). Motor en `strategic`: `EventDispatcher` (orden instante e id, se borran al ejecutarse, tope 2000 por tic), `PulseRunner` (`fe_strategic_clock`; piezas por etapa y código; azar `PulseRandom` = semilla de la galaxia × 1000003 + pulso) y `StrategicEngine`, que los intercala por instante dentro de `GameTickProcessor`; recuperación con tope de 12 pulsos por tic. Pulso fijado en 600 s de juego (6 por jornada). `game.rules.ImperialCalendar` (jornada 3600 s, ciclo 24 jornadas, duraciones redondeando a la jornada) en la partida, el mapa y el registro; pantalla `/games/{id}/log` y enlace con los sucesos sin ver desde el mapa. Ficha «Tiempo y motor estratégico» en Mecánicas. Aún no hay etapas del pulso (llegan con la producción, 4.5). 559 tests en verde. |
| 2026-12-22 | 4.2, 4.3 | Hechos | — | Catálogo de construcciones (`colony/catalog`: `fe_construction_type`; clases producción, viviendas, hábitat, almacén y diplomático; distritos permitidos por código, `ORB` para el orbital y `*` para cualquiera) con borrador CON01–CON21 (una por edificio de producción BLD001–BLD017, más viviendas, hábitat, almacén y edificio diplomático) y pestaña Economía → **Construcciones** (`/admin/constructions`). Edificios por ranura (3 por distrito, 4 en el orbital) con niveles (`fe_colony_building`); obras con cola de 5, pago por adelantado, devolución al cancelar y evento de fin `COLONY_BUILD_DONE` (`fe_colony_construction`); la extracción solo va en un distrito cuya fuente saque su edificio. Almacén por colonia compartido con sus subcolonias (`fe_colony_stock`; 10 000 de base más los almacenes) y balance de energía con el factor solar de la estrella (`EnergyBalance`). Coste solo en créditos hasta P5c. 574 tests en verde. |
| 2026-12-22 | 4.7 | Hecho | — | Resumen del imperio `/games/{id}/empire` (créditos, colonias con edificios, obras, energía y almacén) y pantalla de colonia `/games/{id}/colonies/{colonyId}` (planeta, estrella y factor solar, energía, almacén con existencias, distrito orbital y distritos con su fuente y sus ranuras, encargar o subir en cada ranura lo que admite, cola con lo que falta y cancelar): `colony/view/ColonyViewService`, `ColonyController`, `empire.html`, `colony.html`, `fragments/colony_fr.html`, `colony.css`; enlace Imperio en el mapa. Solo para el dueño. Población y producción se suman con 4.4 y 4.5. 578 tests en verde. |
| 2026-12-22 | 5.3, 5.4 | Hechos | — | Flotas del mapa en `fleet` (`fe_map_fleet`, `fe_map_fleet_ship`; borrado en `GameDeletionService`): naves por clase del catálogo de batalla (leídas con `FleetShipClassRepository`, sin los repositorios de la batalla táctica), postura (`FleetStance`: prudente, a muerte, retirada, evitar; sus reglas en 7.2–7.3), dividir y unir paradas. Flota inicial al nacer el imperio (`InitialFleet`: 2 cazas ligeros, destructor y crucero; borrador hasta 5.1/5.2) por la interfaz `colony.EmpireFoundedListener`. Movimiento: camino más corto (`Routes`, determinista), velocidad de la nave más lenta, tramo = longitud × 660 / velocidad s (mín. 600; borrador en `TravelRules`), evento `FLEET_ARRIVAL` por tramo, detener en el siguiente sistema. Visión: donde están las flotas propias. Mapa: flotas dibujadas (`map.MapFleets`; las ajenas solo en sistemas vistos). Pantalla `/games/{id}/fleets`. Fichas «Colonias» y «Flotas» en Mecánicas. 587 tests en verde. |
| 2026-12-22 | P5c, P5e, P5f, 6.1 | Resueltas | — | P5f: tres niveles de necesidad (básicas: agua y alimentos procesados, sin ellas la población no crece y luego baja; confort: bienes de consumo, medicamentos y raciones, dan estabilidad y rendimiento; lujo: alimentos enriquecidos, naves y vehículos civiles, drogas recreativas, dan impuestos y poder político). P5c: cada edificio produce por lotes y cada lote tarda X pulsos; naves y edificios se fabrican por tiempo; precio de referencia generado: precio base de las materias primas sin refinar, la energía y el agua, y se escala por receta (si se complica, se simplifica o se deja para luego). P5e: mercancías según el valor de la clase (militares: placas, blindajes, armas, láser, escudos, propulsores, sensores, computadoras; civiles: placas, piezas mecánicas, componentes, propulsores), editable por clase; mantenimiento en créditos por pulso según el valor; reponer munición como opción de modo. 6.1: clases de carga en `fe_ship_class` con capacidad y marca «solo modo colonias» (fuera de las partidas tácticas y del equilibrio de batalla). P5d (fertilizantes) sigue abierta. |
| 2026-12-22 | 4.6b | Hecho | — | Campos nuevos del catálogo de economía: precio base de las materias primas (`Resource.basePrice`), necesidad de la población que cubre un recurso (`needTier` y consumo por 1000 habitantes y pulso), lote de cada receta (`Recipe.outputQuantity` y `pulsesPerBatch`) y extracción por nivel y pulso (`ProductionBuilding.extractionPerPulse`, 10). Borrador con paso `ensureEconomyDrafts` (materias primas a 1, energía y agua a 0,5; necesidades de P5f). Precio de referencia puro (`economy/rules/PriceModel`): ingredientes por unidad producida + 25 % por paso. Pestaña Economía → **Producción y precios** (`/admin/economy`), con un guardado validado por bloque. 591 tests en verde. |
| 2026-12-22 | 4.4, 4.5 | Hechos | — | Población (Colony.population, necesidades cubiertas por nivel) y producción en el pulso, en dos etapas del motor (ColonyProductionStep, ColonyPopulationStep) con fórmulas puras (colony/rules/PopulationRules, ProductionRules, Shares). Puestos de trabajo por nivel en cada construcción (20 extracción, 40 producción); rendimiento = nivel × trabajadores × estabilidad × energía; la extracción saca la fuente de su distrito; los demás edificios reparten entre sus recetas con porcentajes (pantalla de colonia) y cada lote espera a tener ingredientes. Distrito orbital genera 6 de energía. Colonia inicial con 300 habitantes, 200 de agua y 200 de alimentos procesados. Impuestos a los créditos del imperio. 597 tests en verde. |
| 2026-12-22 | 5.1, 5.2, 5.5 | Hechos | — | Coste estratégico de cada clase en tabla propia `fe_ship_cost` (no toca el catálogo de batalla): mercancías, créditos, tiempo y mantenimiento; borrador por valor (`fleet/rules/ShipCostDraft`: 0,05 mercancías, 0,5 cr y 8 s por punto de valor, mínimo 1 jornada; mantenimiento 0,0002 cr por punto y pulso), militar o civil (las de carga); pestaña Flotas → **Coste de naves** (`/admin/ship-costs`) con precio de referencia de las mercancías y vuelta al borrador. Astillero orbital (`ConstructionKind.SHIPYARD`, CON22, solo en el distrito orbital, 5 niveles; paso `ensureShipyard`); pedidos `fe_ship_order` de hasta 50 naves, cola de 5, pago entero al encargar, una nave por evento (tiempo / nivel del astillero) que se une a la «Flota de <colonia>»; cancelar devuelve lo que falta. Mantenimiento en la etapa de consumo (`FleetUpkeepStep`); los créditos pueden quedar en negativo (alerta y sin encargos). El imperio guarda la fracción de crédito (`Empire.creditFraction`): impuestos y mantenimiento ya no se redondean en cada pulso. Campos de 6.1 ya en `fe_ship_class` (`cargoCapacity`, `coloniesOnly`): huellas golden regeneradas solo por esos dos campos. 609 tests en verde. |
| 2026-12-22 | 6.1 | Hecho | — | Tres clases de carga en `fe_ship_class` (`HAULER_LIGHT` 500, `HAULER_MEDIUM` 2500, `HAULER_HEAVY` 10000 de carga; sin armas) sembradas por `fleet/catalog/seed/CargoClassBaseline` (solo las que falten; dureza de escudo 10 para no repetir la migración `ensureRevaluation`). «Solo modo colonias» las saca de las flotas tácticas (`FleetOptionsService`) y de las tablas de equilibrio de la herramienta; se editan en Catálogo → Naves (grupo nuevo «Modo colonias»: carga y solo colonias; huella `admin-edit` regenerada solo por ese grupo). Su coste es civil. 610 tests en verde. |
| 2026-12-22 | 6.2, 6.3 | Hechos | — | Órdenes logísticas (`logistics`, `fe_logistics_order`): mercancía, colonia de origen y destino propias, cantidad por ciclo imperial, mínimo en origen, prioridad 1–5 y una flota con naves de carga. La flota queda ocupada (`MapFleet.task`: sin mover, dividir ni unir a mano) y pasa a «Evitar combate»; la carga va a bordo (`cargoResource`, `cargoAmount`). Etapa de logística del pulso (`LogisticsStep`): carga mín(bodega, cupo que falta, origen − mínimo), viaja, descarga lo que quepa y vuelve; el cupo se reinicia cada ciclo; con poca mercancía cargan antes las de más prioridad. Pantalla **Logística** (`/games/{id}/logistics`, enlace en la cabecera común): cumplimiento del ciclo con barra, motivo (`LogisticsProblem`: faltan cargueros, falta mercancía, destino lleno, sin ruta, flota o colonia perdida), lo que puede mover la flota por ciclo, cambiar, pausar y borrar (descarga en una colonia propia si está en su sistema). Flotas muestran bodega, carga y si cumplen una orden. 615 tests en verde. |
| 2026-12-22 | 7.1 | Hecho | — | Encuentros (`warfare`, `fe_encounter`): etapa nueva del pulso `COMBAT` («Encuentros y combate», tras la logística; `EncounterStep`) que abre un encuentro donde haya flotas paradas de imperios hostiles en el mismo sistema (`warfare/rules/EncounterRules`: hasta la fase 11 todos los distintos; la protección imperial no impide combatir) y lo cierra cuando ya no; alerta y fin en el registro de cada imperio. Las flotas que solo pasan no se encuentran (intercepciones con 7.3). Recuadro «Encuentros hostiles» en la pantalla de flotas. El combate queda para 7.2 (consulta de fórmulas). 618 tests en verde. |
| 2026-12-22 | 7.2 | Hecho | — | Combate automático aprobado por el usuario: una ronda por pulso en cada encuentro abierto (`warfare/rules/AutoCombat`, puro; fórmulas en `AutoCombatFormulas`, como las tácticas a distancia ideal e inteligencia de referencia; `ROUND_TICKS` 12 en 4 pasos; suerte ±15 %). Fuego repartido por firma × naves; escudo → blindaje → casco; daño al casco guardado en `fe_map_fleet_ship.hull_damage`. Retiradas por postura (`RetreatRules`; valor inicial en `fe_map_fleet.combat_start_value`) hacia el sistema propio más cercano; flotas sin naves se pierden con su carga. Informe por ronda en el registro. `AutomaticBattleResolver` en el registro de formas de resolver. Calibración en Flotas → Combate automático contra el duelo táctico. Munición sin límite por ahora. 633 tests en verde. |
| 2026-12-22 | 7.3 | Hecho | — | Posturas con sus reglas en `FleetStance` (descripción y si intercepta: prudencia y a muerte, sí; inferioridad y evitar, no). Intercepciones: `fleet/FleetInterception` (interfaz) implementada por `warfare/FleetInterceptor` (`InterceptionRules`): una flota de paso se detiene ante una flota hostil armada que intercepta. Flotas trabadas (`fe_map_fleet.engaged`, lo marca la etapa de encuentros): no se dividen ni se unen, la logística no las mueve (motivo nuevo `ENGAGED`) y el jugador solo puede retirarlas a un vecino (`retreat_system_id`): salen tras la próxima ronda, sin disparar. Refuerzos avisados en el informe. Pantalla de flotas: estado trabado, retirada pendiente y descripción de la postura. 637 tests en verde. |
| 2026-12-22 | 7.4 | Hecho | — | Construcciones de tipo `DEFENSE` (`ConstructionType.defenseClass`, `defenseUnits`; borrador CON23 batería planetaria en distritos industriales y CON24 plataforma orbital, `ensureDefenses`). Clases estáticas del catálogo de naves (velocidad 0, solo colonias: `DEF_BATTERY`, `DEF_PLATFORM`; `DefenseClassBaseline` al arrancar), fuera de los astilleros (`ShipCosts.buildable`). En combate (`ColonyDefenses`): nivel × unidades por nivel − destruidas, del lado del dueño de la colonia; abren encuentros, nunca se retiran ni interceptan; las bajas van a `ColonyBuilding.defenseLost`/`defenseDamage` y se repara 1 unidad por pulso sin combate (`DefenseRules`); el edificio no pierde niveles. Herramienta de construcciones con clase y unidades; la colonia muestra las unidades en servicio; ficha `DefenseDoc`. |
| 2026-12-22 | 7.5 | Hecho | — | Intención de asedio en la flota (`MapFleet.siegeObjective`, `siegeColonyId`; se borra al ponerse en marcha). Se declara desde la pantalla de flotas (`SiegeOrders`, `SiegeViewService`): flota parada y armada, colonia hostil de su sistema, objetivo que funcione y que la protección permita (`SiegeRules.declare`). Bloquear funciona (`BlockadeObjective`); saquear y conquistar siguen pendientes (paso 14) y la protección imperial no los permite. Etapa `SiegeStep` (tras los encuentros): anula intenciones que ya no valen y marca `Colony.blockaded` mientras los sitiadores dominen la órbita (sin flotas armadas ni defensas en servicio del dueño), con aviso al empezar y al terminar. Efecto: la logística no carga ni descarga en una colonia bloqueada (`LogisticsProblem.BLOCKADED`); la colonia lo muestra. |
| 2026-12-22 | 7.6 | Hecho | — | Las protecciones ya funcionan: `ProtectionPolicy.shields()` (imperial sí, sin protección no). `ColonyRules` gana `peaceCycles` (1) y `newcomerCycles` (2), en el tipo y la partida. Paz al empezar: nadie combate ni asedia. Novato: quien nace con la partida empezada (`Empire.protectedUntilGameSeconds`, en `EmpireFounding`). `ShieldRules` + `Shields` (protegidos por jugador): sus flotas y defensas no abren encuentros ni combaten ni se traban, no interceptan ni son interceptadas, y sus colonias no se pueden asediar (`ShieldRules.PEACE`, `TARGET_SHIELDED`; `SiegeStep` anula los asedios contra ellos). El novato pierde la protección al declarar un asedio (aviso). La pantalla de flotas avisa de la paz y de la protección de novato. Los periodos de paz elegibles al crear y la protección tras un ataque (lucha de facciones) quedan para el paso 14. |
| 2026-12-22 | 9.1 | Hecho | — | Nave colonia (`COLONY_SHIP`, solo colonias, civil, sin bodega; en `CargoClassBaseline`, se encarga en astilleros). Orden Colonizar en la pantalla de flotas (`fleet/Colonization`, `ColonizationRules`): flota parada, no trabada ni logística, con nave colonia; planeta libre de su sistema, no luna, no natal de sector inicial, fuera del núcleo imperial y las zonas de facción. Es inmediata: gasta la nave, la flota desaparece si queda vacía y la colonia nace con 200 × habitabilidad colonos y su distrito orbital. Colonia lunar (CON25) y base estelar de sistema (CON26): obras de nivel único del distrito orbital con su efecto al terminar (`ConstructionEffect`: `MoonColonyEffect` funda la subcolonia de la luna libre; `SystemBaseEffect` crea la `SystemBase`, una por sistema), comprobado al encargar y al terminar (`ensureSettlement`). Ficha `ColonizationDoc`. |
| 2026-12-22 | 9.2 | Hecho | — | Etapa `ControlStep` (CONTROL): poder político por sistema y jugador (`ControlRules`, borrador: colonia 10 + 1 por 100 habitantes + 1 por nivel de edificio; base estelar 50 por nivel; flotas paradas 1 por 1000 de valor). `StarSystem.controllerId` para quien tenga más poder (sin empate) y `Sector.controllerId` para quien tenga más de la mitad del poder del sector (no en el núcleo imperial ni en las zonas de facción), con aviso al ganar y perder un sector. Ficha `ControlDoc`. El mapa aún no enseña el control (lo hará con los puntos, 9.3–9.4). |
| 2026-12-22 | 9.3 | Hecho | — | `SectorPointsStep` (CONTROL, tras el control): cada sector dominado da 1 punto por pulso a su dueño (`PointsRules`). `VictoryStep` (VICTORY): `SectorPointsVictory` ya funciona; con la meta o al acabar el tiempo (`PointsRules.timeUp`: ciclos de la partida) termina la partida (`Game.finish`; el motor no hace más pulsos), guarda el ganador si es único (empate = victoria compartida, sin ganador único) y manda a todos la clasificación final. El historial y la pantalla de clasificación, en 9.4. |
| 2026-12-22 | 9.4 | Hecho | — | Clasificación en la página del imperio (`StandingsViewService`: puesto, puntos, sectores dominados, marca de inactivo). Al terminar, `VictoryStep` guarda el historial (`PlayerStatsService`: victoria y derrotas, o empate para los ganadores compartidos). Visitas: `PlayerActivity` (desde `PresenceConfig`, como mucho una escritura cada 10 min) guarda `GamePlayer.lastSeenAt`; `InactivityStep` (LOGISTICS) marca `Empire.inactive` tras 2 ciclos sin visitas y pone sus flotas paradas sin tarea en Retirarse en inferioridad; al volver deja de estar inactivo. Ficha `InactivityDoc`. El mapa enseña el control: borde verde en los sectores que dominas, rojo discontinuo en los de otro (todos lo ven) y un anillo en los sistemas que ves (`MapControl`, implementado en `victory/ControlOwners`). **El tipo `COLONIES` sigue solo para el personal**: abrirlo a todos espera la decisión del usuario (tras la partida de prueba, 9.5). |
| 2026-12-22 | Preguntas | Resuelta P5d (por ahora) | — | Los nitratos se fabrican y se venden como una mercancía más; su uso como fertilizante de las granjas queda pendiente para cuando el usuario lo aplique (no bloquea ningún paso). |
| 2026-12-22 | Preguntas | Resueltas P9c y la parte de P15 | — | Cuatro facciones (el Imperio Caído y las tres), sistema imperial en el centro del núcleo, comercio T1–T2 en todas y T3–T4 solo en el núcleo, a referencia ± 13 %. La diplomacia de la web solo sirve para unirse a partidas; la del juego es otra: la fase 11 ya no espera a P15b (que pasa a 11b). Nueva P9d: reputación y encargos. |
| 2026-12-22 | 8.1–8.2 | Hecho | — | Catálogo `fe_faction` (`Faction`, `FactionCatalogBaseline`: FAC01 Imperio Caído en el núcleo, T1–T4; FAC02–FAC04 en las zonas 1–3, T1–T2; margen 13 %; comportamiento Comerciante, que ya funciona). Estaciones (`map/NpcStations`): el sistema más cercano al centro de cada sector no jugador (el del núcleo es el sistema imperial); el mapa las marca con un rombo. `Markets` (estaciones y precios con `economy/ReferencePrices`, que la herramienta de economía también usa) y `TradeOrders`: comprar a la bodega (un recurso a la vez) y vender lo que lleva, con una flota parada en la estación, al momento y con los créditos del imperio (`MarketRules`). Panel en la pantalla de flotas. Herramienta: Mapa → Facciones (nombre, idea, color, niveles, margen y lista de precios). Ficha `MarketDoc`. El mercado dinámico queda como 8.2b. |
| 2026-12-22 | Preguntas | P9d en pausa | — | Las facciones tienen una tregua entre ellas (sin rivalidad) y por ahora no se aplica la reputación: 8.3 y 8.4 quedan en pausa hasta que el usuario lo decida. |
| 2026-12-22 | 11 | Hecho | — | Diplomacia dentro de la partida. Sin tratados los imperios son neutrales (Relations, que leen encuentros, intercepción, combate, asedio, visión, movimiento y victoria): solo combaten los que están en guerra. Tratados e_treaty (8 tipos, TreatyType): propuesta y aceptación con caducidad de 1 ciclo; guerra declarada con aviso de 1 jornada, anunciada a todos, que arrastra a los defensores (alianza, defensa mutua, protector) salvo tratado que la impida, y quita la protección de novato; la paz la acaba; romper avisa a todos y vale 1 jornada más; la no agresión (1–14 ciclos) no se rompe; el protectorado paga un 5–50 % de los impuestos al protector (Tributes, vía colony/TaxShares) y el vasallo no declara guerras; derecho de paso = parar en sistemas ajenos (sin él solo se atraviesan). Alianzas e_alliance + e_alliance_member con líder: no se combaten, comparten visión, paso libre, se defienden y suman sus puntos para ganar juntos; con tratados libres o firmando el líder por todos; salir tarda 1 jornada y el liderazgo pasa al miembro más antiguo. DiplomacyStep (LOGISTICS) hace caducar y terminar tratados, anuncia las guerras y cierra salidas. Pantalla de diplomacia (DiplomacyController, diplomacy.html) con enlace en la cabecera; la clasificación muestra la alianza. Ficha DiplomacyDoc. Las partidas ya creadas pasan a neutrales. Bloques de alianzas: 11c. |
| 2026-12-25 | Almacenes | Hecho | — | Límite por recurso, espacio por tipos de almacén, espacio dinámico, aumento automático y reservas de agua y energía; una fábrica sin sitio para su producto no gasta ingredientes. Edificios CON35–CON44, categoría Infraestructura y página `/games/{id}/storage`. Reglas en [almacenes.md](almacenes.md). La logística, más adelante. |
| 2026-12-25 | Almacenes: reparto a mano y reservas | Hecho | — | Fuera el aumento automático y el espacio dinámico: cada recurso cabe hasta su límite; «Repartir lo libre» por tipo, aviso de espacio nuevo al terminar un almacén y sitio obligatorio en el destino de una orden logística. Depósito propio, 100 por nivel. Reservas de infraestructura con objetivo de llenado: agua, alimentos (CON45) y combustibles (CON46); los edificios no las gastan salvo que su ficha lo diga. El agua del almacén va con los líquidos. |
| 2026-12-25 | Estabilidad y consumo | Hecho | — | La estabilidad (0–100) se guarda en cada colonia y va hacia básicas 50 + confort 30 + lujo 20, subiendo 0,25 o bajando 0,5 por turno; cambia la producción (50–110 %) y el crecimiento (`StabilityRules`). Sin básicas cae a 0 y por debajo de 20 la gente se marcha, pero toda colonia tiene al menos 5 grupos: por ahora no mueren. Escalera de consumo por grupos (`ConsumptionSteps`), desde × 0,5: básicas × 0,75 / 1 / 1,25 desde 10 / 15 / 20; confort, lo mismo desde 15 / 20 / 25; lujo × 1 / 1,5 / 2 desde 20 / 30 / 40. El confort consume 4 veces menos y el lujo la mitad (`NeedsBaseline`); el impuesto extra por lujo sube de 1 a 3 cr por grupo. |
| 2026-12-25 | 8.2c | Hecho | — | Rutas comerciales con el Imperio Caído (`factions/TradeRoute*`, tabla `fe_trade_route`, evento `TRADE_ROUTE_DONE`) y página Comercio de cada colonia (`/games/{id}/trade/{colonyId}`). Decidido por el usuario: 3 rutas por jugador, un envío de un solo recurso por ruta, hasta 1000 unidades, 1 jornada, el mismo precio que la estación (± 13 %) y sin cancelar. La compra se paga al encargar y bloquea su sitio en el almacén; la venta saca la mercancía al momento y se cobra al final, al precio de cuando se encargó. |
| 2026-12-25 | Planetas y distritos | Hecho | — | Rediseño decidido por el usuario: planeta habitable sí o no, 9 climas, 14 terrenos que salen del clima, varios yacimientos por distrito (uno por ranura, se pueden tapar), demoler edificios nivel a nivel y gobierno de distrito (+20 % de producción en el suyo). Sustituye a la habitabilidad en % y a los tipos Habitable, Fértil, Yacimiento y Yermo de las secciones 2 y 6. Las partidas de antes no se convierten. Detalle en [diseno-distritos.md](diseno-distritos.md). Siguiente: bonificaciones de climas y terrenos. |
| 2026-12-26 | Carguero ligero y astillero permanente | Hecho | — | Decisión del usuario. El **carguero ligero** (`HAULER_LIGHT`) baja de 500 a 100 de bodega y tiene receta propia (`fleet/rules/ShipRecipes`): 10 placas de naves, 16 placas metálicas, 10 materiales estructurales, 10 piezas mecánicas, 3 propulsores, 4 combustible espacial, 8 componentes eléctricos, 6 productos sintéticos, 4 refrigerantes, 4 componentes electrónicos, 1 computadora y 1 sensor; 3.000 cr. Por ahora, para probar, es la única nave que ofrecen los astilleros (`ShipyardRules.OFFERED_CLASSES`); las demás clases, también la nave colonia, siguen en el catálogo sin cambios y no se encargan. El **astillero orbital** es permanente, como el gobierno local (`ConstructionKind.PERMANENT`): toda colonia nace con uno a nivel 1, es único y no se demuele; su energía pasa de −4 a −1 por nivel para que la natal no empiece en déficit. `LightHaulerRedesign`, `ensurePermanentShipyard` y `PermanentBuildingsSeeder` pasan lo ya guardado y las colonias ya fundadas. |
