# Diseño: motor de inteligencia en dos canales (radar y sensor pasivo)

Estado: **propuesta para revisar** (21-12-2026). Los números son provisionales: sirven para ver si el
comportamiento tiene sentido; se calibran después con la herramienta.

## 1. Qué cambia y qué no

**No cambia**

- La salida: un valor de 0 a 100 por bando y grupo enemigo (`BattleVisibility.intel`).
- Los niveles y sus umbrales (`IntelLevel`): Contacto 20, Posicionando 40, Analizando 60, Escaneando 80,
  Evaluando 90, Completado 95.
- La forma de subir y bajar: cada UT la inteligencia se acerca a un **objetivo** a una **velocidad**; si el objetivo
  baja, se pierde poco a poco (`IntelFormulas.step` y `lossRate`, con INFO_LOSS).
- Los bonus que ya hay: naves del mejor observador (3,93 × ln n), otros observadores y misión (INTEL_TARGET).

**Cambia**

- La detección se divide en dos canales con su propio objetivo y velocidad:
  - **Radar** (activo): ve la **firma**, el tamaño físico.
  - **Sensor pasivo**: oye las **emisiones**, que son dos valores: **electrónica** (radares encendidos) y
    **térmica** (propulsores y disparos).
- El tamaño sale de la **firma**, no de pequeño, mediano o grande.
- La zona cuenta de dos formas: el **bulto** (estar juntos delata) y el **enmascaramiento** (el grande esconde al
  pequeño).
- Disparar deja de ser un pulso con tope fijo por arma: el arma **emite**, y si el enemigo lo oye, su inteligencia
  **salta** y luego se pierde poco a poco.
- Se quita el modo Escucha. El reconocimiento elige en la orden si va en pasivo (por defecto) o en activo.

## 2. Controles del jugador (por grupo)

| Control | Opciones | Qué hace |
|---|---|---|
| Modo | **Activo / Pasivo** | Pasivo: radar apagado; solo escucha el pasivo y no emite electrónica. Activo: radar y pasivo a la vez, y el radar emite. |
| Potencia | **Baja / Media / Alta** | Alcance del radar y lo que emite (×0,5 / ×1 / ×1,25 de la potencia del equipo). Solo actúa en Activo. |
| Barrido | **Amplio / Enfocado** | Amplio: rápido, pero solo blancos grandes. Enfocado: el cono se estrecha a la cuarta parte (ve blancos 4 veces más pequeños o más lejos) y barre a la mitad de velocidad. |

La **frecuencia** no es un control: la fija el equipo y le da su papel. Las misiones y tácticas pueden fijar los
controles, como ahora.

## 3. Valores

### Equipo de sensores (un solo equipo con dos bloques)

| Bloque | Valor | Qué significa |
|---|---|---|
| Radar | **Potencia** (100 = referencia) | Alcance y emisión. Divide la firma que hace falta para ver. |
| Radar | **Cono** | Firma mínima que ve a distancia 0 con potencia de referencia. Ancho (número alto): barre rápido pero solo ve lo grande. |
| Radar | **Frecuencia** | Techo de detalle: hasta qué inteligencia puede llevar el radar. También acorta el alcance: más frecuencia, más nítido pero de más cerca. |
| Radar | **Emisión electrónica** | Lo que emite por nave con el radar encendido, a potencia Media. Es la misma en una nave grande o pequeña. |
| Pasivo | **Sensibilidad electrónica** | Emisión electrónica mínima que oye a distancia 0. Número bajo = oído fino. |
| Pasivo | **Sensibilidad térmica** | Lo mismo para la emisión térmica. |

### Clase de nave

| Valor | De dónde sale |
|---|---|
| **Firma** | La de ahora (tamaño físico). |
| **Emisión térmica** | Del empuje de sus propulsores: 100 × (empuje total / 300)^1,5. Crece más que el empuje, así que muchos cazas no igualan a un acorazado. Se calcula en `ShipComponents.apply`, como la velocidad. |

La térmica se multiplica por la **marcha** (marcha / crucero, con un suelo del 20 % para el calor de la nave
parada) y por los **postquemadores**. La firma de radar deja de crecer con la marcha: es solo el tamaño, con sus
modificadores. El tránsito (×0,5) se aplica a todos los canales.

### Propulsores: qué valor se queda y para qué

