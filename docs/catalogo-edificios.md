# Catálogo de edificios: fichas

Fichas del catálogo diseñado (`docs/plan-edificios.md`, fases 1 y 2), empezado el 24-12-2026 por los edificios de
**producción**. Lo marcado **[D]** lo decidió el usuario (E1–E5 del plan); lo demás lo propuso Claude y
el usuario lo aprobó ese mismo día. **Implementado** en el código el 24-12-2026. Los números de partida son los del borrador del código: si el
personal los ha cambiado en la herramienta, manda la herramienta.

1 pulso = 600 s de juego; 1 jornada = 1 hora de juego = 6 pulsos.

---

> **Turno de trabajo** (en espacios cortos, "turno") es el nombre que ve el jugador para el pulso de 10 minutos de juego;
> aquí y en el código se sigue llamando pulso.
>
> **Población y trabajadores** (24-12-2026, decisión del usuario; `colony/rules/Workforce`): cada 100 habitantes son 1
> grupo de población (1327 → 13). Los grupos ocupan los espacios de trabajo de los edificios o están sin trabajo. Se
> asignan solos (primero los edificios que dan energía, luego uno a cada edificio) salvo los que fije el jugador. En un
> edificio con varias recetas cada grupo trabaja en una (`RecipeCrews`): el jugador los pone con + y −, hasta los espacios
> del edificio; si no, van solos a las recetas que la colonia puede fabricar, primero la especializada y lo más escaso. Un
> edificio rinde según sus propios espacios cubiertos, y una planta solar sin trabajadores no da energía. Para no
> cambiar el equilibrio, toda la población se multiplicó por 5 y su consumo e impuestos por habitante se dividieron entre 5.

## 1. Reglas comunes de los edificios de producción

- **Niveles [D]**: un edificio ocupa un cupo y tiene 5 niveles. Cada nivel cuesta más que el anterior, con una curva
  fuerte.
- **Gobierno [D]**: ningún edificio supera el nivel del centro de gobierno local de su colonia, que pasa a tener
  5 niveles.
- **Especialización [D]**: al llegar a nivel 3, un edificio que puede fabricar varias recetas elige una y la produce
  mejor.
- **Coste [D]**: créditos y mercancías desde el nivel 1.
- **Mantenimiento [D]**: todos pagan una cantidad pequeña de créditos por pulso.

### 1.1 Curva por nivel

| Nivel | Créditos y mercancías | Tiempo | Rendimiento, energía y puestos |
|---|---|---|---|
| 1 | × 1 | × 1 | × 1 |
| 2 | × 1,8 | × 1,5 | × 2 |
| 3 | × 3,2 | × 2,25 | × 3 |
| 4 | × 5,8 | × 3,4 | × 4 |
| 5 | × 10,5 | × 5,1 | × 5 |
| **Total** | **× 22,3** | **× 13,2** | |

Es × 1,8 por nivel en coste y × 1,5 en tiempo. Hoy el coste es × 1, 2, 3, 4, 5 (× 15 en total).

### 1.2 Mercancías

Cantidad en el nivel 1: **1 unidad por cada 100 créditos**; después sigue la misma curva. Lo que cambia es el material:

| Nivel | Mercancías | De dónde salen |
|---|---|---|
| 1 | Metal (el material básico) | Refinería metalúrgica (hematita + energía) |
| 2 | 60 % acero, 40 % placas metálicas | + Planta química (carbono) y taller mecánico |
| 3 | 50 % placas metálicas, 50 % materiales estructurales | + aluminio y cobre |
| 4 | 50 % materiales estructurales, 50 % piezas mecánicas | " |
| 5 | 50 % piezas mecánicas, 50 % componentes eléctricos | + Fábrica electrónica y polímeros |

**Metal [D]** (25-12-2026; `MetalRedesign`): hematita + energía → metal (material refinado, T2, RES063);
metal + carbono + energía → acero; el cobre ya no da ácidos químicos. El carbono sigue saliendo del grafito, en la
planta química (`CarbonFromGraphite`). Los catálogos de antes se convierten solos al arrancar.

