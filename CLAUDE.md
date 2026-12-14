# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Proyecto

Fallen Empire: juego de navegador por partidas (Spring Boot 4.1, Java 21, Thymeleaf, JPA + MariaDB, empaquetado WAR).
Es una app independiente de la web MicroGames: comparte su base de datos y recibe a los usuarios por SSO
con un token de un solo uso. El código, los comentarios, la UI y los mensajes de commit están en **español**.

## Comandos

Usar el wrapper de Maven (en Windows `mvnw.cmd` o `./mvnw` desde Git Bash):

```
./mvnw test                                   # todos los tests
./mvnw test -Dtest=CombatEngineTest           # una clase
./mvnw test -Dtest=CombatEngineTest#nombreTest  # un método
./mvnw spring-boot:run                        # local en http://localhost:8081/game
./mvnw package                                # genera target/game.war (Tomcat externo)
```

- Para arrancar en local hace falta `.env` en la raíz (DB_HOST, DB_PORT, DB_NAME, DB_USERNAME, DB_PASSWORD, WEB_URL), que se carga con `spring.config.import`. Está en .gitignore: no leerlo ni commitearlo.
- La web de MicroGames debe estar corriendo (puerto 8080) para el login: crea la tabla `login_token`.
- `FE_DEV_TEST_GAME=true` activa `DevTestGameSeeder`, que crea una partida de tipo `TEST`. El SQL para borrarlas está en `ELIMINAR PARTIDAS DE TEST A FUTURO.txt`.
- Los tests son unitarios puros, sin Spring ni BD: las entidades se crean a mano y los ids se fijan por reflexión (ver `CombatFixtures`). Hay que mantenerlos así.

## Reglas de la base de datos compartida

- Solo se mapean tablas `fe_*`. Nunca añadir entidades de tablas de la web.
- `login_token` pertenece a la web: aquí solo se lee y se marca como usada, con SQL directo en `SsoService`.
- `ddl-auto=update`: el esquema lo genera Hibernate. Nunca borra columnas: al quitar un campo de una entidad, añadir la columna a `BattleSchemaCleanup` (si es NOT NULL sin valor por defecto, los INSERT fallarían). Los `@Enumerated(STRING)` se crean como `ENUM` nativo de MariaDB y `update` no les añade valores nuevos: en campos nuevos usar `columnDefinition = "VARCHAR(n) ..."`; si un ENUM existente necesita valores nuevos, añadirlo a `BattleSchemaCleanup.ENUM_TO_VARCHAR`.
- Los cambios en datos existentes (renombrar o cambiar el comportamiento de filas de catálogo) se hacen con pasos idempotentes `ensure*` en los seeders, no con migraciones.

## Arquitectura

### Reloj de juego y tick
- `Game` lleva un reloj propio en **segundos de juego**: `clockGameSeconds + (ahora - clockRealAt) * speedFactor`. Al cambiar la velocidad se vuelve a anclar. Cualquier evento futuro se guarda en segundos de juego, nunca en fecha real.
- `GameTickScheduler` (con `fixedDelay` `fe.tick.interval-ms`, así que los ticks no se solapan) → `GameTickService` arranca las partidas que toca y procesa cada partida en marcha → `GameTickProcessor.process` abre **una transacción por partida**, con bloqueo de fila (`findByIdForUpdate`), calcula `gameSeconds` una sola vez y resuelve lo que haya vencido. Ahí se engancharán los futuros eventos y las condiciones de victoria.

### Batallas (`battle/`)
Cada batalla tiene su propio reloj de turnos (`nextTurnAtGameSeconds`, `turnDurationSeconds`). `BattleTurnService.resolveDueTurns` resuelve los turnos vencidos (hasta 50 por tick para ponerse al día). `resolveTurn` es el pipeline central:

1. **Órdenes** (`orders/`): `OrderResolver` valida la orden del jugador con `OrderValidator`. Si no es válida, usa la orden por defecto del grupo y, si tampoco vale, una al azar de `randomPool`, siempre filtrando antes de sortear. Los grupos que no están `IN_POSITION` siguen con su misión.
2. **Maniobras** (`maneuvers/`): `OrderExecutionService` aplica primero los refuerzos (fusión de grupos) y luego divide, cancela e inicia misiones. `StackManeuvers` y `ZoneGeometry` contienen la lógica pura.
3. **Combate** (`combat/`): `CombatEngine.resolve(CombatState, CombatCatalog, rng)` es **puro, sin repositorios**. Hace visibilidad → adquisición de blancos → disparo → daño → post-turno (moral, suministros…) → comprobación del fin de la batalla. Las fórmulas están en `CombatFormulas`. `StatResolver` aplica los `BattleActiveModifier` (primero sumas, luego multiplicaciones; se filtran por bando, clase o grupo). `CombatCatalog` precarga el armamento de cada clase, la matriz de multiplicadores de daño y los datos por zona.
4. Persistencia, repliegue de las misiones fracasadas (`OrderExecutionService.failMissions`), avance de misiones y caducidad de modificadores.
5. Registro del turno (`BattleTurnLog`): un resumen JSON (`util/SimpleJson`, serializador propio) y textos por bando generados con `TurnSummaryBuilder`.

