# Reestructuración modular de Fallen Empire

Evaluación y plan por pasos (21-12-2026, sobre `32ed131` 0.0.3f). **Documento vivo**: al terminar un paso se marca
`[x]` y se apunta el commit. Para retomar, ver [Cómo retomar](#cómo-retomar).

Objetivo: que cambiar una mecánica obligue a abrir **un solo paquete** y que añadir una misión, un arma o una fase de
combate no toque diez archivos. Sin cambiar el comportamiento del juego: cada paso es una refactorización pura,
comprobada por tests.

---

## 1. Evaluación

### 1.1 Cifras

- 196 clases en `main` (≈17 600 líneas Java) y 77 en `test` (≈7 800). Plantillas: ≈5 400 líneas, de ellas ≈1 900
  de CSS y ≈1 700 de JS embebidos.
- Siete archivos concentran un tercio del código:

| Archivo | Líneas | Qué mezcla |
|---|---|---|
| `battle/config/SeederBattleCatalog` | 2359 | datos iniciales + ~80 pasos `ensure*` históricos en orden cronológico |
| `battle/combat/CombatEngine` | 1959 | 10 subsistemas: firmas, sensores e inteligencia, rastreo, fijación, disparo, misiles, daño, servicio, munición, fin, desenlace de misiones |
| `battle/services/BattleViewService` | 1862 | vista entera; `getView` tiene ≈350 líneas; opciones de orden, tarjetas enemigas, armas, fichas, etiquetas |
| `admin/AdminCatalogService` | 1259 | equilibrio, matrices, simuladores, equipamiento y los textos de la pestaña Mecánicas (`mechanics()`, ≈450 líneas) |
| `battle/maneuvers/StackManeuvers` | 848 | ≈70 funciones estáticas de 6 temas: movimiento, marcha, postquemadores/combustible, retirada, ciclo de misión, división/fusión |
| `admin/AdminEditService` | 708 | definición de campos editables de 3 entidades + parseo y validación |
| `battle/maneuvers/OrderExecutionService` | 642 | aplicar órdenes, misiones, enfriamientos, copia/fusión de visibilidad y fijaciones |

### 1.2 Problemas

1. **Paquetes por capa técnica, no por mecánica.** `battle/entities` (47 clases), `battle/repository` (24) y
   `battle/services` (11) mezclan todas las mecánicas. Tocar, p. ej., los sensores obliga a abrir `entities`
   (SensorMode/Power/Sweep), `combat` (IntelFormulas, SensorProfile, CombatEngine), `services` (BattleOrderService,
   BattleViewService), `config` (seeder) y `admin` (mechanics, edición).
2. **Ciclos de dependencia entre paquetes**:
   - `combat ↔ maneuvers`: `FireControl` y `CombatEngine` usan `Bombing`/`Reconnaissance`/`StackManeuvers`, y
     estas usan `FireControl`, `Ammo`, `Fuel`, `EmergencyManeuvers`, `IntelLevel`.
   - `combat ↔ objective`: `ZoneControl` usa `CombatEngine`; `CombatEngine` usa `ObjectiveControl`.
   - `orders ↔ maneuvers` (`KnownContacts`, `OrderValidator` ↔ `OrderExecutionService`).
   - `entities → combat` (`BattleStack` importa `Ammo`) y `entities → objective` (`Battle`, `BattleSide`, `Game`,
     `GameType` importan `ObjectiveSettings`/`ObjectiveRules`).
   - `report → services` (`TickInput` y `MissionsSection` usan `services.BattleTurnLogData.OrderLine`;
     `BattleTurnService` pasa al informe `BattleViewService.objectiveZoneName`).
3. **Misiones repartidas.** La lógica de cada misión está en ~10 sitios: `FireControl`, `CombatEngine.resolve`
   (desenlace), `TurnReport` (5 listas de ids: fallidas, canceladas, postquemadores, detectadas, impactos),
   `BattleTurnService` (un bloque por lista), `OrderValidator`, `KnownContacts`, `OrderExecutionService`,
   `BattleViewService` (`reconnaissanceFacts`, `bombingFacts`), `AdminCatalogService` (`bombingSection`) y el seeder.
4. **Motor de turno monolítico.** `BattleTurnService.resolveTurn` (≈180 líneas) hace las 7 etapas en línea y el
   servicio tiene 19 dependencias. `TurnReport` tiene 15 parámetros posicionales.
5. **Entidad dios `BattleStack`**: ≈37 campos de 7 ámbitos (posición, misión, sensores, propulsión, tácticas,
   objetivo de tiro, estado de combate) y 107 métodos públicos.
6. **Documentación de mecánicas lejos de su código**: `AdminCatalogService.mechanics()` redacta todas las
   secciones; al cambiar una mecánica hay que acordarse de ir allí.
7. **Seeder acumulativo**: una BD vacía ejecuta los `seed*` originales y luego ~80 migraciones encadenadas. Los datos
   de catálogo van en `Object[]`/`double[]` con posiciones mágicas (`WEAPON_PROFILES`, `LOADOUT_REBALANCE`…).
8. **Front embebido**: CSS y JS dentro de `battle.html`, `admin.html`, `battle_cards.html`, `battle-ready.html` y
   `battle_report.html`. (Buena noticia: los scripts no usan expresiones Thymeleaf en línea, así que extraerlos es
   mecánico.)
9. **Huecos de tests**: el motor de combate está bien cubierto, pero no hay red para `BattleViewService`,
   `BattleTurnService` (depende de repositorios) ni el seeder. No hay test de "huella" que garantice que una
   refactorización no cambia el resultado de una batalla.

### 1.3 Lo que ya está bien (conservar)

- `CombatEngine.resolve` es puro (sin repositorios) y determinista: permite tests de huella.
- Fórmulas ya separadas: `CombatFormulas`, `IntelFormulas`, `TrackingFormulas`, `Ammo`, `Fuel`, `Countermeasures`,
  `StatResolver`, `EmissionFormulas`.
- `orders/`, `objective/` y `report/` ya están partidos en piezas con una que las junta.
- Todas las entidades tienen `@Table` explícito → **mover entidades de paquete no cambia el esquema**.
- Tests unitarios puros con `CombatFixtures`.

---

## 2. Catálogo de motores y mecánicas

**Motor** = orquestador que ejecuta una etapa en orden fijo y no contiene fórmulas. **Mecánica** = regla del juego
con sus constantes, fórmulas puras y estado propio. Columna "Destino" = paquete objetivo (sección 3).

### 2.1 Motores

| Motor | Hoy | Etapas | Destino |
|---|---|---|---|
| Reloj y tick de partida | `Game`, `GameTickScheduler` → `GameTickService` → `GameTickProcessor` | arrancar partidas, procesar vencidos | `game/tick` (sin cambios grandes) |
| Turno de batalla | `BattleTurnService.resolveTurn` | estrategias → tácticas y velocidad → órdenes → ejecución (refuerzos, maniobras) → combate → persistencia → secuelas de misiones → reloj → informe | `battle/turn` (`TurnPipeline` + un `TurnStep` por etapa) |
| Combate | `CombatEngine.resolve` | munición inicial → inteligencia → rastreo y fijación → disparo → defensa antimisil → daño → post-turno (escudos) → servicio → recarga → objetivo → fin → desenlace de misiones → informe | `battle/combat` (orquestador) + fases en las mecánicas |
| Órdenes | `OrderResolver`, `OrderValidator`, `OrderContext` | pedida → predeterminada → azar válido → HOLD | `battle/orders` |
| Ejecución de órdenes | `OrderExecutionService` | refuerzos, divisiones, lanzar misión, retirada, enfriamientos | `battle/orders/execution` |
| Objetivo | `ObjectiveControl` | control de zona, captura, moral | `battle/objective` |
| Informe | `RoundReportBuilder` + `*Section` | avisos, balance, hechos clave, combate, misiones | `battle/report` |
| Vista | `BattleViewService`, `GroupPanelBuilder` | ensamblar `BattleView` | `battle/view` |
| Simuladores | `WeaponSimulator`, `ShipDuelSimulator`, `FireSchedule` | herramienta | `admin/simulators` |

### 2.2 Mecánicas

| Mecánica | Código actual | Destino |
|---|---|---|
| Tiempo (tick, ronda, fase, UT) | `BattleRules` | `battle/core` |
| Zonas y geometría | `BattleRules.ZONE_WIDTHS`, `depth`, `ZoneGeometry`, `BattleZone` | `battle/core/zones` |
| Movimiento y viaje | `StackManeuvers` (position, zoneAt, traveling, heading, positionAt, advance) | `battle/mechanics/movement` |
| Marcha y velocidad | `StackManeuvers` (throttle*, speed, missionSpeed, currentSpeed) | `battle/mechanics/movement` |
| Propulsión: combustible y postquemadores | `Fuel`, `StackManeuvers` (afterburner*, burnFuel, retime) | `battle/mechanics/propulsion` |
| Maniobras de emergencia | `EmergencyManeuvers`, `StackManeuvers.emergencyManeuversWanted` | `battle/mechanics/propulsion` |
| Retirada | `StackManeuvers` (retreat*, withdrawSpeed, fallbackZone), penalización en `OrderExecutionService` | `battle/missions/common` |
| Firmas y emisiones | `SignatureScale`, `EmissionFormulas`, `EmissionType`, `CombatEngine` (baseGroupSignature, radarSignature, thermal/electronicEmission, physical/impactSignature, evasion) | `battle/mechanics/signature` |
| Sensores (radar + pasivo) | `SensorProfile`, `SensorMode/Power/Sweep`, `IntelChannel`, `CombatEngine.sensorPower` | `battle/mechanics/sensors` |
| Inteligencia | `IntelFormulas`, `IntelLevel`, `IntelSignals`, `BattleVisibility`, `CombatEngine` (updateIntel, observers, intelReading, ZoneMass, pulse) | `battle/mechanics/intel` |
| Memoria de contactos y fantasmas | `ContactMemory`, `BattleContact`, `BattleGhost`, `GroupNames.enemy`, `BattleTurnService.recordContacts/updateGhosts` | `battle/mechanics/intel/contacts` |
| Rastreo (computadora de tiro) | `TrackingFormulas`, `TrackingChannel`, `BattleAcquisition`, `CombatEngine` (updateTracking…pinnedTarget) | `battle/mechanics/tracking` |
| Fijación de arma | `CombatEngine.updateWeaponLock`, `trackReady`, `spendWeaponLock` | `battle/mechanics/tracking` |
| Elección de blanco | `CombatEngine` (pickTarget, mostDamage, strikeObjective, principalTarget, canAttack), `priorityTargetId` | `battle/mechanics/gunnery` |
| Puntería e impacto | `CombatFormulas.hitChance`, `CombatEngine.hitChance` | `battle/mechanics/gunnery` |
| Daño, escudo y blindaje | `CombatFormulas`, `CombatEngine` (applyDamage, regenerateShield, armorFactor, impactValue) | `battle/mechanics/damage` |
| Misiles: interceptación y bengalas | `Countermeasures`, `CombatEngine` (escortsOf, interceptSlot, missileStopped, flared) | `battle/mechanics/missiles` |
| Munición y suministros | `Ammo`, `CombatEngine` (initAmmo, reloadAll) | `battle/mechanics/ammo` |
| Servicio: reparación, reabastecimiento, repostaje | `CombatEngine` (service…repairPool), `ServicePriority` | `battle/mechanics/service` |
| Bloqueo de armas | `FireControl` | `battle/missions` (lo deciden las misiones) |
| Modificadores | `StatResolver`, `ModifierSpec/Stat/Operation/Source`, `BattleActiveModifier` | `battle/mechanics/modifiers` |
| Estrategias | `BattleStrategyService`, `StrategyType*` | `battle/mechanics/strategy` |
| Tácticas | `BattleTacticService`, `Tactic*` | `battle/mechanics/tactics` |
| Órdenes de movimiento y de grupo | `OrderType`, `OrderCategory`, `SplitRules`, `StackManeuvers.split/merge` | `battle/orders` |
| Misiones: reglas comunes | `MissionControls`, `MissionPhase`, `MissionOutcome`, cancelar/fracasar | `battle/missions/common` |
| Misión de patrulla | códigos `PATROL` en vista e iconos | `battle/missions/patrol` |
| Misión de reconocimiento | `Reconnaissance` + trozos en FireControl, KnownContacts, OrderValidator, vista, admin | `battle/missions/reconnaissance` |
| Misión de bombardeo | `Bombing` + trozos en FireControl, CombatEngine, vista, admin | `battle/missions/bombing` |
| Misión de reabastecimiento | `"RESUPPLY"` en CombatEngine | `battle/missions/resupply` |
| Objetivo: control, captura, moral | `objective/*` | `battle/objective` |
| Fin de batalla | `CombatEngine` (checkEnd, turnLimitOutcome, lossReason), `BattleEndReason` | `battle/objective/end` |
| Series al mejor de 5 | `BattleSeriesService` | `game/series` |
| Valor y componentes de nave | `ShipValue`, `ShipComponents` | `battle/catalog/balance` |
| Indicativos de grupo | `GroupNames` | `battle/core` |

---

## 3. Estructura objetivo

```
com.microgames.fallenempire
├─ app/            FallenEmpireApplication, ServletInitializer, config/ (Security, Scheduling, GlobalModelAdvice, PublicUrls)
├─ platform/       security/, player/, presence/, broadcast/, util/   (infraestructura compartida con la web)
├─ game/           entities, repository, clock/, tick/, series/, deletion/, web/ (GameController, HomeController)
├─ battle/
│  ├─ core/        Battle, BattleSide, BattleStack (+ @Embeddable), BattleRules, ZoneGeometry, GroupNames, sus repositorios
│  ├─ catalog/     ShipClass, Weapon, Equipment, OrderType…, repositorios, balance/ (ShipValue, ShipComponents, SignatureScale)
│  │  └─ seed/     CatalogBaseline (datos actuales, declarativos) + migrations/ (ensure* por versión)
│  ├─ turn/        TurnPipeline, TurnContext, steps/
│  ├─ combat/      CombatEngine (orquestador), CombatState, CombatContext, CombatPhase, TurnReport
│  ├─ mechanics/   una carpeta por mecánica: fórmulas puras + constantes + fase de combate + MechanicDoc
│  │  ├─ signature/ sensors/ intel/ engagement/ tracking/ gunnery/ damage/ missiles/ ammo/ service/
│  │  └─ movement/ propulsion/ modifiers/ strategy/ tactics/
│  ├─ missions/    Mission (interfaz), MissionRegistry, common/, patrol/, reconnaissance/, bombing/, resupply/
│  ├─ orders/      resolución, validación, execution/
│  ├─ objective/   control, captura, moral, end/
│  ├─ report/      sin cambios grandes
│  └─ view/        BattleViewAssembler + builders/, dto/, web/ (BattleController)
└─ admin/          balance/, simulators/, edit/, mechanics/ (recolecta los MechanicDoc), samples/
```

Reglas de dependencia (las comprueba el paso 9.3):
- `mechanics/*` solo dependen de `core`, `catalog` y de otras mecánicas de nivel igual o más bajo: sensors (0) →
  movement y propulsion (1, se consultan entre sí) → signature (2) → intel (3) → engagement (4) → tracking (5) →
  missiles (6) → gunnery (7) → damage (8) → ammo, command, service (9). Nunca de `turn`, `view`, `admin` ni
  repositorios. (Corregido en 9.3: la firma usa la potencia de sensores y la marcha, así que va por encima de ellas.)
- `missions/*` dependen de `mechanics` y `core`; las mecánicas preguntan a las misiones solo a través de la interfaz
  `Mission` (registro), nunca por la clase concreta.
- `combat` y `turn` son orquestadores: juntan fases, no tienen fórmulas.
- `view`, `report` y `admin` solo leen; solo los usan ellos mismos y quien los monta o los sirve (`services`, `turn`,
  `controllers`).
- Las misiones concretas (`missions/<misión>`) no se importan entre sí.

---

## 4. Reglas para cada paso

1. **Refactorización pura**: no cambiar valores, fórmulas, orden de iteración ni el orden de las llamadas al `Random`.
2. Antes y después: `./mvnw test` en verde y **huella de batalla idéntica** (paso 0.1).
3. **Cada clase nueva nace en su paquete destino** (sección 3), aunque el resto se mueva después (fase 9).
4. No renombrar campos de `RoundReport` ni de sus records: se guarda como JSON en `fe_battle_turn_log`
   (`summaryAttacker/Defender`) y se vuelve a leer; los informes viejos dejarían de leerse. El JSON en bruto
   (`summary` = `BattleTurnLogData` con el `TurnReport`) hoy solo se escribe, nunca se lee: sus campos sí pueden
   cambiar. Mover de paquete es seguro (no se guarda la clase).
5. No cambiar nombres de columnas ni tablas. Si un paso toca una entidad, comparar `SHOW COLUMNS` antes y después.
6. Al terminar un paso: marcar `[x]` aquí, anotar en "Registro" y **proponer** el commit (solo se hace si se pide).
   Formato de commit: `<versión> - Reestructuracion: <paso>`.
7. Pasos de tamaño S/M caben en una sesión; los L están partidos en sub-pasos que se pueden cortar entre medias sin
   dejar el código roto (cada sub-paso compila y pasa tests).
8. Si tras mover clases un test falla con "Unresolved compilation problem" (mensaje del compilador de Eclipse),
   son clases que el IDE compiló a la vez en `target/`: `./mvnw clean test`. Mover paquetes siempre con `clean`.

---

## 5. Plan por pasos

### Fase 0 — Red de seguridad (imprescindible antes de nada)

- [x] **0.1 Test de huella del combate** (M). Hecho: `battle/combat/CombatGoldenTest` → huella
  `src/test/resources/golden/combat.txt`. 11 grupos de 7 clases, 83 ticks (cruza una ronda), gana el atacante por
  aniquilación; cubre las 10 armas, misiles con antiaéreo y bengalas, 48 reparaciones, munición agotada, bombardeo
  completo (ida, detectado, ataque, vuelta, fin) y reconocimiento fracasado (retirada y fin). Entre ticks imita lo puro
  de `BattleTurnService` (borrar destruidos, secuelas de misiones, `advance`) y mueve las líneas a mano cada 20 ticks.
  Decimales a 6 cifras. Comprobado: pasa dos veces y un cambio del 1 % en `ARMOR_AFFECTED_SHARE` lo rompe (línea 297).
  **Uso (todas las huellas)**: `./mvnw test -Dtest='*GoldenTest'`. Si falla, dice la primera línea distinta y deja
  la huella actual en `target/golden/<nombre>.actual.txt`. Solo si el cambio de resultado es querido: regenerar con
  `-Dgolden.update=true` (o borrando el archivo) y revisar el diff en git. **En la reestructuración nunca se regenera.**
  No cubre (por ahora): misión cancelada, postquemadores de regreso, impacto del torpedo sobre su objetivo,
  estrategias/tácticas/modificadores ni puntos de mando (cada 360 ticks).
- [x] **0.2 Huella de maniobras y órdenes** (S). Hecho: `battle/maneuvers/ManeuversGoldenTest` → huella
  `golden/maneuvers.txt` (≈4900 líneas). Parte 1: 216 situaciones (2 bandos × zonas 0/4/8 × 3 clases × 12 estados:
  libre, visto, sin combustible, enfriamiento, recibe refuerzo, PQ a mano, reconocimiento en ida/destino/vuelta,
  bombardeo en ida, replegándose, cancelado) × 20 variantes de orden → `OrderValidator` + `OrderResolver` + zonas
  ofrecidas; salen los 13 motivos de rechazo. Parte 2: 17 trayectorias tick a tick (avance con cada marcha, repliegues,
  emergencia, patrulla, reabastecimiento, reconocimiento completo/cancelado/fracasado/detectado, bombardeo
  detectado/retirado, retirada del avance, PQ hasta agotar combustible). Parte 3: dividir y unir. Comprobado: un
  cambio en `Fuel.BURN_PER_TICK` la rompe. El código común de las huellas está en `testsupport/GoldenFiles`
  (`CombatGoldenTest` ya lo usa; su huella no cambió).
- [x] **0.3 Huella del informe** (S). Hecho: `battle/report/ReportGoldenTest` → huella `golden/report.txt`. La batalla
  de 0.1 se sacó a `battle/combat/GoldenBattle` (pública, con `run(listener)` que entrega cada tick grupos, naves antes,
  misiones, sucesos de maniobra y órdenes; la huella del combate no cambió). Cada tick se suma al informe de su ronda
  para los dos bandos como en `BattleTurnService` (con `reportStacks` replicado); se vuelcan los UT nuevos y avisos
  vigentes por tick y el JSON guardado al cerrar cada ronda (2 rondas). Comprueba además que
  `RoundReportJson.read(write(r))` devuelve lo mismo (regla 4). Comprobado: un cambio en
  `BalanceSection.CRITICAL_HULL` la rompe.
- [x] **0.4 Línea base** (S). 405 tests en verde, `./mvnw test` ≈ 9 s (21-12-2026, con la huella 0.1).

### Fase 1 — Front fuera de las plantillas (riesgo bajo, independiente)

- [x] **1.1 CSS** (M). Hecho: 9 archivos en `static/css/` (`battle-cards`, `group-panel`, `battle-report`, `battle`,
  `admin`, `battle-ready`, `game`, `games`, `fe-common`), cada uno con una línea de cabecera. Extraídos por número de
  línea y verificado que el contenido es idéntico; cada `<style>` se cambió por su `<link th:href="@{/css/…}">` en el
  mismo sitio (mismo orden de cascada). En `fe_fr.html` solo queda en línea el `:root` del tema (es dinámico). No había
  `url(...)` ni sintaxis de Thymeleaf dentro del CSS. Se quitaron los fragmentos `cardStyles`, `groupPanelStyles` y
  `reportStyles` (no los usaba nada más).
- [x] **1.2 JS** (M). Hecho: 11 archivos en `static/js/` (`group-panel`, `battle`, `battle-series-wait`, `admin-duel`,
  `admin-simulator`, `admin-cards-lab`, `battle-ready`, `game-new`, `game`, `game-lobby-wait`, `games-delete`), mismo
  método y verificación. `<script th:src>` sin `defer` en el mismo sitio (se ejecutan en el mismo momento); los dos con
  `th:if` lo conservan. Los scripts no leían nada de Thymeleaf. Se quitó el fragmento `groupPanelScript`.
  CLAUDE.md: añadida la regla "CSS y JS en static, nunca en las plantillas".
  **Pendiente: revisión visual** (`docs/revisiones-pendientes.txt`, n.º 2).
- [ ] **1.3 Huella del contenido en las URL de CSS y JS** (S, **opcional, pedir permiso**). Al estar en archivos, el
  navegador puede usar una versión vieja tras actualizar el servidor (ya pasaba con `fe-bar.css`). Arreglo estándar:
  `spring.web.resources.chain.strategy.content.enabled=true` y `...content.paths=/css/**,/js/**` en
  `application.properties` (Thymeleaf reescribe `@{/css/x.css}` a `/css/x-<hash>.css`). Hay que arrancar la app para
  comprobarlo (toca la BD local y el tick), así que se hace solo si el usuario lo aprueba.

### Fase 2 — Romper ciclos pequeños

- [x] **2.1** (S) `BattleViewService.objectiveZoneName` y `objectiveText` → `objective/ObjectiveTexts`;
  `BattleTurnLogData` → `report/` (o `turn/`): `report` deja de depender de `services`.
  Hecho: `objective/ObjectiveTexts` (`zoneName`, `text`); `shortName`/`viewerZoneName` → `rules/ZoneNames`
  (`shortName`, `forViewer`; irá a `core` en la fase 9); `BattleTurnLogData` → `report/`; test
  `ViewerZoneNameTest` → `rules/ZoneNamesTest`.
- [x] **2.2** (S) `BattleStack` deja de importar `Ammo`. Ya estaba cumplido (solo lo nombra un comentario); sin cambios.
- [x] **2.3** (S) `ObjectiveSettings`/`ObjectiveRules` → `battle/core` (primer habitante del paquete; el `@Embeddable`
  no depende del paquete: mismas columnas, sin `@EntityScan` que lo limite). Las entidades ya no importan `objective`.
- [x] **2.4** (S) `ZoneControl` deja de usar `CombatEngine`. Solo usaba `baseGroupSignature`, así que se adelantó el
  3.2 (ver abajo). Ni `objective` ni `entities` importan ya `CombatEngine` (solo lo nombran comentarios).

### Fase 3 — Partir `CombatEngine` en fases (L; huella idéntica tras cada sub-paso)

Diseño: `CombatContext` (st, cat, stats, links, rng y acumuladores: volleys, dealt, losses, repairs…) y
`interface CombatPhase { void run(CombatContext ctx); }`. `CombatEngine.resolve` queda como lista ordenada de fases
+ ensamblado del informe (≈100 líneas). Cada fase vive en su mecánica.

- [x] **3.1** (S) `Links` → `combat/CombatLinks` (público: las fases irán a `mechanics/*`). `combat/CombatContext`
  (record: `st`, `cat`, `stats`, `links`, `rng`; `CombatContext.of`). Hecho: `resolve` crea el contexto y las fases de
  primer nivel (`initAmmo`, inteligencia, rastreo, `fire`, `applyDamage`, `postTurn`, `service`, `reloadAll`,
  `checkEnd`) lo reciben y desempaquetan al principio. **Los métodos internos siguen con `(st, cat, stats, links)`**:
  se pasan al contexto cuando se mueve su fase (3.3 en adelante), para que cada paso sea pequeño.
- [x] **3.2** (M) Firmas y emisiones estáticas → `mechanics/signature/Signatures`; `sensorPower` →
  `mechanics/sensors/SensorPowerFormula.effective`. Hecho junto con el 2.4: `baseGroupSignature`, `radarSignature`,
  `thermalEmission`, `electronicEmission` (las dos), `physicalSignature`, `impactSignature` y `transitFactor`
  (privada). Sin delegados: los pocos llamadores (vista, herramienta, `ZoneControl`, 2 tests) usan las clases nuevas.
  **`evasion` se queda en `CombatEngine`**: no es firma, irá con la fase de disparo (3.5).
- [x] **3.3** (M) Inteligencia → `mechanics/intel/`. Hecho en tres piezas: `IntelPhase` (`run` = el antiguo
  `updateIntel`, `recordSignals`, `gatherer`, `observers`, `intelTarget`, `IntelReading`/`intelReading`,
  `leadChannel`, `frequencyOf`), `ZoneMass` y `FirePulse` (`run` = el antiguo `pulse`, `pulseTarget`). `FirePulse`
  recibe `FirePulse.Shot` (tirador, arma, disparos), no la `Volley` privada del motor: `CombatEngine.shotsOf` la
  convierte en el mismo orden. `canEngage` se queda en el motor (lo usan rastreo y disparo; irá con ellos).
  `CombatEngine`: 1821 → 1579 líneas.
- [x] **3.4** (M) Rastreo y fijación → `mechanics/tracking/TrackingPhase` (`run` = el antiguo `updateTracking`, el
  pool de pistas, `updateWeaponLock`, `pinnedTarget`, `missionTarget`; públicos `trackReady` y `trackRate`).
  Lo que comparten rastreo y disparo va a una capa nueva por debajo de los dos, **`mechanics/engagement/`**:
  `Engagement` (`canEngage`, `trackable`, `distance`, `NO_REACH_LIMIT`) y `HitModel` (`hitChance`, `impactValue`,
  `evasion`, `expectedDamage`). Así el rastreo no depende del disparo (orden de capas: intel → engagement →
  tracking → gunnery). `distance` pierde el parámetro `cat`, que no usaba. Los métodos siguen con parámetros
  sueltos (`st, cat, stats, links`); pasarlos a `CombatContext` queda para cuando el disparo también esté fuera.
  `CombatEngine`: 1579 → 1078 líneas.
- [x] **3.5** (M) Disparo → `mechanics/gunnery/`: `FirePhase` (`run` = el antiguo `fire`, `fireTasks`, `shoot`,
  `weaponReady`, `fireOrder`, `FireTask`, `spendWeaponLock`, `baseDamage`, `armorFactor`, `shotsOf`; llama a
  `FirePulse` al final, como antes), `TargetSelection` (`pickTarget`, `strikeObjective`, `mostDamage`,
  `principalTarget`, `canAttack`) y `Volley` (record público: lo usan el daño y el informe, que siguen en el motor).
  `hitChance` ya estaba en `engagement/HitModel` (3.4).
- [x] **3.6** (S) Defensa antimisil → `mechanics/missiles/MissileDefense` (`escortsOf`, `interceptSlot`,
  `baseInterceptCapacity`, `missileStopped`, `flared`, enum `MissileStop`). Hecho junto con el 3.5 (el disparo la
  llama en cada misil). Capas: tracking → missiles → gunnery → damage. `CombatEngine`: 1078 → 662 líneas.
- [x] **3.7** (M) Daño → `mechanics/damage/`: `DamagePhase` (`run` = el antiguo `applyDamage`), `VirtualGroup` (naves
  en memoria) y `ShieldRegeneration` (`regenerate`). Los puntos de mando por ronda → `mechanics/command/CommandPoints`.
  `postTurn` se queda en el motor, solo llamando a las dos. `armorFactor` e `impactValue` ya se movieron (3.4/3.5).
  `CombatState.destroy` pasa a público.
- [x] **3.8** (M) Servicio → `mechanics/service/`: `ServicePhase` (`run`, bahías, a quién atiende, combustible,
  `servicePriority`), `Repair` (casco y escudo) y `Resupply` (munición, `requestsResupply`, `ammoShare` y
  `RESUPPLY_ORDER_CODE`, que usan el seeder, los iconos de órdenes y la huella de maniobras). `Ammo.EPS` y
  `Fuel.EPS` pasan a públicos.
- [x] **3.9** (S) Munición → `mechanics/ammo/AmmoPhase` (`init`, `reload`); fin de batalla →
  `objective/end/BattleEnd` (`check`, `Outcome`, `shipsOf` público: lo usa también el informe).
- [x] **3.10** (S) `combat/TurnReportAssembler` (solo lee) + `mechanics/gunnery/AttackMarks` (marca a los atacados) +
  `missions/MissionOutcomes` (reconocimiento, bombardeo detectado y torpedo lanzado; las dos `outcome` son puras,
  así que separarlas del montaje no cambia nada). Javadoc de `CombatEngine` reescrito con la lista de fases (el
  anterior hablaba de una variación de ±10 % por andanada, que ya no existe). **`CombatEngine`: 1959 → 80 líneas.**
  Decisión: **sin interfaz común `CombatPhase`**. Las fases tienen entradas y salidas distintas (el disparo
  devuelve andanadas, el daño las recibe, el servicio devuelve reparaciones…); forzar una interfaz obligaría a
  meter acumuladores mutables en el contexto sin ganar nada. El motor ya es la lista ordenada de fases.
- [x] **3.11** (S, opcional) Pasar a `CombatContext` los métodos internos de las fases que aún reciben
  `(st, cat, stats, links)` sueltos (`Engagement.trackable`, `HitModel.expectedDamage`, `TargetSelection`,
  `MissileDefense`…). Solo limpieza; hacerlo si molesta al tocar esas fases.
  *Hecho (2026-12-22, al final):* `Engagement.trackable`, `HitModel.expectedDamage`, `TargetSelection`
  (`pickTarget`, `mostDamage`, `canAttack`), `TrackingPhase` (`updateTracks`, `updateWeaponLock`, `trackReady`; su
  `TrackContext` guarda el `CombatContext`) y `FirePhase` (`fireTasks`, `shoot`) reciben el contexto. Se quedan con
  parámetros sueltos las que solo usan una o dos piezas (`MissileDefense`, `ServicePhase.readyBays`, `HitModel.hitChance`).

### Fase 4 — Misiones como módulos (L)

- [x] **4.1** (M) `missions/Mission` (ganchos con valor por defecto, el de un grupo sin misión: `weaponsLocked`,
  `weaponLocked`, `returnsFire`, `keepsTracking`, `controlsLocked`, `afterburnersAllowed`, `sensorMode`,
  `sensorPower`, `sensorSweep`, `cancelPenalized`) y `MissionRegistry` (lista fija `ALL`, sin Spring; la misión
  sale del `OrderBehavior` de `BattleStack.missionOrder`, como hacían `Reconnaissance.is` y `Bombing.is`; `NONE` si
  no hay). `ReconnaissanceMission` y `BombingMission` implementan los ganchos llamando a las reglas que ya había.
  `FireControl` y `MissionControls` preguntan al registro. La regla común escondida en el reconocimiento ("misión
  cancelada: controles fijados y armas bloqueadas, salvo el bombardeo") → `missions/common/MissionRules`
  (`cancelledPenalized`, `cancelledWithoutPenalty`, sensores de la vuelta cancelada). Equivalencia comprobada caso a
  caso antes de cambiar (las fases de misión son excluyentes) y por las huellas. Borrados de `Reconnaissance`
  `controlsLocked`, `sensorMode` y `sensorPower` (solo los usaba su test, que ahora prueba `MissionControls`).
  Ganchos que el plan proponía y aún no hacen falta (`validate`, `onLaunch`, `afterCombat`, `facts`, `doc`): se
  añaden cuando se mueva lo suyo (4.3, 4.4, fase 10), para no dejar ganchos vacíos sin usar.
- [x] **4.2** (M) `Reconnaissance` → `missions/reconnaissance/`, `Bombing` → `missions/bombing/`, `MissionControls` y
  `FireControl` → `missions/common/`. `StackManeuvers.throttle`, `OrderExecutionService` (vuelta sin enfriamiento)
  y `Reconnaissance.outcome` usan `MissionRules` en vez de preguntar "¿es bombardeo?": el reconocimiento ya no
  depende del bombardeo.
  **Queda** (se hace al tocar cada sitio): comprobaciones por tipo de misión en `StackManeuvers` (marcha, estado al
  llegar), `OrderExecutionService` (Retirada del bombardeo → suceso `BOMBING_CANCELLED`, vuelta, `startReturn`),
  `OrderValidator`, `BattleOrderService` y `BattleViewService`. Ciclo temporal `maneuvers` ↔ `missions`
  (`StackManeuvers` usa las misiones y ellas usan `StackManeuvers`); se rompe al partir `StackManeuvers` (fase 5).
- [x] ~~**4.3**~~ **DESCARTADO tal como estaba** (`TurnReport` con `List<MissionEvent>` y un `switch` único). Motivos:
  (1) la huella del combate imprime `TurnReport.toString()`, así que cambiar sus campos obliga a regenerarla, y eso
  lo prohíbe la regla 2; (2) `TurnReport` va dentro del resumen JSON que se guarda (`BattleTurnLogData`);
  (3) `BattleTurnService` aplica los resultados **por tipo y en orden fijo** (fracasos → cancelaciones →
  postquemadores → detecciones → torpedos), y un `switch` grupo a grupo cambiaría el orden de los sucesos de
  maniobra que lee el informe. Lo que tenía de bueno se hace en la fase 6: ese bloque ("secuelas de misiones")
  pasa a ser un `TurnStep` propio, con el mismo orden. `MissionOutcomes` (3.10) ya agrupa las cinco listas.
- [ ] ~~**4.4**~~ **APLAZADO a la fase 7** (textos de la misión en la vista y la herramienta; patrulla y
  reabastecimiento como `Mission` mínimas). Motivos: los textos usan `BattleView.Fact` y `turnsLabel` de la vista, y
  **la vista no tiene huella**: un cambio de texto por error no lo vería ningún test. Hacerlo en la fase 7 después
  de crear una huella de la vista (paso 7.0). Diseño: la misión da sus textos como datos neutros
  (`missions/MissionFact(label, value, note)`) y la vista los convierte; el formato de UT pasa a una utilidad
  común. Patrulla y reabastecimiento son `OrderBehavior.STANDARD`: el registro tendrá que buscarlas por código.
- Hecho cuando: añadir una misión nueva = una carpeta en `missions/` + registro + seeder.

### Fase 5 — `StackManeuvers` y `BattleStack`

- [x] **5.1** (M) Partir `StackManeuvers` en `mechanics/movement/Movement` (posición, viaje, `advance`),
  `mechanics/movement/Throttle` (marcha y velocidades), `mechanics/propulsion/Afterburners` (+ `Fuel`),
  `missions/common/Retreat`, `missions/common/MissionLifecycle` (start/cancel/finish), `orders/SplitMerge`.
  Sub-paso intermedio permitido: `StackManeuvers` como fachada que delega; quitarla al final.
  **Hecho así:** `StackManeuvers` ya no existe (sin fachada: se cambiaron todos los llamadores). `advance` y
  `finish` van con el ciclo de vida (`MissionLifecycle`, junto con `MissionOutcome`), no con `Movement`.
  `bombingDetected` pasó al bombardeo (`Bombing.onDetected`). `ZoneGeometry` pasó a `rules/` (con `BattleRules`)
  para que mecánicas y misiones no dependan de `maneuvers`; sus tests, a `rules/`. En `maneuvers/` quedan
  `OrderExecutionService` (5.3) y `ManeuverEvent`.
  **Queda para la fase 9:** las mecánicas consultan a las misiones (`FireControl`, `MissionControls`,
  `MissionRegistry`, `MissionLifecycle`, `Retreat`): es lo previsto (la misión decide, la mecánica pregunta), pero
  tres siguen nombrando una misión concreta: `TargetSelection`, `TrackingPhase` y `Throttle` usan `Bombing`.
  Pasarlas a `Mission` (objetivo de la misión, marcha de la misión) antes del test de arquitectura (9.3).
- [ ] ~~**5.2**~~ **APLAZADO (sección 6), saltar.** (M) `BattleStack` con `@Embeddable` y los **mismos nombres de campo** (mismas columnas):
  `SensorSettings` (sensorMode, sensorPower, sensorSweep, reconSensorMode), `PropulsionState` (fuel, afterburners,
  afterburnerFromTurn, emergencyManeuvers, throttle, missionThrottle), `MissionState` (missionOrder, missionPhase,
  missionTravelTurns, originZone, destinationZone, arrivesAtTurn, returnAtTurn, missionTargetId,
  missionDetectedAtTurn), `TacticState` (activeTactic, pendingTactic, tacticReadyAtTurn). Comparar `SHOW COLUMNS
  FROM fe_battle_stack` antes y después: ni una columna nueva. Mantener getters de `BattleStack` delegando al
  principio para no tocar 100 llamadores de golpe.
- [x] **5.3** (S) `OrderExecutionService`: copia/fusión de visibilidad, fijaciones y enfriamientos →
  `orders/execution/StackStateTransfer`; penalización de retirada → `missions/common/Retreat`.
  **Hecho así:** dos componentes en `orders/execution/`: `OrderCooldowns` (enfriamiento al terminar, pendiente al
  cancelar o fracasar, castigo de la retirada y su herencia al dividir y unir) y `StackStateTransfer` (`onSplit`,
  `onMerge`: enfriamientos, visibilidad, contactos y fijaciones, en el mismo orden que antes). El castigo no va a
  `Retreat` porque escribe en la base de datos y `Retreat` es puro; la constante sigue allí.
  `OrderExecutionService` pasa de 10 repositorios a 5 + los dos componentes. Este código no lo cubren las huellas
  (usa repositorios): se copió sin cambios, salvo juntar en `cooldownFor` la búsqueda repetida del enfriamiento.
  **Comprobar al arrancar** (anotado en revisiones-pendientes): dividir, reforzar, cancelar y retirarse en una
  partida local.

### Fase 6 — Motor de turno

- [x] **6.0** (M) Huella del turno: `BattleTurnService.resolveDueTurns` real sobre `FakeRepository` (como
  `ViewGoldenTest`), con la batalla de `GoldenBattle` y órdenes de jugador en algunos ticks (dividir, reforzar,
  cancelar, retirada). Volcar por tick lo que se guarda: grupos, enfriamientos, visibilidad, fijaciones, contactos,
  fantasmas e informe. Protege el 6.1 y cubre de paso lo de 5.3, 6.2 y 6.3 (no el arranque de Spring ni la BD).
  Va antes del 6.1.
  **Hecho así:** `services/TurnGoldenTest`: `resolveDueTurns` real con OrderPhase, OrderExecutionService (con
  OrderCooldowns y StackStateTransfer), CombatEngine, CombatPersistence y RoundReportWriter sobre tablas en memoria
  (`FakeRepository` + guardar/borrar, con borrado en cascada de lo que cuelga de un grupo). Guion: reconocimiento,
  bombardeo (rechazado dos veces, por inteligencia y por estar a la vista), avances, división, refuerzo, repliegue,
  retirada rechazada y retirada que cancela un avance (castigo de enfriamientos). Cada tick vuelca las filas
  cambiadas de todas las tablas (+ nueva, ~ campos que cambian, - borrada) y, al cerrar cada ronda, su informe.
  Termina en el tick 136 por aniquilación. Huella `golden/turn.txt` (~330 KB). Los embebidos sin `toString` se
  vuelcan campo a campo (con `@hash` la huella cambiaba entre ejecuciones). No cubre el arranque de Spring ni la
  BD real.
- [x] **6.1** (M) `TurnContext` (battle, turn, rng, sides, zonas, grupos, assignments, maneuvers, report…) y
  `interface TurnStep`. Etapas: `StrategyStep`, `TacticAndSpeedStep`, `OrderStep`, `ExecutionStep`, `CombatStep`,
  `PersistStep`, `MissionAftermathStep`, `ClockStep`, `ReportStep`. `resolveTurn` = recorrer la lista.
  **Hecho así:** en `battle/turn/`: `TurnContext` (lo fijo del turno y lo que deja cada etapa, campos del paquete),
  `TurnStep` y 9 etapas (@Component); `OrderPhase` pasó a ser `OrderStep`. `BattleTurnService` recibe las etapas por
  constructor y las pone en un `List.of` en orden fijo (no se deja el orden a Spring); queda en ~90 líneas y 12
  dependencias (3 repositorios + 9 etapas). `TurnGoldenTest` idéntica. CLAUDE.md actualizado.
- [x] **6.2** (S) `persistCombat`, `recordContacts`, `updateGhosts` → `turn/CombatPersistence`;
  `reportStacks` + escritura del `BattleTurnLog` → `report/RoundReportWriter`.
  **Hecho así:** `turn/CombatPersistence` (`recordContacts`, `persist`) y `report/RoundReportWriter`, con
  `snapshot` (lo que hay que tomar del combate antes de guardarlo: los destruidos pierden su visibilidad) y `write`.
  Mismo orden de lecturas y escrituras. `ReportGoldenTest` usa ahora el `reportStacks` real (antes tenía una
  copia) y la huella no cambió. `BattleTurnService` pasa de 536 a unas 330 líneas.
- [x] **6.3** (S) Agrupar repositorios en `turn/BattleStateStore` (cargar/guardar estado) para bajar las 19
  dependencias.
  **Hecho de otra forma:** un almacén genérico solo cambiaría de sitio las llamadas. En su lugar, la resolución de
  órdenes pasó a `turn/OrderPhase` (lee órdenes, enfriamientos, inteligencia, contactos y fantasmas y llama a
  `OrderResolver`), que ya es una etapa para el 6.1. `BattleTurnService`: de 19 dependencias a 15 y de 536 a 222
  líneas (con el 6.2).

### Fase 7 — Vista de batalla

- [x] **7.0** (S) Huella de la vista: `ViewGoldenTest` con la batalla de `GoldenBattle` volcando, en varios ticks y para
  los dos bandos, lo que construye `BattleViewService` sin BD (tarjetas, fichas de órdenes y misiones, objetivo).
  Si `getView` necesita repositorios, volcar las piezas puras (builders estáticos). Va antes del 7.1.
  **Hecho así:** `services/ViewGoldenTest` llama al `getView` real (atacante, defensor y espectador; ticks 1, 30 y
  el final) con los servicios reales que usa (órdenes, tácticas, estrategias, `GroupPanelBuilder`) sobre
  repositorios en memoria (`testsupport/FakeRepository`: proxy que responde por nombre de método y falla nombrando
  el que falte). Solo se sustituyen el plazo de órdenes (depende de la hora) y las fichas de jugador (tablas de la
  web). Huella `golden/view.txt` (~800 KB): un bloque igual a otro ya escrito sale como "= ruta". Sensible: un 1 %
  en el casco la rompe.
  **No cubre** (datos vacíos en el test): contactos recordados y fantasmas, informes de rondas, tácticas,
  estrategias, enfriamientos y modificadores. Si el 7.1 toca esas piezas, ampliar antes los datos del test (p. ej.
  contactos con `turn/CombatPersistence` sobre `FakeRepository`).
- [x] **7.1** (L) Partir `BattleViewService` en `view/builders/`: `OrderOptionsBuilder` (optionsFor, speedOptions,
  orderHint, retreatTargets, destinationTargets, reinforce/strikeCandidates), `EnemyCardBuilder` (enemyCard,
  ghostCard, enemyIntelDetails, cardGroups, enemyWeapons), `WeaponViewBuilder` (weaponsOf, trackViews, channelViews,
  targetChoices, ammo*, bestAim), `FactsBuilder` (weaponFacts, serviceFacts, orderFacts, statLabel, ranges),
  `StatusLabels` (statusKind/Label, missionLabel, throttleNote), `ZoneLabels` (viewerZoneName, shortName).
  `BattleViewAssembler.getView` solo junta. Sub-pasos: un builder por sesión.
  Nota (3.4): `BattleViewService.Aiming` copia `distance`, `trackRate` y `trackable` del motor (con
  `StackManeuvers.positionAt` y el mapa de inteligencia, no con `CombatState`). Al partir la vista, que use
  `Engagement`/`TrackingFormulas` donde la fórmula sea la misma, sin cambiar lo que se muestra.
  - [x] 7.1a Fichas: `battle/view/Facts` (orderFacts con los modificadores que da quien llama, misiones, armas,
    bahías, tabla de esquive, adquisición) y `battle/view/ViewText` (decimal, turnsLabel). Los builders van en
    `battle/view` sin subcarpeta `builders`. `BattleViewService.orderFacts(type)` se queda (lo usa `AdminCardSamples`)
    y delega. `GroupPanelBuilder` tiene otro `decimal` con BigDecimal: no se unen salvo que las huellas lo permitan.
  - [x] 7.1b Menú de órdenes: `battle/view/OrderOptions` (optionsFor, marchas, qué hará cada orden, candidatos a
    reforzar y objetivos de bombardeo, zonas de repliegue y destinos). No es un componente de Spring: lo crea
    `BattleViewService` con el validador y su `orderFacts`. `groupLabel` y `STRIKE_TARGET_KIND` se usan ya desde ahí
    (`AdminCardSamples`, `GroupPanelBuilder`).
  - [x] 7.1c Tarjetas enemigas: `battle/view/EnemyCards` (visibles, fantasmas, contactos de los sensores y su vista
    por grupo; lee las armas con la función que le da `BattleViewService`), `CardGroups` (agrupar y ordenar tarjetas)
    y `Gauges` (casco, escudo y nivel de inteligencia). `ShipIcons` pasa también a `battle/view`, para que la vista no
    dependa de `services`. `SensorContactsTest` y `ShipIconsTest` van a `test/.../view`; `EnemyIntelDetailsTest` se
    queda en `services` porque también prueba `BattleOrderService`.
  - [x] 7.1d Armas propias: `battle/view/WeaponViews` (estado de cada arma, munición, pistas de la computadora de tiro,
    canales y blancos elegibles; `Aiming` con la puntería) y `StackDetails` (datos de clase y tabla de sensores).
    Las fórmulas copiadas del motor no se han unido: las del motor piden `CombatState`/`CombatLinks`; la única diferencia
    real (la tarjeta no aplica REACH) va a `docs/revisiones-pendientes.txt` n.º 5.
  - [x] 7.1e Etiquetas: `battle/view/StatusLabels` (estado y su color, fase de la misión, orden dada, aviso de marcha)
    y `GroupControls` (modos de sensor y tácticas de la clase). `ZoneLabels` no hace falta: los nombres de zona ya
    están en `rules/ZoneNames` (2.1).
  - [x] 7.1f `getView` solo junta (unas 70 líneas): `load` lee todo en `battle/view/ViewScene` (record de solo
    lectura), `ownStackViews` monta las tarjetas propias con su menú y su tarjeta grande, `ZoneMap` el mapa por zonas y
    `Indicators` la cabecera (naves, detectados, resultado). `ZoneRulers` pasa también a `battle/view`. Las lecturas
    siguen en el mismo orden salvo el plazo de órdenes (hora), que ahora se pide tras la carga. Quedan en el servicio las
    piezas que leen repositorios (estrategia, ficha del jugador, fichas de órdenes) y `ownStackViews`, que pide tipos de
    orden, contexto y tácticas.
- [x] **7.2** (S) Tests unitarios de cada builder puro (no hay ninguno hoy). Hecho: `ViewTextTest`, `GaugesTest`,
  `StatusLabelsTest`, `CardGroupsTest`, `IndicatorsTest`, `FactsTest` (17 tests, con `view/ViewFixtures`). Las piezas
  con repositorios o mucho estado (`OrderOptions`, `EnemyCards`, `WeaponViews`, `ZoneMap`) las sigue cubriendo la huella
  de la vista.
- [x] **7.3** (S) `BattleView` (42 records en un archivo) → `view/dto/` agrupados por tarjeta/panel/orden.
  *Hecho (2026-12-22, al final):* cada record en su archivo dentro de `battle/dto` (40 archivos; sin mover de
  paquete). `BattleView` se queda con sus campos y `PlayerTag` (choca con `player/PlayerTag`). Las plantillas no
  cambian (leen campos, no tipos) y la huella de la vista escribe el nombre corto, que es el mismo: idéntica.
  **Aplazado al final** (decidido el 2026-12-21): mucho movimiento de imports y poco beneficio; hacerlo tras la fase 9.

### Fase 8 — Catálogo y seeder

- [x] **8.0** (S) Huella del seeder: `config/SeederGoldenTest` lo ejecuta sobre tablas en memoria
  (`testsupport/MemoryTable`, que entiende las consultas derivadas por nombre; `testsupport/EntityDump`) desde una BD
  vacía, vuelca el catálogo (`golden/seed.txt`, filas ordenadas sin su id) y lo vuelve a ejecutar hasta que no cambia,
  volcando lo que cambia en cada arranque. Encontró la revisión n.º 6 (dos arranques para estabilizarse). Límite: en
  memoria las entidades son las mismas instancias, así que un cambio sin `save` se vería aquí y no en la BD real.
  Pendiente opcional: que `TurnGoldenTest` use `MemoryTable` en vez de su `Table`.
- [x] **8.1** (M) Partir `SeederBattleCatalog`: `catalog/seed/CatalogBaseline` (los `seed*` de BD vacía) y
  `catalog/seed/migrations/` con los `ensure*` agrupados por mecánica (sensores, armas, misiones, estrategias,
  clases…) conservando **exactamente el mismo orden de ejecución** en un único runner.
  Hecho en `battle/config/seed/` (el paquete `catalog` llega en la fase 9): `SeederBattleCatalog` (solo el orden, unas
  130 líneas), `CatalogBaseline` y 13 clases `*Migrations` por tema, con métodos estáticos de paquete. `SignatureScale`
  va también a `seed` (solo la usa el seeder). Huella `seed.txt` idéntica. Se perdieron solo los separadores de sección
  y un comentario suelto sin constante.
- [x] **8.2** (S) Tablas `Object[]`/`double[]` (`WEAPON_PROFILES`, `LOADOUT_REBALANCE`…) → records con nombre.
  *Hecho:* las 18 tablas `Object[]`/`String[][]` (y los pares de modificadores de estrategia) son records con campos
  con nombre (`GenericSensor`, `FireControlProfile`, `LoadoutChange` + `Mount`, `Thruster`, `Propulsion`,
  `OrderPlacement`, `DodgeProfile`…), sin *casts*. Se conservan las colecciones (List sigue List, Map sigue Map) para
  no cambiar el orden de ejecución. Las bengalas (una sola fila) pasan a constantes. Las tablas de pares
  `{ anterior, nueva }` en `int[]`/`double[]` se quedan: ya son claras y no llevan *casts*.
- [ ] ~~**8.3**~~ **DESCARTADO (sección 6), saltar.** (M) Consolidar: si todas las BD (local y la del Tomcat) ya arrancaron con 0.0.3f, la
  baseline puede llevar los valores actuales y los `ensure*` antiguos se archivan (se borran del código; quedan en
  git). Antes: volcar el catálogo de cada BD y compararlo con lo que crearía la baseline en una BD vacía.

### Fase 9 — Mover lo que quede a la estructura objetivo

- [x] **9.0** (S) Las mecánicas dejan de nombrar el bombardeo (pendiente de 5.1): `Mission` gana `throttle`
  (marcha que fija la misión), `firesAtObjective` (dispara primero al objetivo) y `locksOnObjective` (la fijación de
  misiles y torpedos va al objetivo); `BombingMission` los responde con las reglas de `Bombing`. `Throttle`,
  `TargetSelection` y `TrackingPhase` preguntan a `MissionRegistry`. Mismo criterio (el registro elige por
  `OrderBehavior.BOMBING`, igual que `Bombing.is`); huellas idénticas.
- [~] **9.1** (M) Mover paquetes restantes (entities y repositories a su mecánica/núcleo/catálogo; `controllers` a
  `game/web` y `battle/view/web`; `config`, `security`, `player`, `presence`, `broadcast`, `util` a `app`/`platform`).
  Un commit por paquete. Con `@Table` explícito no cambia el esquema; comprobar que Spring sigue escaneando (todo
  cuelga de `com.microgames.fallenempire`).
  *Hecho en parte (9.1a):* las fórmulas de `combat/` que son de una sola mecánica pasan a ella: `IntelSignals` y
  `ContactMemory` → `mechanics/intel`, `TargetEstimate` → `engagement`, `Countermeasures` → `missiles`, `Fuel` y
  `EmergencyManeuvers` → `propulsion`, `EmissionFormulas` → `signature`, `Ammo` → `ammo` (nivel 0 en
  `ArchitectureTest`: la usan misiles, disparo y servicio). Se quedan en `combat/` como base común las que usan
  mecánicas de todos los niveles: `CombatFormulas`, `IntelFormulas`, `IntelLevel`, `TrackingFormulas`, `StatResolver`,
  `ActiveCombat`, `SensorProfile` (partirlas exigiría repartir funciones sueltas entre niveles).
  **Aplazado al final (con 7.3):** repartir `entities` y `repository` (71 archivos) entre núcleo, catálogo y mecánicas,
  y `config`/`security`/`player`/… a `app`/`platform`. Solo cambia imports en casi todo el proyecto y no hace el juego
  más fácil de modificar; con `ArchitectureTest` vigilando se puede hacer cuando convenga, un paquete por commit.
  *Descartado por ahora (2026-12-22):* al cerrar los demás aplazados se decide no hacerlo (lo más seguro: no mueve
  entidades JPA ni repositorios y no toca los imports de casi todo el proyecto). Si algún día molesta, se retoma por
  aquí, un paquete por commit, con las huellas y `ArchitectureTest` como red.
- [x] **9.2** (S) Tests a los mismos paquetes que su código.
  *Hecho:* `BombingTest`, `ReconnaissanceTest` y `MissionLifecycleTest` → `missions/<misión>` y `missions/common`;
  `AmmoTest`, `ContactMemoryTest` y `FuelTest`, con su clase (9.1a). Se quedan donde están los que prueban un
  comportamiento de varias piezas (`Combat*Test`, huellas) y `TargetEstimateTest` (usa `CombatFixtures`, que es del
  paquete de tests de `combat`).
- [x] **9.3** (S) Test de arquitectura sin dependencias nuevas: un test que lea los `import` de `src/main` y falle si
  se rompen las reglas de la sección 3 (casero, sin ArchUnit: sección 6).
  *Hecho (antes que 9.1, para que vigile los movimientos):* `src/test/java/.../ArchitectureTest.java`, 5 reglas:
  capas puras (`combat`, `mechanics`, `missions`, `objective`, `rules`) sin repositorios, servicios, turno, vista,
  informe, órdenes, `config`, `admin`, `controllers`, `game`, Spring Data ni JPA; niveles de las mecánicas
  (`MECHANIC_LEVEL`: una carpeta nueva necesita su nivel); las mecánicas solo ven `missions` (interfaz y registro) y
  `missions.common`; las misiones concretas no se importan entre sí; vista, `dto`, informe y `admin` solo los usan
  ellos y quien los monta. Comprobado: un import prohibido en `Throttle` y otro en `Signatures` lo rompen.
  *Hecho después (2026-12-22, aplazado 9.0b):* `MissionLifecycle` y `MissionOutcomes` ya no nombran `Bombing`
  ni `Reconnaissance`: nuevos ganchos de `Mission` (`locksControlsOnLaunch`, `playerControlledReturn`,
  `stealthyReturn`, `returnsInCombat`, `combatOutcome` → `MissionEvent`, `strikesWith`); la regla común "la misión
  cancelada con castigo fracasa si le disparan" pasa a `MissionOutcomes.event`. Nueva regla
  `commonMissionCodeAsksTheInterface`: solo `MissionRegistry` nombra misiones concretas (comprobado con un import en
  `MissionLifecycle`). Una misión nueva = su paquete + su `Mission` + una línea en `MissionRegistry.ALL`.
  También `OrderExecutionService` pregunta a `Mission` para empezar la vuelta (`startReturn`), la detección
  (`onDetected`), el resultado del ataque (`firesAtObjective`) y la cancelación sin castigo (`cancelPenalized`).
  Siguen nombrando misiones concretas, a propósito: el lanzamiento del bombardeo (necesita las armas de la clase,
  repositorio), `OrderValidator` (requisitos de cada misión: oculto, combustible, destinos), los textos de la vista
  (`Facts`, `OrderOptions`), `BattleOrderService` y el seeder. Pasarlos a `Mission` haría que las misiones
  dependieran de `orders` y de la vista; una misión nueva sí obliga a tocarlos.
  **Quedan fuera de las reglas:** `combat` ↔ `objective` se usan en los dos sentidos (fin de batalla); `CombatEngine` es `@Component` (sin
  repositorios: se admite).

### Fase 10 — Documentación de mecánicas junto a su código

- [x] **10.0** (S) Huella de la pestaña Mecánicas: `admin/MechanicsGoldenTest` (17 secciones con texto, reglas y
  pasos; `golden/mechanics.txt`).
- [x] **10.1** (M) `interface MechanicDoc { AdminView.Section section(); int order(); }`. Cada mecánica y misión
  tiene su `*Doc` (con los textos que hoy están en `AdminCatalogService.mechanics()`, leyendo sus constantes en vivo).
  `admin/mechanics/MechanicsCatalog` los recolecta en orden.
  *Hecho así:* sin interfaz ni `order()`: cada `*Doc` tiene `static DocSection doc()` y `admin/MechanicsCatalog`
  (lista fija, en orden de lectura) los junta y los pasa a `AdminView.Section`. Los datos de la ficha (`DocSection`,
  `DocRule`) y el formato (`DocText`: `num`, `pct`, `rule`, `section`) están en `battle/core/doc`, para que las
  mecánicas no dependan de `admin`. 17 fichas: `rules/TimeDoc`, `turn/TurnDoc`, `mechanics/{signature, movement,
  intel, sensors, tracking, gunnery, damage, missiles, ammo, service}/*Doc`, `orders/OrdersDoc`,
  `missions/{reconnaissance, bombing}/*Doc`, `objective/ObjectiveDoc`, `objective/end/BattleEndDoc`.
  `AdminCatalogService` pierde ~540 líneas (1261 → 731). En `ArchitectureTest`, los `*Doc` quedan fuera de los
  niveles (citan constantes de varias mecánicas) y una regla nueva comprueba que solo los usa `admin`. Huella de
  Mecánicas idéntica.
- [x] **10.2** (M) `AdminCatalogService` → `admin/balance/BalanceService` (values, matrices, equalValue*),
  `admin/simulators/SimulatorService`, `admin/catalog/EquipmentCatalog`.
  *Hecho así:* primero la huella (`admin/AdminCatalogGoldenTest` + `golden/admin.txt`: resumen, matrices, armas,
  tablas de impacto y daño, simuladores y duelos sobre el catálogo real sembrado en memoria con
  `battle/config/seed/SeededCatalog`, que renumera la tercera ranura porque sus ids cambian en cada JVM, revisión
  n.º 6). Luego cinco piezas en `admin/` (mismo paquete: sin cambiar visibilidades de `AdminView`):
  `BalanceFormulas` (estáticas: igual valor, impacto de grupo, eje de firmas, `hitsToKill`), `BalanceTables`
  (resumen y matrices), `WeaponTables`, `Simulators` y `EquipmentCatalog`. `AdminCatalogService` queda como fachada
  (el mismo `@Service` que recibe el controlador: el arranque no cambia) que delega en una línea y lleva los
  `@Transactional(readOnly = true)` de siempre (en clases que no son de Spring no harían nada). Huella idéntica.
- [x] **10.3** (S) `AdminEditService`: listas de `Spec` → `admin/edit/fields/ShipFields`, `WeaponFields`,
  `EquipmentFields`; el servicio solo parsea, valida y guarda.
  *Hecho (2026-12-22):* primero la huella `AdminEditGoldenTest` (`golden/admin-edit.txt`: todos los formularios de
  edición, guardar los mismos valores sin errores, un valor erróneo con su mensaje, ajustes y navegación). Luego
  `admin/EditFields` (qué es un campo, `Spec`/`Kind`, constructores por tipo, listas de opciones y `plain`) y las
  listas en `ShipFields.ALL`, `WeaponFields.ALL` y `EquipmentFields.of(tipo)`. Se quedan en `admin` (sin
  subcarpeta `edit/fields`), como las piezas del 10.2. `AdminEditService` pasa de 708 a ~455 líneas: leer, validar
  y guardar.
- [x] **10.4** (S) Actualizar `CLAUDE.md` (sección Arquitectura) con los nuevos punteros y una regla: "cada
  mecánica en `battle/mechanics/<nombre>` con fórmulas, constantes, fase y `MechanicDoc`".

---

## 6. Decisiones (tomadas el 21-12-2026: "lo más seguro")

1. **5.2 Embeddables en `BattleStack`: APLAZADO.** No se hace dentro de este plan; se reconsiderará al final, cuando
   todo lo demás esté hecho y la huella lo cubra. Saltar el paso 5.2.
2. **8.3 Consolidar el seeder: NO.** No se borra ningún `ensure*`; solo se reorganizan (8.1, 8.2) manteniendo el orden
   de ejecución. Saltar el paso 8.3.
3. **9.3: test casero de imports**, sin dependencias nuevas (nada de ArchUnit).
4. **Commits**: `0.0.4a - Reestructuracion: <paso>`, `0.0.4b`…, solo cuando el usuario lo pida.
5. Si hay una mecánica nueva urgente, se puede adelantar solo la fase que la toque (p. ej. la 4 para una misión).

## 7. Hallazgos (posibles fallos; NO se arreglan dentro de la reestructuración)

Se apuntan en **`docs/revisiones-pendientes.txt`** (petición del usuario) para revisarlos después, cada uno con su
propio commit y regenerando las huellas a propósito. Al encontrar uno nuevo durante un paso: añadirlo allí (con dónde,
qué pasa y cómo comprobarlo) y seguir con el paso sin arreglarlo.

## Cómo retomar

1. Leer este archivo, sección 4 (reglas) y el **Registro** de abajo.
2. Buscar el primer `[ ]` de la sección 5 y leer su ficha. Si el último registro dice "a medias", empezar por ahí.
3. `git status` y `./mvnw test` (deben estar en verde) antes de tocar nada.
4. Al terminar: tests + huella, marcar `[x]`, añadir línea al Registro y proponer el commit.

Prompt sugerido para una sesión nueva: *"Continúa la reestructuración según docs/reestructuracion.md: siguiente paso
pendiente."*

## Registro

| Fecha | Paso | Estado | Commit | Notas |
|---|---|---|---|---|
| 2026-12-21 | Evaluación | hecho | — | Documento creado; código sin tocar |
| 2026-12-21 | Decisiones | hecho | — | Lo más seguro: 5.2 aplazado, 8.3 no, test de imports casero, commits 0.0.4x |
| 2026-12-21 | 0.1 + 0.4 | hecho | (sin commit) | `CombatGoldenTest` + huella; 405 tests verdes. Siguiente: 0.2 |
| 2026-12-21 | 0.2 | hecho | (sin commit) | `ManeuversGoldenTest` + `GoldenFiles`; 407 tests verdes. Siguiente: 0.3 |
| 2026-12-21 | 0.3 | hecho | (sin commit) | `GoldenBattle` + `ReportGoldenTest`; 408 tests verdes. **Fase 0 completa.** Siguiente: 1.1 |
| 2026-12-21 | 1.1 + 1.2 | hecho | (sin commit) | CSS y JS a `static/`; 408 tests verdes. Falta revisión visual (txt n.º 2). Siguiente: 1.3 (si se aprueba) o 2.1 |
| 2026-12-21 | 2.1–2.4 + 3.2 | hecho | (sin commit) | `ZoneNames`, `ObjectiveTexts`, `BattleTurnLogData` a `report`; `ObjectiveSettings`/`ObjectiveRules` a `core`; `mechanics/signature/Signatures` y `mechanics/sensors/SensorPowerFormula`. 408 tests verdes, huellas idénticas. **Fase 2 completa.** Siguiente: 3.1 |
| 2026-12-21 | 3.1 + 3.3 | hecho | (sin commit) | `CombatLinks`, `CombatContext`; inteligencia a `mechanics/intel` (`IntelPhase`, `ZoneMass`, `FirePulse`). 408 tests verdes, huellas idénticas. Siguiente: 3.4 |
| 2026-12-21 | 3.4 | hecho | (sin commit) | `mechanics/tracking/TrackingPhase`; capa nueva `mechanics/engagement` (`Engagement`, `HitModel`). 408 tests verdes, huellas idénticas. Siguiente: 3.5 |
| 2026-12-21 | 3.5 + 3.6 | hecho | (sin commit) | `mechanics/gunnery` (`FirePhase`, `TargetSelection`, `Volley`) y `mechanics/missiles/MissileDefense`. 408 tests verdes, huellas idénticas. Siguiente: 3.7 |
| 2026-12-21 | 3.7–3.10 | hecho | (sin commit) | Daño, servicio, munición, fin de batalla, `MissionOutcomes` y `TurnReportAssembler`. `CombatEngine` 1959 → 80 líneas. 408 tests verdes, huellas idénticas. **Fase 3 completa** (3.11 opcional). Siguiente: fase 4 (misiones) |
| 2026-12-21 | 4.1 + 4.2 | hecho | (sin commit) | `Mission` + `MissionRegistry` + `MissionRules`; reconocimiento y bombardeo a `missions/`, `FireControl` y `MissionControls` a `missions/common`. 408 tests verdes, huellas idénticas. Siguiente: 4.3 |
| 2026-12-21 | 4.3, 4.4 | decidido | — | 4.3 descartado (huella, resumen guardado y orden de aplicación); su parte útil va a la fase 6. 4.4 aplazado a la fase 7 tras una huella de la vista (nuevo 7.0). **Fase 4 cerrada.** Siguiente: 5.1 |
| 2026-12-21 | 5.1 | hecho | (sin commit) | `StackManeuvers` partido en `orders/SplitMerge`, `mechanics/movement/{Throttle, Movement}`, `mechanics/propulsion/Afterburners`, `missions/common/{Retreat, MissionLifecycle, MissionOutcome}`; `Bombing.onDetected`; `ZoneGeometry` a `rules/`. 408 tests verdes, huellas idénticas. Siguiente: 5.3 (5.2 aplazado) |
| 2026-12-21 | 5.3 | hecho | (sin commit) | `orders/execution/{OrderCooldowns, StackStateTransfer}`; `OrderExecutionService` sin el código de enfriamientos y herencias. 408 tests verdes, huellas idénticas. **Fase 5 cerrada** (5.2 aplazado). Siguiente: fase 6 (turno en etapas) |
| 2026-12-21 | commit | hecho | 8f79f39 | `0.0.4a - Reestructuracion: plan, huellas, CSS/JS a static y fases 2 a 5` |
| 2026-12-21 | 6.2 | hecho | (sin commit) | `turn/CombatPersistence`, `report/RoundReportWriter`; la huella del informe usa el `reportStacks` real. 408 tests verdes, huellas idénticas. Siguiente: 6.1 (o 6.3) |
| 2026-12-21 | 6.3 | hecho | (sin commit) | `turn/OrderPhase` en vez de un almacén de repositorios. 408 tests verdes, huellas idénticas. Siguiente: 6.1 (mejor tras comprobar en local las revisiones 3 y 4) |
| 2026-12-21 | 7.0 | hecho | (sin commit) | `services/ViewGoldenTest` + `testsupport/FakeRepository`; `GoldenBattle.Tick` lleva también las fijaciones. 409 tests verdes. Siguiente: 7.1 (un builder por sesión) |
| 2026-12-21 | commit | hecho | f518b84 | `0.0.4b - Reestructuracion: guardado del combate, informe y ordenes fuera del turno (6.2-6.3) y huella de la vista (7.0)` |
| 2026-12-21 | 6.0 | hecho | (sin commit) | `services/TurnGoldenTest` + `combat/GoldenOrders` (catálogo compartido) + `GoldenBattle.fleet()`. 410 tests verdes (dos pasadas). Siguiente: 6.1 |
| 2026-12-21 | commit | hecho | e93e9e9 | `0.0.4c - Reestructuracion: huella del turno completo (6.0)` |
| 2026-12-21 | 6.1 | hecho | (sin commit) | Turno en etapas (`battle/turn`: `TurnContext`, `TurnStep`, 9 etapas). 410 tests verdes, las 5 huellas idénticas. **Fase 6 cerrada.** Siguiente: 7.1 |
| 2026-12-21 | commit | hecho | be23a0f | `0.0.4d - Reestructuracion: turno en etapas (6.1)` |
| 2026-12-21 | 7.1a | hecho | (sin commit) | Fichas a `battle/view/Facts` y `ViewText`; `BattleViewService` 1825 → 1569 líneas. 410 tests verdes, huellas idénticas. Siguiente: 7.1b `OrderOptionsBuilder` |
| 2026-12-21 | 7.1b | hecho | (sin commit) | Menú de órdenes a `battle/view/OrderOptions`; `BattleViewService` 1569 → 1303 líneas. 410 tests verdes, huellas idénticas. Siguiente: 7.1c `EnemyCardBuilder` |
| 2026-12-21 | 7.1c | hecho | (sin commit) | Tarjetas enemigas a `battle/view/EnemyCards`, `CardGroups` y `Gauges`; `ShipIcons` a `battle/view`. `BattleViewService` 1303 → 1049 líneas. 410 tests verdes, huellas idénticas. Siguiente: 7.1d `WeaponViewBuilder` |
| 2026-12-21 | 7.1d | hecho | (sin commit) | Armas propias a `battle/view/WeaponViews` y datos de clase a `StackDetails`. `BattleViewService` 1049 → 712 líneas. 410 tests verdes, huellas idénticas. Revisión n.º 5 (REACH en la tarjeta). Siguiente: 7.1e etiquetas de estado y zona |
| 2026-12-21 | 7.1e | hecho | (sin commit) | Etiquetas a `battle/view/StatusLabels` y `GroupControls`. `BattleViewService` 712 → 580 líneas. 410 tests verdes, huellas idénticas. Siguiente: 7.1f partir `getView` |
| 2026-12-21 | 7.1f | hecho | (sin commit) | `getView` partido: `ViewScene`, `ZoneMap`, `Indicators`; `ZoneRulers` a `battle/view`. `BattleViewService` 580 → 516 líneas (1825 al empezar el 7.1). 410 tests verdes, huellas idénticas. **7.1 cerrado.** Siguiente: 7.2 tests de las piezas puras |
| 2026-12-21 | 7.2 | hecho | (sin commit) | Tests de las piezas puras de la vista (17 nuevos). 427 tests verdes, huellas idénticas. Siguiente: 7.3 `BattleView` → `view/dto/` |
| 2026-12-21 | 7.3 | aplazado | — | Al final de la reestructuración (mucho movimiento de imports, poco beneficio) |
| 2026-12-21 | 8.0 | hecho | (sin commit) | Huella del seeder (`SeederGoldenTest`, `MemoryTable`, `EntityDump`). 428 tests verdes. Revisión n.º 6. Siguiente: 8.1 partir el seeder |
| 2026-12-21 | 8.1 | hecho | (sin commit) | Seeder partido en `battle/config/seed/` (runner + `CatalogBaseline` + 13 `*Migrations`). 428 tests verdes, huella del seeder idéntica. Siguiente: 8.2 tablas `Object[]` → records |
| 2026-12-21 | commit | hecho | 3790333 | `0.0.4e - Reestructuracion: vista de batalla partida en piezas (7.1-7.2) y seeder con huella y partido por temas (8.0-8.1)` |
| 2026-12-21 | 8.2 | hecho | (sin commit) | Tablas del seeder con nombre (records, sin *casts*). 428 tests verdes, huella del seeder idéntica. Siguiente: fase 9 (sacar `Bombing` de las mecánicas a `Mission`) |
| 2026-12-22 | 9.0 | hecho | (sin commit) | Mecánicas sin `Bombing`: ganchos `throttle`, `firesAtObjective` y `locksOnObjective` en `Mission`. 428 tests verdes, huellas idénticas |
| 2026-12-22 | 9.3 | hecho | (sin commit) | `ArchitectureTest` casero (5 reglas, pasan todas). 433 tests. Siguiente: 9.2 tests junto a su código y 9.1 mover paquetes |
| 2026-12-22 | 9.2 | hecho | (sin commit) | Tests de misiones a `missions/`; los de munición, memoria de contactos y combustible, con su clase |
| 2026-12-22 | 9.1 | parcial | (sin commit) | 9.1a: 8 fórmulas de `combat/` a su mecánica. Resto (entities, repository, app/platform) aplazado al final con 7.3. 433 tests verdes, huellas idénticas. Siguiente: fase 10 (documentación de cada mecánica junto a su código) |
| 2026-12-22 | 10.0-10.1 | hecho | (sin commit) | Huella de Mecánicas; cada ficha en su `*Doc` (17), `MechanicsCatalog` las junta. Huella idéntica |
| 2026-12-22 | 10.4 | hecho | (sin commit) | CLAUDE.md: fichas `*Doc` y regla de `ArchitectureTest`. Siguiente: 10.2 partir `AdminCatalogService`, 10.3 `AdminEditService` |
| 2026-12-22 | 10.2 | hecho | (sin commit) | Huella de la herramienta (`AdminCatalogGoldenTest`, `SeededCatalog`); `AdminCatalogService` → fachada + 5 piezas. 436 tests verdes, huellas idénticas. Siguiente: 10.3 `AdminEditService` |
| 2026-12-22 | 10.3 | hecho | (sin commit) | Huella de la edición (`AdminEditGoldenTest`); listas de campos a `EditFields`, `ShipFields`, `WeaponFields`, `EquipmentFields`. 437 tests verdes, huellas idénticas. Fase 10 completa; quedan los aplazados (7.3, resto de 9.1, 3.11) |
| 2026-12-22 | commit | hecho | 5602378 | `0.0.4g - Reestructuracion: fichas de mecanicas junto a su codigo, herramienta partida y CLAUDE.md al dia (fase 10)` |
| 2026-12-22 | 9.0b (aplazado) | hecho | (sin commit) | `MissionLifecycle`, `MissionOutcomes` y parte de `OrderExecutionService` preguntan a `Mission` (8 ganchos nuevos, `MissionEvent`); regla de arquitectura para el código común de misiones. 438 tests verdes, huellas idénticas |
| 2026-12-22 | 7.3 | hecho | (sin commit) | Records de `BattleView` a un archivo cada uno en `battle/dto` (40). 438 tests verdes, huellas idénticas |
| 2026-12-22 | 3.11 | hecho | (sin commit) | Las funciones internas del combate con `(st, cat, stats, links)` reciben `CombatContext`. 438 tests verdes, huellas idénticas |
| 2026-12-22 | 9.1 (resto) | descartado | — | No se reparten `entities`/`repository` ni los paquetes de la aplicación (solo imports, ningún beneficio para cambiar mecánicas). **Plan completo.** |
