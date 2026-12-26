# Distritos de los planetas: diseño

Dónde van los edificios de una colonia. Empezado el 23-12-2026 con tres tipos de distrito (Habitable, Minero y Yermo);
**rediseñado el 24-12-2026** a petición del usuario con clima, terreno y urbanizabilidad, que es lo que describe este
documento y lo que hay en el código. **El 25-12-2026** el usuario cambió la habitabilidad (sí o no), los climas, los
terrenos (salen del clima) y los yacimientos (varios, uno por cupo). El primer modelo está en
`docs/diseno-distritos-anterior.md`. Todos los números
son editables en la herramienta (Lugares y Construcciones): si el personal los ha cambiado, manda la herramienta.

---

## 1. Idea del usuario (24-12-2026)

- Cada distrito tiene **clima** (lo controla el tipo de planeta; un planeta puede tener varios, como los polos) →
  **terreno** (lo controla el planeta y permite algunos edificios) → **urbanizabilidad** (sale del clima, la cambia el
  terreno y limita algunos edificios).
- Además puede tener **yacimientos** (metales, minerales, gases o agua), cada uno en un cupo, y **características** que
  bonifican la fertilidad, la energía, etc.
- El **distrito orbital** es especial y siempre es igual.
- Lo que un planeta no tenga se **compra en las estaciones NPC**.

## 2. Decisiones

| # | Tema | Decisión del usuario |
|---|---|---|
| T1 | Urbanizabilidad | Solo bloquea viviendas, hábitats y edificios políticos. La industria no la mira. |
| T2 | Terreno | Cambia la urbanizabilidad del clima y fija los **cupos** del distrito. |
| T3 | Climas | Varios por planeta. |
| T4 | Yacimientos | **Varios por distrito, cada uno en un cupo.** Ahí va su extractor o cualquier otro edificio, que lo tapa; no se pierde (4.4). |
| T5 | Habitable | El planeta lo es **o no** (4.1). Decide sus climas. |
| T6 | Granjas | Sin yacimiento: las limita el distrito. |
| T7 | Ganado | Solo en la granja. El criadero cerrado se eliminó el 25-12-2026. |
| T8 | Viviendas | Siempre al **100 %** donde la urbanizabilidad las deja. |
| D1 | Nº de distritos | Base del tamaño del planeta × factor de su tipo (± rasgos). |
| D4 | Orbital | Siempre **8 cupos**. |
| D6, D13 | Estrella | La órbita del planeta respecto a la franja habitable cambia la probabilidad de que sea habitable, sus climas y qué tipo de planeta sale (7.2). |
| D9 | Nombres | El yacimiento se nombra por su recurso (*Yacimiento de hematita*). |
| D10, D17 | Coproductos | En recetas y en extracción (7.3). |
| D15 | Natal | **Bueno, pero no perfecto** (6). |
| D16 | Variantes | Añadir una es una ficha nueva en la herramienta, sin código (5.2). |
| D20 | Hábitats | Ni en gaseosos ni en cinturones: su población vive en el orbital. |
| D21 | Edificios del orbital | Centro de gobierno local (uno por colonia, nace con ella) y granja hidropónica. |
| D22 | Inicio del natal | Con el gobierno, un extractor por cada recurso distinto y dos granjas. |
| D23 | Garantía de recursos | Cada sistema tiene todos los recursos extraíbles. Los agrícolas ya no cuentan: se cultivan. |
| T9 | Terreno y clima | El terreno sale del **clima de cada distrito**; el tipo de planeta solo favorece el suyo. Un planeta mezcla climas: uno bueno puede tener polos helados y dunas. |
| T10 | Demoler | Un nivel cada vez, con duración (5.4). |
| T11 | Gobierno de distrito | En los distritos no orbitales: +10, +15 o +20 % de producción en el suyo, según su nivel. A nivel 3 permite especializarlo (5.5). |

Las cantidades de yacimientos por terreno están **a prueba**. Lo que propuso Claude y no se ha discutido: los
porcentajes de los terrenos en cada clima, los números de la demolición y el coste del gobierno de distrito.