La natal no tiene bauxita (aluminio), así que el nivel 3 obliga a colonizar o a comprar en la estación NPC.

**Existencias iniciales**, para que nadie se quede bloqueado: la natal empieza con **150 de metal** y cada nave
colonia deja **100 de metal** en la colonia que funda.

### 1.3 Mantenimiento

**0,2 % del coste en créditos del nivel 1, por nivel y pulso.** Una mina paga 3 por nivel; una fábrica militar, 12.
Los siete extractores con los que nace la natal suman unos 18, frente a los 100 del gobierno. El gobierno no paga: sus
100 créditos ya son netos.

### 1.4 Especialización

- La receta elegida rinde **+30 % a nivel 3, +40 % a nivel 4 y +50 % a nivel 5**. Gasta ingredientes en la misma
  proporción, pero no más energía ni trabajadores.
- Las demás recetas se siguen pudiendo fabricar, sin bonificación.
- La primera elección es gratis; cambiarla cuesta los créditos de la mejora a nivel 3.
- No se especializan los extractores (sacan su yacimiento), la energía ni los edificios de una sola receta.

### 1.5 Ritmo de las recetas (problema encontrado)

En el borrador, una mina a nivel 1 saca **10 unidades por pulso** y una refinería a nivel 1 fabrica **1**: una sola mina
da para diez refinerías, y la industria casi no compensa (una refinería añade menos de 1 crédito de valor por pulso).
Por nivel de edificio y pulso:

| Producto | Unidades por pulso |
|---|---|
| T1 y T2 (hidrógeno, metal, acero, carbono, polímeros…) | 5 |
| T3 (placas, piezas, circuitos…) | 3 |
| T4 (bienes de consumo, alimentos enriquecidos, armas, propulsores…) | 1 |

Los ingredientes por unidad no cambian, así que los precios de referencia tampoco. Una mina alimenta dos refinerías.

### 1.6 Precios de las mercancías

Decisión del usuario (24-12-2026): las materias primas T1 van de 12 a 24, con la hematita la más barata, y lo demás
sale de su receta: ingredientes + energía y mano de obra + aumento de valor. Los números los propuso Claude
(`ProcessingCost`, `PriceModel`, `ResourceCatalogBaseline.BASE_PRICES`).

- **T0** (infraestructura; también los edificios que las producen): energía 2, agua 4.
- **T1**: hematita 12 · nitrógeno y vegetal 13 · oxígeno y productos agrícolas 14 · bauxita y azufre 15 · grafito e
  hidrógeno 16 · calcopirita 18 · cuarzo 19 · animal 20 · helio 24. El metal se fabrica: 17,2.
- **Gasto por lote**: 2 grupos de trabajadores a 5 créditos y 4 de energía a su precio, entre los lotes por pulso: 3,6 (T2),
  6 (T3) y 18 (T4).
- **Aumento de valor**, sobre ingredientes y gasto: 10 % (T2), 15 % (T3) y 20 % (T4).
- **Coproductos**: descuentan como mucho el 10 % de los ingredientes. Con el tope anterior (75 %) un producto podía
  valer menos que su mena.

Ejemplos: metal 17,2 · carbono 21,6 · cobre 23,8 · acero 46,6 · placas metálicas 60,4 · piezas mecánicas 109,4.

**Créditos × 10** (decisión del usuario, 24-12-2026), para que cuenten frente a estos precios: créditos iniciales (10.000),
coste de edificios y naves, impuestos (1 por grupo de población y hasta 3 más con el lujo cubierto; antes 1 + 1), créditos del gobierno (100) y mantenimiento. Las
cantidades de mercancías no cambian. En la base de datos solo suben los valores del borrador anterior
(`ConstructionCreditScale`, `ShipCosts.ensureCreditScale`).

### 1.7 Comprobaciones

