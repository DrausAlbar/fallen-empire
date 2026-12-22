# CLAUDE.md

Guía para Claude Code en este repositorio. Solo reglas y punteros: el detalle de cada mecánica está en el código
(javadoc de cada clase y constante) y en la pestaña **Mecánicas** de la herramienta de administración
(cada mecánica o misión escribe su ficha en su clase `*Doc`, junto a su código, leyendo sus constantes en vivo;
`admin/MechanicsCatalog` las junta en orden). Al cambiar una mecánica, actualiza su javadoc y su `*Doc`, no este
archivo, salvo que cambie una regla de las de abajo. La versión larga anterior (historia y valores de cada mecánica,
puede estar desfasada) está en `docs/mecanicas-detalle.md`: leerla solo si hace falta.

## Proyecto

Fallen Empire: juego de navegador por partidas (Spring Boot 4.1, Java 21, Thymeleaf, JPA + MariaDB, WAR). App
independiente de la web MicroGames: comparte su base de datos y recibe a los usuarios por SSO con token de un solo uso.
Código, comentarios, UI y commits en **español**.

## Comandos

```
./mvnw test                                    # todos los tests
./mvnw test -Dtest=CombatEngineTest            # una clase
./mvnw test -Dtest=CombatEngineTest#nombreTest # un método
./mvnw spring-boot:run                         # local en http://localhost:8091/game (el 8081 es del Tomcat del juego)
./mvnw package                                 # target/game.war (Tomcat externo)
```

- Arrancar en local necesita `.env` en la raíz (DB_HOST, DB_PORT, DB_NAME, DB_USERNAME, DB_PASSWORD, WEB_URL). Está en
  .gitignore: **no leerlo ni commitearlo**.
- La web de MicroGames (en local, puerto 8090; en Tomcat, 8080) debe estar corriendo para el login (crea `login_token`).
- `FE_DEV_TEST_GAME=true` activa `DevTestGameSeeder` (partida `TEST`; el personal la borra como cualquier otra,
  `GameDeletionService`).
- Tests **unitarios puros, sin Spring ni BD**: entidades a mano, ids por reflexión (`CombatFixtures`). Las pruebas de
  combate que no prueban la inteligencia la congelan con `heldIntel`. Mantenerlos así.

## Reglas de la base de datos compartida

- Solo se mapean tablas `fe_*`. Nunca entidades de tablas de la web.
- `login_token` es de la web: solo se lee y se marca usada con SQL directo (`SsoService`). Avatar y tema
  (`user_profile.avatar_img`, `theme`) igual, en `PlayerTagService.profile` → `WebProfile`; sus listas copian
  `ProfileOptions` de la web (si la web añade opciones, copiarlas).
- `ddl-auto=update`: Hibernate nunca borra columnas. Al quitar un campo de una entidad, añadir la columna a
  `BattleSchemaCleanup.REMOVED_COLUMNS` (si es NOT NULL sin default, los INSERT fallarían).
- `@Enumerated(STRING)` crea `ENUM` nativo y `update` no le añade valores: en campos nuevos usar
  `columnDefinition = "VARCHAR(n) ..."`; si un ENUM existente necesita valores, `BattleSchemaCleanup.ENUM_TO_VARCHAR`.
- Cambios en datos existentes: pasos idempotentes `ensure*` en los seeders (`battle/config/seed/SeederBattleCatalog`, una clase por tema; huella `SeederGoldenTest`), que
  solo cambian valores que siguen siendo los anteriores. Nunca migraciones.
- En los seeders no hay sesión abierta: las relaciones perezosas se comparan por id, no leyendo sus campos.

## Arquitectura (punteros)

- **Reloj**: `Game` cuenta segundos de juego (`clockGameSeconds + (ahora - clockRealAt) * speedFactor`); todo evento
  futuro se guarda en segundos de juego. `GameTickScheduler` → `GameTickService` → `GameTickProcessor.process`
  (una transacción por partida, `findByIdForUpdate`).
- **Batalla** (`battle/`): tick de 5 s reales (`BattleRules`; internamente "turno"), ronda = 60 ticks, fase = 6 rondas,
  máximo 200 rondas. El turno es una lista fija de etapas (`battle/turn`, `TurnStep` + `TurnContext`) que monta
  `BattleTurnService`: estrategias → tácticas y velocidad → órdenes → ejecución → combate → guardado → secuelas de
  misiones → reloj → informe (`report/RoundReportBuilder`). No reordenarlas: comparten el azar del turno.