## 3. Modelo

```
planeta (tipo, tamaño, órbita, estrella, rasgos)
  ├─ habitable: sí o no
  ├─ distrito orbital: siempre 8 cupos
  └─ distritos naturales = base del tamaño × factor del tipo ± rasgos
       └─ cada uno:
            1. clima            por el tipo de planeta, si es habitable y su órbita  → urbanizabilidad de partida
            2. terreno          por el clima × lo típico del tipo de planeta         → cupos, edificios, ± urbanizabilidad
            3. características  0 a 2 (costa, suelo fértil, geotérmica…)             → bonificaciones y bloqueos
            4. yacimientos      entre el mínimo y el máximo del terreno, uno por cupo
```

**Urbanizabilidad** = la del clima + los pasos del terreno + los de las características, entre Nula y Alta:

| Nivel | Qué permite |
|---|---|
| Nula | Nadie vive ahí: solo industria y extracción |
| Baja | Hábitats |
| Media | Hábitats y viviendas |
| Alta | También edificios políticos (diplomático) |

Ser habitable no pone más límites por su cuenta: todo sale del clima. Además, solo los planetas habitables dan población
base por sus distritos, y una nave colonia desembarca allí a todos sus colonos (en los demás, el mínimo).

Las reglas están en `DistrictRules` (sin azar) y el orden de las tiradas, en `DistrictRoller`.

## 4. Catálogo de lugares

### 4.1 Habitable y climas

**Habitable** = base del tipo × factor de la órbita ± rasgos. Sale en torno al 25 % de los planetas. El natal, siempre.

| Tipo | Base | | Zona orbital | Factor |
|---|---|---|---|---|
| Continental | 95 % | | Abrasadora | × 0,1 |
| Oceánico | 90 % | | Cálida | × 0,6 |
| Desértico | 50 % | | Templada | × 1 |
| Helado | 35 % | | Fresca | × 0,6 |
| Volcánico | 15 % | | Helada | × 0,1 |
| Los demás | Nunca | | | |

Rasgos: Clima templado +20 puntos, Gravedad alta −15, Radiactivo lo hace no habitable.

| Código | Clima | Urbanizabilidad | % en cada tipo, antes de la órbita |
|---|---|---|---|
| | **Planetas habitables** | | |
| ZON01 | Templado | Alta | Continental 55 · oceánico 45 · desértico 10 · helado 10 · volcánico 15 |
| ZON15 | Tropical | Media | Continental 20 · oceánico 40 · volcánico 40 |
| ZON02 | Árido | Media | Continental 15 · desértico 80 · volcánico 45 |
| ZON03 | Helado (polar) | Media | Continental 10 · oceánico 15 · desértico 10 · helado 90 |
| | **Planetas no habitables** | | |
| ZON13 | Abrasador | Baja | Continental 15 · oceánico 10 · desértico 45 · volcánico 65 · rocoso 15 |
| ZON16 | Glacial (polar) | Baja | Continental 20 · oceánico 30 · desértico 10 · helado 75 · rocoso 15 |
| ZON17 | Tóxico | Baja | Continental 65 · oceánico 60 · desértico 25 · helado 10 · volcánico 30 · rocoso 5 |
| ZON14 | Sin atmósfera | Baja | Desértico 20 · helado 15 · volcánico 5 · rocoso 65 · lunas y cinturones 100 |
| ZON09 | Atmósfera densa | Nula | Gaseoso 100 |

- En **Abrasador** no hay yacimientos de agua (decidido por el usuario, 25-12-2026): su parte se reparte entre las demás
  familias del terreno. Es un dato de cada clima o característica (`blockedFamily`, «Sin yacimientos de»).
- La órbita los multiplica: cerca de la estrella, Árido y Abrasador hasta × 3; lejos, Helado y Glacial hasta × 3.
- **Polos**: un planeta con 5 distritos o más tiene al menos uno Helado (Glacial si no es habitable), si ese clima puede
  salir en él.