| Valor actual | Qué hace hoy | Con el diseño nuevo |
|---|---|---|
| `thrust` (empuje) | Velocidad y coste de combustible | **Se queda**, y además da la emisión térmica de la clase. |
| `afterburner_thrust` | Multiplica el empuje con postquemadores (velocidad) | **Se queda**. En la herramienta se llamará "Postquemadores: empuje ×" para que no parezca un empuje. |
| `afterburner_signature` | Multiplica la firma con postquemadores (ligero ×2, medio y pesado ×1,5) | **Pasa a ser térmica**: columna nueva `afterburner_thermal` (mismos valores) y la vieja a `REMOVED_COLUMNS`. Igual en la clase, donde hoy es la media ponderada por empuje (`ShipComponents.afterburnerSignature`). |
| `emergency_maneuvers` | Permite las maniobras de emergencia | Sin cambios. |

El selector de marcha de la tarjeta, que hoy dice "firma ×", dirá "térmica ×".

### Arma

| Valor | Qué significa |
|---|---|
| **Emisión** por disparo | Sustituye a `revealGain` y `revealCap`. |
| **Tipo de emisión** | Térmica o electrónica. |

## 4. Reglas

### 4.1 Grupos

Cada grupo es una sola mancha con tres valores: firma, térmica y electrónica. Cada uno es el de una nave × un
factor por el número de naves: **cada vez que se dobla el número de naves, el grupo se ve ×1,6** (exponente 0,68).

> 10 cazas ligeros (firma 120): firma de grupo 574. 40 cazas: 1475.

La electrónica solo cuenta si el grupo está en Activo, y se multiplica por su potencia.

### 4.2 Radar

1. **Firma que hace falta** a una distancia: cono ÷ potencia, y **se dobla cada 450 unidades** (ajustado por la
   frecuencia: con frecuencia 3, cada 520; con 6, cada 370). En Enfocado, el cono es la cuarta parte.
2. **Señal** = (firma del blanco / firma que hace falta)^0,5, como mucho ×1,5 (igual que ahora).
3. **Objetivo** = (70 + naves + apoyo + misión) × señal − 10, sin pasar del **techo de la frecuencia**.
4. **Techo** = 35 + 10 × frecuencia (como mucho 97):

   | Frecuencia | 1 | 2 | 3 | 4 | 5 | 6 | 7 |
   |---|---|---|---|---|---|---|---|
   | Techo | 45 | 55 | 65 | 75 | 85 | 95 | 97 |
   | Llega a | Posicionando | Posicionando | Analizando | Analizando | Escaneando | Evaluando | Completado |

   Como la inteligencia se acerca al objetivo sin llegar nunca del todo, cada techo está unos puntos por encima del
   umbral que quiere alcanzar.
5. **Velocidad** = 12 % × (cono / 1000)^0,25 × señal, y la mitad en Enfocado. Un cono ancho barre más rápido.

### 4.3 Sensor pasivo

Dos subcanales, cada uno con su **emisión que hace falta** = sensibilidad, que se dobla con la distancia:

| Subcanal | Se dobla cada | Techo | Llega a |
|---|---|---|---|
| Electrónico | 1200 unidades | 42 | Posicionando |
| Térmico | 600 unidades | 62 | Analizando |

- El electrónico llega mucho más lejos que el radar: **encender el radar te delata antes de ver tú al enemigo**.
- Señal y objetivo, igual que el radar, con el techo de la tabla.
- **Velocidad fija para todos**: 10 % × señal. Escuchar no es barrer; los equipos solo cambian en sensibilidad.

### 4.4 Cómo se juntan

- **Observadores**: en cada canal, el mejor observador marca objetivo y velocidad; los demás suman su bonus de apoyo,
  como ahora.
- **Canales**: manda el que da el objetivo más alto (con su velocidad), y los otros dos suman un apoyo pequeño (el
  mismo bonus de apoyo, por calidad), sin pasar del techo del canal que manda.

### 4.5 Zona: bulto y enmascaramiento

Solo cuentan los grupos del **bando observado** que están en la zona del blanco; las naves propias del observador
no cuentan.

1. **Bulto**: se calcula el objetivo del radar (y del térmico) como si todos los grupos de la zona fueran una sola
   mancha, con techo 24 (Contacto). Cada grupo de la zona recibe como mínimo ese objetivo: se sabe que *hay algo*,
   pero no su tamaño ni cuántos son.
