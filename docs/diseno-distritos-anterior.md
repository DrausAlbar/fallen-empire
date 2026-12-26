# Distritos de los planetas: modelo anterior (sustituido)

> Sustituido el 24-12-2026 por `docs/diseno-distritos.md`. Se guarda solo como historia de las decisiones.

Primer paso del catálogo de edificios (`docs/plan-edificios.md`, fase D): antes de diseñar los edificios hay que fijar
dónde van. Empezado el 23-12-2026. Lo decidido está en la [sección 2](#2-decisiones-tomadas); lo que falta, en la
[sección 6](#6-preguntas-abiertas).

---

## 1. Idea del usuario (23-12-2026)

- Cada planeta tiene una cantidad de distritos según su tipo (y su tamaño).
- Cada distrito tiene **cupos** para edificios según su **tamaño**, distinto entre distritos.
- Los **tipos de distrito** salen de la **habitabilidad** del planeta y de su tipo; la **estrella** también influye.
- Hay **tipos y subtipos** (p. ej. *Distrito minero – Yacimiento de hematita*, *Distrito habitable – Zona fértil*).
- **El tipo y los subtipos del distrito desbloquean, bloquean o cambian edificios**: una planta de agua no rinde igual
  sobre un acuífero que sobre hielo; unas viviendas en zona habitable no alojan lo mismo que un hábitat en un
  distrito no habitable.
- Lo que un planeta no tenga se **compra en las estaciones NPC**.

## 2. Decisiones tomadas

| # | Tema | Decisión (usuario, 23-12-2026) |
|---|---|---|
| D1 | Nº de distritos | Base del tamaño del planeta × factor del tipo de planeta (± rasgos). |
| D2 | Agua y gases | No son tipos de distrito: son **subtipos** (yacimientos). |
| D3 | Subtipos | Un distrito puede tener **varios subtipos**, pero **un solo yacimiento** (una fuente). |
| D4 | Cupos | Distritos de **3, 5 o 7 cupos**, variable entre distritos, según el tipo y el tamaño del planeta. El **orbital, siempre 8** (cambiado el 24-12-2026; antes, de 4 a 8 según tipo y tamaño). |
| D5 | Habitabilidad | El % de distritos habitables sale de la habitabilidad del planeta (× 0,75, editable). |
| D7 | Planeta natal | Con la mayor cantidad posible de recursos básicos; lo que falte se compra en las estaciones NPC. Se puede tocar el árbol de recursos si hace falta. |
| D8 | Partidas existentes | Las de colonias son de prueba: se borran. Hacer lo necesario para que el cambio funcione. |
| D6 | Estrella | Suma o resta habitabilidad según la **órbita del planeta**: cada tipo de estrella tiene su **franja habitable** (órbitas); dentro, bonificación; fuera, penalización (más caliente hacia dentro, más fría hacia fuera). |
| D10 | Coproductos | Sí: **opción A**, coproductos en las recetas (sección 3.6). |
| D13 | Tipo de planeta | También según la zona orbital: la órbita multiplica los pesos de cada tipo (7.2). |
| D15 | Natal | **Bueno, pero no perfecto**: le faltan algunos recursos y alguno es pobre (7.9). |
| D16 | Variantes | Muchos edificios tienen variantes según el distrito (granja → granja hidropónica, agua → deshielo…). **Añadir una debe ser fácil**: una ficha nueva en la herramienta, sin código (7.7). |
| D17 | Árbol de recursos | Se pueden cambiar algunas recetas de T1 para que den varios recursos refinados (7.8). |
| D11 | Base de distritos | 2/3/5/7/9 por tamaño (aprobado con el catálogo). |
| D19 | Oxígeno | No es soporte vital. Más usos de los recursos, en el futuro. |
| D20 | Hábitats | **No hay hábitats en gaseosos ni en cinturones**: su población vive solo en el distrito orbital. Se hace con **zonas requeridas**: un edificio pide zonas y solo va en un distrito natural que tenga alguna; el hábitat pide un clima (Templada, Árida o Helada). |
| D21 | Distrito orbital | Tiene varios **edificios especiales**; entre ellos, el **centro de gobierno local** (uno por colonia, ya construido al fundarla; da energía sin depender del sol y créditos en cada pulso: **12 de energía y 10 créditos por nivel**, confirmado el 24-12-2026) y la **granja hidropónica** (agua + energía → vegetal: la comida de gaseosos y cinturones). |
| D22 | Inicio del natal | Empieza con el **extractor de cada yacimiento** a nivel 1 (minas, granjas, pozo) y con el **centro de gobierno**, que da los primeros créditos. |
| D24 | Granja y pozo | En el distrito Habitable (la granja, donde haya yacimiento agrícola; el pozo, también en los acuíferos). |
| D9 | Nombres | Según el contexto: el recurso conserva su nombre (**hematita**, que usan las recetas y el mercado) y el yacimiento se nombra por su recurso (*Yacimiento de hematita*), para que el jugador vea qué saca de él. |
| D23 | Garantía de recursos | Cada sistema tiene los recursos que sus planetas **pueden** dar: un distrito habitable solo se añade a un planeta cuyo tipo tiene habitabilidad, así que un sistema de gaseosos y cinturones se queda sin yacimientos agrícolas: hace vegetal con la granja hidropónica del orbital o compra lo demás (23-12-2026; la hidropónica, 24-12-2026). |

## 3. Modelo

```
planeta (tipo, tamaño, estrella, rasgos)
  ├─ distrito orbital: siempre 8 cupos (lo crea la nave colonia)
  └─ nº de distritos = base del tamaño × factor del tipo ± rasgos
       └─ cada distrito:
            1. tipo        Habitable (según habitabilidad) · Minero · Yermo (el resto, por el tipo de planeta)
            2. tamaño      3 · 5 · 7 cupos (pesos por tipo y tamaño de planeta)
            3. zonas       0..n subtipos de terreno (clima, costa, geotérmica…), con exclusiones
            4. yacimiento  0..1 subtipo con recurso → la fuente del distrito (riqueza del sector, como ahora)
```

### 3.1 Tipos de distrito

| Tipo | Para qué | Cómo sale |
|---|---|---|
| **Habitable** | Viviendas, servicios, industria ligera, granjas (con Zona fértil) | % = habitabilidad × 0,75 (con rasgos y estrella) |
| **Minero** | Extracción: minas, canteras, gasíferas, agua | El resto de distritos se reparte entre Minero y Yermo por los pesos del tipo de planeta |
| **Yermo** | Industria pesada, energía, defensas | " |

### 3.2 Yacimientos (subtipo con recurso; como mucho uno por distrito)

| Yacimiento | Recurso | Tipo donde sale |
|---|---|---|
| Yacimiento de hematita / bauxita / calcopirita | Esa mena | Minero |
| Veta de cuarzo · Depósito de azufre · Veta de grafito | Ese mineral | Minero |
| Bolsa de hidrógeno / helio / nitrógeno / oxígeno | Ese gas | Minero (casi todos en los gaseosos) |
| Acuífero | Agua | Minero o Habitable |
| Casquete de hielo | Agua | Minero (helados, lunas) |
| Mar | Agua | Habitable con Costa (oceánicos) |
| Zona fértil (vegetal, animal o productos agrícolas) | Ese agrícola | Habitable |

### 3.3 Zonas (subtipos de terreno, varias por distrito)

| Zona | Efecto (borrador) | Excluye | Frecuente en |
|---|---|---|---|
| Templada | Viviendas al 100 % | Árida, Helada | Continental, oceánico |
| Árida | Viviendas al 70 %; solar +20 % | Templada, Helada | Desértico |
| Helada | Viviendas al 70 %; el agua sale como hielo | Templada, Árida | Helado, lunas |
| Costa | Permite el yacimiento Mar y la acuicultura | Árida | Oceánico |
| Geotérmica | Permite la planta geotérmica | — | Volcánico (y rasgo Geotermia) |
| Expuesta | Solar +50 % (según la estrella) | — | Junto a estrellas blancas y azules |
| Irradiada | Viviendas al 50 %; bloquea granjas | — | Púlsar, gigante azul |
| Inestable | Un tamaño menos (7 → 5 → 3); bloquea industria pesada | — | Volcánico (y rasgo Superficie inestable) |
| Atmósfera densa | Sin superficie: plataformas flotantes; ni viviendas ni hábitats (D20) | — | Gaseoso |
| Microgravedad | Ni viviendas ni hábitats (D20); minas +20 % | — | Cinturón, lunas diminutas |
| Ruinas | Permite la excavación de ruinas | — | Rasgo Ruinas imperiales |

### 3.4 Reglas de distrito sobre los edificios

Cada construcción lleva una lista de reglas: **contexto** (tipo, zona o yacimiento) → **efecto**. Efectos posibles:

- **Permitir** o **bloquear** el edificio.
- **Variantes**: el cupo ofrece el grupo ("Extracción de agua") y las variantes que valen ahí; si vale más de una, elige el jugador (sistema en 7.7).
- **Modificar** por %: viviendas, producción, energía, puestos.

Ejemplos:

| Edificio | Contexto | Resultado |
|---|---|---|
| Extracción de agua | Acuífero / Casquete de hielo / Mar | Pozo / Planta de deshielo (más energía, más rendimiento) / Desalinizadora |
| Viviendas | Habitable templado / árido o helado / irradiado | 100 % / 70 % / 50 % de alojamiento |
| Viviendas | Minero o Yermo | Bloqueadas: se construye un **Hábitat** (40 %) |
| Granja | Sin Zona fértil / con Árida | Bloqueada / −30 % |
| Planta eléctrica | Geotérmica / Expuesta | Variante Planta geotérmica / solar × 1,5 |
| Industria pesada | Inestable | Bloqueada |

### 3.5 Influencia de la estrella

1. **Franja habitable por órbita** (D6): cada tipo de estrella fija las órbitas de su franja. La órbita del planeta
   decide su **zona orbital** (caliente, templada o fría), que suma o resta habitabilidad y cambia el clima de sus
   distritos. Números en la sección 7.2.
2. **Probabilidad de zonas**: blanca y gigante azul → Expuesta; púlsar y gigante azul → Irradiada.

### 3.6 Coproductos: un mineral que da varios recursos

Pregunta del usuario: ¿la hematita puede dar más de un recurso al refinarse, para surtir un planeta con menos
yacimientos? Sí, y tiene base real. Hoy cada receta da un solo producto (`fe_recipe.product_id` único) y todas son
1 : 1 (los ingredientes no tienen cantidad: valen 1). Tres formas de hacerlo:

| Opción | Cómo | Ejemplos |
|---|---|---|
| **A. Coproductos en las recetas** (recomendada) | Una receta da su producto y, además, uno o varios **coproductos** en menor cantidad | Calcopirita → cobre + azufre (es un sulfuro de cobre y hierro) · Bauxita → aluminio + algo de hematita (el "barro rojo") · **Electrólisis**: agua + mucha energía → hidrógeno + oxígeno · **Separación de aire** (planetas con atmósfera respirable) → nitrógeno + oxígeno |
| B. Yacimientos mixtos | Un yacimiento saca dos recursos a menor ritmo | Yacimiento de sulfuros (calcopirita + azufre), Bolsa mixta (hidrógeno + helio) |
| C. Menas compuestas | Recursos brutos nuevos que se separan en varios | Mena polimetálica, regolito |

Con la opción A, un natal completo necesitaría solo **9 yacimientos**: agua, hematita, bauxita, calcopirita, cuarzo,
grafito y los tres agrícolas (en Zonas fértiles de distritos habitables). El azufre saldría de la calcopirita, el
hidrógeno y el oxígeno del agua, y el nitrógeno del aire. Solo el **helio** habría que comprarlo en una estación NPC
o sacarlo de un gaseoso. Coste técnico: una tabla de coproductos por receta; el grafo de recursos (`ResourceGraph`)
y el precio de referencia (`PriceModel`) deben admitir que un recurso tenga varios orígenes y repartir el coste de la
receta entre sus productos.

### 3.7 Garantías

- **Cada sistema tiene todos los recursos extraíbles** (como ahora): si falta uno, se cambia el yacimiento de un
  distrito del cuerpo más afín, o se añade un distrito.
- **Planeta natal de plantilla**: bueno pero no perfecto (D15, plantilla en 7.9); lo que le falte, en su sistema o en la estación NPC.

### 3.8 Cupos totales (aviso)

Con 3/5/7 cupos (media 5) y la base de distritos actual, el natal (continental grande, 11 distritos) pasaría de 37 a
unos **60 cupos** (55 más el orbital). Puede que haya que bajar la base de distritos por tamaño (pregunta D11).

## 4. Lo que cambia en el código

| Pieza | Cambio |
|---|---|
| Catálogo (`map/catalog`) | `fe_district_kind` pasa a los tres tipos; tabla nueva de **subtipos** (zona o yacimiento, recurso, exclusiones); tamaños de distrito (3/5/7; el orbital, siempre 8); factor de distritos en `fe_planet_type`; habitabilidad en `fe_star_type`; pesos nuevos en `fe_place_weight` (tamaños por tipo y tamaño de planeta, zonas y yacimientos por tipo de planeta, multiplicadores de estrella) |
| Mapa de cada partida | `fe_planet_district` con tipo, tamaño, zonas y su único yacimiento (`fe_district_source`, una por distrito); lo que se quite, a `BattleSchemaCleanup` |
| Generador (`map/generation`) | `DistrictRoller`, `BodyGenerator`, `SourcePicker`, `HomePlanet`, `ResourceGuarantee`; huella nueva |
| Colonias | Cupos por distrito (`ColonyLayout`); etiquetas del distrito, grupos de edificio, condiciones de cada variante y modificadores por etiqueta (7.7), en lugar del campo de distritos permitidos |
| Economía (si se elige la opción A) | Coproductos en las recetas; `ResourceGraph`, `PriceModel`, producción y herramienta de recetas |
| Herramienta | Lugares (tipos, subtipos, tamaños, cascada y vista previa); Construcciones (reglas de distrito) |
| Pantallas | Detalle del sistema y del planeta, colonia, Dominio, sector |
| Partidas de prueba | Borrar las de colonias antes de implementar (D8) |

## 5. Siguientes pasos

- [x] D.1 Modelo decidido (sección 2).
- [x] D.2 Catálogo borrador revisado y aprobado ("avancemos", 23-12-2026; sección 7, con los cambios de D19–D22).
- [x] D.3 Borrador de números (sección 7).
- [x] D.4a **Catálogo de lugares**: tres tipos de distrito (Fértil pasa a yacimiento de Habitable), zonas
  (`fe_district_zone`), tamaños de distrito (`fe_district_size`), zonas orbitales (`fe_orbit_band`), franja de cada
  estrella, factor de distritos y cupos del orbital por tipo y tamaño, natal en la plantilla de galaxia; tablas de
  pesos nuevas; pasos `ensure*` sobre el catálogo cargado; herramienta Lugares (fichas y tablas nuevas).
- [x] D.4b **Generador y mapa**: la órbita decide tipo de planeta y habitabilidad; cada distrito con tipo, tamaño,
  zonas y como mucho un yacimiento; cupos del orbital; natal de plantilla; garantía de recursos; entidades
  (`fe_planet_district`, `fe_planet`) y guardado; tests puros.
- [x] D.5a **Colonias**: cupos por distrito y del orbital en las obras y las pantallas; la granja pasa al Habitable y el
  pozo también va en él (`ConstructionCatalogBaseline.ensureDistrictRedesign`).
- [x] D.5c **Distrito orbital** (24-12-2026): siempre 8 cupos (`DistrictRules.ORBITAL_SLOTS`); **zonas requeridas**
  en cada construcción (`required_zones`, `BuildRules.NO_ZONE`): el hábitat pide clima, así que no va en gaseosos ni
  cinturones (D20); **centro de gobierno local** (clase `LOCAL_GOVERNMENT`, CON27: +12 de energía sin sol y 10
  créditos por nivel y pulso, uno por colonia, `BuildRules.uniqueProblem`) que sustituye a la energía gratis del
  orbital; **granja hidropónica** (CON28, edificio BLD018, receta REC046 agua + energía → vegetal; el vegetal sigue
  siendo materia prima en precios y cadenas); `ColonyStart`: toda colonia nace con el gobierno y la natal, además,
  con el extractor de cada yacimiento (D21, D22).
- [x] D.5b **Variantes** (24-12-2026), hecho con lo mínimo de 7.7: cada variante es una construcción normal con
  **zonas requeridas** (alguna) y **zonas excluidas** (ninguna); no hay grupos ni etiquetas aparte (el tipo de distrito
  ya va en "distritos" y el yacimiento en el edificio de producción). **Modificadores de zona** en `fe_construction_modifier`
  (construcción, zona, efecto Producción / Viviendas / Energía generada, %; los de un edificio se suman, el factor no
  baja de 0; el orbital no tiene zonas). `ConstructionType` gana `excluded_zones`, `solar` (si lo que genera depende de
  la estrella: sustituye a mirar la clase del gobierno) y el coproducto de extracción. Las opciones de obra enseñan el
  efecto de la zona ("producción −30 %"). Borrador (`ConstructionVariantsBaseline`, una vez): planta de deshielo CON30
  (Helada, +50 %, −3), desalinizadora CON31 (Costa, +20 %, −2), planta geotérmica CON32 (Geotérmica, 18 sin sol),
  cosechadora atmosférica CON33 (Atmósfera densa, helio × 0,2); el pozo no va en Helada; la granja no va en Irradiada y
  −30 % en Árida y Helada; viviendas −30 % en Árida y Helada y −50 % en Irradiada; planta eléctrica +50 % en Expuesta y
  +20 % en Árida; mina y cantera +20 % en Microgravedad; la industria pesada no va en Inestable. Quedan para más
  adelante (necesitan algo que no existe): recicladora de agua y acuicultura (recetas nuevas), reactor de fusión
  (energía que consume helio), colector orbital.
- [x] D.6 **Coproductos en recetas** (24-12-2026): tabla `fe_recipe_output` (`RecipeOutput`, cantidad por lote
  obligatoria, hasta 3 por receta); salen con cada lote (`ColonyProductionStep`); precio por el **método del crédito**
  (`PriceModel.productCost`: el producto paga el coste menos lo que valen sus coproductos, como mínimo el 90 % desde el 24-12-2026; antes, el 25 %); el
  grafo dice de dónde más sale un recurso sin cambiar cadenas; la herramienta los edita en la ficha del recurso y los
  enseña en Producción y precios. Borrador: cobre → ácidos 0,3; aluminio → hematita 0,2; silicio → obleas de cuarzo 0,2;
  electrólisis REC047 (planta química: agua 2 + energía 2 → hidrógeno + oxígeno 1); separación de aire REC048 (planta
  atmosférica nueva BLD019 / CON29, solo en zona Templada: energía 2 → nitrógeno + oxígeno 0,5).
- [x] D.6b **Coproductos de extracción** (24-12-2026): un recurso y una cantidad por unidad extraída en la propia
  construcción (no si es lo mismo que el yacimiento). La cosechadora atmosférica da helio × 0,2 con cualquier gas.
- [ ] D.7 Fichas `*Doc`, herramienta de construcciones y pantallas; pasar a la fase 0 del plan de edificios.

## 6. Preguntas abiertas

| # | Pregunta | Recomendación |
|---|---|---|
| — | (Ninguna: D11, D12 y D14 se dan por aprobadas con el "avancemos"; D18 resuelta como D19.) | — |

## 7. Catálogo (borrador para revisar, 23-12-2026)

Todos los números son editables en la herramienta. Los ya existentes que cambian van marcados *(cambia)*.

### 7.1 Número de distritos

**Base por tamaño** *(cambia, propuesta D11)*: diminuto 2 · pequeño 3 · mediano 5 · grande 7 · enorme 9.
**Factor por tipo de planeta**: continental, desértico, rocoso y luna 100 % · helado y volcánico 90 % ·
oceánico 80 % · gaseoso 60 % · cinturón 120 %. Se redondea; mínimo 1.

### 7.2 Estrella: franja habitable y zona orbital

| Estrella | Órbitas de la franja | Máx. planetas |
|---|---|---|
| Enana roja | 1 | 4 |
| Naranja | 1–2 | 6 |
| Amarilla | 2–3 | 7 |
| Blanca | 3–4 | 6 |
| Gigante azul | 4–5 | 5 |
| Gigante roja | 4–5 (las interiores, calcinadas) | 5 |
| Enana blanca | 1 | 3 |
| Púlsar | Ninguna (todo irradiado) | 3 |

| Zona orbital | Habitabilidad | Clima de sus distritos | Tipo de planeta (D13) |
|---|---|---|---|
| Caliente (antes de la franja) | −10 la primera órbita fuera, −25 más allá | Árida × 3, Helada × 0,2, Expuesta × 2 | Volcánico y desértico × 2, helado × 0,2 |
| Templada (en la franja) | +15 | Templada × 1,5 | Continental y oceánico × 2 |
| Fría (después de la franja) | −10 la primera órbita fuera, −25 más allá | Helada × 3, Árida × 0,2, Expuesta × 0 | Helado y gaseoso × 2, volcánico × 0,2 |

Púlsar: −25 en todas las órbitas. La habitabilidad nunca baja de 0.

### 7.3 Tipo de distrito

- **Habitable**: probabilidad = habitabilidad final del planeta (tipo + rasgos + zona orbital) × 0,75.
- **El resto, Minero : Yermo**: continental 70 : 30 · oceánico 70 : 30 · desértico 55 : 45 · helado 60 : 40 ·
  volcánico 60 : 40 · rocoso 55 : 45 · gaseoso 70 : 30 · cinturón 85 : 15 · luna 60 : 40.

Ejemplo: continental en la franja (80 + 15 = 95) → 71 % habitables, 20 % mineros, 9 % yermos.

### 7.4 Tamaño de los distritos (cupos)

| Tamaño del planeta | Pequeño (3) | Mediano (5) | Grande (7) | Media |
|---|---|---|---|---|
| Diminuto | 70 | 30 | 0 | 3,6 |
| Pequeño | 50 | 40 | 10 | 4,2 |
| Mediano | 30 | 50 | 20 | 4,8 |
| Grande | 20 | 50 | 30 | 5,2 |
| Enorme | 10 | 50 | 40 | 5,6 |

Por tipo: cinturón, pequeños × 2; gaseoso, grandes × 1,5. La zona Inestable baja un tamaño.

**Orbital**: siempre 8 cupos (D4, 24-12-2026).

**Cupos de un planeta típico** (distritos × media + orbital): continental mediano 5 × 4,8 + 8 ≈ **32**; grande
7 × 5,2 + 8 ≈ **44**; enorme 9 × 5,6 + 8 ≈ **58**. Antes: 28, 37 y 46.

### 7.5 Yacimientos

| Tipo de distrito | Probabilidad de yacimiento | Cuál |
|---|---|---|
| Minero | 100 % | Mena, mineral, gas o agua, por los pesos de recursos del tipo de planeta (los de ahora) |
| Habitable | 45 % | Zona fértil (agrícola) 80 % · agua 20 % |
| Yermo | 0 % | — |

El agua sale como **Casquete de hielo** si el distrito es Helado (o el planeta es helado o luna), como **Mar** si
tiene Costa y como **Acuífero** en lo demás. La riqueza, como ahora (sector y nivel).

### 7.6 Zonas

**Clima** (uno por distrito; los gaseosos y cinturones no tienen):

| Tipo de planeta | Templada | Árida | Helada |
|---|---|---|---|
| Continental | 70 | 15 | 15 |
| Oceánico | 70 | 5 | 25 |
| Desértico | 10 | 85 | 5 |
| Helado | 5 | 0 | 95 |
| Volcánico | 0 | 90 | 10 |
| Rocoso | 10 | 50 | 40 |
| Luna | 0 | 40 | 60 |

Multiplicado por la zona orbital (7.2).

**Otras zonas** (probabilidad por distrito, independiente):

| Zona | Probabilidad | Efecto |
|---|---|---|
| Costa | Oceánico 50 % · continental 15 % · otros 0 (no con Árida) | Permite el agua de mar y la acuicultura |
| Geotérmica | Volcánico 30 % · otros 3 % · rasgo Geotermia +20 | Permite la planta geotérmica |
| Expuesta | 5 % · × 2 blanca · × 3 gigante azul · × 2 zona caliente | Solar +50 % |
| Irradiada | Púlsar 40 % · gigante azul 15 % · rasgo Radiactivo +20 | Viviendas al 50 %; bloquea granjas |
| Inestable | Volcánico 15 % · otros 3 % · rasgo Superficie inestable +25 | Un tamaño menos; bloquea industria pesada |
| Atmósfera densa | Gaseoso 100 % | Sin superficie: plataformas flotantes; ni viviendas ni hábitats (D20) |
| Microgravedad | Cinturón 100 % · lunas diminutas 50 % | Ni viviendas ni hábitats (D20); minas +20 % |
| Ruinas | Un distrito si el planeta tiene el rasgo Ruinas imperiales | Permite la excavación de ruinas |

### 7.7 Edificios y variantes (D16)

**Cómo funciona** (todo con datos, sin código por variante):

1. **Etiquetas del distrito**: todo lo que se puede preguntar de un distrito. Tipo (`HAB`, `MIN`, `YER`, `ORB`),
   clima y zonas (`TEMPLADA`, `COSTA`, `GEOTERMICA`…), yacimiento y su recurso, tipo de planeta y zona orbital.
2. **Grupo de edificio**: lo que el jugador ve en el cupo ("Granja", "Extracción de agua", "Viviendas"…).
3. **Variante**: una construcción normal del catálogo (con sus costes, energía, puestos, viviendas, receta o
   extracción) que pertenece a un grupo y lleva **condiciones** sobre las etiquetas: *requiere todas*, *requiere
   alguna*, *excluye*. Si en un cupo valen varias variantes del grupo, el jugador elige.
4. **Modificadores**: una tabla *(edificio o grupo, etiqueta, efecto, %)*, p. ej. *Granja + ARIDA → producción −30 %*.

Añadir una variante = una ficha nueva en Economía → Construcciones: grupo, condiciones y números. La herramienta
valida que las etiquetas existan y avisa de los grupos sin ninguna variante posible en algún tipo de distrito. Las
condiciones sustituyen al campo actual de distritos permitidos (`DIS01,ORB,*`), con un paso `ensure*` que lo traduce.

**Qué admite cada tipo de distrito** (punto de partida):

| Tipo | Edificios |
|---|---|
| Habitable | Viviendas, servicios, almacén, edificio diplomático, industria ligera (alimentaria, fábrica civil, electrónica), energía, batería; granja; agua; planta atmosférica con clima Templado |
| Minero | La extracción de su yacimiento, hábitat, almacén, energía |
| Yermo | Industria pesada (refinerías, química, polímeros, taller, fábrica militar, astillero civil, refinería espacial), energía, almacén, hábitat, batería |
| Orbital | Viviendas orbitales, astillero orbital, plataforma de defensa, colonia lunar, base estelar, refinería espacial, fábrica militar, almacén, diplomático, granja hidropónica |

**Variantes del borrador**:

| Grupo | Variante | Condición | Qué cambia |
|---|---|---|---|
| Extracción de agua | Pozo | Acuífero | 100 %, energía −1 |
| | Planta de deshielo | Casquete de hielo | 150 %, energía −3 |
| | Desalinizadora | Mar | 120 %, energía −2 |
| | Recicladora de agua | Cualquiera, sin yacimiento de agua | Receta: energía → poca agua |
| Granja | Granja | Zona fértil | Saca su fuente (vegetal, animal o productos agrícolas) |
| | Granja hidropónica | Habitable u orbital, sin Irradiada | Receta: agua + energía → vegetal, menos rendimiento |
| | Acuicultura | Costa | Receta: agua + energía → animal |
| Viviendas | Viviendas | Habitable | Templada 100 % · Árida o Helada 70 % · Irradiada 50 % (modificadores) |
| | Viviendas orbitales | Orbital | Como ahora |
| | Hábitat | Minero o Yermo | 40 % |
| Energía | Planta eléctrica | Habitable o Yermo | Solar: según la estrella (Expuesta × 1,5, Árida × 1,2) |
| | Planta geotérmica | Geotérmica | No depende de la estrella, +50 % |
| | Reactor de fusión | Yermo u orbital | Consume helio, mucha energía, no depende de la estrella |
| | Colector orbital | Orbital | Solar × 1,3 |
| Mina | Mina | Minero con mena o mineral | Como ahora |
| | Mina de asteroides | Microgravedad | +20 % |
| Gasífera | Gasífera | Minero con gas | Como ahora |
| | Cosechadora atmosférica | Atmósfera densa con gas | Coproducto: hidrógeno → + helio × 0,2 |

Otros modificadores: granja −30 % en Árida o Helada; granja bloqueada en Irradiada; industria pesada bloqueada en
Inestable.

### 7.8 Coproductos y recetas (D10, D17)

Una receta (o una extracción, en la cosechadora) da su producto y, además, **coproductos** en menor cantidad.

| Receta | Ingredientes | Producto | Coproductos | Edificio | Base |
|---|---|---|---|---|---|
| REC003 Cobre *(cambia)* | Calcopirita + energía | Cobre | **Ácidos químicos** × 0,3 | Refinería metalúrgica | Real: las fundiciones de cobre fabrican ácido sulfúrico con sus gases |
| REC002 Aluminio *(cambia)* | Bauxita + energía | Aluminio | Hematita × 0,2 | Refinería metalúrgica | Real: el "barro rojo" es óxido de hierro |
| REC007 Silicio refinado *(cambia)* | Cuarzo + carbono + energía | Silicio refinado | Obleas de cuarzo × 0,2 | Refinería tecnológica | Licencia de juego: cristales puros que se separan al refinar |
| Electrólisis *(nueva)* | Agua × 2 + energía × 2 | Hidrógeno | Oxígeno × 1 | Planta química | Real |
| Separación de aire *(nueva)* | Energía × 2 | Nitrógeno | Oxígeno × 0,5 | Planta atmosférica *(nueva, clima Templado)* | Real |
| Cosechadora atmosférica *(extracción)* | Bolsa de hidrógeno | Hidrógeno | Helio × 0,2 | Gasífera (variante) | Real: los gigantes gaseosos son hidrógeno y helio |

La hematita no lleva coproducto: es casi solo hierro, y con carbono lo que suelta es CO₂. Si se quiere que dé algo,
lo menos forzado es *escoria* como material de construcción, que hoy no existe.

**Usos en el árbol** (comprobado el 23-12-2026): todos los coproductos son recursos que ya existen y se usan.
Ácidos químicos en 8 recetas, hidrógeno en 5, helio en 4 (más el reactor de fusión), hematita en el acero, obleas de
cuarzo en sensores y láser, nitrógeno en amoniaco y refrigerantes. El **oxígeno** solo entra en combustible y
nitratos, y pasaría a salir de dos recetas: puede sobrar (pregunta D18).

**Coste técnico**: tabla de coproductos por receta y por variante de extracción; un recurso puede tener varios
orígenes (`ResourceGraph`); el precio de referencia (`PriceModel`) reparte el coste de la receta entre producto y
coproductos según su precio; la producción reparte la salida; la ficha del recurso en la herramienta enseña todos
sus orígenes.

### 7.9 Planeta natal (plantilla, D15)

Continental grande en la franja habitable de su estrella, **9 distritos** y orbital de 8. Bueno pero no perfecto:
dos fuentes **Pobres** y tres recursos que no tiene.

| Distrito | Tipo | Cupos | Zonas | Yacimiento (riqueza) |
|---|---|---|---|---|
| 1 | Habitable | 7 | Templada | — |
| 2 | Habitable | 5 | Templada | Zona fértil: vegetal (Normal) |
| 3 | Habitable | 5 | Templada | Zona fértil: animal (**Pobre**) |
| 4 | Habitable | 3 | Templada, Costa | Acuífero (Normal) |
| 5 | Minero | 3 | Templada | Hematita (Normal) |
| 6 | Minero | 3 | Árida | Calcopirita (Normal) |
| 7 | Minero | 3 | Árida | Cuarzo (Normal) |
| 8 | Minero | 3 | Templada | Grafito (**Pobre**) |
| 9 | Yermo | 5 | Árida | — |

Total: 37 cupos + 8 del orbital = **45** (antes 37).

**Al empezar** (D22): centro de gobierno en el orbital y, a nivel 1, granja de vegetal, granja de animal, pozo, mina de
hematita, mina de calcopirita y canteras de cuarzo y grafito (consumen 11 de energía; el gobierno da 12).

- **Lo tiene o lo fabrica**: agua, hematita, calcopirita, cuarzo, grafito, vegetal y animal; ácidos químicos (del
  cobre), hidrógeno y oxígeno (electrólisis), nitrógeno (planta atmosférica), obleas de cuarzo (del silicio).
- **Le falta**: **bauxita** (aluminio), **productos agrícolas**, **helio** y **azufre**. Los tendrá algún otro
  cuerpo de su sistema (la garantía de recursos por sistema) o se compran en la estación NPC.
- La granja hidropónica le permite producir más vegetal en el orbital si lo necesita.