- **Apertura de la natal**: con 10.000 créditos y 150 de metal puede encargar planta solar, refinería metalúrgica,
  planta química y taller mecánico (9.500 créditos, 95 de metal). Usan 11 de los 13 de energía que quedan libres (con
  sol normal) y, con los extractores, 15 espacios de trabajo para 15 grupos de población: justo el pleno empleo. Con eso ya fabrica metal, acero
  (el carbono, del grafito de su mina) y placas.
- **Amortización** de cada mejora (créditos + mercancías a precio de referencia ÷ valor que añade):

| | Nivel 1 | Nivel 5 |
|---|---|---|
| Mina (con hematita a precio 1, antes de 1.6) | 21 pulsos (3,5 jornadas) | unos 225 pulsos (37 jornadas) |
| Refinería metalúrgica, haciendo acero a 5 por pulso | 85 pulsos (14 jornadas) | unos 470 pulsos (78 jornadas), especializada |

  Con los precios de 1.6, a nivel 1: y créditos × 10, la mina se amortiza en unos 18 pulsos y la refinería en unos 97. La tabla usa los
  precios anteriores.

  Es una aproximación: valora las mercancías de todos los niveles como acero, y los niveles altos piden otras más caras.

## 2. Fichas

Créditos del nivel 1 (las mercancías, 1 por cada 100) y del nivel 5; energía, puestos y mantenimiento, por nivel.
Zonas y modificadores, en `docs/diseno-distritos.md` 5.

### 2.1 Extracción y cultivo (1 espacio de trabajo por nivel; solo se especializa la granja)

| Código | Edificio | Saca | Nivel 1 | Nivel 5 | Tiempo n.1 | Energía | Mant. |
|---|---|---|---|---|---|---|---|
| CON05 | Pozo | Agua | 1.200 | 12.600 | 2 h | −1 | 2,4 |
| CON30 | Planta de deshielo | Agua | 1.800 | 18.900 | 2 h | −3 | 3,6 |
| CON31 | Desalinizadora | Agua del mar (sin yacimiento) | 1.600 | 16.800 | 2 h | −3 | 3,2 |
| CON07 | Mina | Hematita, bauxita, calcopirita | 1.500 | 15.750 | 2 h | −2 | 3,0 |
| CON08 | Cantera | Cuarzo, azufre, grafito | 1.200 | 12.600 | 2 h | −2 | 2,4 |
| CON09 | Gasífera | Hidrógeno, nitrógeno, helio, oxígeno | 1.500 | 15.750 | 2 h | −2 | 3,0 |
| CON33 | Cosechadora atmosférica | El gas de su yacimiento, en capas de nubes | 2.500 | 26.250 | 3 h | −3 | 5,0 |
| CON10 | Granja (sin yacimiento; se especializa a nivel 3) | Vegetal, animal, productos agrícolas | 1.000 | 10.500 | 2 h | −1 | 2,0 |

### 2.2 Energía (2 espacios de trabajo por nivel, sin especialización)

| Código | Edificio | Nivel 1 | Nivel 5 | Tiempo n.1 | Energía | Mant. |
|---|---|---|---|---|---|---|
| CON06 | Planta solar | 1.500 | 15.750 | 2 h | +12, según la estrella | 3,0 |
| CON48 | Satélites solares (capas de nubes) | 2.250 | 23.625 | 2 h | +8, según la estrella | 4,5 |
| CON32 | Planta geotérmica | 3.000 | 31.500 | 3 h | +18, sin sol | 6,0 |

### 2.3 Industria (2 espacios de trabajo por nivel)