2. **Enmascaramiento**: lo que el grupo pasa de 40 por sí mismo se reduce si es mucho más pequeño que el mayor de la
   zona:
   - claridad = (su firma / firma del mayor) × frecuencia × 1,5, como mucho 1;
   - lo que pasa de 40 se multiplica por la raíz de la claridad.
   
   La **frecuencia alta lo rompe**. En el térmico se compara la térmica; el electrónico no se enmascara (cada radar
   es una señal distinta).
3. Objetivo final del grupo = el mayor entre el bulto y el suyo enmascarado.

### 4.6 Disparo: pulso

Al terminar los disparos de la UT (como ahora `reveal`):

1. Emisión de la andanada = emisión del arma × (disparos)^0,68, separada por tipo.
2. Con esa emisión, el pasivo del enemigo calcula un objetivo, con el techo de ese subcanal (térmico 62,
   electrónico 42).
3. La inteligencia **salta la mitad del camino** hacia ese objetivo (si ya sabía más, no cambia).
4. Después se pierde con la pérdida gradual normal.

Si ningún observador enemigo oye a esa distancia, no hay pulso.

## 5. Valores propuestos

### Sensores

| Equipo | Lo llevan | Potencia | Cono | Frecuencia (techo) | Emisión electrónica | Sens. electrónica | Sens. térmica | Papel |
|---|---|---|---|---|---|---|---|---|
| Reconocimiento | Caza ligero | 110 | 600 | 5 (85) | 60 | 120 | 900 | Oído fino, radar estrecho, discreto |
| Vigilancia | Destructor, Apoyo | 90 | 1000 | 6 (95) | 100 | 240 | 1800 | Identifica de cerca |
| Combate | Crucero, Acorazado, Capital | 100 | 3000 | 3 (65) | 150 | 450 | 3600 | Ve grande y lejos, poco detalle, delata |
| Bombardeo | Caza pesado | 80 | 2000 | 4 (75) | 50 | 360 | 3000 | Afinado a grandes, discreto |

### Emisión térmica de las clases (empuje actual)

| Clase | Propulsores | Empuje total | Térmica por nave | Grupo de referencia a crucero | Con postquemadores |
|---|---|---|---|---|---|
| Caza ligero | 1 ligero | 300 | 100 | 10 naves: 479 | 718 |
| Caza pesado | 2 ligeros | 600 | 283 | 10: 1354 | 2031 |
| Destructor | 2 medios | 1440 | 1052 | 5: 3142 | 4713 |
| Crucero | 2 medios | 1440 | 1052 | 5: 3142 | 4713 |
| Apoyo | 2 medios | 1440 | 1052 | 5: 3142 | 4713 |
| Acorazado | 1 pesado | 2000 | 1721 | 2: 2758 | 4137 |
| Capital | 2 pesados | 4000 | 4869 | 1: 4869 | 7303 |

40 cazas ligeros a crucero dan 1225: el 71 % de un acorazado solo.

### Armas

| Arma | Tipo | Emisión por disparo | Ahora (ganancia / tope) |
|---|---|---|---|
| Antiaéreo | Electrónica (radar de tiro) | 50 | 1 / 60 |
| Autocañón | Térmica | 50 | 1 / 60 |
| Cañón de asalto | Térmica | 100 | 2 / 60 |
| Cañón medio | Térmica | 150 | 3 / 60 |
| Batería secundaria | Térmica | 150 | 3 / 60 |
| Cañón pesado | Térmica | 200 | 4 / 60 |
| Misil ligero | Electrónica (guiado) | 150 | 3 / 45 |
| Misil pesado | Electrónica (guiado) | 250 | 5 / 45 |
| Torpedo | Térmica | 300 | 6 / 45 |
| Artillería | Térmica | 400 | 8 / 60 |
| Batería pesada | Térmica | 500 | 10 / 60 |
| Batería principal | Térmica | 600 | 12 / 60 |
| Bengalas, Bahía de servicio | — | 0 | 0 |

## 6. Ejemplos

Todos a potencia Media. Distancias de referencia: misma zona (0), frente a frente (800), línea a línea (1400),
retaguardias (2100). Cada grupo con su número de naves de referencia.