Información (visibilidad): cada bando tiene un valor 0-100 por grupo enemigo (`BattleVisibility.info`), con suelo, decaimiento proporcional, ganancia pasiva por sensores, firma y distancia, ganancia de las órdenes de reconocimiento en destino y pérdida cuando el objetivo retrocede (según su `ShipSize`). Las fórmulas y umbrales están en `InfoFormulas`; `visibilityLevel` (0/1/2) se deriva de ella y es lo que usan las armas (`minVisibility`).

Misiones: al terminar con normalidad vuelven al origen. Reforzar (`REINFORCE`) une el grupo entero a otro de su clase y zona, en posición y sin más orden que HOLD; quien va a recibir refuerzos solo puede mantener posición (`OrderContext.committedStackIds` y `reinforcedStackIds`). Al unir se suman naves, casco y escudo, y de lo demás se queda el mayor de los dos: enfriamientos de órdenes y de armas, información que el enemigo tenía de cada grupo y fijaciones en ambos sentidos (`OrderExecutionService.applyReinforcements`). El repliegue (`FALL_BACK`) va a una zona de la retaguardia que elige el jugador (`BattleOrder.targetZone`; por defecto la anterior a su posición, o a su origen si está en misión): en posición se separa el porcentaje comprometido y se retira (`StackManeuvers.retreat`); en la ida o en destino cancela la misión y cuenta la distancia (`cancelMission`). Viaja en tránsito (no dispara, más evasión, menos firma), se aleja zona a zona (`zoneAt`) y no se puede cancelar; una misión de vuelta tampoco. La misión fracasada se repliega a la zona por defecto. Las órdenes `covert` (reconocimiento) no inician ataques; al lanzarlas el enemigo pierde la pista del grupo, `detectionFactor` frena la información que gana sobre él y, si le fija la posición (nivel 1), el grupo devuelve el fuego ese turno y la misión fracasa tras el combate (`TurnReport.failedMissionStackIds`).

Impacto, fijación y blanco: la probabilidad de impacto es `precisión × F_alcance × F_tamaño × F_seguimiento × F_info` (`CombatFormulas`). La eficacia de cada arma por distancia está en la tabla de alcances (`WeaponRange`, `fe_weapon_range`; el arma 1 de cada clase es la de corta distancia y la 2 la de distancia). El arma tiene además `resolution` frente a la firma del blanco, `trackingSpeed` frente a su evasión (que pesa más cuanto más cerca está) y `lockThreshold`. Cada ranura tiene su propia recarga (`cooldownTurns` del arma, `BattleStack.slot1/2ReadyAtTurn`): la de corta distancia dispara cada turno y la de distancia recarga más. La fijación es una barra por pareja de grupos que sube cada turno con `adquisición × EXPOSURE × F_info`. Cada arma dispara cuando la barra llega a su umbral, y la barra se pierde si el blanco queda como simple contacto o fuera del alcance de todas las armas. Cada arma elige el blanco con mayor daño esperado, da más peso a su tamaño preferido (`preferredSize`). Cuenta solo el daño útil: a cada blanco se le asigna como mucho su vida más un 30 % (`OVERKILL_MARGIN`), y lo que ya le han asignado otras armas del bando ese turno se descuenta, así el fuego se reparte. Las armas eligen de una en una, primero las que tienen menos blancos posibles. Escudo: absorbe el daño, pero la penetración hace pasar al casco una parte (`CombatFormulas.shieldBleed`: 1 - escudo medio que le queda a cada nave / penetración, con tope), así que las armas penetrantes matan naves pequeñas sin agotar su escudo y las débiles tienen que agotarlo antes. Daño (`CombatEngine.fire` y `applyDamage`): cada disparo (naves × monturas) tira su propio dado de impacto con la probabilidad del arma. Durante la fase de daño cada grupo atacado se convierte, solo en memoria, en N naves virtuales (`VirtualGroup`) con la vida de la nave media (casco total / N y escudo total / N), así que un grupo al 70 % tiene naves al 70 %. Un tercio de las naves que disparan, redondeando hacia arriba (`FOCUS_FRACTION`), hace fuego focalizado: los impactos de cada una forman un paquete contra la nave en el punto de mira, que pasa a la siguiente al caer; lo que sobra del paquete que la destruye se pierde (overkill). El resto hace fuego disperso: cada impacto cae en una nave viva al azar. El escudo y la penetración se aplican por impacto con el escudo que le queda a esa nave; una nave cae en cuanto su casco llega a 0 y el daño sobrante se pierde. Al final se cuentan las naves vivas y se suman su casco y escudo para volver a los totales del grupo. Misiles (armas `interceptable`): antes del dado de impacto, cada misil lo atacan por turno los grupos con antiaéreo (`interceptCapacity`) del bando del blanco que están en su zona o por delante, del más avanzado al más retrasado, también en tránsito; cada uno gasta 1 de su capacidad y lo derriba con `INTERCEPT_MAX_CHANCE` (90 %). Si pasa, el blanco aún lo esquiva o lo derriba con su defensa propia (`ShipClass.missileDefense`: caza ligero 60 %, pesado 40 %, crucero y acorazado 25 %, capital 50 %). Ambas se multiplican por `missileDefenseFactor(distancia desde la que se lanzó)`: 2/3 desde la misma zona, máximo a 2 zonas (el antiaéreo, 60 % desde su zona). El misil que pasa las dos defensas impacta seguro (`MISSILE_HIT_CHANCE`): su riesgo es la intercepción, no la puntería. Los grupos en viaje cuentan en la zona por la que pasan (`StackManeuvers.zoneAt`), así que reciben fuego de paso. La Incursión (`OrderBehavior.STRIKE`, `BattleOrder.targetStack` → `BattleStack.missionTargetId`) va a la zona de un enemigo con la posición fijada, fija su blanco el doble de rápido y le dispara con prioridad; si lo pierde, cada arma dispara al mejor blanco de la zona objetivo de la misión y, si allí no hay ninguno, al mejor de cualquier zona. Fuera de las misiones con objetivo, cada arma de cada grupo elige su blanco por daño esperado.

