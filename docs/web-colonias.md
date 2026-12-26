# Web del modo colonias: diseño y maqueta

Documento vivo (empezado el 23-12-2026). Recoge lo decidido sobre el aspecto de la web de colonias, cómo está montada
la maqueta, su paso al juego y lo que queda pendiente. Al retomar: leer **Paso al juego** (estado y siguiente paso)
y **Pendiente**.

## Cómo trabajar

- Maqueta estática que usa los archivos reales del juego: `node maqueta/servir.js` → http://localhost:8095/
  (sirve `maqueta/` y después `src/main/resources/static`, sin caché: se edita y se recarga). No abrir con doble clic:
  las máscaras SVG y `<use>` no cargan desde `file://`.
- Páginas: `index.html` (inicio), `colonias.html` (mis colonias), `resumen.html` (Resumen), `dominio.html`
  (Dominio: los sectores), `sector.html` (un sector, con datos en `sector-datos.js`), `mapa.html` (mapa de la galaxia, con datos inventados en `mapa-datos.js`), `planetas.html` (generador de planetas y estrellas,
  pruebas: selector Planeta/Estrella, cada modo con sus controles y su galería).
- `maqueta/herramientas.js/.css`: panel de pruebas (set de adornos, los 11 temas reales de la web, color libre,
  muestra de la paleta derivada, imagen del banner). Guarda la elección en `localStorage`. **No va al juego.**
- La barra de enlaces está **copiada** en `index.html` y `colonias.html`: al pasar al juego será un fragmento de
  Thymeleaf.
- Comprobación visual usada: Edge sin ventana con captura de pantalla (para el 3D, `--use-angle=swiftshader
  --enable-unsafe-swiftshader`).
- Al pasar al juego: rutas con `@{...}`, el set con la variable `ornSet` (fragmentos en
  `templates/fragments/ornaments_fr.html`), CSS y JS en `static/css` y `static/js` (regla del proyecto: nunca dentro
  de las plantillas).

## Decisiones de diseño

- **Término "Dominio"**: el conjunto de colonias y flotas de un jugador se llama **Dominio**, nunca "imperio" (el
  Imperio es la facción y el trasfondo del juego). El nombre podrá cambiar según las políticas del jugador, así que en
  el juego no irá escrito a mano: saldrá de un valor del modelo (p. ej. `nombreDominio`, "Dominio" por defecto). En
  el código ya existe la entidad `Empire` (estado del jugador en la partida); el cambio de término es de la interfaz.
- **Temática**: "Imperio caído" (set imperial) como base. Hay cuatro **sets de adornos** intercambiables:
  `imperial`, `industrial`, `cientifico`, `militar`. Mismos archivos, ids y medidas; cambian solo los dibujos y la
  letra de títulos (`--orn-fuente`).
- **Letra del set imperial: Orbitron** (elegida por el usuario tras verla en `maqueta/fuentes.html`). Servida desde el
  propio juego (`static/fonts/orbitron.woff2`, licencia OFL en `fonts/LEEME-orbitron.txt`, `@font-face` en
  `fe-ornaments.css`). Va en títulos, barra de enlaces, nombre del jugador, títulos, lugar, pestañas, nombres de
  sistema y planeta, y cifras destacadas (barra de recursos, cifras de entradilla y del balance). **No** en texto
  corrido ni en columnas de tablas: sus cifras no tienen todas el mismo ancho. Los otros sets conservan su letra.
- **Color**: todo sale del tema del perfil de la web (`--mg-accent`, `--mg-base`; lista en `player/WebProfile.THEMES`,
  11 temas). La paleta ampliada se **deriva** de esos dos colores en `fe-ornaments.css`: tonos del acento, `--orn-2`
  (vecino, +40° de tono) y `--orn-3` (opuesto), superficies, textos, estados (`--orn-ok/aviso/peligro/info`) y un color
  por recurso global (`--rec-*`). Pendiente de opinión: en Ámbar, `--orn-2` sale verde lima (se puede girar el tono al
  otro lado).
- **Miniaturas de estrella sin recuadro**: se amplían (130–160 %) y eso recortaba la corona de las grandes (gigante
  azul) en un cuadro. Regla común en `colonias-web.css`: máscara circular en `[data-estrella-tipo].con-imagen` (con
  `:where`, especificidad 0) que apaga la corona antes del borde.
- **Efectos de estrella guardados como referencia** (`maqueta/efectos.html` + `efectos.css` + `efectos.js`, solo
  maqueta). Al usuario le gustan todos; aún no decide cuáles usar en los fondos de los sistemas (ahora sin efecto: la
  luz anterior se retiró). **Algunos pueden servir para eventos solares** (ver Pendiente). Cada uno es una
  clase `ef-<nombre>` con una capa `.ef-capa` debajo del contenido, color = `--brillo` de la estrella, centro en `--x`:
  - `ef-rayos`: haces en abanico que giran (90 s por vuelta).
  - `ef-ondas`: tres anillos que nacen en la estrella y se apagan (6 s, desfasados).
  - `ef-viento`: partículas que se alejan de la estrella (dos capas a distinta velocidad).
  - `ef-polvo`: bruma del color de la estrella a la deriva (40 s).
  - `ef-chispa`: una chispa recorre la órbita hasta el último planeta (5 s).
  - `ef-barrido`: reflejo que cruza la franja al pasar el ratón.
  - `ef-encendido`: al elegir, la estrella ilumina la franja y queda más brillante.
  - Por tipo: `ef-tipo-pulsar` (haz de faro), `ef-tipo-azul` (rayos intensos), `ef-tipo-roja` (parpadeo
    irregular), `ef-tipo-gigante` (halo que se hincha), `ef-tipo-blanca` (centelleo en cruz).
  Para usar uno en el juego: pasar su bloque a `colonias-web.css` como pieza común (`cw-…`) y añadir la clase y la
  capa a la franja del sistema.
- **Luz de estrella (retirada el 23-12-2026)**: el halo que respiraba y el destello horizontal de los fondos de los
  sistemas se quitaron de Dominio y de la página del sector a petición del usuario. La pieza (`.cw-luz-estrella`)
  vive ahora solo en `maqueta/efectos.css`, como opción 0 de la muestra. Los fondos de sistema conservan el brillo
  fijo del color de su estrella (franja y diagrama).
- **Colores de los tiers de mercancías** (`--tier-0` … `--tier-4` en `fe-ornaments.css`; `data-tier` pone `--tier`):
  **fijos, sin mezcla con el tema**, para que se distingan igual en los 11 temas. Misma luz y saturación (oklch
  0.76–0.82 / 0.11–0.12) y tonos repartidos: T0 Infraestructura cian, T1 Materias primas terracota, T2 Refinados
  violeta, T3 Componentes rosa, T4 Manufacturados lima. Contraste mínimo contra la base más clara de los temas: 8:1.
  Se usan en las filas del almacén y del Inventario, las tarjetas flotantes de recurso y los grupos de la
  pestaña Recursos del sector (brillo, borde y título). En el panel de la maqueta salen en la muestra de la paleta.