### Radar: objetivo en Amplio / Enfocado

**10 cazas ligeros (Reconocimiento, techo 85)**

| Blanco | 0 | 800 | 1400 | 2100 |
|---|---|---|---|---|
| 10 cazas ligeros | 71 / 85 | 31 / 71 | 14 / 39 | 3 / 17 |
| 10 cazas pesados | 85 / 85 | 81 / 85 | 44 / 85 | 20 / 49 |
| 5 destructores | 85 / 85 | 85 / 85 | 76 / 85 | 37 / 84 |
| 5 cruceros | 85 / 85 | 85 / 85 | 85 / 85 | 56 / 85 |
| 2 acorazados | 85 / 85 | 85 / 85 | 85 / 85 | 75 / 85 |

**5 destructores (Vigilancia, techo 95)**

| Blanco | 0 | 800 | 1400 | 2100 |
|---|---|---|---|---|
| 10 cazas ligeros | 45 / 95 | 16 / 42 | 5 / 19 | 0 / 5 |
| 10 cazas pesados | 95 / 95 | 48 / 95 | 23 / 56 | 7 / 24 |
| 5 destructores | 95 / 95 | 81 / 95 | 42 / 94 | 17 / 43 |
| 5 cruceros | 95 / 95 | 95 / 95 | 63 / 95 | 28 / 66 |
| 2 acorazados | 95 / 95 | 95 / 95 | 83 / 95 | 38 / 87 |

**5 cruceros (Combate, techo 65)**

| Blanco | 0 | 800 | 1400 | 2100 |
|---|---|---|---|---|
| 10 cazas ligeros | 23 / 57 | 10 / 29 | 3 / 16 | 0 / 6 |
| 10 cazas pesados | 65 / 65 | 34 / 65 | 19 / 49 | 8 / 27 |
| 5 destructores | 65 / 65 | 59 / 65 | 36 / 65 | 19 / 48 |
| 5 cruceros | 65 / 65 | 65 / 65 | 56 / 65 | 31 / 65 |
| 2 acorazados | 65 / 65 | 65 / 65 | 65 / 65 | 43 / 65 |

Velocidad con señal 1 (% del camino por UT), Amplio / Enfocado: Reconocimiento 10,6 / 3,7 · Vigilancia 12 / 4,2 ·
Combate 15,8 / 5,6 · Bombardeo 14,3 / 5.

### Pasivo: térmico (a crucero) / electrónico (blanco en Activo, Media)

**10 cazas ligeros (Reconocimiento) escuchan**

| Blanco | 0 | 800 | 1400 | 2100 |
|---|---|---|---|---|
| 10 cazas ligeros | 62 / 42 | 41 / 42 | 26 / 42 | 14 / 42 |
| 10 cazas pesados | 62 / 42 | 62 / 42 | 51 / 42 | 31 / 42 |
| 5 cruceros | 62 / 42 | 62 / 42 | 62 / 42 | 52 / 42 |
| 2 acorazados | 62 / 42 | 62 / 42 | 62 / 42 | 48 / 42 |

**5 cruceros (Combate) escuchan**

| Blanco | 0 | 800 | 1400 | 2100 |
|---|---|---|---|---|
| 10 cazas ligeros | 29 / 42 | 15 / 38 | 8 / 31 | 2 / 23 |
| 10 cazas pesados | 56 / 42 | 32 / 34 | 19 / 27 | 10 / 20 |
| 5 cruceros | 62 / 42 | 54 / 42 | 35 / 41 | 20 / 32 |
| 2 acorazados | 62 / 42 | 50 / 34 | 32 / 27 | 18 / 20 |

### Zona: 10 cazas ligeros solos → junto a 2 acorazados (radar Enfocado)

| Observador | 0 | 800 | 1400 | 2100 |
|---|---|---|---|---|
| 5 cruceros (frecuencia 3) | 57 → 46 | 29 → 29 | 16 → 24 | 6 → 24 |
| 5 destructores (frecuencia 6) | 95 → 66 | 42 → 41 | 19 → 24 | 5 → 24 |
| 10 cazas ligeros (frecuencia 5) | 85 → 59 | 71 → 54 | 39 → 39 | 17 → 24 |

