# Almacenes de las colonias

Reglas decididas con el usuario el 25-12-2026. Los valores vigentes están en el código (`colony/rules/Warehouse`,
`StorageLedger`, `colony/ColonyStore`) y en la pestaña Mecánicas; los de cada edificio, en Economía → Construcciones, y el
tipo de cada recurso, en Economía → Recursos. La logística (pedir hasta X, prioridades…) queda para más adelante.

El mismo día el usuario quitó el **aumento automático** de los límites y el **espacio dinámico**: el espacio lo reparte
siempre el jugador.

## Capacidad

- Un almacén por colonia, compartido por el planeta, su distrito orbital y las lunas.
- **Límite de un recurso** = depósito propio de los edificios + lo que asigne el jugador (de 10 en 10; botones de 10, 100 y
  1000). No baja de lo guardado y no sube solo. Sin depósito ni espacio asignado, no cabe nada.
- **Depósito propio** (no se reparte; decidido por el usuario: **siempre se suma** a lo que ya tenía, nunca lo baja): +100 por nivel por cada recurso que el edificio fabrica o extrae y +20 por cada uno que
  solo gasta. Cuentan todas sus recetas, cada recurso una vez. Un extractor solo cuenta su yacimiento y su coproducto.
- **Espacio para repartir**, por tipos: Agrícola, Gas, Materiales, Líquidos, Industrial, Componentes,
  Mercancías y Militar. Un recurso usa primero el de su tipo y después el general. El agua va con los líquidos.
- **«Repartir lo libre»**, en cada tipo: divide a partes iguales, de 10 en 10, lo que queda libre de ese tipo (no el general)
  entre los recursos que salen en su lista. Solo actúa al pulsarlo.

| Edificio | Por nivel |
|---|---|
| Centro de gobierno | 5000 repartidos: 500 de cada tipo (las partes de agua y energía son reservas) |
| Almacén de un tipo (CON35–CON42) | 5000 de su tipo |
| Almacén general (CON03) | 2000 para cualquier recurso |
| Depósito de agua (CON43), Banco de baterías (CON44) y Almacén de alimentos (CON45) | 1000 de reserva |
| Depósito estratégico (CON46) | 1000 de reserva: 500 de combustible y 500 de combustible espacial |

Se construyen en el orbital y en cualquier distrito menos en las capas de nubes de un gigante gaseoso, sin límite de cantidad. En el menú de construir, los depósitos de agua y
las baterías, el almacén de alimentos y el depósito estratégico van en **Logística**, con los demás almacenes (decidido por el
usuario, 25-12-2026).

Al terminar un almacén o subirlo de nivel, el registro dice cuánto espacio queda por repartir (`StorageNotice`).

## Almacén lleno

- **Fábricas**: antes de hacer un lote se mira si cabe el producto; si no, no se hace ni gasta ingredientes. Si caben algunos
  lotes, se hacen esos.
- Lo **extraído**, los **coproductos** y lo **devuelto** al cancelar una obra o naves que no quepa se pierde. Antes de
  cancelar se avisa de cuánto se perdería.
- La carga de una flota que no cabe sigue a bordo.

## Avisos

Pedidos por el usuario el 25-12-2026 (`ColonyStops`, `StopNotices`):

- **Falta un recurso**: una receta tiene el lote hecho y no puede sacarlo. **Falta espacio**: no cabe el producto o lo que
  saca un extractor. Los coproductos no avisan: se pierden sin parar nada.
- **Población**: falta algo de las necesidades básicas (confort y lujo no avisan).
- Van al registro como Aviso, uno por colonia y turno. No se repite del mismo recurso hasta que pasa un ciclo sin el problema.
- Mientras dura se ve en la tarjeta del edificio, en la lista de edificios, en la fila del recurso en el almacén y como
  número en el enlace Almacén de la barra lateral.

## Reservas de infraestructura

Pedidas por el usuario el 25-12-2026 (`ReserveKind`, `ReserveGoal`, `ReserveNeeds`). No se reparten: tienen el espacio de sus
edificios.