- **Combate** (`combat/`): `CombatEngine.resolve(CombatState, CombatCatalog, rng)` es **puro, sin repositorios**, y
  solo junta las fases en orden con un `CombatContext`; cada fase vive en su mecánica (`battle/mechanics/<mecánica>`:
  intel, tracking, gunnery, missiles, damage, service, ammo…; capas y reglas en `docs/reestructuracion.md`).
  Fórmulas en piezas aparte: `CombatFormulas` (impacto, escudo, blindaje, misiles), `IntelFormulas` + `IntelLevel`
  (inteligencia), `TrackingFormulas` (computadora de tiro), `Ammo` (munición), `Countermeasures` (bengalas),
  `TargetEstimate`, `ActiveCombat`, `StatResolver` (modificadores). Ranuras de arma por número (`BattleStack.SLOTS`).
- **Catálogo y equilibrio**: firmas como referencia (`SignatureScale`), valor calculado (`ShipValue`), componentes
  (`ShipComponents.apply`, que copia equipamiento a la clase en cada arranque y al guardar en la herramienta).
- **Herramienta** (`admin/`, solo personal): `AdminCatalogService` (equilibrio a igual valor, matriz),
  `MechanicsCatalog` (pestaña Mecánicas: junta los `*Doc`; una mecánica nueva lleva su `*Doc` y una línea ahí),
  `AdminEditService` (edición validada; los campos de cada ficha en `ShipFields`, `WeaponFields`, `EquipmentFields`), plantillas `admin.html` y `fragments/admin_fr.html`.
- **UI de batalla**: `BattleController`, `BattleViewService` → `BattleView`, `battle.html`; tarjetas compartidas en
  `fragments/battle_cards.html`. La página no se recarga: sondea `/battle/state` y sustituye trozos. CSS y JS de las
  páginas en `static/css` y `static/js` (uno por página o pieza), nunca dentro de las plantillas.
- **Partidas** (`BATTLE_TEST`, "Partida normal"): al mejor de 5 (`BattleSeriesService`), pantalla previa
  (`battle-ready.html`), historial `PlayerStatsService`. Borrado por el personal en `GameDeletionService`: **si se añade
  una tabla que cuelgue de una partida, añadirla ahí**.
- **Seguridad**: `/sso` canjea el token (UPDATE atómico), sesión propia `FESESSION` (en local
  `FE_DEV_SESSION`, para no pisar la del Tomcat: las cookies no distinguen puertos); sin sesión → `/play/resume` de la
  web. `SsoController.safeNext` solo admite rutas del juego. URLs de la web vía `PublicUrls.forRequest`.
- **Barra y emisiones**: `fe_fr.html`, `fe-bar.css/js`, `Broadcast` (`/admin/broadcast`).

## Invariantes

- **Determinismo**: un único `Random(seed * 1_000_003 + turn)` por turno, compartido por órdenes y combate. No añadir
  otras fuentes de azar ni iterar colecciones sin orden (bandos por id).
- **Zonas**: eje 0..8, 3000 unidades (`BattleRules.ZONE_WIDTHS`). El atacante sube el índice, el defensor lo baja: usar
  `BattleRules.depth`, `destinationZone` y `ZoneGeometry.STANDARD`, nunca cuentas a mano.
- Las órdenes van con el grupo entero (`BattleRules.WHOLE_GROUP_PERCENT`); para mandar una parte se divide antes
  (`SplitRules`, `BattleOrderService.splitGroup`). Máximo 30 grupos por bando.
- Órdenes: solo existen y se ofrecen las que tienen `OrderType.category` (Movimientos, Misiones, Grupos). Las antiguas
  se borraron (0.0.3f, `OrderMigrations.OBSOLETE_ORDERS`): una orden retirada va a esa lista y se quita su código.

## Forma de trabajar

- **Siempre modular**: cada pieza de una mecánica en su propia función o clase, y una que las junte. Constantes con
  nombre.
- **Dependencias entre paquetes**: las vigila `ArchitectureTest` (capas puras sin base de datos ni vista, niveles de
  las mecánicas en `MECHANIC_LEVEL`, las mecánicas solo ven la interfaz `Mission`). Si falla, mover la pieza a su
  sitio; cambiar la regla solo si de verdad ya no vale (y en `docs/reestructuracion.md`).
- Inyección por constructor, sin Lombok.
- Commits: `<versión> - <descripción>` (p. ej. `0.0.1d - Sistema de emulacion de batallas`). Solo cuando se pida.