### 4.2 Terrenos

| Código | Terreno | Cupos | Urb. | Yacimientos | De qué (%) |
|---|---|---|---|---|---|
| TER01 | Llanura | 7 | — | 0–2 | Menas 50, minerales 10, agua 40 |
| TER02 | Colinas | 5 | — | 1–2 | Menas 50, minerales 40, agua 10 |
| TER03 | Montaña | 3 | −1 | 2–3 | Menas 60, minerales 40 |
| TER04 | Cuenca | 5 | — | 1–3 | Gases 55, agua 45 |
| TER05 | Campo volcánico | 3 | −1 | 2–3 | Menas 45, minerales 45, gases 10 |
| TER06 | Asteroides | 3 | −3 | 2–3 | Menas 50, minerales 30, agua (hielo) 20 |
| TER07 | Capas de nubes | 5 | −3 | 3–5 | Gases 100, sin oxígeno |
| TER08 | Bosque | 5 | — | 0–1 | Menas 20, minerales 10, agua 70 |
| TER09 | Archipiélago | 4 | — | 1–2 | Minerales 10, gases 20, agua 70; siempre con Costa |
| TER10 | Pantano | 4 | — | 1–3 | Minerales 10, gases 65, agua 25 |
| TER11 | Dunas | 6 | −1 | 1–2 | Menas 20, minerales 70, gases 10 |
| TER12 | Casquete de hielo | 4 | −1 | 2–3 | Gases 20, agua 80 |
| TER13 | Géiseres | 4 | — | 2–3 | Minerales 15, gases 65, agua 20 |
| TER14 | Cráter | 4 | — | 2–3 | Menas 55, minerales 30, gases 10, agua 5 |

Asteroides y Capas de nubes son de cinturones y gaseosos (12 % y 88 %, los anillos) y traen su propio clima. Los demás
salen del clima del distrito (%):

| Clima | Llanura | Colinas | Montaña | Cuenca | Volcánico | Bosque | Archip. | Pantano | Dunas | Casquete | Géiseres | Cráter |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Templado | 25 | 20 | 12 | 12 | 3 | 18 | 5 | 5 | | | | |
| Tropical | 15 | 12 | 10 | 10 | 5 | 25 | 8 | 15 | | | | |
| Árido | 25 | 17 | 17 | 8 | 3 | | | | 30 | | | |
| Helado | 20 | 13 | 17 | 10 | 2 | 10 | | | | 23 | 5 | |
| Abrasador | 15 | 12 | 20 | 8 | 20 | | | | 20 | | 5 | |
| Glacial | 15 | 10 | 17 | 10 | 2 | | | | | 30 | 8 | 8 |
| Tóxico | 17 | 13 | 13 | 15 | 10 | | 8 | 18 | | | 6 | |
| Sin atmósfera | 17 | 18 | 25 | 10 | 5 | | | | | | | 25 |

Y cada tipo de planeta multiplica el suyo: oceánico, Archipiélago × 8; volcánico, Campo volcánico × 4; desértico, Dunas ×
1,5; helado, Casquete × 1,5; rocoso, Montaña × 1,5; luna, Cráter × 1,5.

### 4.3 Características

Como mucho dos por distrito, cada una con su probabilidad según el tipo de planeta, la órbita y la estrella.

| Código | Característica | Efecto | No sale en |
|---|---|---|---|
| ZON04 | Costa | Al menos uno de sus yacimientos es de agua; permite la desalinizadora | Árido, Abrasador, Glacial, sin atmósfera, atmósfera densa; terrenos secos |
| ZON05 | Actividad geotérmica | Permite la planta geotérmica, sin bonificarla | Atmósfera densa; asteroides |
| ZON06 | Alta insolación | Planta solar +20 %, granja −20 % | Atmósfera densa |
| ZON07 | Irradiado | Un nivel menos de urbanizabilidad; sin granjas | Con Suelo fértil |
| ZON08 | Inestable | Dos cupos menos; sin industria pesada | Atmósfera densa |
| ZON12 | Suelo fértil | Granjas +20 % | Helado, Glacial, Abrasador, Tóxico, sin atmósfera, atmósfera densa, Irradiado; pantano y terrenos secos |