Con escolta, de lejos solo se sabe que hay algo junto a los acorazados (Contacto); de cerca los cazas se
identifican peor (pierden entre 11 y 29 puntos). La frecuencia alta es la que mejor los separa.

### Pulso: andanada de térmica 400 por disparo, oída por 5 destructores

| Disparos | 0 | 800 | 1400 | 2100 |
|---|---|---|---|---|
| 1 | salta a 20 | 11 | 6 | 3 |
| 5 | 31 | 23 | 15 | 8 |
| 20 | 31 | 31 | 26 | 16 |

(Salto desde 0 inteligencia: la mitad del camino al objetivo del pulso. Repetido en cada UT que dispara.)

## 7. Lo que muestra cada nivel

| Nivel | Ahora | Se añade |
|---|---|---|
| Contacto (20) | Aviso y firma total aproximada | **Canal por el que se le detecta** (radar, electrónico o térmico) |
| Posicionando (40) | Tamaño de las naves y firma total | **Si tiene el radar en Activo o Pasivo** |
| Analizando (60) | Número aproximado y velocidad | **Zona a la que va y su posición** |
| Escaneando (80) | Tipo de nave | — |
| Evaluando (90) | Número exacto, casco y escudo | — |
| Completado (95) | Enfriamiento de sus armas | — |

## 8. Cambios de datos

- **Equipo**: el cono reutiliza la columna `sensor_amplitude` y la frecuencia, `sensor_frequency` (cambia su
  significado: ahora es el techo). `sensor_focus` se quita (a `REMOVED_COLUMNS`; hecho en la fase 1). Faltan
  emisión electrónica y sensibilidades (fase 2). Igual en `ShipClass`, que copia los valores
  (`ShipComponents.apply`), más la emisión térmica calculada.
- **Arma**: `emission` y `emission_type` (VARCHAR); `reveal_gain` y `reveal_cap`, a `REMOVED_COLUMNS`.
- **Propulsores y clase**: `afterburner_thermal` sustituye a `afterburner_signature` (ver la tabla de propulsores
  de la sección 3); la clase guarda además su emisión térmica calculada.
- **Grupo**: barrido (VARCHAR). El modo y la potencia ya están; `SensorPower` pasa a Baja / Media / Alta y se quita
  `SensorMode.LISTENING` (los grupos guardados con él pasan a Pasivo).
- **Orden de reconocimiento**: opción de reconocimiento pasivo o activo junto a la zona destino.
- Valores nuevos con pasos `ensure*` en `SeederBattleCatalog` que solo cambian lo que sigue con los valores
  anteriores.

## 9. Fases

Hechas todas (21-12-2026):
- 0-3: perfil del sensor, radar (cono, frecuencia con techo, barrido), canal pasivo (emisiones electrónica y
  térmica, térmica desde el empuje, marcha fuera de la firma), unión de canales, bulto y enmascaramiento. La actividad
  de la zona ya no existe.
- 4: cada arma tiene emisión y canal (`Weapon.emission`, `emissionType`; fuera `reveal_gain` y `reveal_cap`). El
  disparo es un pulso (`CombatEngine.pulse`, `IntelFormulas.pulsed`): el pasivo enemigo lo oye y la inteligencia
  salta la mitad del camino. REVEAL y CANNON_REVEAL multiplican la emisión.
- 5: fuera el modo Escucha. El reconocimiento elige en la ficha de la orden los sensores en destino: Pasivo (por
  defecto) o Activo (potencia Baja y Enfocado), guardado en `BattleStack.reconSensorMode`. La ficha del enemigo
  añade el canal que lo delata (`BattleVisibility.detectedBy`, desde Contacto), si su radar está encendido (desde
  Posicionando) y su posición y rumbo (desde Analizando).
- 6: la herramienta muestra en cada sensor tres tablas (radar, pasivo térmico y pasivo electrónico) y edita los
  valores nuevos; `mechanics()` está al día.
Las órdenes Escaneo de alta potencia (emisión electrónica ×1,15) y Bombardeo (térmica ×0,7) solo tienen lo mínimo:
se rehacen.

0. **Preparación** (sin cambiar el comportamiento): una sola función que monte la observación desde un grupo o
   una clase, usada por el motor (`CombatEngine.intelTarget`), la tarjeta (`BattleViewService.sensorRanges`) y la
   herramienta (`AdminCatalogService.sensorTarget`).