- **Agua, alimentos procesados y combustibles** (combustible y combustible espacial).
- **Se llenan antes que el almacén**, hasta el objetivo que elija el jugador: no, 1, 3, 6 o 12 ciclos de lo que gasta la
  población, o entera (la estratégica, solo no o entera). De inicio, 3 ciclos y la estratégica entera. Lo que ya no cabe en el
  almacén también va a la reserva, hasta llenarla.
- **Quién las gasta**: la población, cuando se acaba lo del almacén. **Los edificios no**, salvo los que lo indiquen en su
  ficha (`ConstructionType.usesReserves`; de partida, ninguno). Tampoco la logística, las obras ni el astillero.
- **Energía**: aparte, porque no es una mercancía. Se carga con lo que sobra en cada turno de trabajo y se gasta sola si falta, antes de que baje la producción.

## Inicio

Una colonia (la natal o la que funda una nave) nace con 300 asignados al agua, los alimentos y el metal
(`PopulationRules.START_LIMIT`). Lo que produce empieza con el depósito de sus edificios.

## Compras en camino

Pedido por el usuario el 25-12-2026 (`StorageLedger.block` y `deliver`; reglas del comercio en `factions/rules/TradeRouteRules`).

- Una compra al Imperio Caído necesita sitio libre en el almacén (no cuenta el de las reservas) y lo **bloquea** hasta que
  llega. Mientras tanto no lo usa nadie más (producción, logística, devoluciones) y el límite no puede bajar de lo guardado
  más lo bloqueado.
- Al llegar entra siempre entera. En la fila del recurso se ve «N en camino», y no se puede quitar de la lista.

## Logística

Una orden no se crea si la mercancía no tiene sitio en el almacén de destino. El formulario lo avisa y deja asignarle 100, 500 o
1000 allí mismo («Espacio en destino»).

## Partidas de antes

En el primer arranque sin estas mecánicas (`BattleSchemaCleanup`), lo que ocupaba espacio dinámico se queda como límite y la reserva
de agua pasa a la línea del agua. Los límites ya asignados no cambian.

## Páginas

`/games/{id}/storage` (`StorageTotalViewService`, `storage-total.html`), llamada **Inventario**: la suma de todo el dominio, el almacén de cada
colonia y, por tipos, dónde está cada recurso y qué está lleno. Solo se mira. Se llega desde el menú Recursos y desde la barra lateral de cada colonia.

`/games/{id}/storage/{colonyId}` (`StorageViewService`, `storage.html`): el de una colonia, donde se reparte: el espacio general y una sola tabla, en un marco, con los recursos agrupados por tipo: lo guardado, el saldo por turno (con las lunas), cuándo se llena o se
agota y el límite. Al señalar un recurso (o la energía) sale su tarjeta con la producción, el consumo y el
balance por turno, sumando las lunas (pedido por el usuario, 25-12-2026). No salen los recursos sin existencias, sin límite y sin edificios que los usen:
están en «Añadir recurso».

La categoría **Infraestructura**, la primera de la tabla, solo tiene las reservas, con su objetivo y para cuánto dan. En el
Inventario no salen, ni tampoco el agua (decidido por el usuario, 25-12-2026). Lo guardado y la capacidad de cada colonia sí
cuentan el agua del almacén en las dos páginas, pero no las reservas.

Las tablas son **franjas** de una línea (`.al-franjas`), como los distritos del planeta, en el color del nivel del recurso
(rojo o ámbar si está lleno o casi).

**Quitar de la lista** (pedido por el usuario, 25-12-2026; `StorageService.remove`, `ExpectedGoods`): la × de la franja, solo
si el recurso está a 0 y no se espera: nadie lo produce ahora, ninguna orden logística en marcha lo trae y no tiene parado a
ningún edificio. Libera lo asignado; el depósito de sus edificios sigue. Vuelve a salir solo si hay o se espera, o con «Añadir
recurso».

## Ideas para después

- Riesgos por tipo en los asedios (perder o incendiar un depósito).
- Logística: pedir hasta llenar un límite.