- **Tamaño de los adornos**: una sola variable, `--orn-escala` (0.8). Escala también los bordes del marco, para que
  las esquinas sigan encajando.
- **Fondo de la web**: espacio negro con estrellas en `body.cw`, fijo al desplazarse. Los paneles con marco son
  translúcidos (`--orn-panel-fondo`, 58 %), **salvo las tarjetas de colonias**, que son opacas (decidido por el
  usuario).
- **Banner**: hueco para imagen (1920 × 680 en el inicio, 1920 × 260 en las interiores); se desvanece por abajo sobre
  las estrellas. Barra de enlaces encima, con menús que se abren hacia abajo (clic, flechas, Escape).
- **Página de colonias** (plantilla de las interiores): cabecera corta con avatar, nombre, alianza y títulos; barra de
  recursos globales centrada (créditos, investigación, control político, influencia diplomática y huecos para
  futuros); barra vertical a la izquierda y centro con las colonias (provisional: es lo siguiente a
  mejorar). Los botones de categoría de mercancías que iban bajo los recursos se quitaron el 25-12-2026 (usuario): las
  existencias de todo el dominio están en el Inventario.
- **Cabecera del jugador a todo el ancho**: avatar y datos pegados a la izquierda del todo, el lugar a la derecha del
  todo (sin ancho máximo centrado).
- **Franja: el fondo de los bloques** (pieza común `.cw-franja` en `colonias-web.css`; nació en los sistemas de
  Dominio y el usuario pidió llevarla a todo): fondo oscuro con un brillo de color (`--brillo`) entrando por la
  izquierda. `data-brillo` pone el color de un tipo de estrella o de planeta; si no, es el acento del tema (o el color
  del estado, en avisos y alertas). Variantes: `.centro` (brillo detrás, para los planetas) y `.seccion` (paneles
  grandes: brillo desde la esquina de arriba y algo translúcido, para que se vean las estrellas). Usada en: paneles
  de sección de todas las páginas, sectores, sistemas y planetas de Dominio, alertas y avisos del Resumen, tarjetas
  de colonia (color de su planeta), botones de sistema, planetas, ubicaciones y grupos de recursos de la página del
  sector. Solo pone el fondo: los bordes son de cada pieza.
- **Pestañas** (pieza común, `.cw-pestanas` + `js/colonias-pestanas.js`): botones encima de un bloque que cambian la
  sección que se ve debajo (una a la vez). Accesibles (tablist/tab/tabpanel, flechas, Inicio, Fin). La elegida queda en
  la dirección como `#ver-<id>` (enlazable, se conserva al recargar; el prefijo evita el salto del navegador). Una
  pestaña puede llevar un número de aviso con el color de su estado.
- **Miniaturas al verse**: planetas, estrellas y sectores se generan cuando su elemento aparece en pantalla
  (IntersectionObserver), así miden bien dentro de pestañas ocultas y las páginas largas no generan todo de golpe.
- **Barra vertical, grupo Colonias**: Resumen, Mis colonias, Dominio, Producción, Almacenes, Población, Construcciones
  ("Fundar colonia" quitado; el menú Colonias de la barra de arriba igual).
  Pegada al borde izquierdo con un margen (`--margen-borde`, 28 px en `.cw-principal`, que ya no tiene ancho máximo);
  el centro se centra en el resto (1040 px, 1380 px con `.ancho`). Bajo cada encabezado de grupo, una tira del borde
  de la barra del set (`--orn-borde-barra`) que se desvanece a la derecha (`.cw-vnav h3::after`).
  La barra lleva fondo de franja con borde redondeado. Bajo el enlace Dominio, subenlaces (`ul.cw-vnav-sub`):
  Sectores (`dominio.html`), Sistemas (`sector.html`) y Colonias (`colonias.html`); se marca el subenlace de la página
  y Dominio queda en el acento (`.abierto`). "Colonias" repite destino con "Mis colonias": resolver al reorganizar
  los enlaces.
- **Mis colonias**: todas las colonias en un solo marco (`section.orn-panel.cl-marco`); cada colonia es una franja
  con borde redondeado y el brillo de su planeta, como los sistemas de Dominio.
- **Resumen** (`resumen.html`, misma plantilla que colonias): tres secciones con marco, **una por pestaña**
  (Combates y ataques, con el número de sucesos; Comercio y rutas; Sectores, con el número de avisos).
  - **Combates y ataques**: una tarjeta por suceso con el color de su estado (combate en curso = peligro, ataque en
    camino = aviso, asedio tuyo = información): dónde, tiempo restante, bandos, postura, intención (bloquear, saquear,
    conquistar), barra de fuerzas o de progreso, nota de protección imperial y botones de acción.
  - **Comercio y rutas**: cifras (cargueros, órdenes, cumplimiento medio, saldo del mercado), tabla de **órdenes
    logísticas** (mercancía, origen → destino con los saltos, cantidad por día, cumplimiento con barra y motivo del
    fallo, cargueros), operaciones de mercado recientes y contratos con jugadores (vacío hasta la fase 12).
  - **Sectores**: los **avisos** de los sectores con colonias, agrupados por sector: tipo con el color de su estado
    (Suministro, Almacén, Construcción, Sector…), qué pasa y dónde, hace cuánto y un botón. Ej.: suministro cortado,
    alimentos para pocas horas, almacén lleno o casi (la producción se para), edificio terminado, flota desconocida,
    cambio de poder político. Enlace a la página Dominio.
- **Dominio** (`dominio.html`): cifras del dominio y la tarjeta **Sectores con colonias** (por ahora solo esos;
  antes era una pestaña del resumen): cada sector plegable (`<details>`), con su imagen de fondo, quién
    lo domina y tu poder político; dentro, sus sistemas (estrella, tipo, energía) con los planetas en orden sobre una
    línea de órbita, tamaño según el planeta, y marca de tu colonia (acento) o de otro jugador (peligro). Cinturón de
    asteroides dibujado con CSS (anillo de puntos). Sistemas sin explorar: sin planetas. Cada sector enlaza a su
    página ("Ver sector →"; en la maqueta solo el Sector 4). Cada **sistema es una franja propia**, distinta
    del sector: fondo oscuro con el brillo del color de su estrella por la izquierda y el nombre grande en la letra del
    set. **Pulsarla la elige** (no navega) y cambia la tarjeta de la estrella; el botón de la tarjeta lleva a la página
    del sector con ese sistema (`sector.html#sis-A-12`, guardado en `data-enlace` del nombre).
  - **Tarjeta de la estrella** a la derecha (`js/dominio-estrella.js`, estilos de la tarjeta del planeta de
    `sector.css`): muestra el sistema elegido (clic, o Intro / espacio con el foco; al entrar, el primero): imagen de la
    estrella, descripción del tipo, clase espectral, temperatura, energía solar con barra (escala hasta 160 %) y a qué
    rinden sus plantas; sector, quién controla, planetas, colonias, puntos de salto y botón "Ver el sistema en su
    sector". Lee los datos de la fila (`data-control`, `data-saltos` y lo que ya muestra).