1. Radar: firma de grupo por exponente (sin pequeño, mediano ni grande), cono, frecuencia con techo, barrido.
2. Pasivo: emisiones electrónica y térmica, térmica desde el empuje, marcha fuera de la firma.
3. Unión de canales, bulto y enmascaramiento.
4. Pulso del disparo con emisión por arma.
5. Controles en la tarjeta (barrido, nombres de potencia, fuera Escucha), opción del reconocimiento, niveles
   nuevos de la sección 7.
6. Herramienta: tablas de radar y pasivo, `mechanics()`, edición de los valores nuevos. Calibración.

## 10. Puntos a vigilar

Calibración tras la fase 6 (las mismas tablas que la herramienta, con el catálogo actual):
- **Pasivo térmico** (sensibilidad térmica ×2 el 21-12-2026, elegido por el usuario para que el radar pese más):
  5 cruceros oyen a 5 cruceros a crucero con 35 a 800 unidades (antes 54), por debajo de las armas que piden 40; los
  cazas ligeros de reconocimiento siguen oyendo a las naves de línea con 56-62 hasta 1400.
- **El electrónico satura en 42** contra cualquiera con el radar encendido a casi todas las distancias: encender el
  radar delata siempre hasta Posicionando. Es lo buscado.
- **El pulso**: 1 disparo de artillería (400) oído por 5 destructores en la misma zona salta 20 puntos; 5 disparos,
  31. A 2100, 3 y 8.

- **Las naves de línea solas no identifican la clase** (techo 65): necesitan destructores o exploradores. Es
  intencionado (trabajo en equipo), pero cambia el juego.
- **El pasivo térmico llega a Analizando (60)**, y todas las armas piden 40 o 60: un grupo puede disparar sin
  encender el radar si oye bien al blanco. Si no se quiere, subir el `minIntel` de algunas armas o bajar el techo
  térmico.
- **El Enfocado es lento** (3,7-5,6 % por UT): quizá ×0,6 en vez de ×0,5.
- **Bengalas**: emisión 0 para no castigarlas; podrían ser térmicas (delatan al lanzarlas).
- Resuelto: el bulto ya solo da Contacto (techo 24) y el enmascaramiento es el doble de fuerte. La nave de apoyo
  lleva 2 propulsores medios (1052 de térmica por nave, por debajo del acorazado, con 1721).

## 11. La firma fuera de la inteligencia

Hoy la "firma de detección" (`CombatEngine.detectionSignature`: firma × marcha × postquemadores × tránsito × emisión
del sensor × factor de grupo) se usa también fuera de la inteligencia. Al separar los canales, cada uso tiene que
elegir qué firma lee. **Las tres propuestas están aprobadas** (21-12-2026). Las órdenes de escaneo y bombardeo se
rehacerán más adelante: solo se adaptan lo justo para que sigan funcionando.

| Uso | Dónde | Propuesta |
|---|---|---|
| **Bonus de impacto por tamaño** del blanco (`signatureBonus` frente a `minSignature` del arma) | `CombatEngine.impactSignature` | **Hecho**: firma física del grupo (con modificadores y tránsito), sin marcha ni emisiones. Mantiene el factor de grupo antiguo por tamaño (`CombatFormulas.impactGroupFactor`), porque la firma mínima de las armas se calibró con él; con el factor nuevo cambiarían todos los aciertos. |
| **Control de zona** (quién va por delante: más firma parada en la zona) | `ZoneControl.signature` → `baseGroupSignature` | **Hecho**: usa el factor nuevo (×1,6 al doblar naves). |
| **Modificadores de firma** de órdenes | Escaneo de alta potencia (firma ×1,15), Bombardeo (firma ×0,7) | Escaneo: pasa a **emisión electrónica ×1,15** (lo que delata es su radar). Bombardeo: firma ×0,7 y **térmica ×0,7** (llega discreto). Estadísticas nuevas: `THERMAL_EMISSION` y `ELECTRONIC_EMISSION`; `SIGNATURE` queda solo para el tamaño. |
| **Emisión del sensor que sube la firma** (`emissionFactor`) | Tarjeta del grupo (`GroupPanelBuilder`) y detección | Desaparece: pasa a ser la emisión electrónica, en su propio canal. La tarjeta mostrará firma, térmica y electrónica por separado. |