Ruinas (ZON11) se quitó el 26-12-2026 (decisión del usuario, `RuinsRemoval`); nunca llegó a salir en un mapa. Las
bonificaciones de cada característica, en 5.2.

Terrenos secos: montaña, campo volcánico, asteroides, capas de nubes, dunas, casquete de hielo, géiseres y cráter.

Los rasgos Fértil (+150 %) y Ecosistema hostil (−80 %) del planeta cambian la probabilidad de Suelo fértil.

### 4.4 Yacimientos

- Cada distrito saca tantos como diga su terreno, en cupos al azar y uno por cupo. Cada uno tiene su recurso y su riqueza.
- El **extractor** (mina, pozo, cantera, gasífera…) solo se construye en el cupo de un yacimiento que pueda sacar. La
  desalinizadora es la excepción: saca el agua del mar y va en un cupo **sin** yacimiento.
- En ese cupo cabe **cualquier otro edificio** que admita el distrito: el yacimiento queda tapado, sin usar, y vuelve al
  demolerlo.
- Cada sistema tiene todos los recursos extraíbles (`ResourceGuarantee`): si falta uno, cambia un yacimiento repetido; si
  no, lo añade en un cupo libre; si tampoco, añade un distrito. Nunca pone un recurso en un tipo de planeta donde pesa 0 (oxígeno
  en un gaseoso): si no hay otro sitio en el sistema, falta. Medido en 40 galaxias de 4 jugadores (25-12-2026): a un 4 %
  de los sistemas les falta algo, casi siempre gases; a ningún sector le falta nada.

## 5. Edificios

### 5.1 Dónde va cada uno

| Edificio | Terreno | Además |
|---|---|---|
| Viviendas | Cualquiera, orbital | Urbanizabilidad Media |
| Hábitat | Cualquiera, orbital | Urbanizabilidad Baja |
| Edificio diplomático | Cualquiera, orbital | Urbanizabilidad Alta |
| Granja | Llanura, Colinas, Cuenca, Bosque, Archipiélago, Pantano | Templado, Tropical o Árido, sin Irradiado |
| Granja hidropónica | Donde no se puede construir la granja, y el orbital | Sin Atmósfera densa (capas de nubes) |
| Industria pesada (refinerías metalúrgica y tecnológica, química, polímeros, taller, fábrica de vehículos, fábrica militar, refinería espacial) | Llanura, Cuenca, Campo volcánico, Asteroides, Dunas, Cráter | Sin Inestable; nunca en el orbital |
| Industria ligera (alimentaria, electrónica, civil) | Cualquiera, orbital | Sin Atmósfera densa (capas de nubes) |
| Planta solar | Cualquiera, orbital | Sin Atmósfera densa (capas de nubes) |
| Planta geotérmica | Campo volcánico, Géiseres o Actividad geotérmica | No en el orbital |
| Satélites solares | Capas de nubes | Con Atmósfera densa; no en el orbital |
| Almacenes y depósitos | Cualquiera, orbital | Sin Atmósfera densa (capas de nubes) |
| Extracción | El cupo de su yacimiento | Variantes del agua y del gas (5.2); nunca en el orbital |
| Gobierno de distrito | Cualquiera menos el orbital | Uno por distrito (5.5); sin Atmósfera densa (capas de nubes) |
| Batería planetaria | Cualquiera menos el orbital | Sin Atmósfera densa (capas de nubes) |
| Astillero, plataforma de defensa, centro de gobierno, colonia lunar, base estelar | Solo el orbital | — |

En el orbital no se mira la urbanizabilidad. Cada construcción guarda estas condiciones como datos: terrenos, zonas
requeridas (alguna), zonas excluidas (ninguna), a qué construcción sustituye (solo va donde esa no cabe) y si trabaja al
aire libre; la urbanizabilidad la pone su clase
(`ConstructionKind`). Las comprueba `BuildRules`.