- **Sector** (`sector.html`, `js/sector-vista.js` + `css/sector.css`, prefijo `sc-`): versión ampliada de un sector de
  Dominio. Página más ancha (`.cw-principal.ancho`), migas "Dominio › Sector 4" y el lugar en su variante sector.
  Dos **pestañas**, como en el Resumen: **Sistemas y planetas** (la primera, a la que llegan los enlaces `#sis-…`) y
  **Recursos del sector** (con el número de recursos en déficit; `#ver-recursos`).
  - **Pestaña Recursos: producción y demanda del sector** (solo lo de tus colonias del sector; de las ajenas no se sabe): por
    categoría, cada recurso con su saldo por día, un indicador (barra = producción frente a demanda, marca = la demanda)
    y su color (déficit grave, déficit, justo, excedente). Cifras de cuántos tienen déficit o excedente y cuáles solo se
    importan; filtro Todos / Déficit / Excedente; nota al pasar el ratón (de dónde llega, adónde va el excedente). La
    energía va marcada "local": no se transporta.
  - **Selector de sistemas**: un botón por sistema con su estrella, punto del color de quien lo controla y marcas
    (colonias tuyas o ajenas, combate, sin explorar).
  - **Vista del sistema**: cabecera (estrella, energía, quién controla, aviso de combate); diagrama con la estrella
    asomando por la izquierda y los planetas en orden sobre la órbita, a su tamaño, con marca de dueño y sus **lunas**
    debajo; "ubicaciones": puntos de salto (los del sector cambian de sistema; los de fuera van al mapa; aviso de
    piratas), flotas (tuyas y ajenas, dónde y postura) e instalaciones. Sin explorar: solo la estrella y los saltos.
  - **Derecha, resumen del planeta** elegido: imagen, tipo, tamaño, habitabilidad, población y capacidad (barra),
    estabilidad, energía; **necesidades** con un aviso claro arriba ("3 sin cubrir · 1 urgente") y un piloto por
    necesidad agrupadas en básicas, confort y lujo; distritos (con ranuras), producción principal, obras y lunas. De
    otro jugador: datos estimados por inteligencia. Sin colonizar: yacimientos. Botón **Entrar al planeta** (o "Ver
    planeta") → `planeta.html#A-12-III` (la página siguiente).
  - Las **lunas** también se eligen (botón bajo su planeta): la tarjeta dice "Luna de A-12 V" y muestra lo que se
    sepa (tipo, tamaño, distritos, yacimientos). El selector de sistemas ocupa todo el ancho, y la vista del sistema y
    la tarjeta empiezan debajo, a la misma altura.
  - Lo elegido queda en la dirección (`#sis-A-12/III`, una luna `#sis-A-12/V-b`). Por defecto, el sistema natal y tu colonia más poblada.
- **El lugar** (a la derecha de la cabecera, en todas las páginas interiores): lo que se está viendo. Sistema (imagen
  de la estrella, tipo, energía solar, planetas, sector), planeta (imagen del planeta, tipo, tamaño, habitabilidad, de
  quién es la colonia), sector (imagen del sector, tipo, sistemas, tu poder político) y, en las páginas generales
  (inicio, mis colonias), **el dominio** (medallón del set; colonias, sistemas, sectores, habitantes, flotas, sectores
  dominados). Siempre con **quién domina el sector y su alianza**. La imagen va al fondo a la derecha y se desvanece
  hacia el texto y por todo el borde. En el juego solo se pinta la variante que toque; en la maqueta se cambia desde
  el panel de pruebas.

## Archivos

| Archivo | Qué es |
|---|---|
| `static/images/ornaments/<set>/` | `esquina.svg`, `esquina-inf.svg`, `borde-barra.svg`, `remate.svg` (máscaras) y `ornamentos.svg` (`orn-medallon`, `orn-ala`, `orn-rombo`, en `currentColor`) |
| `static/css/fe-ornaments.css` | Paleta, sets, escala y clases de adornos (`.orn-panel`, `.orn-nav`, `.orn-sep`, `.orn-titulo`) |
| `static/css/colonias-web.css` | Plantilla común: fondo, banner, barra y menús, jugador, recursos, barra vertical |
| `static/css/colonias-lista.css` | Tarjetas de colonia (provisional) |
| `static/css/dominio-resumen.css` | Resumen (avisos de combate, tablas de comercio, avisos de sectores) y Dominio (sectores con sistemas y planetas) (`dr-*`) |
| `static/js/colonias-nav.js` | Menús de la barra |
| `static/js/dominio-estrella.js` | Tarjeta de la estrella de la página Dominio (`DominioEstrella.crear(tarjeta, contenedor)`) |
| `static/js/sector-vista.js` / `static/css/sector.css` | Página de un sector (`SectorVista.crear(datos, { balance, selector, sistema, planeta })`) |
| `static/js/colonias-pestanas.js` | Pestañas (`.cw-pestanas`, estilos en `colonias-web.css`) |
| `static/images/resources/v1/` | Iconos de todos los recursos, en sus propios colores: uno por código (`RES000.svg`…) y `creditos.svg`. Se ponen con `fe_rec(codigo)` de `fe_fr.html` (tamaño en `fe-icons.css`); catálogo en `maqueta/iconos/recursos.html` |
| `static/images/terrains/` / `static/css/terrenos.css` | Paisaje de cada terreno (`TER01.svg`…) y del distrito orbital (`ORB.svg`; máscara de 900×150 que se repite) / colores de climas y terrenos (`data-clima`, `data-terreno`) y su uso en la barra del distrito |
| `static/images/icons/recursos.svg` | Iconos antiguos de los recursos globales, de un solo color: el juego ya no los usa; las maquetas, solo el hueco vacío |
| `static/js/planeta-3d.js` | Motor de planetas en 3D |
| `static/js/astros.js` / `static/js/astros-hilo.js` | Dibujan planetas y estrellas en un hilo aparte, sin parar la página: `Astros.imagen(p, px, segundos)` (imagen fija guardada) y `Astros.girar(canvas, p)`. Si el navegador no puede, en la propia página |
| `static/js/imagenes-guardadas.js` | Guarda en el navegador (IndexedDB) las imágenes de astros y sectores para no repetirlas en cada página. **Al cambiar cómo se dibujan, subir su `VERSION`** |
| `static/js/planetas-miniaturas.js` | Pone el planeta o la estrella en elementos con `data-planeta-tipo`/`-semilla` o `data-estrella-tipo`/`-semilla`; lo pintado después se añade con `Miniaturas.observar(raiz)` |
| `static/js/sector-imagen.js` | Imagen de un sector (canvas 2D, con semilla) para `data-sector-tipo`/`-semilla`; tipos SEC01–SEC08 |
| `static/js/mapa-galaxia.js` / `static/css/mapa-galaxia.css` | Mapa de la galaxia (componente: `MapaGalaxia.crear(elemento, datos, { alElegir, ornamentos })`) y estilos de su pantalla y panel |
| `static/js/mapa-galaxia-panel.js` | Panel de información del mapa (`MapaPanel.crear(elemento, datos, mapa, { urlSistema, urlColonia })`) |
| `static/fonts/orbitron.woff2` | Letra Orbitron (set imperial) |
| `templates/fragments/ornaments_fr.html` | Fragmentos `separador`, `titulo(texto)`, `rombo` |
| `templates/fragments/colonias_fr.html` | Marco común del juego: `cw_head`, `cw_arriba`, `cw_nav`, `cw_vnav`, `cw_enlace`, `cw_avisos`, `cw_scripts` (ver "Paso al juego") |
| `static/js/dominio.js` | Arranque de la página Dominio del juego (tarjeta de la estrella) |
| `static/js/mapa.js` | Arranque del mapa del juego: pide los datos (JSON) y junta mapa y panel |

Técnica de los adornos: lo que se estira (marcos, barra) va como **máscara CSS** con el color de fondo del tema; las
piezas de tamaño fijo van con `<use>` y `currentColor`.

## Rendimiento (Firefox)

Medido con las maquetas; Firefox es el que más lo nota. Reglas al añadir efectos:

- Nada de `backdrop-filter` en barras fijas ni `background-attachment: fixed`: las estrellas del fondo van en su
  propia capa fija (`body.cw::before`).
- En lienzos que se redibujan, ni `shadowBlur` ni `filter` por cuadro: `trazarConBrillo` y dibujos preparados. El mapa
  va a 30 cuadros por segundo si nadie lo mueve.
- El programa de los planetas tarda ~4 s en compilarse y Firefox lo repite en cada página: siempre por `astros.js`.
- Pendiente: al desplazar Dominio en Firefox se pierden algunos cuadros; lo que más pesa son las máscaras de los adornos.

## Planetas en 3D (`planeta-3d.js`)

- WebGL sin librerías. Un único shader calcula cada píxel: no hay malla. Ruido simplex 3D (Ashima, MIT), fractal,
  crestas y celdas de Worley para cráteres.
- **Misma semilla, mismo planeta**: todos los jugadores verían el mismo. Al llevarlo al juego, la semilla saldría del
  planeta (id u otra fija).
- Capas en orden: relieve → agua (nivel del mar) → tierras por altura y humedad → dunas, ciudades (día), cráteres →
  lava → polos → luz de la estrella (+ brillo en el agua) → luces de ciudades (noche) → nubes (giran más deprisa) →
  atmósfera (borde y halo) → anillos (con la sombra del planeta).
- Tipos: continental, oceánico, desértico, helado, volcánico, rocoso, gaseoso, luna (los del catálogo de lugares, sin
  el cinturón). Cada uno con paleta de 6 colores y valores de partida en `TIPOS`.
- Ajustes decididos con el usuario:
  - La estrella solo **tiñe** la luz (`TINTE_ESTRELLA` = 30 %).
  - La barra de **dunas** controla la superficie que cubren (zonas bajas) y lo marcadas que son.
  - Las **ciudades** se ven de día (manchas grises con calles) y de noche (luces), en las mismas zonas.
  - La barra de **lava** controla la extensión: grietas sueltas → grietas más anchas → por encima de la mitad, también
    mares de lava en lo bajo. Nunca bajo el agua.
- **Modo estrella** (`parametrosEstrella(tipo, semilla)`): superficie granulada con manchas, borde más oscuro, corona
  con rayos; haces que giran (el púlsar). Los 8 tipos del catálogo (EST01–EST08) en `ESTRELLAS`, cada uno con valores
  de partida editables (0..1): `color`, `tamano` (radio), `granulado`, `manchas`, `corona` (alcance y fuerza),
  `rayos`, `haces` (0 = sin haces) y `velocidad` (movimiento de superficie y corona). El color de la estrella es
  también el que tiñe la luz de sus planetas.
- Rendimiento: listas con `instantanea()` (un solo lienzo oculto para todas; los navegadores admiten unos 16 contextos
  WebGL por página); solo el visor va en vivo.

## Mapa de la galaxia (`mapa-galaxia.js`)

- Estilo elegido con el usuario: **espacio realista + retícula del set de adornos**. Un lienzo dibuja por capas
  (espacio con paralaje en 3 capas → disco de la galaxia con brazos y núcleo dorado del Imperio → nebulosa de cada
  sector con `SectorImagen` → retícula → territorio → rutas → flujos y estados animados → estrellas y marcas); encima,
  capa HTML con los **nombres de sectores y estrellas** (botones accesibles), ficha, barra, rosa de los vientos y
  minimapa. Caché de las capas fijas: solo se rehace al mover la vista, cambiar el tema o una capa.
- **Estrellas**: imágenes del motor 3D, 3 variantes por tipo (24 en total, una vez); tamaño por tipo, destello en cruz
  en las brillantes, titileo. Sin visión: apagadas y sin color.
- **Rutas**: algo curvas, con degradado entre el color de sus dos estrellas; las de entre sectores, más gruesas y con
  brillo. Flujos logísticos con trazos que avanzan en el sentido de la carga; rutas con piratas con pulso rojo.
- **Territorio**: celdas de Voronoi recortadas a un círculo (`RADIO_TERRITORIO`) por sistema controlado; relleno
  suave y frontera solo donde linda con otro dueño o con el vacío (dibujada por dentro de cada celda).
- **Retícula según el set**: imperial = carta (líneas finas, rombos, columnas A, B… y filas 1, 2…), industrial = taller
  (discontinua, mayor cada 5, cruces, X/Y), científico = polar (anillos y grados), militar = táctica (solo marcas de
  cruce). La rosa de los vientos es el medallón del set.
- **Nombres**: los de sector siempre (en el color de quien lo controla; se atenúan de cerca); los de estrella, de
  lejos solo los importantes (tus colonias, estaciones) y todos desde `ZOOM_NOMBRES`.
- **Pantalla**: a todo el alto de la ventana sin desplazamiento (`body.mp-cuerpo`, `.mp-pantalla`): mapa a la izquierda
  y **panel de información** a la derecha (`mapa-galaxia-panel.js`, se desplaza por dentro). El mapa avisa de lo elegido
  (`alElegir`) y el panel lo muestra; sus enlaces eligen en el mapa. Sin nada elegido: **estado de la galaxia** (cifras,
  control por dueño con barra, tu dominio, avisos de combates y piratas, tu logística, estaciones, leyenda, ayuda).
  Estrella: imagen propia (su semilla), sector, control, colonias, estación, planetas según visión, combate, rutas a
  vecinos, logística que pasa, acciones. Sector: imagen, control, cifras, sistemas con sus marcas, sectores vecinos.
  Al pasar el ratón por una estrella, solo una ficha corta (nombre, tipo, sector, quién controla).
- Interacción: arrastrar, rueda (el punto bajo el ratón queda quieto), teclado (flechas, + −, 0, Escape = volver al
  estado de la galaxia), pulsar una estrella (panel y acercamiento), pulsar el nombre de un sector (panel, va a él y lo
  rodea con un aro), minimapa (pulsar o arrastrar),
  botones de capas (nombres, territorio, rutas, logística, flotas, nebulosas, retícula).
- **Flotas** (añadidas al pasarlo al juego): un triángulo por flota, tuyas con tu color y ajenas con el de peligro;
  paradas, encima de su estrella y en fila si hay varias; de viaje, en su punto del tramo y apuntando a su destino.
- **Nombres de sector que se pisan** (en la galaxia del juego el núcleo y las zonas de facción están juntos): el
  nombre va encima del sector; si pisa a otro ya puesto, debajo; si también pisa, se oculta hasta acercar la vista.
  Se ponen antes los tuyos y los que tienen dueño.
- Colores: variables `--mp-*` en `css/mapa-galaxia.css` (tuyo = acento del tema, aliado, rival = peligro, Imperio,
  las 3 facciones y una común para facciones nuevas); cada dueño se pinta con la de su **tono**
  (`duenos[clave].tono`; en la maqueta, la clave). El JS las lee y vuelve a leerlas si cambia el tema o el set.
- Nota de comprobación: en las capturas sin ventana, las transiciones CSS salen a medias (empiezan al capturar);
  desactivarlas en la página de prueba para ver el estado final. El mapa se redibuja en cada cuadro: con
  `--virtual-time-budget` Edge no termina, y con `--screenshot` normal el lienzo grande sale negro. Capturarlo por
  el protocolo de depuración (Edge con `--remote-debugging-port`, `Page.navigate`, esperar unos segundos reales,
  `Page.captureScreenshot`; node ya trae `WebSocket` y `fetch`).
- Pendiente del mapa: camino de una flota al elegir destino (y mandarla desde el mapa), entrar en un sistema
  (planetas en órbita), enlace "Ver sector" cuando exista su página, refresco de las flotas sin recargar.

## Paso al juego (empezado el 23-12-2026)

Se sustituyen las páginas antiguas **poco a poco** (decidido por el usuario): cada página de la maqueta reemplaza a
la del juego que cubría lo mismo; mientras tanto, la barra nueva enlaza con las páginas antiguas que aún no se han
pasado. Todo sigue sin commitear en la rama `0.0.1f-informacion-reconocimiento` (el usuario prefirió no commitear
antes de empezar).

**Qué ya es del juego** (no hay que copiarlo): todo `static/css`, `static/js`, `static/images/ornaments`,
`static/images/icons/recursos.svg`, `static/fonts/orbitron.woff2` y `templates/fragments/ornaments_fr.html`.
**Qué es solo maqueta** (no pasa): `maqueta/herramientas.*`, `servir.js`, `*-datos.js`, `efectos.*`,
`fuentes.html`, `planetas.*`.

### Estado

| Maqueta | Juego | Estado |
|---|---|---|
| marco común (barra, jugador, lugar, recursos, barra vertical) | `fragments/colonias_fr.html` + `DomainFrameService` → `DomainFrame` | **hecho** |
| `colonias.html` (Mis colonias) | `empire.html`, `ColonyController` `GET /games/{id}/empire`, `ColoniesViewService` → `ColoniesView` | **hecho** (con la clasificación debajo) |
| `dominio.html` (en el juego, Sectores) | `domain.html`, `DomainController` `GET /games/{id}/domain`, `DomainViewService` → `DomainView` | **hecho** |
| `sector.html` (vista de un sistema) | `system.html`, `GET /games/{id}/systems/{systemId}`, `SystemViewService` → `SystemView` | **hecho** el sistema; falta el sector (selector y balance) |
| (sin maqueta) | `colony.html` + `planeta_fr.html` + `colony_fr.html` (astillero), `ColonyFrameService`, `ColonyOverview` | **hecha** (24-12-2026) |
| `mapa.html` | `galaxy.html`, `MapController` `GET /games/{id}/map` (+ `/map/data` JSON), `GalaxyMapService` → `GalaxyMap`, `js/mapa.js` | **hecho** (el SVG antiguo, `galaxy.js` y `galaxy.css`, borrado) |
| `resumen.html` | `summary.html`, `DomainController` `GET /games/{id}/summary`, `SummaryViewService` → `SummaryView` | **hecho** (con huecos, ver abajo) |
| menús Flotas, Diplomacia, Logística (sin maqueta) | `fleets.html`, `diplomacy.html`, `logistics.html`; marco con `DomainFrameService.frame(gameId, userId, page)` | **en el marco nuevo** (23-12-2026) |

### Cómo está montado

- **Código** (todo en `colony/view`, solo lo usan los controladores): `DomainFrameService` monta el marco (dueño de
  la partida, jugador, alianza, recursos globales, el dominio como lugar) y cada página
  tiene su servicio y sus records, que lo incluyen. Piezas puras: `DomainNav` (enlaces y página actual),
  `DomainText` (cifras: miles con espacio duro desde 10 000, signo, plurales, unidades) y `AstroVisuals` (código del
  catálogo → clave de dibujo: PLA01 → `continental`, EST03 → `amarilla`, SEC06 → `inicial`; tamaño relativo `--t`).
  Un test (`AstroVisualsTest`) comprueba que cada clave existe en `planeta-3d.js`, `sector-imagen.js` y en los
  `data-brillo` de `colonias-web.css`: si se añade un tipo al catálogo, hay que darle clave y dibujo.
- **Plantilla de cada página**: `<head th:replace="~{fragments/colonias_fr.html :: cw_head('Título', ~{::link})}">`
  con sus `<link>` dentro; `<body class="cw" th:classappend="${'orn-' + frame.ornSet()}" th:with="ornSet=${frame.ornSet()}">`;
  `fe_fr :: fe_topbar` (música y emisiones), `cw_arriba(frame)`, `.cw-principal` con `cw_vnav(frame)` y el centro,
  `cw_avisos` (mensajes flash) y `cw_scripts` al final. El modelo lleva `page` y `frame`.
- **Sin Bootstrap** en estas páginas (la maqueta no lo usa): solo Font Awesome (barra de música y avatar),
  `fe-bar.css`, `fe-ornaments.css` y `colonias-web.css`.
- `ornSet` es `imperial` (`DomainFrameService.DEFAULT_ORN_SET`) hasta que el jugador pueda elegirlo; el nombre del
  dominio, `DEFAULT_DOMAIN_NAME` ("Dominio"), sale de `DomainFrameService.domainName` (ahí irán las políticas).
- Poder político por sector: `ControlStep.power` (se hizo público para las vistas).
- **Mapa** (página a pantalla completa, sin banner): la plantilla solo lleva la barra de enlaces
  (`colonias_fr :: cw_nav(nav)`, el mismo trozo que usa `cw_arriba`), los avisos, `#mapa` y el panel. Los datos llegan
  por JSON (`GET /games/{id}/map/data`, `GalaxyMapService.data` → `GalaxyMap.Data`, con los campos en español que
  esperan los scripts) y `js/mapa.js` junta mapa y panel. Las direcciones van en `data-*` de `#mapa` (con el contexto
  `/game` delante): datos, detalle de un sistema (`/map/systems/{id}`, el JSON de siempre, `GalaxyViewService`, que
  ahora solo hace eso), página de una colonia y carpeta de los adornos. Coordenadas: el centro de los sectores pasa a
  0,0 y todo se multiplica por `GalaxyMapService.MAP_SCALE` (0,12): un sector queda de radio 138, como en la maqueta.
  Funciona para el personal y para quien mira sin dominio (sin la clave `tuyo`).
- **Comprobación visual sin la web** (en local no se entra sin el SSO): test temporal que pinta la plantilla con
  `SpringTemplateEngine` + `ClassLoaderTemplateResolver("templates/")` y un `WebContext` hecho con
  `JakartaServletWebApplication.buildApplication(new MockServletContext()).buildExchange(request, response)`
  (contexto vacío, así las rutas salen `/css/...`), con los datos de `DomainViewFixture` (galaxia generada de verdad);
  el HTML se sirve con un servidor node que mire primero esa carpeta y luego `static/`, y se captura con Edge sin
  ventana. Borrar el test al terminar (no es una prueba del proyecto).

### Decisiones al pasarlo (23-12-2026)

- **Enlaces a páginas que aún no existen**: se ven apagados ("Próximamente"), en su sitio, para que la barra tenga
  ya su forma. Al pasar una página, se le pone su dirección en `DomainNav`.
- **Barra de arriba** (25-12-2026, dictada por el usuario; `DomainNav`): **Resumen** (enlace) · **Dominio** (Colonias,
  Sistemas, Sectores) · **Recursos** (Inventario, Logística) · **Flotas** (enlace) · **Diplomacia** (Alianza; Facción,
  Contactos y Mensajes, apagados) · **Galaxia** (enlace: por ahora, el mapa). El menú Dominio lleva el nombre del dominio.
  - Sistemas (`systems.html`, `GET /games/{id}/systems`): solo los que tienen colonias del jugador. Sectores es la página
    que antes se llamaba Dominio (`domain.html`). Comparten `fragments/dominio_fr.html`.
  - Inventario (antes Almacenes) abre el total del dominio (`storage-total.html`).
  - El **registro** es la primera sección del Resumen; `/log` redirige a él.
- **Barra lateral** (25-12-2026, dictada por el usuario; `DomainSides`): enlaza **lo relacionado con donde se está**. No
  hay pestañas en las páginas: cada una es un enlace de aquí, con su dirección. Un enlace puede llevar un número de aviso
  (`DomainNav.Badge`).
  - **Resumen**: Registro (sucesos sin ver), Combates y ataques (cuántos), Comercio y rutas, Sectores
    (`/summary`, `/summary/combat`, `/summary/trade`, `/summary/sectors`). Solo abrir el registro lo marca como visto.
  - **Dominio**: Colonias, Sistemas, Sectores, y la lista de lo que enseña la página (tus colonias, sistemas o sectores).
  - **Una colonia** (su página, `/storage/{id}`, `/colonies/{id}/logistics` y `/trade/{id}`): Planeta, Almacén, Logística, Comercio, Astillero (si
    tiene) y su sistema; debajo, el Inventario del dominio y tus colonias: cambiar de colonia deja en la misma página. Arriba se marca Dominio. Una
    luna usa el almacén de su planeta, y su logística enseña las órdenes de ese almacén.
  - **Un sistema**: tus colonias en él y tus sistemas.
  - **Recursos**: Inventario y Logística de todo, y lo mismo de cada colonia. Comercio abre el de la primera colonia.
  - **Flotas**: cada flota lleva a su tarjeta.
  - **Diplomacia**: Alianza (`/diplomacy`, con las invitaciones) y Tratados (`/diplomacy/treaties`, con las propuestas).
  - Apagados: Investigación, Políticas (Dominio); Producción, Población, Construcciones (colonia); Producción
    (Recursos); Facción, Contactos, Mensajes (Diplomacia).
- **Recursos globales**: créditos reales; investigación, control político e influencia diplomática aún no existen y
  se ven apagados con "—" (sin los dos huecos vacíos de la maqueta).
- **Categorías**: todas las mercancías de cada tier, en el orden del catálogo, sumando los almacenes de las colonias
  (una luna comparte el de su planeta); las que no hay se ven tenues; la cuenta del botón es cuántas hay.
- **Jugador**: avatar = icono del perfil de la web; alianza por su nombre (las alianzas del juego no tienen TAG) o
  "Sin alianza"; los títulos aún no existen (no se pinta la lista); debajo, la partida y la fecha imperial.
- **Mis colonias**: tarjeta entera enlaza a la colonia; datos: planeta (tipo · tamaño), población, distritos en uso
  (con algún edificio, sin el orbital), poder político (`ControlRules.colonyPower`), energía (en rojo si falta),
  almacén, edificios y obras; marcas Capital, Luna, Bloqueada. Debajo, la clasificación (tabla común `.cw-tabla`,
  que sale de la `.dr-tabla` de la maqueta).
- **Dominio**: sectores en el orden en que llegó el jugador; "Domina tu dominio / X / Nadie"; poder político propio
  y total del sector; sistemas sin visión: "Sin visión: no se ven sus planetas" y sin control (como el mapa).
  Planetas a su tamaño (`--t` por el puesto de su tamaño en el catálogo; gaseosos y cinturones al máximo); los
  cinturones con el anillo de CSS. Los sistemas aún no enlazan a su sector (no hay página).
- `dominio-estrella.js`: el rombo se copia de la página (antes era una ruta fija `/images/...`, que fallaba bajo
  `/game`), la energía máxima llega en `data-energia-max` (la del catálogo) y el tipo en `data-estrella-nombre`.
  La clase espectral, la temperatura y el texto de cada tipo siguen fijos en el JS (adorno, no datos de juego).
- Páginas antiguas: el enlace "Imperio" pasa a "Mis colonias" (y se añade "Dominio") en `colony_fr.html`.
- **Mapa** (23-12-2026): dueños por clave: `tuyo` (quien mira), `j<id>` (otro jugador; tono `aliado` si comparte
  alianza con quien mira, si no `rival`) y el código de cada facción (`FAC01` imperio, `FAC02` legitimistas, `FAC03`
  constitucionalistas, `FAC04` autonomistas; una nueva, tono común `faccion`). Lo sabe todo el mundo: quién domina
  cada sector (un sector no jugador sin dueño es de su facción, y sus sistemas también), las estaciones ("Estación de
  <facción>") y la logística propia. Solo con visión: quién controla un sistema, sus colonias, sus combates
  ("Combate en curso", encuentros abiertos) y las flotas ajenas (o las que viajan desde o hacia un sistema que ves).
  Natal = el sistema de tu planeta natal. Logística = tus envíos sin pausar, por el camino más corto
  (`Routes.shortestPath`); los repetidos, una vez.
- **Panel del mapa** en el juego: la cifra "con visión" de tu dominio pasa a "flotas"; nota de qué se ve (o
  "Personal: ves todos los sistemas"); en un sistema con visión, sus **planetas** (del JSON de detalle, desplegables
  con rasgos, distritos con fuentes y lunas, como el mapa antiguo), sus **flotas** (aquí, hacia, llega de) y un botón
  "Ver <colonia>" por cada colonia tuya; los botones de la maqueta sin destino ("Ver sistema", "Enviar flota") se
  quitan. La leyenda sale de los tonos de los dueños que hay.
- **Sector inicial**: la elección va arriba del panel (lista de sectores iniciales: el nombre lleva el mapa al sector,
  "Empezar aquí" lo elige; los ocupados, "Ya lo ha elegido otro jugador"). Mensaje al elegir: "Tu dominio empieza
  aquí…" (antes "Tu imperio").
- Se pierde la cuenta de entradas nuevas del registro que el mapa antiguo enseñaba junto a su enlace (la barra nueva
  no lleva cuentas todavía).

### Resumen y ajustes (23-12-2026)

- **Resumen en el juego**, con datos reales: combates (encuentros abiertos: tus flotas, contra quién con sus naves,
  postura), asedios a tus colonias, flotas hostiles cuyo siguiente salto es un sistema con colonia tuya ("Ataque en
  camino": llegada, naves, tus defensas en servicio, qué puede declarar según la protección de la partida), tus
  asedios, nota de paz o de novato, y las órdenes logísticas (camino por sistemas, cupo por ciclo, cumplimiento del
  ciclo y motivo si fallan). **Huecos** (pieza común `.cw-pendiente`, en línea o `.bloque`, "Próximamente"):
  fuerza de cada bando, intención del atacante, saldo y operaciones de mercado, contratos entre jugadores y avisos
  por sector (decidido por el usuario: si un dato de la maqueta no existe, hueco en su sitio).
- **Centro más ancho**: `--centro-max` 1480 px (1720 px en `.ancho`); antes 1040/1380 dejaban mucho vacío.
- **Dominio**: la tarjeta de la estrella va **dentro del marco** de los sectores, separada por una línea vertical
  decorativa (fragmento `separador_v`, clase `.orn-sep-v`: la doble línea de `.orn-sep` de pie, **sin medallón**:
  el usuario lo quitó). La columna derecha (`.dr-lateral`, sticky) termina con el separador del set (`separador`,
  con el medallón). La tarjeta lleva el botón **"Gestionar el sistema →"** a la página del sistema
  (`data-enlace` y `data-enlace-texto` del nombre del sistema; en la maqueta sigue "Ver el sistema en su sector").
  En pantallas estrechas la columna derecha pasa debajo con un filete.
- **Página del sistema** (`system.html`, `DomainController` `GET /games/{id}/systems/{systemId}`,
  `SystemViewService` → `SystemView`, `js/sistema-vista.js`, `css/sistema.css` con las piezas de `sector.css`):
  migas Dominio › Sector › sistema; un marco con cabecera (natal, energía, control, tus colonias, acciones: mapa,
  flotas, logística), aviso de combate, diagrama con los planetas en orden y sus lunas, puntos de salto (enlazan a
  la página de cada vecino), flotas (tuyas siempre; ajenas con visión; paradas, que llegan o que salen) e
  instalaciones (base del sistema, defensas de las colonias); tras la línea vertical, la ficha del cuerpo elegido
  (rasgos, distritos por clase, yacimientos, lunas) con **"Gestionar la colonia →"** si es tuya o "Colonizar con una
  flota →" si está libre, y el separador al final. Planetas, distritos y yacimientos salen del detalle del mapa
  (`GalaxyViewService`, que decide la visión). Lo elegido queda en `#cuerpo-p<id>`; por defecto, tu colonia.
  En el nav marca Dominio. Es la base de la futura página del sector (que añadirá el selector y el balance).

### Páginas antiguas pasadas al marco nuevo (23-12-2026)

- Flotas, logística, diplomacia ("Tratados y alianzas"), registro y la página de una colonia ya no usan Bootstrap ni la
  cabecera antigua (`coHead`/`coFlash` borrados de `colony_fr.html`, que solo guarda el astillero): marco común, barra
  vertical, paneles `.orn-panel.cw-franja.seccion.dr-seccion` y tarjetas en franja con el color de su estado.
- **Piezas comunes nuevas** en `colonias-web.css`: formularios (`.cw-form`, `.cw-campo`, `.cw-control`), `.cw-explica`,
  `.cw-suave`, `.cw-aviso.aviso`/`.info`. Reutilizan las piezas `dr-*` de `dominio-resumen.css` (sección, cifras,
  estado, acciones, barra, datos, nota, vacío; nueva `.dr-accion.peligro`), que esas páginas enlazan.
- Texto: "imperios" → "dominios" en diplomacia (término Dominio).
- Arreglado al pasarlo: en flotas, el panel de la estación de mercado y el del asedio no salían nunca (`th:if` se
  evalúa antes que `th:with`).

### Siguiente: página del sector

`SectorVista.crear(datos, {...})` lee un objeto con la forma de `maqueta/sector-datos.js`: hacer un servicio que dé
ese JSON (o el HTML) con datos reales. Hay que mapear antes, contra la economía real: el **balance de producción y
demanda por día** de las colonias del sector (`ColonyEconomy`), las **necesidades por grupos** (básicas, confort,
lujo: `NeedTier`), flotas e instalaciones de cada sistema, lunas y yacimientos. Luego: enlace "Ver sector →" en
Dominio (`data-enlace` del nombre del sistema) y en el panel del mapa; después, planeta y resumen.

**Datos que la maqueta inventa y el juego aún no tiene**: títulos del jugador, TAG de alianza, recursos de
progreso (investigación, control político, influencia), avisos de sector, saldo del mercado.

## Pendiente

- [ ] Decidir qué efectos de `maqueta/efectos.html` van en los fondos de los sistemas (ahora no llevan ninguno).
- [ ] Eventos solares (cuando existan en el juego): usar los efectos de la muestra como señal visual. Ideas: llamarada
  = ondas de pulso rápidas e intensas; viento solar fuerte = viento estelar acelerado; tormenta = parpadeo; actividad
  alta = rayos más intensos.
- [x] **Página del planeta** (24-12-2026, hecha directamente en el juego, `colony.html`). Todo en **un solo marco** con los
  separadores del set entre secciones. Arriba, los recursos en una fila de grupos pequeños: **básicas** (los **créditos**, los
  primeros), **confort** y **lujo**, con la **producción** debajo; cada uno, solo su icono y `lo que hay / lo que cabe` (25-12-2026, pedido por
  el usuario; antes, consumo / balance), con un punto si tiene aviso. Los créditos no llevan capacidad y la energía enseña su reserva; el agua y los alimentos suman la suya.
  Los **avisos** (se agota, faltan ingredientes…) van en una línea bajo los recursos (`plAvisosRecursos`), no en la tarjeta. Al señalar un recurso sale su
  **tarjeta flotante**: producción, consumo y balance de la colonia por turno. Es la misma (`FlowCards`, `flotantes_fr.html`,
  `css/flotantes.css`, `colonia-flotantes.js`) en lo que produce y consume cada edificio y en el almacén. Debajo, de
  izquierda a derecha: el planeta en 3D girando sin interacción (`planeta-vivo.js`), sus datos y los edificios con su icono y su nivel
  (llevan a su distrito; al señalarlos, tarjeta con nivel, distrito, producción y consumo), con las obras y el almacén. Después, los distritos, en vertical y con una barra cada uno: al pulsar uno se abren sus edificios y espacios libres
  (`<details>`; `colonia-distritos.js` recuerda los abiertos). Cada edificio tiene su tarjeta;
  `colonia-trabajadores.js` cambia solo los trozos `data-pieza` sin recargar. Las cifras salen de `ColonyFlows`, con la misma cuenta
  (`ColonyOutput`) que la etapa de producción.
- [x] **Tarjeta de un edificio** (24-12-2026, orden dictado por el usuario; `planeta_fr :: plTarjeta`): icono, nombre, nivel y, a la
  derecha, la especialidad (desde el nivel 3 se abre debajo para elegirla); trabajadores y el interruptor **Automáticos**
  (apagarlo fija los grupos que hay); **Produce** y **Consume** con iconos y cantidades por turno, de ese edificio
  (`ColonyFlows.report`, `BuildingCards`; en rojo lo que falta; el consumo incluye energía y mantenimiento en créditos); una
  fila por producción con sus grupos y + / −; y al pie, lo que cuesta subirlo (en rojo lo que no se puede pagar) con el
  botón "Subir a nivel N". Iconos en `images/icons/edificios.svg`, uno propio por edificio (los
  almacenes, según lo que guardan); cuál lleva cada uno, en `BuildingIcons`, y `BuildingIconsTest` avisa si falta alguno.
- [x] **Espacio libre y menú de construir** (25-12-2026, pedido por el usuario). Un espacio sin edificio es una parcela
  dibujada (`images/districts/parcela.svg`, en `currentColor`: toma el color del terreno; ámbar si hay una obra) con el
  alto de los edificios de su fila (`planeta_fr :: plRanura`, `plLibre`). Al pulsarla se abre dentro la tarjeta de
  **categorías** (`ConstructionCategory`), y al elegir una, sus edificios con coste, duración y efectos del distrito. La
  tarjeta no crece: la lista se desplaza dentro. El menú viene una vez por distrito en un `<template>` (`plMenu`,
  `BuildMenu`) y `colonia-construir.js` lo copia en la parcela; Escape vuelve y luego cierra. Necesita JavaScript.
- [x] **Almacenes** (25-12-2026, `storage.html`, `almacenes.css`; reglas en [almacenes.md](almacenes.md)). Arriba, el espacio general; el paso de los botones (10, 100, 1000) queda a la vista
  al bajar; una tabla con las reservas de infraestructura y cada tipo de almacén, con «Repartir lo libre» en cada uno, y, al final, "Añadir recurso" con los que no se enseñan.
  `colonia-trabajadores.js` envía también estos formularios (`data-por-detras`).
- [x] **Comercio** (25-12-2026, `trade.html`, `comercio.css`, `comercio.js`): las rutas del jugador (ocupadas y libres) y los
  formularios de comprar y vender al Imperio Caído. No está en la barra de arriba: se llega por la lateral.
- [ ] Sector: páginas de los demás sectores (en la maqueta solo el 4) y enlace "Ver sector" desde el panel del mapa.
- [ ] **Centro de la página de colonias**: rehacer la información de cada colonia (siguiente paso del diseño). El
  planeta en la tarjeta se ve pequeño: ajustarlo ahí.
- [ ] Planetas: cinturón de asteroides (no es esfera), lunas en órbita, aspecto según los rasgos del catálogo
  (contaminación, radiación…), luces de ciudades según la población real de la colonia, ciudades de día algo más
  marcadas si hace falta.
- [x] Reorganizar los menús de arriba (25-12-2026).
- [x] Barra lateral según el lugar que se ve (25-12-2026).
- [ ] Diplomacia: páginas de Facción, Contactos (amigos) y Mensajes. Logística: ampliarla (lo dirá el usuario).
- [x] **Yacimientos por espacio y demoler** (25-12-2026). Cada espacio con yacimiento lo enseña debajo (tachado si otro
  edificio lo tapa) y su menú de construir incluye el extractor; hay un menú por yacimiento distinto y otro para los demás
  espacios (`data-menu`). "Demoler" va al pie de la tarjeta. Paisajes TER08–TER14 y colores de ZON15–ZON17.
- [ ] Barra de enlaces en móvil: menú plegable (ahora pasa a varias filas).
- [ ] Decidir si `maqueta/` se guarda en git o va a `.gitignore`.
- [ ] Pasar la maqueta a Thymeleaf: hechos el marco, Mis colonias, Dominio y el mapa; faltan Sector, planeta y
  Resumen (ver "Paso al juego").
- [ ] Cuenta de entradas nuevas del registro en la barra de arriba (en la lateral del Resumen ya sale).