Invariantes importantes:
- **Determinismo**: un único `Random(seed * 1_000_003 + turn)` por turno, compartido por órdenes y combate. Mismo estado y misma semilla dan el mismo resultado. No introducir otras fuentes de aleatoriedad ni iterar colecciones sin orden (los bandos se ordenan por id).
- **Zonas**: eje 0..8 (`BattleRules`). El atacante avanza subiendo el índice y el defensor bajándolo. Usar `BattleRules.depth` y `destinationZone` en vez de hacer cuentas a mano.
- El compromiso de naves de una orden es 25, 50, 75 o 100 %, y como máximo hay 30 grupos por bando.
- Los catálogos (armas, clases de nave, órdenes, zonas) se siembran en `battle/config/SeederBattleCatalog`. Las órdenes estructurales (`HOLD`, `FALL_BACK`, `REINFORCE`) tienen un `OrderBehavior` que el código usa por su código.
- La UI de batalla está en `BattleController` (`/games/{id}/battle` y `/games/{id}/battle/orders`), `BattleViewService` → `BattleView` DTO y la plantilla `battle.html`. `BattleOrderService` gestiona el plazo para dar órdenes (`fe.battle.order-lock-seconds`). El menú solo ofrece las órdenes con `OrderType.playerSelectable` (por ahora Mantener posición, Avance, Reconocimiento, Repliegue y Reforzar) que la clase puede ejecutar desde su zona; las que no se pueden dar ahora (enfriamiento...) salen desactivadas con el motivo.

### Pruebas de batalla (`BATTLE_TEST`)
Es el único tipo de partida que ven los jugadores; los demás tipos (y sus partidas) solo los ve el personal (`GameService.isAllowed`). Dos jugadores, velocidad x15 e inicio fijos (`applyTypeRules`): la partida empieza cuando se une el segundo. `BattleSeriesService.process`, llamado por el tic tras resolver los turnos, suma un punto al ganador de cada batalla terminada (`Battle.scored`, `GamePlayer.battleWins`; el empate no suma), termina la partida cuando alguien llega a `BATTLE_TEST_WINS_TO_WIN` (5; `Game.winnerUserId`) y, si no hay batalla en curso, crea la siguiente con la flota de prueba igual para los dos (`BattleService.createBattle`), alternando el atacante. En estas partidas no hay escaramuza contra el bot.

### Seguridad
`/sso` canjea el token con un `UPDATE ... used=0 → 1` atómico, registra al jugador en `fe_player` (`PlayerAccountService`) y crea una sesión propia (cookie `FESESSION`, context path `/game`).

## Convenciones
- Mensajes de commit: `<versión> - <descripción>`, por ejemplo `0.0.1d - Sistema de emulacion de batallas`.
- Inyección por constructor, sin Lombok.