### 5.2 Variantes y modificadores

Una variante es una construcción normal con sus zonas requeridas o excluidas; añadir otra es una ficha nueva.

| Edificio | Dónde | Qué cambia |
|---|---|---|
| Pozo | Yacimiento de agua, salvo en Helado, Glacial o Sin atmósfera | — |
| Planta de deshielo | Yacimiento de agua en Helado, Glacial o Sin atmósfera | Más energía que el pozo |
| Desalinizadora | Costa, en un cupo sin yacimiento | Saca como un yacimiento normal; más energía que el pozo |
| Planta solar | Cualquiera menos Atmósfera densa, y el orbital | Según la estrella |
| Satélites solares | Atmósfera densa (capas de nubes) | Según la estrella; menos energía y más caros que la planta solar |
| Planta geotérmica | Actividad geotérmica, Campo volcánico o Géiseres | No depende de la estrella |
| Mina | Yacimiento de hematita, bauxita o calcopirita | — |
| Cantera | Yacimiento de cuarzo, azufre o grafito | — |
| Gasífera | Yacimiento de gas, salvo en Atmósfera densa | — |
| Cosechadora atmosférica | Yacimiento de gas en Atmósfera densa (capas de nubes) | Solo saca su yacimiento |

**Capas de nubes** (decidido por el usuario, 25-12-2026): los edificios de los gigantes gaseosos son variantes adaptadas.
Hechas: cosechadora y satélites solares. Los **almacenes y depósitos** van en el orbital, nada flotante, y ahí va también la
granja hidropónica y la industria ligera; la pesada no va en ningún gaseoso, salvo en sus anillos. Tampoco van
el gobierno de distrito ni la batería planetaria: en las nubes solo quedan la cosechadora y los satélites solares.

**Bonificaciones** (decididas por el usuario, 26-12-2026; `PlaceBonuses`). Un clima suele dar ±10 % y una característica o un
terreno, ±20 %; las de un mismo distrito se suman (de −40 % a +50 %) y no cuentan en el orbital.

| Edificio | Clima | Característica | Terreno |
|---|---|---|---|
| Granja | Tropical +10 · Árido −20 | Suelo fértil +20 · Alta insolación −20 | Bosque +20 |
| Planta solar (energía) | Árido +20 · Sin atmósfera +10 · Helado −10 · Glacial −20 | Alta insolación +20 | — |
| Planta geotérmica (energía) | Abrasador +10 | — | Campo volcánico +20 · Géiseres +20 |
| Planta atmosférica | Templado +10 | — | — |
| Planta de deshielo | Helado +10 · Glacial +20 | — | Casquete de hielo +20 |
| Desalinizadora | — | — | Archipiélago +20 |
| Mina | — | Inestable +10 | Montaña +20 · Cráter +20 |
| Cantera | — | Inestable +10 | Colinas +20 · Dunas +20 |
| Gasífera | Tóxico +10 | — | Cuenca +20 · Pantano +20 |
| Planta química | Tóxico +10 | — | — |
| Refinería tecnológica | Sin atmósfera +10 | — | — |
| Refinería espacial | — | Irradiado +10 | — |
| Planta alimentaria | — | Costa +10 | — |

Sin bonificación: Atmósfera densa, Llanura, Asteroides y Capas de nubes. La Actividad geotérmica solo **permite** la planta
geotérmica.

Los modificadores están en `fe_construction_modifier` (construcción, clima, característica o terreno, efecto, %).

### 5.3 Comida

- **Granja**: 10 unidades por nivel y turno de trabajo, repartidas entre vegetal, animal y productos agrícolas; se
  puede especializar. No gasta materias primas ni necesita yacimiento.
- **Granja hidropónica**: agua + energía → vegetal. Sustituye a la granja: si cambia dónde va una, cambia la otra.
- El **ganado** y los **productos agrícolas** salen solo de la granja: donde no la hay, llegan de otra colonia o se compran.

