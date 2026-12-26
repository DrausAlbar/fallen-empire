# Catálogo de edificios: plan de diseño

Planificación del catálogo de edificios de las colonias, redactada el 23-12-2026 sobre `23b7ed5` (0.0.6l).
**Documento vivo**: al terminar un paso se marca `[x]` y se apunta en el [Registro](#registro). Para retomar, ver
[Cómo retomar](#cómo-retomar). Es parte del modo colonias (`docs/plan-colonias.md`, secciones 2.3 y 6.2) y sigue sus
reglas (sección 4 de ese plan).

Es solo planificación: los edificios nuevos de la sección 4 son **candidatos**, no decisiones, y los números son de
ejemplo.

---

## 1. Objetivo

Pasar del borrador técnico actual (26 construcciones creadas para que el motor funcione) a un **catálogo diseñado**:
cada edificio con un papel claro, una ficha completa, coste y progresión equilibrados, requisitos y límites, efectos
que se entienden en la pantalla del planeta y un icono propio. Al terminar, el catálogo vive en la herramienta
(Economía → Construcciones), igual que el de recursos y recetas: este documento queda como diseño y registro.

## 2. Lo que ya existe (23-12-2026)

### 2.1 Motor

- **Dos capas**: `economy/catalog/ProductionBuilding` (BLD001–BLD017, lo que produce sale de sus recetas y de los
  recursos que extrae) y `colony/catalog/ConstructionType` (CON01–CON26, lo que se construye en una ranura).
  Una construcción de producción apunta a su BLD.
- **Ficha actual** (`ConstructionType`): código, nombre, clase (`ConstructionKind`: producción, viviendas, hábitat,
  almacén, diplomático, astillero, defensa, colonia lunar, base estelar), BLD, extracción, distritos permitidos
  (`DIS01` Habitable, `DIS02` Fértil, `DIS03` Yacimiento, `DIS04` Yermo, `ORB` orbital, `*` cualquiera), nivel
  máximo, tiempo y créditos del nivel 1 (nivel n = n × nivel 1), energía, almacén, viviendas y puestos por nivel,
  clase y unidades de defensa, notas.
- **Ranuras** (`ColonyLayout`): 3 por distrito natural y 4 en el orbital; cola de 5 obras por colonia. Un planeta
  tiene de 3 a 14 distritos: **13 a 46 ranuras** (el natal, continental grande con 11 distritos, 37).
- **Efectos ya conectados**: energía (con el factor solar de la estrella), almacén, viviendas, puestos de trabajo,
  producción por recetas o extracción de la fuente del distrito, defensas en combate, astillero (acorta las naves),
  fundar la luna y crear la base estelar (`ConstructionEffect`).
- **Lo que cuenta un edificio fuera de sí mismo**: poder político = 1 por nivel, igual para todos
  (`ControlRules.POWER_PER_BUILDING_LEVEL`); estabilidad = por las necesidades cubiertas (`StabilityRules`).

### 2.2 Catálogo actual (sin cambios desde la semilla)

| Grupo | Construcciones |
|---|---|
| Población | CON01 Viviendas (Habitable, orbital), CON02 Hábitat (cualquiera) |
| Logística | CON03 Almacén, CON04 Edificio diplomático (único nivel) |
| Extracción | CON05 Pozo, CON07 Mina, CON08 Cantera, CON09 Gasífera (Yacimiento), CON10 Granja (Fértil) |
| Energía | CON06 Planta solar, antes eléctrica (+12 por nivel) |
| Industria | CON11–CON21: refinería metalúrgica, planta química, refinería tecnológica, polímeros, alimentaria, taller mecánico, fábrica electrónica, astillero civil, fábrica militar, refinería espacial, fábrica civil |
| Militar | CON22 Astillero orbital, CON23 Batería planetaria, CON24 Plataforma orbital |
| Asentamiento | CON25 Colonia lunar, CON26 Base estelar de sistema |

### 2.3 Huecos detectados

1. **Coste solo en créditos**: las naves ya cuestan mercancías (`fe_ship_cost`), los edificios no (pendiente desde
   P5c).
2. **Los tres recursos de progreso no los produce nada**: puntos de investigación (RES059), control político (RES060)
   e influencia diplomática (RES061) no tienen edificio.
3. **Ningún edificio sube la estabilidad** ni da servicios a la población: solo las necesidades cubiertas.
4. **Sin límites ni requisitos**: todo se puede construir en cualquier colonia, tantas veces como ranuras haya, desde
   el primer momento (salvo la colonia lunar y la base estelar, que comprueban su efecto: luna libre, una base por
   sistema).
5. **Sin mantenimiento**: un edificio solo cuesta energía y trabajadores; las flotas sí pagan créditos por pulso.
6. **Progresión plana**: coste y tiempo lineales con el nivel, y todos los niveles rinden igual.
7. **Los rasgos no tocan los edificios** (Geotermia sube la energía de la colonia entera; Ruinas imperiales no tiene
   efecto).
8. **Faltan papeles enteros**: administración de la colonia, sensores y visión, logística (velocidad de carga),
   reparación de flotas (hoy el daño al casco de una nave del mapa, `MapFleetShip.hullDamage`, no se repara nunca),
   terraformación.
9. **Nombres que chocan**: "Astillero civil" (BLD014, fabrica la mercancía *Naves y vehículos civiles*) frente a
   "Astillero orbital" (CON22, construye naves).
10. **Sin identidad visual**: ni iconos ni colores por familia, que necesita la futura página del planeta
    (`docs/web-colonias.md`).

## 3. Ficha de edificio (plantilla propuesta)

Cada edificio del catálogo diseñado se describe con esta ficha. Los campos marcados *(nuevo)* no existen aún en
`ConstructionType`.

| Campo | Qué es |
|---|---|
| Código y nombre | CONnn; nombre corto que el jugador entiende |
| Categoría | Una de las siete de la sección 4 (el grupo al construir) |
| Papel | Una frase: para qué lo construye el jugador |
| Dónde | Tipos de distrito; *(nuevo)* tipos de planeta o rasgo necesarios |
| Límite *(nuevo)* | Sin límite · uno por colonia · uno por Dominio · uno por sistema |
| Requisitos *(nuevo)* | Otro edificio y su nivel, población mínima, tecnología (paso 13 de colonias) |
| Niveles | Nivel máximo y curva de coste, tiempo y rendimiento por nivel |
| Coste | Créditos y *(nuevo)* mercancías por nivel |
| Mantenimiento *(nuevo)* | Créditos por pulso por nivel |
| Consumo | Energía y puestos de trabajo por nivel |
| Efectos | Los actuales (energía, almacén, viviendas, producción, defensa) y *(nuevo)* efectos con nombre: estabilidad, recursos de progreso, visión, carga, reparación… |
| Poder político | Por nivel *(nuevo: hoy es 1 para todos)* |
| En asedio | Qué le pasa al saquear o conquistar (paso 14 de colonias) |
| Texto e icono | Descripción para el jugador e icono del sprite (`general.svg`) |

## 4. Familias y candidatos

**Decidido por el usuario (25-12-2026)**: los edificios se agrupan por su función en siete categorías, implementadas
en `colony/catalog/ConstructionCategory` y editables en la ficha de cada uno. Sustituyen a las familias de la tabla de
abajo, que queda solo como lista de candidatos.

| Categoría | Edificios de hoy |
|---|---|
| Administración | Centro de gobierno local, edificio diplomático, colonia lunar, base estelar |
| Población | Viviendas, hábitat |
| Extracción y generación | Extractores, plantas solar, geotérmica y atmosférica, granja, granja hidropónica |
| Logística | Almacenes y reservas: agua, energía, alimentos y estratégica |
| Refinado | Refinerías metalúrgica y tecnológica, planta química, planta de polímeros |
| Producción | Alimentaria, taller mecánico, fábricas electrónica, civil, de vehículos civiles y militar, refinería espacial |
| Militar | Astillero orbital, batería, plataforma orbital |

El usuario fijó las categorías; el reparto de los casos dudosos (fábrica militar y refinería espacial en Producción,
colonia lunar y base estelar en Administración) es propuesta.

Propuesta de familias, con los edificios actuales y **candidatos** nuevos (marcados ✦) para discutir. Cada candidato
dice de qué mecánica depende: si esa mecánica aún no existe, se diseña ahora y se implementa cuando exista.

| Familia | Actuales | Candidatos ✦ | Depende de |
|---|---|---|---|
| **Administración** | — | ✦ Centro de colonia (único por colonia, nace al colonizar en el orbital; su nivel limita el de los demás y da control político) · ✦ Sede del Dominio (única, en el natal) | Recursos de progreso (paso 13) |
| **Población y servicios** | Viviendas, Hábitat | ✦ Arcología (viviendas densas, nivel alto) · ✦ Centro médico · ✦ Centro de ocio · ✦ Seguridad (estabilidad; luego, contra piratas) | Estabilidad (existe) |
| **Extracción** | Pozo, Mina, Cantera, Gasífera, Granja | Revisar si alguna se divide o se mejora por nivel | — |
| **Energía** | Planta eléctrica | ✦ Planta solar (rinde por la estrella) · ✦ Planta geotérmica (rasgo Geotermia) · ✦ Reactor de fusión (consume hidrógeno o helio, no depende de la estrella) | Energía (existe) |
| **Industria** | Las 11 de producción con recetas | Renombrar el astillero civil (p. ej. "Fábrica de vehículos civiles"); revisar números | — |
| **Progreso** | Edificio diplomático | ✦ Laboratorio (puntos de investigación) · ✦ Oficina de gobierno (control político) · el diplomático genera influencia diplomática | Árboles (paso 13), diplomacia (existe) |
| **Logística y comercio** | Almacén | ✦ Puerto de carga (más carga por pulso en las órdenes logísticas) · ✦ Lonja o bolsa (comercio entre jugadores) | Logística (existe), comercio (paso 12) |
| **Militar** | Astillero orbital, Batería, Plataforma | ✦ Dique de reparación (repara el casco de las flotas del sistema) · ✦ Escudo planetario · ✦ Estación de sensores | Combate (existe), inteligencia estratégica (paso 15) |
| **Asentamiento y especiales** | Colonia lunar, Base estelar | ✦ Terraformador (sube habitabilidad o cambia un distrito) | Rasgos (existen) |

Recomendación técnica para los recursos de progreso: tratarlos como la **energía**, que ya genera la planta eléctrica
sin receta (recurso extraíble de su BLD). Un laboratorio sería un edificio de producción más (BLD018), con puestos,
energía y estabilidad, y el motor de producción ya serviría; solo cambia adónde va lo producido (un fondo del Dominio
en vez del almacén de la colonia).

## 5. Preguntas de diseño (antes de la fase 2)

| # | Pregunta | Recomendación |
|---|---|---|
| E6 | **Límites**: ¿qué edificios son únicos (por colonia, Dominio o sistema)? | Únicos: centro de colonia, sede, diplomático, base estelar, colonia lunar, escudo. |
| E7 | **Escasez**: ¿qué frena más al jugador: ranuras, energía, trabajadores o créditos? | Ranuras y energía al principio; trabajadores y mantenimiento al crecer. |
| E8 | **Poder político**: ¿igual para todos los edificios o según la familia? | Según la familia (administración y progreso más). |

## 6. Plan por fases

Tamaños: S (una sesión), M (2–3), L (varias).

### Fase D — Distritos (primero, decidido por el usuario el 23-12-2026)
- [x] D Fijar cómo van los edificios en los planetas: distritos con clima, terreno, urbanizabilidad, características y
  yacimientos, uno por cupo (rediseñado el 24 y el 25-12-2026). Diseño y pasos en `docs/diseno-distritos.md`. (M)

### Fase 0 — Marco
- [ ] 0.1 Resolver E1–E9 con el usuario y apuntarlas en la sección 7. (S) Hechas E1–E5 y E9; faltan E6–E8.
- [ ] 0.2 Cerrar la plantilla de ficha (sección 3). La lista de familias ya está: las siete categorías de la sección 4,
  con su icono. (S)

### Fase 1 — Revisión de lo que hay
- [ ] 1.1 (Clasificadas en categorías el 25-12-2026.) Decidir de cada una: se queda, se renombra, se
  fusiona o se retira. (S)
- [ ] 1.2 Rellenar la ficha completa de las que se quedan (con los campos nuevos en blanco donde no aplique). (S)

### Fase 2 — Diseño por familias
Una ficha por edificio, una familia por paso. Orden propuesto (lo que más pesa en toda la economía primero):
- [ ] 2.1 Administración (centro de colonia, sede). (S)
- [ ] 2.2 Población y servicios. (S)
- [ ] 2.3 Extracción y energía. (S)
- [ ] 2.4 Industria (revisión de las 11 y sus nombres). (S)
- [ ] 2.5 Progreso (laboratorio, gobierno, diplomático). (S)
- [ ] 2.6 Logística y comercio. (S)
- [ ] 2.7 Militar. (S)
- [ ] 2.8 Asentamiento y especiales. (S)

### Fase 3 — Equilibrio
- [ ] 3.1 Fórmulas puras de coste por nivel, mantenimiento y amortización (coste ÷ valor producido por pulso a precio
  de referencia, `ReferencePrices`). (M)
- [ ] 3.2 Herramienta (Economía → Construcciones): columnas de amortización, energía por puesto y avisos (edificios
  que nunca se amortizan, que no caben en ningún planeta, sin icono). (M)
- [ ] 3.3 Simulador de apertura: una colonia natal con un orden de obras fijo durante N jornadas, para comprobar
  tiempos (p. ej. "primera fábrica a la jornada X"); test puro con huella. (M)

### Fase 4 — Implementación (por bloques, solo lo que tenga su mecánica)
- [ ] 4.1 Modelo: familia, límite, requisitos, mantenimiento, poder político por nivel, curva por nivel; coste en
  mercancías en tabla propia (como `fe_ship_cost`); efectos con nombre en tabla propia (objetivo + valor por nivel).
  Columnas nuevas con `columnDefinition` y valor por defecto; pasos `ensure*` que solo tocan valores del borrador. (L)
- [ ] 4.2 Reglas puras: comprobar límites y requisitos al encargar y al terminar (`BuildRules`); aplicar los efectos
  nuevos en sus etapas del pulso. (M)
- [ ] 4.3 Borrador del catálogo diseñado en `ConstructionCatalogBaseline` (catálogo vacío) y pasos `ensure*` para el
  ya cargado. (M)
- [ ] 4.4 Herramienta: editar los campos nuevos, validado. (M)
- [ ] 4.5 Fichas `*Doc` (`ColonyDoc` y las de cada efecto nuevo) en la pestaña Mecánicas. (S)
- [ ] 4.6 Iconos de familia y de edificio en el sprite general; uso en la colonia y en la futura página del planeta.
  (M)

### Fase 5 — Prueba
- [ ] 5.1 Partida de prueba (paso 9.5 de colonias) y ajuste en la herramienta. (M)

## 7. Decisiones tomadas

| # | Tema | Decisión (usuario, 24-12-2026) |
|---|---|---|
| E1 | Progresión | Un edificio por cupo, con 5 niveles (según el edificio; por ahora, los de producción). Los que pueden fabricar varias recetas se **especializan a nivel 3**: ganan producción en la elegida. |
| E2 | Coste en mercancías | Sí, desde el nivel 1. |
| E3 | Curva | Cada nivel cuesta más que el anterior, con una curva fuerte (propuesta: × 1,8). |
| E4 | Mantenimiento | Todos los edificios, pequeño. |
| E5 | Gobierno | El centro de gobierno local limita el nivel de los demás: nunca superan el suyo. |
| E9 | Formato | Fichas en `docs/catalogo-edificios.md`, empezando por producción. |

## Cómo retomar

1. Leer este archivo (secciones 5, 6 y 7) y el Registro.
2. Seguir el primer `[ ]` de la sección 6; si lo bloquea una pregunta de la sección 5, hacerla antes.
3. Para las fases 3 y 4: `git status` y `./mvnw test` en verde antes de tocar nada.
4. Al terminar un paso: marcar `[x]`, apuntar decisiones en la sección 7 (y quitar su pregunta de la 5), añadir una
   línea al Registro y proponer el commit.

Prompt sugerido: *"Continúa el catálogo de edificios según docs/plan-edificios.md: siguiente paso pendiente."*

## Registro

| Fecha | Paso | Estado | Commit | Notas |
|---|---|---|---|---|
| 2026-12-23 | Plan | Redactado | — | Inventario del borrador (26 construcciones, sin editar desde la semilla), huecos, plantilla de ficha, familias con candidatos, preguntas E1–E9 y fases. |
| 2026-12-23 | D | Propuesta | — | El usuario pide empezar por los distritos (tipo + subtipo, cupos por tamaño, habitabilidad y estrella). Propuesta y preguntas D1–D9 en `docs/diseno-distritos.md`. |
| 2026-12-23 | D.1 | Decidido | — | Tres tipos (Habitable, Minero, Yermo); agua y gases como yacimientos; varias zonas y un solo yacimiento por distrito; cupos 3/5/7 y orbital 4–8; las zonas permiten, bloquean, sustituyen o modifican edificios; natal con los máximos básicos y compra en NPC. Abiertas: estrella, coproductos, base de distritos, listas. |
| 2026-12-23 | D.2 | Catálogo borrador | — | Estrella por órbita (franja habitable) y tipo de planeta por órbita; coproductos en recetas y extracción; sistema de variantes con datos (etiquetas, grupos, condiciones, modificadores); natal bueno pero no perfecto. Catálogo en la sección 7 de `docs/diseno-distritos.md`, pendiente de revisión. |
| 2026-12-23 | D.4–D.5a | Hecho | — | Catálogo de lugares nuevo (tipos, zonas, tamaños de distrito, zonas orbitales, franjas, natal escrito en la plantilla; tablas de factores donde vacío = ×1 y 0 prohíbe), generador por órbita y entidades; cupos por distrito y del orbital en las colonias; paso `ensure` desde el borrador anterior. 761 tests en verde. Siguiente: D.5b variantes y D.5c orbital. |
| 2026-12-24 | D.5c | Hecho | — | Orbital siempre de 8 cupos; zonas requeridas por construcción (el hábitat pide clima: nada de hábitats en gaseosos ni cinturones); centro de gobierno local (uno por colonia, nace con ella, +12 de energía sin sol y 10 créditos por nivel y pulso; sustituye a la energía gratis del orbital); granja hidropónica en el orbital (BLD018, REC046 agua + energía → vegetal; el vegetal sigue siendo materia prima); la natal nace con el extractor de cada yacimiento. 769 tests en verde. Siguiente: D.5b modificadores de zona (viviendas en Árida, agua como hielo…) o D.6 coproductos. |
| 2026-12-24 | D.6 | Hecho | — | Coproductos en las recetas (`fe_recipe_output`): salen con cada lote, se descuentan del precio del producto (método del crédito, mínimo 25 %), se editan en la ficha del recurso. Cobre → ácidos, aluminio → hematita, silicio → obleas de cuarzo; electrólisis y separación de aire (planta atmosférica, zona Templada). 777 tests en verde. Pendiente: coproductos de extracción (cosechadora) con las variantes. |
| 2026-12-24 | D.5b–D.6b | Hecho | — | Variantes por zona: zonas excluidas, `solar` y coproducto de extracción en la construcción; modificadores de zona (`fe_construction_modifier`: producción, viviendas, energía generada) aplicados en energía, viviendas y producción y editables en la herramienta; borrador con deshielo, desalinizadora, geotérmica y cosechadora atmosférica (helio). 787 tests en verde. Siguiente: D.7 (pantallas y fichas) o fase 0 del plan de edificios. |
| 2026-12-24 | 0.1, 2.3, 2.4 | Propuesta | — | Decididas E1–E5; fichas de extracción, energía, industria y gobierno en `docs/catalogo-edificios.md`, con curva, mercancías, mantenimiento, especialización y ritmo de recetas pendientes de aprobar. |
| 2026-12-24 | 0.1, 2.3, 2.4 | Hecho | — | El usuario aprueba los números. Implementados: curva, mercancías, mantenimiento, tope del gobierno, especialización y lotes por pulso (para todos los edificios, no solo producción). Herramienta de Construcciones reorganizada: árbol por familias y niveles de producto, ficha del edificio elegido y botón de añadir. 800 tests en verde; sin probar contra la base de datos real. |
| 2026-12-24 | Precios | Hecho | — | T1 entre 12 y 24 (hematita la más barata, decisión del usuario); los productos, por ingredientes + energía y mano de obra + aumento de valor (`ProcessingCost`). Detalle en `docs/catalogo-edificios.md` 1.6. Después, los créditos × 10 (inicio, costes de edificios y naves, impuestos, gobierno, mantenimiento), decidido por el usuario. |
| 2026-12-24 | D | Rediseñado | — | A petición del usuario, los tipos Habitable, Minero y Yermo dan paso a clima → terreno → urbanizabilidad. Granja sin yacimiento, criadero cerrado (CON34) y conversión de los mapas y catálogos de antes. |
| 2026-12-25 | Metal ferroso | Hecho | — | Decisión del usuario: hematita + energía → metal ferroso (T1, RES063), que pasa a ser el material básico (nivel 1, existencias iniciales y nave colonia) y la base del acero; el cobre, sin ácidos. `FerrousMetalRedesign` convierte los catálogos de antes. |
| 2026-12-25 | Carbono y alimentos enriquecidos | Hecho | — | Decisión del usuario: el carbono vuelve a salir del grafito (+ energía), en la planta química, tras unas horas saliendo de productos agrícolas; `CarbonFromGraphite` corrige los catálogos guardados así. Alimentos enriquecidos pasa de componente T3 a manufacturado T4 (cambiado por el usuario en la herramienta y pasado al catálogo inicial). |
| 2026-12-25 | Categorías | Hecho | — | Decisión del usuario: siete categorías por función (sección 4); campo `category` en la construcción, automática si está vacía. Al construir en la página del planeta se elige categoría y luego edificio. |
| 2026-12-25 | Metal | Hecho | — | Decisión del usuario: el metal ferroso pasa a llamarse **Metal** y a ser un material refinado (T2). No cambian su precio ni su ritmo. `FerrousMetalRedesign` es ahora `MetalRedesign`. |
| 2026-12-25 | Demoler y gobierno de distrito | Hecho | — | Decisión del usuario: demoler un nivel cada vez, con duración (la mitad que construirlo), y CON47 Gobierno de distrito, que da +20 % de producción en su distrito y más adelante permitirá especializarlo. |
| 2026-12-25 | Dónde van la energía y el agua | Hecho | — | Decisión del usuario: planta eléctrica → **planta solar** (también en el orbital, no en capas de nubes), geotérmica también en Géiseres, desalinizadora **sin yacimiento** (campo `ambientResource`), sin bonificaciones, y depósito de agua y baterías en Logística. `EnergyWaterPlacement` pasa los catálogos ya cargados. |
| 2026-12-25 | Dónde van los extractores | Hecho | — | Decisión del usuario: sin agua en clima Abrasador; la mina saca las menas y la **cantera, los minerales** (cuarzo, azufre y grafito); la gasífera no va en capas de nubes, que son de la cosechadora; sin bonificaciones; todas las reservas en Logística, y desaparece la categoría Infraestructura. `ExtractorPlacement`, `QuarryMinerals` y `ScorchingWithoutWater` pasan los catálogos ya cargados. |
| 2026-12-25 | Asteroides y gaseosos | Hecho | — | Decisión del usuario: asteroides **sin gases** (su parte, al hielo) y gaseosos **sin oxígeno** (`BeltsAndGiants`), hecho. Los edificios de las capas de nubes son **variantes adaptadas** (`GasGiantPlacement`): la cosechadora solo saca su yacimiento, sin helio extra; **satélites solares** (CON48), menos eficientes y más costosos que la planta solar; almacenes y depósitos, en el orbital, nada flotante. Industria y batería planetaria se deciden con su familia. |
| 2026-12-25 | Granjas y cultivo | Hecho | — | Decisión del usuario: la granja, también en Archipiélago y Pantano; la hidropónica, solo donde no se puede construir la granja (campo «sustituye a», `CultivationPlacement`), nunca en las capas de nubes y sí en el orbital; **criadero cerrado eliminado** (`ClosedLivestockRemoval`): el ganado sale solo de la granja. Las centrales de energía cuentan como T0 en la herramienta, igual que los pozos. |
| 2026-12-25 | Dónde va la industria | Hecho | — | Decisión del usuario: ninguna en las capas de nubes; la pesada (también fábrica de vehículos, fábrica militar y refinería espacial, que antes iban en el orbital) solo en distritos naturales; la ligera, también en el orbital (`IndustryPlacement`). Las bonificaciones de la granja se verán con las de distritos y climas. |
| 2026-12-25 | Población, gobierno y defensa | Hecho | — | Decisión del usuario: el gobierno de distrito y la batería planetaria, fuera de las capas de nubes (`OfficeBatteryPlacement`); los demás, igual. **Repaso de dónde va cada edificio, terminado.** Siguen las bonificaciones de climas y terrenos. |
| 2026-12-26 | Bonificaciones de climas y terrenos | Hecho | — | Decisión del usuario: tabla en `docs/diseno-distritos.md` 5.2 (`PlaceBonuses`): granja −20 % en Árido y con Alta insolación, +10 % en Tropical, +20 % con Suelo fértil (antes +50 %) y en Bosque; solar, geotérmica, agua, extractores y cuatro industrias, según el lugar. La Actividad geotérmica solo permite la planta geotérmica. Fuera la característica Ruinas (`RuinsRemoval`). |
| 2026-12-26 | Especialización de distritos | Hecho | — | Decisión del usuario: cinco especializaciones (agrícola, extractiva, energética, industrial y residencial), +10 % para sus edificios, sumado al general (que pasa a +10, +15 y +20 % según el nivel), desde el nivel 3 del gobierno de distrito, que pasa de 1 a 3 niveles (`DistrictOfficeLevels`). La primera elección cuesta 500 créditos; cambiarla es una obra de la cola. Detalle en `docs/diseno-distritos.md` 5.5. |
