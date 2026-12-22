# Modo Colonias: plan del proyecto

Planificación del juego estratégico de Fallen Empire (galaxia, sectores, planetas, colonias, economía, comercio,
facciones, diplomacia), redactada el 22-12-2026 sobre `27a1f9b` (0.0.4h). **Documento vivo**: al terminar un paso se
marca `[x]` y se apunta en el [Registro](#registro). Para retomar, ver [Cómo retomar](#cómo-retomar).

Es solo planificación: los números que aparecen son de ejemplo, no valores de equilibrio. Lo que queda por decidir está
en la [sección 8](#8-preguntas-abiertas), con la fase antes de la que hay que resolverlo.

---

## 1. Visión

Partidas de 2–6 jugadores de unas 2 semanas reales (más adelante, un par de opciones más grandes). Cada jugador elige un
sector, recibe un planeta natal y crece: funda bases estelares y coloniza planetas, los desarrolla según sus distritos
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
| Mapa | Galaxia > sectores > sistemas > planetas. Los sistemas se unen por **rutas de salto** (grafo). |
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
| P4 | Almacenes | **Por colonia**, con capacidad; los **créditos** son globales del imperio. |
| P5 | Árbol de recursos | Base: el catálogo del usuario `docs/catalogo_economia_espacial_reparado.ods` (recursos T0–T4 y especiales, recetas de 2–5 ingredientes sin ciclos, 16 edificios, grupos y eventos de mercado). Decidido además: **precio global de referencia + precio local** en cada mercado (los eventos mueven el de referencia; la oferta, la demanda, la facción y la zona, el local). La **energía** es de consumo de la colonia: ni se comercia ni se transporta. El **agua** es una mercancía normal. **Cada edificio produce todas sus recetas** según el reparto que configure el jugador (una barra, o la población asignada a cada receta). **Receta grafito → carbono**. Las **drogas recreativas** son un bien normal. Se conservan las recetas aunque sean profundas, y la herramienta **calcula la profundidad real** (el nivel T es solo una etiqueta). **Naves y vehículos civiles** es un bien de consumo de la población. Los puntos de investigación, el control político y la influencia diplomática no son mercancías: alimentan los árboles de tecnologías y políticas y la diplomacia. |
| P5b | Correcciones del catálogo | **Corregidas al pasarlo a la base de datos** (decidido por el usuario: "reparar todos los errores"); la hoja `.ods` queda como diseño original y ya no manda: **el catálogo se edita en la herramienta** (pestaña Economía → Recursos y recetas). Correcciones: (1) **Módulo de guiado** con recurso propio, RES062 (T4, militar); (2) la receta de los **misiles** (REC036) lo usa en lugar de los circuitos integrados; (3) **REC045 grafito + energía → carbono** en la planta química, y el carbono pasa a T2 refinado (ya no se extrae); (4) un edificio para cada receta que no lo tenía: placas de naves, placas metálicas y materiales estructurales → taller mecánico (BLD012); fibra óptica y superconductores → refinería tecnológica (BLD009); combustible → refinería espacial (BLD016); refrigerantes → planta química (BLD008); sistemas de láser → fábrica militar (BLD015); módulo de guiado → fábrica electrónica (BLD013); bienes de consumo, medicamentos y drogas recreativas → **Fábrica civil, BLD017, edificio nuevo**; (5) la columna "Instalación sugerida" desaparece: cada receta apunta al ID de su edificio; (6) energía de ámbito **colonia**; (8) los nitratos siguen pendientes de P5d; (7 y 9) "T5" de la hoja Notas y la "Rama" de EventosMercado se aplican al pasar los eventos de mercado, en el paso 8.2 (las notas de diseño ya dicen "Especial"). Además: el grupo de mercado de cada recurso es el de su fila en la hoja Recursos, aunque la hoja GruposMercado los reparta distinto; los ocho grupos que solo aparecen en Recursos (GM11–GM18: Básicos, Químicos básicos, Materiales sintéticos, Construcción, Maquinaria, Electrónica, Medicina, Energía y combustible) quedan **sin demanda ni volatilidad**, para rellenar en la herramienta. Profundidad real resultante: sensores 7, armas de naves y emisores de escudo 8, misiles 9 (la máxima). |
| P6 | Planetas y distritos | 9 tipos de planeta: continental, oceánico, desértico, helado, volcánico, rocoso, gaseoso, cinturón y luna. El tipo fija la **habitabilidad** y qué distritos puede generar. Cada planeta genera N **distritos naturales**; cada distrito tiene uno o varios tipos (**Habitable, Fértil, Yacimiento, Yermo**), algunos excluyentes entre sí. El jugador construye en cada distrito lo que sus tipos permitan. Habrá una lista de **rasgos** posibles. |
| P7 | Niebla de guerra | Del mapa se conocen **solo las estrellas y los sectores**. Los planetas, las naves y lo demás dependen de la **visión**. |
| P8 | Tiempo | **Calendario imperial**: jornada (unidad base) y ciclo (24 jornadas), p. ej. "Ciclo 3 · Jornada 12". A velocidad estándar, 1 jornada ≈ 1 hora real y una partida ≈ 14 ciclos. Por dentro todo sigue en segundos de juego; la UI nunca muestra horas reales ni "pulso" ("UT" queda para la batalla). |
| P9 | Facciones | **Los Legitimistas** (la continuidad imperial), **los Constitucionalistas** (la reforma del Imperio) y **los Autonomistas Económicos** (la libertad institucional). El Imperio Caído es un **núcleo neutral de comercio**: zona central sin guardianes, con el mercado principal de la galaxia. |
| P10 | Colonización | La **nave colonia se establece como primera base estelar** del sistema, y desde la base se coloniza el planeta. |
| P11 | Suministro | **No en el MVP**: las flotas solo pagan mantenimiento. El suministro queda como posible opción de modo. |
| P12 | Cargueros | **Clases de carga nuevas** en el catálogo (sin armas o con armas mínimas, de varios tamaños). |
| P13 | Jugador inactivo | Primero su imperio **pasa a postura defensiva**; si no vuelve, **pasa a ser pirata**. |
| P14 | Tratados y alianzas | Tratados: guerra, paz, alianza, derecho de paso, comercio (con depósitos en un distrito o edificio diplomático), **intercambio de visión, no agresión con plazo, protectorado/vasallaje y defensa mutua**. Tipos de alianza: **Coalición** (cada miembro firma tratados libres), **Federación** (la alianza vota los tratados con terceros), **Hegemonía** (un líder decide la diplomacia) y **Pacto de comercio** (solo comercio y paso entre miembros, sin obligaciones militares). |
| P15 | Alianzas fuera de partida | Serán **grupos de la web**. Comprobado el 22-12-2026: la web aún no tiene grupos ni clanes (solo `social_friendship` y `social_message`), así que primero hay que crearlos en el proyecto de la web. El juego los leerá **solo con SQL directo de lectura**, como el avatar y el tema, lo que exige ampliar la regla de la base de datos compartida en CLAUDE.md cuando se haga la fase 11. |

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
- `docs/catalogo_economia_espacial_reparado.ods` (del usuario): hojas Recursos, Recetas, Ingredientes (cantidades
  POR DEFINIR), Edificios, GruposMercado, EventosMercado y Notas. Es el diseño del árbol de recursos; al implementarlo,
  el seeder pasa a ser la referencia.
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
├── colony/       bases estelares, colonias, construcciones en distritos, población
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

### 6.1 Galaxia
Sectores con 5–8 sistemas; cada sistema con una estrella y varios planetas, lunas o cinturones. Rutas de salto dentro
del sector y pocas entre sectores (cuellos de botella que se pueden bloquear). Tipos de sector: inicial de jugador,
neutral, zona de facción (3) y el núcleo neutral de comercio del Imperio Caído, en el centro. Para 6 jugadores, del orden
de 10–12 sectores y 60–90 sistemas. Entidades: `Sector`, `StarSystem`, `Planet`, `Hyperlane`; catálogos `PlanetType`,
`StarType`.

### 6.2 Planetas, distritos naturales y colonias
El tipo de planeta (continental, oceánico, desértico, helado, volcánico, rocoso, gaseoso, cinturón, luna) fija la
habitabilidad y las probabilidades de cada tipo de distrito. Cada planeta genera N distritos naturales según tipo y
tamaño; cada distrito tiene uno o varios tipos (Habitable, Fértil, Yacimiento, Yermo), con exclusiones entre algunos.
Los rasgos modifican el planeta o sus distritos. El jugador construye en cada distrito lo que sus tipos permitan
(viviendas en Habitable, granjas en Fértil, minas en Yacimiento…), más edificios especiales como el diplomático. La
población crece en los distritos habitables, aporta mano de obra y consume. Entidades: `PlanetDistrict` (distrito
natural y sus tipos), `PlanetTrait`, `StarBase`, `Colony`, `DistrictConstruction`; catálogos `DistrictKind`, `TraitType`,
`ConstructionType`.

### 6.3 Mercancías y producción
Fuente: `docs/catalogo_economia_espacial_reparado.ods`. Niveles: T0 infraestructura (agua, energía), T1 materias primas
(menas, minerales, gases, agricultura y ganadería), T2 materiales refinados, T3 componentes industriales, T4 productos
manufacturados; aparte, tres recursos de progreso que no se comercian (puntos de investigación, control político,
influencia diplomática). Recetas de 2–5 ingredientes, sin ciclos.

- **Edificios de producción** (16): cada uno produce todas sus recetas según el reparto que configure el jugador (una
  barra, o la población asignada a cada receta).
- **Energía**: balance de la colonia; las plantas eléctricas la generan y los edificios la consumen. Ni se comercia ni
  se transporta. Todo lo demás (agua incluida) se guarda en el almacén de la colonia y se mueve con cargueros.
- **Precios**: un precio global de referencia por recurso, que mueven los eventos de mercado (guerra, plaga, crisis
  energética…), y en cada mercado un factor local por su oferta y demanda, su facción y su zona. Los NPC aportan oferta y
  demanda para que no haya mercados vacíos.
- **Profundidad**: la herramienta calcula la profundidad real de cada recurso (sensores 6 pasos, armas y escudos 7,
  misiles 8); el nivel T es una etiqueta.

Entidades previstas: catálogos `Commodity`, `Recipe` (con sus ingredientes), `ProductionBuildingType`; estado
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
- [ ] 0.1 Tipo de partida `COLONIES` ("Colonias") en el seeder de tipos, con `SECTOR_POINTS`; solo visible para el
  personal hasta el hito D. (S)
- [ ] 0.2 `ColonyRules` en la cadena tipo → partida: tamaño de mapa, duración, intervalo del pulso, protección y
  condición de victoria con sus parámetros. Opciones al crear la partida, solo las que el tipo permita. (M)
- [ ] 0.3 Paquetes de la sección 5.1 y sus reglas en `ArchitectureTest`. (S)
- [ ] 0.4 Interfaces de la sección 5.3 con su registro, y sección "Colonias" en la pestaña Mecánicas. (S)

### Fase 1 — Galaxia · hito A
- [ ] 1.1 Catálogos: 9 tipos de planeta (habitabilidad y probabilidades de distrito), tipos de distrito natural con sus
  exclusiones, rasgos y tipos de estrella (seeder `ensure*`, huella). Bloquea: P6b. (M)
- [ ] 1.2 Entidades `Sector`, `StarSystem`, `Planet`, `PlanetDistrict`, `PlanetTrait`, `Hyperlane`; añadirlas a
  `GameDeletionService`. (M)
- [ ] 1.3 `GalaxyGenerator` puro y determinista: sectores, sistemas, rutas (grafo conexo, cuellos de botella entre
  sectores), planetas con sus distritos y rasgos; sectores iniciales equivalentes; zonas de las 3 facciones y núcleo del
  Imperio en el centro; cada yacimiento con su recurso según el tipo de planeta. Tests: misma semilla = mismo mapa
  (huella), grafo conexo, equidad de inicios. Bloquea: P6c. (L)
- [ ] 1.4 Generar el mapa al crear la partida (marca "Fase 2" de `GameService.create`); ampliar `PlaceNames`. (S)
- [ ] 1.5 Pantalla del mapa: galaxia → sector → sistema → planeta (SVG; `galaxy.html`, `static/css`, `static/js`). El
  jugador solo ve estrellas, sectores y rutas hasta que haya visión (2.4). (L)
- [ ] 1.6 Herramienta: vista previa completa de mapas por semilla y tamaño, con métricas de equidad. (M)

### Fase 2 — Jugadores en el mapa · hito A
- [ ] 2.1 `Empire`: estado del jugador en la partida (créditos, puntos; luego reputación y tecnología). (S)
- [ ] 2.2 Elegir sector al unirse (marca de `GameService.join`): pantalla de elección, planeta natal, colonia inicial
  y flota inicial (plantilla del tipo de partida). (M)
- [ ] 2.3 Arranque LOBBY → RUNNING por fecha o cupo; los sectores no elegidos quedan neutrales. (S)
- [ ] 2.4 Visión básica: cada jugador ve los planetas, bases y naves de los sistemas donde tiene colonia, base o flota.
  Núcleo puro en `vision/`. (M)

### Fase 3 — Motor estratégico · hito B
- [ ] 3.1 Cola `fe_game_event` y despachador por tipo, dentro de `GameTickProcessor`. (M)
- [ ] 3.2 Pulso estratégico con etapas fijas y recuperación de pulsos atrasados con tope; fijar el intervalo por
  defecto. (L)
- [ ] 3.3 Azar determinista por pulso compartido por sus etapas. (S)
- [ ] 3.4 Registro de sucesos del imperio: informes y avisos al jugador. (M)
- [ ] 3.5 Calendario imperial puro (segundos de juego → ciclo y jornada; duraciones "en 1 ciclo y 3 jornadas") y su
  uso en la UI. (S)

### Fase 4 — Colonias y economía · hito B
- [x] 4.1 Pasar el catálogo a la base de datos con las correcciones de P5b: tablas `fe_resource`, `fe_recipe`,
  `fe_recipe_input`, `fe_production_building` y `fe_market_group` (paquete `economy/catalog`), cadena pura
  `ResourceGraph` y seeder `ResourceCatalogSeeder` → `ResourceCatalogBaseline`, que **solo carga si no hay recursos**
  (después manda la herramienta; un cambio futuro a datos ya cargados iría en un paso `ensure*`). Tests puros
  (`ResourceGraphTest`, `ResourceCatalogBaselineTest`): sin ciclos, todo con origen, toda receta con edificio, las
  correcciones y la profundidad. Sin huella dorada todavía. (M)
- [ ] 4.2 Almacenes por colonia y balance de energía. (M)
- [ ] 4.3 Qué edificio va en cada tipo de distrito natural (más viviendas y edificios especiales); construir con coste,
  cola y evento de fin. Bloquea: P6c. (M)
- [ ] 4.4 Población: crecimiento en distritos habitables, necesidades y mano de obra. Bloquea: P5f. (L)
- [ ] 4.5 Producción en el pulso: reparto de cada edificio entre sus recetas (barra o población asignada), consumo de
  ingredientes y de energía; fórmulas puras con tests. Bloquea: P5c, P5d. (L)
- [x] 4.6a Herramienta, pestaña Economía → **Recursos y recetas** (`/admin/resources`: `AdminResourceController`,
  `AdminResourceService`, `ResourceForms`, `ResourceCatalogViews`, `fragments/admin_resources.html`): listado por nivel
  con búsqueda y avisos; ficha de cada recurso con su cadena (**ingredientes → recurso → recetas donde se usa**, y la
  cadena completa hacia arriba hasta las materias primas y hacia abajo); crear, editar y borrar recursos con todos sus
  datos y su receta (edificio, hasta 8 ingredientes con cantidad por lote, notas), validado (nombre único, mercancía con
  grupo de mercado, sin ciclos, sin ingredientes de progreso) y sin borrar nada que se use; edificios de producción y
  grupos de mercado (crear, editar, borrar si no se usan). Test: `AdminResourceServiceTest`. (M)
- [ ] 4.6b Herramienta: equilibrio de cantidades por lote, tiempos y precios de referencia. Bloquea: P5c. (M)
- [ ] 4.7 Pantalla de colonia y resumen del imperio. (L)

### Fase 5 — Flotas y movimiento · hito C
- [ ] 5.1 Coste estratégico (mercancías + tiempo) en las clases de nave, editable en la herramienta (`ShipFields`).
  Bloquea: P5e. (M)
- [ ] 5.2 Astilleros y cola de construcción de naves. (M)
- [ ] 5.3 `MapFleet`: naves por clase, ubicación o trayecto, postura; dividir y unir. (M)
- [ ] 5.4 Movimiento por rutas (camino más corto, nave más lenta, llegada como evento), trayectos en el mapa. (L)
- [ ] 5.5 Mantenimiento de flotas por pulso. (S)

### Fase 6 — Logística y cargueros · hito C
- [ ] 6.1 Clases de carga nuevas en el catálogo (capacidad, varios tamaños). (S)
- [ ] 6.2 Órdenes logísticas con reglas y cargueros asignados; planificación de viajes en el pulso. (L)
- [ ] 6.3 Cumplimiento visible (porcentaje y motivos) y postura de los cargueros ante amenazas. (M)

### Fase 7 — Combate automático y defensa · hito C
- [ ] 7.1 Encuentros: flotas hostiles en el mismo sistema (hasta la fase 11 todos los jugadores son hostiles entre sí,
  salvo protección). (M)
- [ ] 7.2 Combate automático por rondas repartidas en el tiempo, detrás de `BattleResolver`, con informe y calibración
  en la herramienta contra el combate táctico. Consultar las fórmulas antes de escribirlas. (L)
- [ ] 7.3 Posturas de flota con sus reglas (catálogo); retirada de flotas trabadas; refuerzos que se unen al combate.
  (M)
- [ ] 7.4 Defensas planetarias y orbitales: catálogo, construcción y combate propio. (M)
- [ ] 7.5 Intención del atacante y asedio por objetivos: bloquear (corta la salida de mercancías y la logística);
  saquear y conquistar quedan detrás de la protección. (L)
- [ ] 7.6 `ProtectionPolicy` del primer modo (bloqueo sí, saqueo y conquista no), protección de novatos y periodos de
  paz. (M)

### Fase 8 — El Imperio Caído, las facciones y el mercado NPC · hito D
- [ ] 8.1 Catálogo de facciones (Legitimistas, Constitucionalistas, Autonomistas Económicos) y núcleo del Imperio, con
  sus zonas del mapa. Bloquea: P9c. (S)
- [ ] 8.2 Estaciones de mercado: precio global de referencia + factor local (oferta, demanda, facción, zona),
  reposición y demanda NPC en el pulso, eventos de mercado del catálogo; mercado principal en el núcleo. (L)
- [ ] 8.3 Reputación por jugador y facción, con sus beneficios y puntos. (M)
- [ ] 8.4 Encargos de facción (entregas, escoltas). (M)

### Fase 9 — Colonización, control y victoria · hito D (MVP)
- [ ] 9.1 Nave colonia → base estelar en el sistema → colonización del planeta desde la base. Bloquea: P10b. (M)
- [ ] 9.2 Poder político por sistema y control de sector. (M)
- [ ] 9.3 Puntos de sector en el pulso: primera `VictoryCondition`. (M)
- [ ] 9.4 Fin de partida, clasificación e historial; jugador inactivo a postura defensiva; abrir el tipo `COLONIES` a
  los jugadores. (M)
- [ ] 9.5 Partida de prueba completa con 2–6 jugadores y ajuste de equilibrio. (L)

### Después del MVP (en este orden, salvo cambio)
- [ ] 10 Piratas con IA (`FactionBehavior`): amenaza a cargueros y colonias débiles; los imperios inactivos que no
  vuelven pasan a piratas. (L)
- [ ] 11 Diplomacia: los nueve tratados, los cuatro tipos de alianza y los tratados libres; grupos de la web (crearlos
  en la web, leerlos con SQL directo, ampliar la regla de CLAUDE.md) para partidas de alianza y reserva de cupos.
  Bloquea: P15b. (L)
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
| P5c | Cantidades por lote, duración de la producción, capacidad de los edificios y precio de referencia (en la hoja: POR DEFINIR). | 4.5 / 4.6b | Precio de referencia calculado desde la receta (ingredientes + valor añadido), como `ShipValue`, con ajuste fino en la herramienta (4.6b). Las cantidades por lote ya se pueden escribir en la ficha de cada recurso. |
| P5d | Fertilizantes: ¿los nitratos (o un fertilizante aparte) aumentan la producción de las granjas? | 4.5 | Insumo opcional de la granja que multiplica su producción. |
| P5e | ¿Qué cuesta cada clase de nave en mercancías? ¿Reponer munición tras un combate consume municiones y misiles? | 5.1 | Militares: placas de naves, blindajes, armas de naves, sistemas de láser, emisores de escudo, propulsores, sensores, computadoras. Civiles (cargueros, nave colonia): placas de naves, piezas mecánicas, componentes, propulsores. Reponer munición, como opción de modo (P11: sin suministro en el MVP). |
| P5f | ¿Qué consume la población y en qué niveles de necesidad? | 4.4 | Básicas: agua, alimentos procesados. Confort: bienes de consumo, medicamentos, raciones. Lujo: alimentos enriquecidos, naves y vehículos civiles, drogas recreativas. |
| P6c | ¿Qué edificio se construye en cada tipo de distrito natural? ¿Qué yacimientos (recurso) puede tener cada tipo de planeta? | 1.3 / 4.3 | Mina, cantera y gasífera en Yacimiento de su recurso; granja en Fértil; viviendas en Habitable; planta eléctrica e industria en Yermo o Habitable. Gaseosos: gases; helados: agua, nitrógeno; volcánicos: azufre, hematita; rocosos y cinturones: menas y cuarzo. |
| P6b | Lista de rasgos de planeta y exclusiones entre tipos de distrito; cuántos distritos genera cada tipo y tamaño. | 1.1 | Exclusiones: Yermo excluye Habitable y Fértil. Rasgos de ejemplo: fértil, rico en minerales, radiactivo, gravedad alta, ruinas imperiales, tormentas. |
| P9c | Qué compra y vende cada facción, y qué beneficios y puntos da. | 8.1 | Por afinidad: Legitimistas → prestigio y protección imperial; Constitucionalistas → políticas y estabilidad; Autonomistas Económicos → precios, contratos y logística. |
| P10b | Colonizar desde la base estelar: pasos, coste y tiempo. ¿Una base permite colonizar todos los planetas de su sistema? | 9.1 | La base coloniza un planeta cada vez, con coste en mercancías y tiempo; más planetas del sistema con ampliaciones de la base. |
| P15b | Grupos de la web: qué necesita la web (crear, unirse, roles) y cuánto dura una reserva de cupos. | 11 | Reserva de 24 h reales. |

Las correcciones del catálogo (P5b) están hechas: ver la sección 2.2. Quedan dos para el paso 8.2, al pasar los
eventos de mercado: su columna "Sector" se llama **Rama** (rama económica, no sector del mapa), y "T5" de la hoja
Notas es el nivel **Especial**. Los nitratos como fertilizante siguen en P5d.

## Cómo retomar

1. Leer este archivo: secciones 2 (decisiones), 4 (reglas) y el **Registro** de abajo.
2. Buscar el primer `[ ]` de la sección 7. Si lo bloquea una pregunta de la sección 8, hacerla antes de empezar.
3. `git status` y `./mvnw test` (deben estar en verde) antes de tocar nada.
4. Al terminar: tests, marcar `[x]`, añadir una línea al Registro, apuntar las decisiones nuevas en la sección 2.2
   (y quitar la pregunta de la 8) y proponer el commit.

Prompt sugerido para una sesión nueva: *"Continúa el modo colonias según docs/plan-colonias.md: siguiente paso
pendiente."*

## Registro

| Fecha | Paso | Estado | Commit | Notas |
|---|---|---|---|---|
| 2026-12-22 | Plan | Redactado | — | Decisiones de la sección 2.1 tomadas con el usuario. |
| 2026-12-22 | Preguntas | Resueltas P1–P4, P6–P15 | — | P5 en pausa (árbol de recursos); quedan P6b, P9c, P10b, P15b (sección 8). |
| 2026-12-22 | P5 | Resuelta | — | Árbol de recursos: catálogo del usuario (`docs/catalogo_economia_espacial_reparado.ods`) + decisiones de mercado, energía, producción y carbono. Abre P5b–P5f y P6c. "Influencia" de control pasa a llamarse "poder político". |
| 2026-12-22 | 4.1, 4.6a, P5b | Hechos | — | Catálogo de economía en la base de datos con las correcciones de P5b (63 recursos, 45 recetas, 17 edificios, 18 grupos de mercado) y herramienta para consultarlo y editarlo (Economía → Recursos y recetas). 461 tests en verde. 4.6b (equilibrio) espera a P5c. |