### 5.4 Demoler

- Un **nivel cada vez**, en la misma cola que las obras. Tarda **la mitad** de lo que costó construir ese nivel
  (`BuildCosts.DEMOLITION_TIME`). No cuesta ni devuelve nada, y se puede cancelar.
- El edificio funciona hasta que termina. Al quitar el nivel 1, su cupo queda libre.
- Por debajo del nivel 3 pierde la especialización. Lo que ya no cabe en el almacén se queda, pero no crece.
- No se demuelen el centro de gobierno, la colonia lunar ni la base estelar.

### 5.5 Gobierno de distrito

CON47, categoría Administración: uno por distrito natural (no en capas de nubes), 3 niveles, 3.000 créditos, 4 h y 2 de energía por nivel. Los
edificios de su distrito producen un **10, 15 o 20 % más** a nivel 1, 2 y 3 (extracción y recetas; no la energía). La ficha de
la construcción lleva el del nivel máximo; el nivel 1 da la mitad y los demás suben por igual.

**Especialización del distrito** (decidida por el usuario, 26-12-2026; `DistrictSpecialization`, `DistrictBonus`). Con el gobierno
de distrito a **nivel 3** se elige una, que da **+10 %** a sus edificios y se suma al general:

| Especialización | Edificios | Qué mejora |
|---|---|---|
| Agrícola | Granja, granja hidropónica, planta alimentaria | Producción |
| Extractiva | Todos los extractores, desalinizadora, planta atmosférica | Producción |
| Energética | Planta solar, planta geotérmica | Energía generada |
| Industrial | Las demás refinerías y fábricas | Producción |
| Residencial | Viviendas, hábitat | Habitantes que aloja |

- La primera elección cuesta 500 créditos (decidido por el usuario) y es al momento. Cambiarla es una obra más de la cola, con los créditos y el tiempo de la mejora a
  nivel 3 (9.600 créditos y 9 h); mientras dura sigue valiendo la anterior, y cancelarla devuelve los créditos.
- Si el gobierno de distrito baja del nivel 3, se pierde.
- Se elige en la tarjeta del propio gobierno de distrito. Como a todos los edificios, el centro de gobierno local le limita el nivel.

## 6. Planeta natal

Continental grande en la franja habitable, 9 distritos y el orbital. Igual para todos.

| # | Terreno | Clima | Características | Yacimientos | Cupos |
|---|---|---|---|---|---|
| 1 | Llanura | Templado | Suelo fértil | — | 7 |
| 2 | Bosque | Templado | — | — | 5 |
| 3 | Cuenca | Templado | Costa | Agua, agua | 5 |
| 4 | Colinas | Templado | — | Hematita, hematita | 5 |
| 5 | Montaña | Árido | — | Calcopirita, calcopirita | 3 |
| 6 | Montaña | Árido | — | Cuarzo, cuarzo | 3 |
| 7 | Montaña | Templado | — | Grafito (**Pobre**), hematita | 3 |
| 8 | Llanura | Árido | — | — | 7 |
| 9 | Montaña (polo) | Helado | — | Agua | 3 |

Total: 41 cupos + 8 del orbital = **49**, con 11 yacimientos. Le faltan bauxita, azufre y los gases: están en otro cuerpo
de su sistema o se compran. Empieza con el centro de gobierno, un extractor de cada recurso (5) y dos granjas.

## 7. Números de apoyo

### 7.1 Número de distritos

**Base por tamaño**: diminuto 2 · pequeño 3 · mediano 5 · grande 7 · enorme 9.
**Factor por tipo de planeta**: continental, desértico, rocoso y luna 100 % · helado y volcánico 90 % ·
oceánico 80 % · gaseoso 60 % · cinturón 120 %. Se redondea; mínimo 1. (El natal tiene 9 por plantilla.)

### 7.2 Estrella: franja habitable y zona orbital