| Código | Edificio | Recetas (especialización a nivel 3) | Nivel 1 | Nivel 5 | Tiempo n.1 | Energía | Mant. |
|---|---|---|---|---|---|---|---|
| CON11 | Refinería metalúrgica | Metal · acero · aluminio · cobre · aleaciones | 2.500 | 26.250 | 3 h | −4 | 5,0 |
| CON12 | Planta química | Carbono · ácidos · amoniaco · nitratos · químicos médicos · explosivos · refrigerantes · electrólisis | 2.500 | 26.250 | 3 h | −4 | 5,0 |
| CON13 | Refinería tecnológica | Silicio · obleas de silicio · obleas de cuarzo · circuitos · procesadores · fibra óptica · superconductores | 3.500 | 36.750 | 4 h | −5 | 7,0 |
| CON14 | Planta de polímeros | Polímeros · productos sintéticos | 2.500 | 26.250 | 3 h | −3 | 5,0 |
| CON15 | Planta alimentaria | Alimentos procesados · enriquecidos · raciones | 2.000 | 21.000 | 2 h | −2 | 4,0 |
| CON16 | Taller mecánico | Placas metálicas · materiales estructurales · placas de naves · piezas mecánicas | 3.000 | 31.500 | 3 h | −3 | 6,0 |
| CON17 | Fábrica electrónica | Componentes eléctricos · electrónicos · módulos de guiado · sensores · computadoras | 4.000 | 42.000 | 4 h | −5 | 8,0 |
| CON18 | **Fábrica de vehículos civiles** (hoy, Astillero civil) | Naves y vehículos civiles (única) | 6.000 | 63.000 | 6 h | −6 | 12,0 |
| CON19 | Fábrica militar | Municiones · misiles · láser · armas de naves · escudos · blindajes | 6.000 | 63.000 | 6 h | −6 | 12,0 |
| CON20 | Refinería espacial | Combustible · combustible espacial · propulsores | 4.000 | 42.000 | 4 h | −5 | 8,0 |
| CON21 | Fábrica civil | Bienes de consumo · medicamentos · drogas recreativas | 3.000 | 31.500 | 3 h | −3 | 6,0 |
| CON28 | Granja hidropónica | Vegetal (única) | 2.000 | 21.000 | 3 h | −3 | 4,0 |
| CON29 | Planta atmosférica | Nitrógeno, con oxígeno (única) | 2.500 | 26.250 | 3 h | −3 | 5,0 |

### 2.4 Centro de gobierno local (CON27)

Limita el nivel de toda la colonia, así que su precio marca el ritmo de la partida. Aprobado: **5 niveles** y bajar su
base de 800 a 400 créditos (**4.000** tras el × 10), con la misma curva. El nivel 1 es gratis (nace con la colonia).

| Nivel | Créditos | Mercancías | Energía | Créditos por pulso |
|---|---|---|---|---|
| 1 | — | — | 12 [D] | 100 |
| 2 | 7.200 | 72 | 24 | 200 |
| 3 | 12.800 | 128 | 36 | 300 |
| 4 | 23.200 | 232 | 48 | 400 |
| 5 | 42.000 | 420 | 60 | 500 |

### 2.4b Astillero orbital (CON22)

Permanente, como el centro de gobierno (26-12-2026, decisión del usuario): toda colonia nace con él a nivel 1, es único y no
se demuele. 5 niveles, 8.000 créditos de base (el nivel 1 es gratis), −1 de energía y 16 de mantenimiento por nivel.

### 2.5 Gobierno de distrito (CON47)

Uno por distrito, fuera del orbital, y 3 niveles: 3.000, 5.400 y 9.600 créditos; el primero, 4 h; −2 de energía y 6 de
mantenimiento por nivel. Los edificios de su distrito producen un 10, 15 o 20 % más y, a nivel 3, se elige la especialización del distrito
(+10 % en sus edificios). Reglas en `docs/diseno-distritos.md` 5.5; demoler, en 5.4.

## 3. Qué hay que implementar

1. Curva por nivel en `BuildRules` y límite por el nivel del gobierno (al encargar).
2. Coste en mercancías: se paga del almacén de la colonia y se devuelve al cancelar; existencias iniciales de metal.
3. Mantenimiento de edificios en el pulso, junto al de las flotas.
4. Unidades por pulso según el nivel del producto.
5. Especialización: receta elegida en `ColonyBuilding`, bonificación en la producción y selector en la colonia.
6. Herramienta, fichas `*Doc` y pasos `ensure*` para el catálogo ya cargado.

Los edificios de almacén (CON03 y CON35–CON46) y lo que guarda cada edificio de producción están en [almacenes.md](almacenes.md).