| Estrella | Órbitas de la franja | Máx. planetas |
|---|---|---|
| Enana roja | 1 | 4 |
| Naranja | 1–2 | 6 |
| Amarilla | 2–3 | 7 |
| Blanca | 3–4 | 6 |
| Gigante azul | 4–5 | 5 |
| Gigante roja | 4–5 | 5 |
| Enana blanca | 1 | 3 |
| Púlsar | Ninguna | 3 |

| Zona orbital | Distancia a la franja | Habitable | Tipos de planeta favorecidos |
|---|---|---|---|
| Abrasadora | 2 órbitas o más hacia dentro | × 0,1 | Volcánico, desértico |
| Cálida | 1 hacia dentro | × 0,6 | Desértico, volcánico |
| Templada | Dentro | × 1 | Continental, oceánico |
| Fresca | 1 hacia fuera | × 0,6 | Helado, gaseoso |
| Helada | 2 o más hacia fuera | × 0,1 | Helado, gaseoso |

### 7.3 Coproductos

Una receta da su producto y, además, otros en menor cantidad. Una extracción también puede, aunque hoy ninguna lo hace
(el helio de la cosechadora se quitó el 25-12-2026). El precio del producto descuenta lo que
valen (método del crédito, `PriceModel`).

| Receta | Producto | Coproducto |
|---|---|---|
| Aluminio | Aluminio | Hematita × 0,2 |
| Silicio refinado | Silicio refinado | Obleas de cuarzo × 0,2 |
| Electrólisis (planta química) | Hidrógeno | Oxígeno × 1 |
| Separación de aire (planta atmosférica, clima Templado o Tropical) | Nitrógeno | Oxígeno × 0,5 |

## 8. Partidas y catálogos de antes

Se convierten solos, una vez, al arrancar:

- **Catálogos** (`PlaceTerrainRedesign`, `ConstructionTerrainRedesign`): los tipos viejos pasan a terrenos y se vuelven a
  cargar los porcentajes de distritos, climas y características. En las construcciones se respeta lo que cambió el
  personal; una lista de distritos editada pasa a "cualquier distrito natural".
- **Mapas** (`DistrictTerrainRedesign`): cada distrito toma el terreno más parecido y conserva sus cupos, sus edificios y
  sus yacimientos; los agrícolas pasan a Suelo fértil. No ganan polos ni terrenos nuevos: eso solo sale en partidas
  nuevas. Un edificio que ya no cabría en su distrito sigue funcionando, pero no se puede ampliar.

**Cambio del 25-12-2026.** El catálogo pasa solo una vez al nuevo modelo (`PlaceClimateRedesign`,
`ConstructionClimateRedesign`), respetando lo editado salvo en los porcentajes que cambian de sentido (climas y terrenos por
tipo de planeta). **Las partidas no se convierten**, por decisión del usuario: arrancan, pero sus planetas cuentan como no
habitables y en sus yacimientos no se pueden construir extractores nuevos. Hay que borrarlas.

## 9. Pasos

- [x] Clima, terreno, urbanizabilidad y características: catálogo, generador, obras, granjas, criadero, herramienta y
  página del planeta (24-12-2026). Con tests; **falta probarlo con la base de datos real**.
- [x] Habitable sí o no, 9 climas, 14 terrenos según el clima, varios yacimientos por distrito, demoler y gobierno de
  distrito (25-12-2026). Con tests y probado en una base de datos temporal, nueva y actualizada desde la anterior.
- [x] Dónde va cada edificio, por familias, con el usuario (25-12-2026).
- [x] Bonificaciones de climas, características y terrenos (26-12-2026, `PlaceBonuses`), y fuera la característica Ruinas.
- [x] Especialización de distritos, desde el gobierno de distrito a nivel 3 (26-12-2026).
- [ ] Probarlo jugando y ajustar los números (sección 2).
- [ ] El efecto del rasgo de planeta Ruinas imperiales (la característica Ruinas ya no existe).
- [ ] Más adelante: recicladora de agua, acuicultura, reactor de fusión, colector orbital.
