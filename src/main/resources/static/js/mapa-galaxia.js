// Mapa de la galaxia de la web de colonias. Un lienzo (canvas) dibuja por capas, de atrás adelante:
//   espacio (estrellas de fondo en 3 capas con paralaje) → disco de la galaxia (brazos y núcleo) → nebulosas de cada
//   sector (js/sector-imagen.js) → retícula según el set de adornos → territorio (quién controla cada sistema) →
//   rutas (más marcadas entre sectores) → flujos logísticos animados y estados de ruta → estrellas (imágenes del motor
//   3D, js/planeta-3d.js) con destellos y marcas (colonias, estaciones, combates) → flotas.
// Encima, una capa HTML con lo que se pulsa y se lee: nombres de sectores y de estrellas (botones accesibles), ficha
// al pasar o elegir una estrella, barra (zoom y capas), rosa de los vientos y minimapa.
// Las capas fijas se guardan en una caché que solo se rehace al mover la vista, cambiar el tema o una capa; cada
// cuadro dibuja la caché y lo animado encima.
//
// Uso: const mapa = MapaGalaxia.crear(elemento, datos, { alElegir, ornamentos }) con datos = { radio, sectores,
// sistemas, rutas, duenos, flujos, flotas } (forma en maqueta/mapa-datos.js; en el juego, colony/view/GalaxyMap).
// alElegir(seleccion) avisa de lo elegido: { tipo: sistema | sector, id } o null (nada; p. ej. para que el panel de
// información, js/mapa-galaxia-panel.js, muestre el estado de la galaxia). ornamentos: dirección de la carpeta de los
// adornos (en el juego lleva delante la del contexto). Devuelve elegir(id), elegirSector(id), soltar(), verGalaxia().
// Colores: variables CSS del elemento (css/mapa-galaxia.css), así siguen al tema; cada dueño se pinta con la de su
// tono (duenos[clave].tono; sin tono, la de su clave): --mp-tuyo, --mp-rival…
const MapaGalaxia = (() => {
    'use strict';

    // ---------- Constantes ----------
    const ZOOM_MIN = 0.32;
    const ZOOM_MAX = 4.5;
    const ZOOM_NOMBRES = 1.05;      // desde aquí se ven los nombres de todas las estrellas
    const ZOOM_CERCA = 1.9;         // desde aquí los nombres de los sectores se atenúan
    const ZOOM_AL_ELEGIR = 2.2;     // acercamiento mínimo al elegir una estrella
    const PASO_RETICULA = 100;      // unidades del mapa entre líneas de la retícula
    const RADIO_TERRITORIO = 70;    // alcance del territorio alrededor de cada sistema controlado
    const LADOS_TERRITORIO = 28;    // lados del polígono que aproxima ese círculo
    const BORDE_TERRITORIO = 2;     // px
    const RELLENO_TERRITORIO = 0.13;
    const SPRITE_PX = 160;          // resolución de las imágenes de estrella
    const VARIANTES = 3;            // imágenes distintas por tipo de estrella (se reparten por semilla)
    const ANIMACION_MS = 450;
    const PARALAJE = [0.03, 0.08, 0.16];   // cuánto se mueve cada capa de estrellas de fondo respecto a la vista
    const TESELA = 512;             // px de cada tesela de estrellas de fondo
    // radio del disco de cada tipo de estrella, en unidades del mapa, y cuáles llevan destello en cruz
    const RADIO_ESTRELLA = {
        'enana-roja': 4.6, naranja: 5.4, amarilla: 6, blanca: 6.2,
        'gigante-azul': 8.6, 'gigante-roja': 9.2, 'enana-blanca': 3.8, pulsar: 3.4,
    };
    const CON_DESTELLO = new Set(['amarilla', 'blanca', 'gigante-azul', 'enana-blanca', 'pulsar']);
    const RADIO_PANTALLA = [1.8, 24];      // px mínimo y máximo del disco de una estrella en pantalla
    const NOMBRE_ESTRELLA = {
        'enana-roja': 'Enana roja', naranja: 'Naranja', amarilla: 'Amarilla', blanca: 'Blanca',
        'gigante-azul': 'Gigante azul', 'gigante-roja': 'Gigante roja', 'enana-blanca': 'Enana blanca', pulsar: 'Púlsar',
    };
    // estilo de retícula de cada set de adornos
    const RETICULAS = { imperial: 'carta', industrial: 'taller', cientifico: 'polar', militar: 'tactica' };
    const CAPAS_INICIALES = {
        reticula: true, territorio: true, nebulosas: true, rutas: true, logistica: true, flotas: true, nombres: true,
    };
    const MS_POR_CUADRO = 1000 / 30;
    const BRILLO_RUTA = [200, 215, 255];   // resplandor de las rutas entre sectores
    const FLOTA_PX = [4, 8];        // px mínimo y máximo de la punta al centro del triángulo de una flota

    const quieto = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    // ---------- Utilidades ----------
    function azarCon(semilla) {
        let a = semilla >>> 0;
        return () => {
            a = (a + 0x6D2B79F5) >>> 0;
            let t = a;
            t = Math.imul(t ^ (t >>> 15), t | 1);
            t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
            return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
        };
    }

    const lienzo = (w, h) => Object.assign(document.createElement('canvas'), { width: w, height: h });

    // un color CSS cualquiera (también oklch, color-mix…) a [r, g, b], pintándolo en un píxel
    const pixel = lienzo(1, 1).getContext('2d', { willReadFrequently: true });
    function rgbDe(css) {
        pixel.clearRect(0, 0, 1, 1);
        pixel.fillStyle = '#000';
        pixel.fillStyle = css;
        pixel.fillRect(0, 0, 1, 1);
        const d = pixel.getImageData(0, 0, 1, 1).data;
        return [d[0], d[1], d[2]];
    }
    const rgba = (c, a) => `rgba(${c[0]},${c[1]},${c[2]},${a})`;

    function el(tag, clase, texto) {
        const e = document.createElement(tag);
        if (clase) e.className = clase;
        if (texto != null) e.textContent = texto;
        return e;
    }

    // ---------- Imágenes que se generan una vez ----------

    // estrellas de fondo: una tesela por capa, cada una con más brillo y menos estrellas
    function teselaEstrellas(capa) {
        const c = lienzo(TESELA, TESELA), g = c.getContext('2d');
        const r = azarCon(9001 + capa * 77);
        const cuantas = [420, 160, 46][capa];
        for (let i = 0; i < cuantas; i++) {
            const x = r() * TESELA, y = r() * TESELA;
            const tam = [0.45, 0.8, 1.3][capa] * (0.6 + r() * 0.8);
            const a = [0.35, 0.55, 0.8][capa] * (0.5 + r() * 0.5);
            const tinte = r();
            const col = tinte < 0.15 ? [255, 210, 170] : tinte < 0.3 ? [170, 200, 255] : [255, 255, 255];
            if (capa === 2) {
                const h = g.createRadialGradient(x, y, 0, x, y, tam * 3.5);
                h.addColorStop(0, rgba(col, a * 0.5));
                h.addColorStop(1, rgba(col, 0));
                g.fillStyle = h;
                g.fillRect(x - tam * 4, y - tam * 4, tam * 8, tam * 8);
            }
            g.fillStyle = rgba(col, a);
            g.beginPath();
            g.arc(x, y, tam, 0, Math.PI * 2);
            g.fill();
        }
        return c;
    }

    // disco de la galaxia: núcleo cálido, dos brazos espirales y polvo; en unidades del mapa, de -radio a +radio
    function discoGalaxia(radio) {
        const px = 1024, c = lienzo(px, px), g = c.getContext('2d');
        const esc = px / (radio * 2), cx = px / 2;
        const r = azarCon(4242);
        g.globalCompositeOperation = 'lighter';
        const halo = g.createRadialGradient(cx, cx, 0, cx, cx, radio * esc);
        halo.addColorStop(0, 'rgba(120,130,200,0.10)');
        halo.addColorStop(1, 'rgba(120,130,200,0)');
        g.fillStyle = halo;
        g.fillRect(0, 0, px, px);
        // brazos: espirales logarítmicas r = a·e^(bθ) hechas de manchas suaves
        const a = 55, b = Math.log((radio * 0.95) / a) / (Math.PI * 3);
        for (let brazo = 0; brazo < 2; brazo++) {
            for (let t = 0; t < Math.PI * 3; t += 0.035) {
                const rr = a * Math.exp(b * t);
                const ang = t + brazo * Math.PI + (r() - 0.5) * 0.25;
                const x = cx + Math.cos(ang) * rr * esc, y = cx + Math.sin(ang) * rr * esc;
                const tam = (22 + rr * 0.16) * esc * (0.7 + r() * 0.6);
                const m = g.createRadialGradient(x, y, 0, x, y, tam);
                const lejos = rr / radio;
                m.addColorStop(0, `rgba(${150 + lejos * 40},${165 + lejos * 20},255,${0.05 * (1 - lejos * 0.6)})`);
                m.addColorStop(1, 'rgba(150,165,255,0)');
                g.fillStyle = m;
                g.fillRect(x - tam, y - tam, tam * 2, tam * 2);
                // polvo de estrellas a lo largo del brazo
                for (let k = 0; k < 3; k++) {
                    g.fillStyle = `rgba(255,255,255,${0.15 + r() * 0.35})`;
                    g.fillRect(x + (r() - 0.5) * tam * 1.6, y + (r() - 0.5) * tam * 1.6, 1, 1);
                }
            }
        }
        // núcleo (el del Imperio Caído): dorado
        const nucleo = g.createRadialGradient(cx, cx, 0, cx, cx, 230 * esc);
        nucleo.addColorStop(0, 'rgba(255,228,170,0.42)');
        nucleo.addColorStop(0.25, 'rgba(255,200,130,0.16)');
        nucleo.addColorStop(1, 'rgba(255,190,120,0)');
        g.fillStyle = nucleo;
        g.fillRect(0, 0, px, px);
        return c;
    }

    // nebulosa de un sector: la imagen del sector (js/sector-imagen.js) con los bordes desvanecidos en círculo
    function nebulosaSector(sector, semilla) {
        if (typeof SectorImagen === 'undefined') return null;
        const px = 384, c = lienzo(px, px), g = c.getContext('2d');
        const img = new Image();
        const lista = new Promise(ok => { img.onload = ok; img.onerror = ok; });
        SectorImagen.imagen(sector.tipo, semilla, px, px).then(url => { img.src = url; });
        return lista.then(() => {
            g.drawImage(img, 0, 0);
            g.globalCompositeOperation = 'destination-in';
            const m = g.createRadialGradient(px / 2, px / 2, 0, px / 2, px / 2, px / 2);
            m.addColorStop(0, 'rgba(0,0,0,1)');
            m.addColorStop(0.55, 'rgba(0,0,0,0.6)');
            m.addColorStop(1, 'rgba(0,0,0,0)');
            g.fillStyle = m;
            g.fillRect(0, 0, px, px);
            return c;
        });
    }

    // la imagen de una estrella sin explorar: apagada una vez aquí (un filtro en cada cuadro es muy lento en Firefox)
    function apagar(img) {
        const c = lienzo(SPRITE_PX, SPRITE_PX), g = c.getContext('2d');
        g.filter = 'saturate(0.35)';
        g.drawImage(img, 0, 0, SPRITE_PX, SPRITE_PX);
        return c;
    }

    async function imagenEstrella(tipo, v) {
        const p = PlanetaMotor.parametrosEstrella(tipo, 100 + v * 37);
        const url = await Astros.imagen(p, SPRITE_PX, v * 5);
        const img = new Image();
        img.src = url;
        await img.decode();
        return { img, apagada: apagar(img), url, tamano: p.tamano };
    }

    // imágenes de estrella con el motor 3D: VARIANTES por tipo (sin WebGL, ninguna y se dibuja un círculo)
    async function imagenesEstrellas() {
        if (typeof PlanetaMotor === 'undefined') return {};
        try {
            const tipos = await Promise.all(Object.keys(RADIO_ESTRELLA).map(async tipo =>
                [tipo, await Promise.all(Array.from({ length: VARIANTES }, (_, v) => imagenEstrella(tipo, v)))]));
            return Object.fromEntries(tipos);
        } catch (e) {
            console.warn('Mapa sin estrellas en 3D:', e.message);
            return {};
        }
    }

    // traza el camino actual con un resplandor alrededor: dos trazos anchos y tenues debajo del suyo. Sustituye a
    // shadowBlur, que es lento (sobre todo en Firefox). alfa = opacidad del trazo
    function trazarConBrillo(g, color, alfa, ancho, brillo) {
        [[brillo * 1.5, 0.13], [brillo * 0.7, 0.2]].forEach(([mas, a]) => {
            g.strokeStyle = rgba(color, a * alfa);
            g.lineWidth = ancho + mas;
            g.stroke();
        });
        g.strokeStyle = rgba(color, alfa);
        g.lineWidth = ancho;
        g.stroke();
    }

    // ---------- Territorio: celdas de Voronoi recortadas a un círculo ----------
    // Cada sistema se queda con la parte de su círculo más cercana a él que a ningún otro sistema; el territorio de
    // un dueño es la unión de las celdas de sus sistemas. Cada lado de la celda guarda con qué sistema linda (null =
    // borde exterior), para dibujar solo la frontera con otros dueños o con el vacío.
    function recortar(poligono, nx, ny, c, etiqueta) {
        const sal = [];
        for (let i = 0; i < poligono.length; i++) {
            const p = poligono[i], q = poligono[(i + 1) % poligono.length];
            const dp = nx * p.x + ny * p.y - c, dq = nx * q.x + ny * q.y - c;
            const corte = () => {
                const t = dp / (dp - dq);
                return { x: p.x + (q.x - p.x) * t, y: p.y + (q.y - p.y) * t };
            };
            if (dp <= 0) {
                sal.push(p);
                if (dq > 0) sal.push({ ...corte(), lado: etiqueta });
            } else if (dq <= 0) {
                sal.push({ ...corte(), lado: p.lado });
            }
        }
        return sal;
    }

    function celdas(sistemas) {
        return new Map(sistemas.map(s => {
            let pol = [];
            for (let i = 0; i < LADOS_TERRITORIO; i++) {
                const a = (i / LADOS_TERRITORIO) * Math.PI * 2;
                pol.push({ x: s.x + Math.cos(a) * RADIO_TERRITORIO, y: s.y + Math.sin(a) * RADIO_TERRITORIO, lado: null });
            }
            sistemas.forEach(o => {
                if (o === s) return;
                const dx = o.x - s.x, dy = o.y - s.y, d = Math.hypot(dx, dy);
                if (d > RADIO_TERRITORIO * 2) return;
                const nx = dx / d, ny = dy / d;
                pol = recortar(pol, nx, ny, nx * (s.x + dx / 2) + ny * (s.y + dy / 2), o.id);
            });
            return [s.id, pol];
        }));
    }

    // ---------- El mapa ----------
    function crear(raiz, datos, opciones = {}) {
        raiz.classList.add('mp-mapa');
        raiz.setAttribute('role', 'region');
        if (!raiz.hasAttribute('aria-label')) raiz.setAttribute('aria-label', 'Mapa de la galaxia');

        const sistemas = datos.sistemas;
        const porId = new Map(sistemas.map(s => [s.id, s]));
        const sectores = new Map(datos.sectores.map(s => [s.id, s]));
        const rutas = datos.rutas.map(r => ({ ...r, sa: porId.get(r.a), sb: porId.get(r.b) }));
        const territorio = celdas(sistemas);
        const capas = { ...CAPAS_INICIALES };
        const flotas = datos.flotas || [];
        const ornamentos = opciones.ornamentos || '/images/ornaments/';
        // tono de un dueño: la variable CSS y la clase (ctl-, col-) con que se pinta
        const tono = clave => (datos.duenos[clave] && datos.duenos[clave].tono) || clave;

        // --- elementos ---
        const canvas = el('canvas', 'mp-lienzo');
        canvas.setAttribute('aria-hidden', 'true');
        const ctx = canvas.getContext('2d');
        const cache = lienzo(1, 1), cc = cache.getContext('2d');
        const capaHtml = el('div', 'mp-capa');
        const ficha = el('div', 'mp-ficha');
        ficha.hidden = true;
        ficha.setAttribute('role', 'status');
        const muestra = el('span', 'mp-muestra');   // para leer colores y la letra de la página
        muestra.hidden = true;
        raiz.append(canvas, capaHtml, ficha, muestra);

        // --- cámara: centro en unidades del mapa y zoom en px por unidad ---
        let W = 1, H = 1, dpr = 1;
        const cam = { x: 0, y: 0, z: 1 };
        let animacion = null;
        let sucio = true;
        let hover = null, elegido = null, sectorElegido = null;
        let colores = null, fuente = 'serif', set = 'imperial';
        let estrellasImg = {}, nebulosas = new Map(), galaxia = null;
        const teselas = [0, 1, 2].map(teselaEstrellas);

        const aPantalla = (x, y) => [(x - cam.x) * cam.z + W / 2, (y - cam.y) * cam.z + H / 2];
        const aMundo = (px, py) => [(px - W / 2) / cam.z + cam.x, (py - H / 2) / cam.z + cam.y];

        function encajar() {
            return Math.min(W, H) / (datos.radio * 2 * 0.92);
        }

        function leerTema() {
            const col = n => { muestra.style.color = `var(${n})`; return rgbDe(getComputedStyle(muestra).color); };
            colores = {
                fondo: col('--mp-fondo'), acento: col('--orn'), texto: col('--orn-texto'),
                duenos: Object.fromEntries(Object.keys(datos.duenos).map(d => [d, col('--mp-' + tono(d))])),
                peligro: col('--orn-peligro'), estacion: col('--mp-estacion'),
            };
            fuente = getComputedStyle(raiz).fontFamily || 'serif';
            set = Object.keys(RETICULAS).find(s => document.body.classList.contains('orn-' + s)) || 'imperial';
            sucio = true;
        }

        function medir() {
            dpr = Math.min(window.devicePixelRatio || 1, 2);
            W = raiz.clientWidth;
            H = raiz.clientHeight;
            for (const c of [canvas, cache]) {
                c.width = Math.round(W * dpr);
                c.height = Math.round(H * dpr);
            }
            canvas.style.width = W + 'px';
            canvas.style.height = H + 'px';
            sucio = true;
        }

        // ---------- Capas fijas (caché) ----------
        function dibujarEspacio(g) {
            g.fillStyle = rgba(colores.fondo, 1);
            g.fillRect(0, 0, W, H);
            teselas.forEach((t, i) => {
                const f = PARALAJE[i];
                const ox = (((-cam.x * cam.z * f) % TESELA) + TESELA) % TESELA;
                const oy = (((-cam.y * cam.z * f) % TESELA) + TESELA) % TESELA;
                for (let x = ox - TESELA; x < W; x += TESELA) {
                    for (let y = oy - TESELA; y < H; y += TESELA) g.drawImage(t, x, y);
                }
            });
        }

        function dibujarGalaxia(g) {
            if (!galaxia) return;
            const [x, y] = aPantalla(-datos.radio, -datos.radio);
            g.globalCompositeOperation = 'lighter';
            g.drawImage(galaxia, x, y, datos.radio * 2 * cam.z, datos.radio * 2 * cam.z);
            if (capas.nebulosas) {
                datos.sectores.forEach(s => {
                    const neb = nebulosas.get(s.id);
                    if (!neb) return;
                    const tam = s.r * 2.9 * cam.z;
                    const [sx, sy] = aPantalla(s.x, s.y);
                    g.globalAlpha = s.tipo === 'nebulosa' ? 0.85 : 0.45;
                    g.drawImage(neb, sx - tam / 2, sy - tam / 2, tam, tam);
                });
                g.globalAlpha = 1;
            }
            g.globalCompositeOperation = 'source-over';
        }

        // retícula: carta (imperial), taller (industrial), polar (científico) o táctica (militar)
        function dibujarReticula(g) {
            const estilo = RETICULAS[set];
            const c = colores.acento;
            const [x0, y0] = aMundo(0, 0), [x1, y1] = aMundo(W, H);
            const ini = v => Math.floor(v / PASO_RETICULA) * PASO_RETICULA;
            g.save();
            g.lineWidth = 1;
            const tamLetra = 10;
            g.font = `${tamLetra}px ${fuente}`;
            if (estilo === 'polar') {
                const [cx, cy] = aPantalla(0, 0);
                g.strokeStyle = rgba(c, 0.09);
                for (let r = PASO_RETICULA; r <= datos.radio; r += PASO_RETICULA) {
                    g.beginPath();
                    g.arc(cx, cy, r * cam.z, 0, Math.PI * 2);
                    g.stroke();
                }
                g.strokeStyle = rgba(c, 0.07);
                g.fillStyle = rgba(c, 0.5);
                g.textAlign = 'center';
                g.textBaseline = 'middle';
                for (let a = 0; a < 360; a += 30) {
                    const rad = (a - 90) * Math.PI / 180;
                    const [ex, ey] = aPantalla(Math.cos(rad) * datos.radio, Math.sin(rad) * datos.radio);
                    g.beginPath();
                    g.moveTo(cx, cy);
                    g.lineTo(ex, ey);
                    g.stroke();
                    const [tx, ty] = aPantalla(Math.cos(rad) * (datos.radio + 22), Math.sin(rad) * (datos.radio + 22));
                    g.fillText(`${a}°`, tx, ty);
                }
                g.restore();
                return;
            }
            // retícula cuadrada: líneas (carta, taller) o solo marcas en los cruces (táctica)
            for (let x = ini(x0); x <= x1; x += PASO_RETICULA) {
                const [sx] = aPantalla(x, 0);
                if (estilo !== 'tactica') {
                    const mayor = estilo === 'taller' && x % (PASO_RETICULA * 5) === 0;
                    g.strokeStyle = rgba(c, mayor ? 0.16 : 0.07);
                    g.setLineDash(estilo === 'taller' && !mayor ? [2, 5] : []);
                    g.beginPath();
                    g.moveTo(sx + 0.5, 0);
                    g.lineTo(sx + 0.5, H);
                    g.stroke();
                }
            }
            for (let y = ini(y0); y <= y1; y += PASO_RETICULA) {
                const [, sy] = aPantalla(0, y);
                if (estilo !== 'tactica') {
                    const mayor = estilo === 'taller' && y % (PASO_RETICULA * 5) === 0;
                    g.strokeStyle = rgba(c, mayor ? 0.16 : 0.07);
                    g.setLineDash(estilo === 'taller' && !mayor ? [2, 5] : []);
                    g.beginPath();
                    g.moveTo(0, sy + 0.5);
                    g.lineTo(W, sy + 0.5);
                    g.stroke();
                }
            }
            g.setLineDash([]);
            // marcas en los cruces: rombo (carta), cruz (taller), retícula de tiro (táctica)
            g.strokeStyle = rgba(c, estilo === 'tactica' ? 0.38 : 0.28);
            g.fillStyle = rgba(c, 0.28);
            for (let x = ini(x0); x <= x1; x += PASO_RETICULA) {
                for (let y = ini(y0); y <= y1; y += PASO_RETICULA) {
                    const [sx, sy] = aPantalla(x, y);
                    g.beginPath();
                    if (estilo === 'carta') {
                        g.moveTo(sx, sy - 2.5); g.lineTo(sx + 2.5, sy); g.lineTo(sx, sy + 2.5); g.lineTo(sx - 2.5, sy);
                        g.fill();
                    } else {
                        const k = estilo === 'tactica' ? 5 : 3.5;
                        g.moveTo(sx - k, sy); g.lineTo(sx + k, sy); g.moveTo(sx, sy - k); g.lineTo(sx, sy + k);
                        g.stroke();
                    }
                }
            }
            // coordenadas en los bordes: letras arriba y números a la izquierda
            g.fillStyle = rgba(c, 0.6);
            g.textBaseline = 'top';
            g.textAlign = 'center';
            // solo dentro de la galaxia: columnas A, B, C… y filas 1, 2, 3… desde su esquina
            const dentro = v => v >= -datos.radio && v < datos.radio;
            const letra = n => String.fromCharCode(65 + n);
            for (let x = ini(x0); x <= x1; x += PASO_RETICULA) {
                if (!dentro(x)) continue;
                const [sx] = aPantalla(x + PASO_RETICULA / 2, 0);
                const col = Math.round((x + datos.radio) / PASO_RETICULA);
                g.fillText(estilo === 'taller' ? `X${x}` : letra(col), sx, 6);
            }
            g.textAlign = 'left';
            g.textBaseline = 'middle';
            for (let y = ini(y0); y <= y1; y += PASO_RETICULA) {
                if (!dentro(y)) continue;
                const [, sy] = aPantalla(0, y + PASO_RETICULA / 2);
                const fila = Math.round((y + datos.radio) / PASO_RETICULA) + 1;
                g.fillText(estilo === 'taller' ? `Y${y}` : String(fila), 6, sy);
            }
            g.restore();
        }

        function trazarCelda(g, pol) {
            g.beginPath();
            pol.forEach((p, i) => {
                const [x, y] = aPantalla(p.x, p.y);
                if (i) g.lineTo(x, y); else g.moveTo(x, y);
            });
            g.closePath();
        }

        function dibujarTerritorio(g) {
            // relleno: todas las celdas opacas en una capa aparte y luego, de una vez, con transparencia (sin costuras)
            const capaT = dibujarTerritorio.capa || (dibujarTerritorio.capa = lienzo(1, 1));
            const t = capaT.getContext('2d');
            if (capaT.width !== cache.width || capaT.height !== cache.height) {
                capaT.width = cache.width;
                capaT.height = cache.height;
            } else {
                t.setTransform(1, 0, 0, 1, 0, 0);
                t.clearRect(0, 0, capaT.width, capaT.height);
            }
            t.setTransform(dpr, 0, 0, dpr, 0, 0);
            sistemas.forEach(s => {
                if (!s.control) return;
                t.fillStyle = rgba(colores.duenos[s.control], 1);
                trazarCelda(t, territorio.get(s.id));
                t.fill();
                t.strokeStyle = t.fillStyle;
                t.lineWidth = 1;
                t.stroke();
            });
            g.save();
            g.setTransform(1, 0, 0, 1, 0, 0);
            g.globalAlpha = RELLENO_TERRITORIO;
            g.drawImage(capaT, 0, 0);
            g.restore();
            // frontera: los lados que no lindan con un sistema del mismo dueño, solo por dentro de la celda
            sistemas.forEach(s => {
                if (!s.control) return;
                const pol = territorio.get(s.id);
                const col = colores.duenos[s.control];
                g.save();
                trazarCelda(g, pol);
                g.clip();
                g.beginPath();
                pol.forEach((p, i) => {
                    const q = pol[(i + 1) % pol.length];
                    const vecino = p.lado && porId.get(p.lado);
                    if (vecino && vecino.control === s.control) return;
                    const [x1, y1] = aPantalla(p.x, p.y), [x2, y2] = aPantalla(q.x, q.y);
                    g.moveTo(x1, y1);
                    g.lineTo(x2, y2);
                });
                trazarConBrillo(g, col, 0.85, BORDE_TERRITORIO * 2, 6);
                g.restore();
            });
        }

        // curva suave de una ruta (algo arqueada, siempre hacia el mismo lado según sus extremos)
        function curva(a, b) {
            const [x1, y1] = aPantalla(a.x, a.y), [x2, y2] = aPantalla(b.x, b.y);
            const dx = x2 - x1, dy = y2 - y1;
            const lado = (a.id < b.id ? 1 : -1) * 0.1;
            return [x1, y1, (x1 + x2) / 2 - dy * lado, (y1 + y2) / 2 + dx * lado, x2, y2];
        }

        // color de cada tipo de estrella, leído una vez (leer un píxel en cada cuadro sería lento)
        const coloresEstrella = new Map();
        function colorEstrella(s) {
            if (!coloresEstrella.has(s.estrella)) {
                const e = typeof PlanetaMotor !== 'undefined' && PlanetaMotor.ESTRELLAS[s.estrella];
                coloresEstrella.set(s.estrella, rgbDe(e ? e.color : '#fff'));
            }
            return coloresEstrella.get(s.estrella);
        }

        function trazarRuta(g, r, inversa) {
            const [x1, y1, cx, cy, x2, y2] = inversa ? curva(r.sb, r.sa) : curva(r.sa, r.sb);
            g.beginPath();
            g.moveTo(x1, y1);
            g.quadraticCurveTo(cx, cy, x2, y2);
        }

        function dibujarRutas(g) {
            const ancho = Math.max(0.7, Math.min(1.6, cam.z * 1.1));
            rutas.forEach(r => {
                const [x1, y1, , , x2, y2] = curva(r.sa, r.sb);
                const grad = g.createLinearGradient(x1, y1, x2, y2);
                const a = r.entreSectores ? 0.75 : 0.38;
                grad.addColorStop(0, rgba(colorEstrella(r.sa), a));
                grad.addColorStop(1, rgba(colorEstrella(r.sb), a));
                trazarRuta(g, r);
                if (r.entreSectores) trazarConBrillo(g, BRILLO_RUTA, 0.4, ancho * 2.1, 6);
                g.strokeStyle = grad;
                g.lineWidth = r.entreSectores ? ancho * 2.1 : ancho;
                g.stroke();
            });
        }

        function rehacerCache() {
            cc.setTransform(dpr, 0, 0, dpr, 0, 0);
            dibujarEspacio(cc);
            dibujarGalaxia(cc);
            if (capas.reticula) dibujarReticula(cc);
            if (capas.territorio) dibujarTerritorio(cc);
            if (capas.rutas) dibujarRutas(cc);
            colocarEtiquetas();
            dibujarMinimapa();
            sucio = false;
        }

        // ---------- Capas animadas (cada cuadro) ----------
        function rutasDe(id) {
            return rutas.filter(r => r.a === id || r.b === id);
        }

        function dibujarResaltes(g, t) {
            // sector elegido: aro discontinuo que gira despacio
            if (sectorElegido) {
                const s = sectores.get(sectorElegido);
                const [x, y] = aPantalla(s.x, s.y);
                g.save();
                g.setLineDash([10, 8]);
                g.lineDashOffset = quieto ? 0 : -t * 10;
                g.beginPath();
                g.arc(x, y, s.r * 1.05 * cam.z, 0, Math.PI * 2);
                trazarConBrillo(g, colores.acento, 0.8, 1.5, 8);
                g.restore();
            }
            // rutas de la estrella señalada o elegida
            [hover, elegido].filter(Boolean).forEach(id => {
                g.save();
                rutasDe(id).forEach(r => { trazarRuta(g, r); trazarConBrillo(g, colores.acento, 0.9, 2, 8); });
                g.restore();
            });
            // rutas con piratas: pulso rojo
            rutas.filter(r => r.estado === 'piratas').forEach(r => {
                g.save();
                const pulso = quieto ? 0.7 : 0.45 + 0.4 * Math.sin(t * 3);
                g.setLineDash([4, 5]);
                trazarRuta(g, r);
                trazarConBrillo(g, colores.peligro, pulso, 3, 10);
                g.restore();
            });
        }

        // flujos logísticos: trazos que avanzan en el sentido de la carga
        function dibujarFlujos(g, t) {
            (datos.flujos || []).forEach((f, n) => {
                for (let i = 0; i < f.camino.length - 1; i++) {
                    const a = f.camino[i], b = f.camino[i + 1];
                    const r = rutas.find(x => (x.a === a && x.b === b) || (x.a === b && x.b === a));
                    if (!r) continue;
                    g.save();
                    g.lineCap = 'round';
                    g.setLineDash([2, 9]);
                    g.lineDashOffset = quieto ? 0 : -(t * 22 + n * 4);
                    trazarRuta(g, r, r.a !== a);
                    trazarConBrillo(g, colores.acento, 0.95, 2, 2.5);
                    g.restore();
                }
            });
        }

        function destello(g, x, y, largo, col, a) {
            g.save();
            g.globalCompositeOperation = 'lighter';
            [[1, 0], [0, 1]].forEach(([dx, dy]) => {
                const grad = g.createLinearGradient(x - dx * largo, y - dy * largo, x + dx * largo, y + dy * largo);
                grad.addColorStop(0, rgba(col, 0));
                grad.addColorStop(0.5, rgba(col, a));
                grad.addColorStop(1, rgba(col, 0));
                g.strokeStyle = grad;
                g.lineWidth = 1;
                g.beginPath();
                g.moveTo(x - dx * largo, y - dy * largo);
                g.lineTo(x + dx * largo, y + dy * largo);
                g.stroke();
            });
            g.restore();
        }

        function radioPantalla(s) {
            return Math.max(RADIO_PANTALLA[0], Math.min(RADIO_PANTALLA[1], RADIO_ESTRELLA[s.estrella] * cam.z));
        }

        function dibujarEstrellas(g, t) {
            sistemas.forEach(s => {
                const [x, y] = aPantalla(s.x, s.y);
                const rp = radioPantalla(s);
                if (x < -60 || y < -60 || x > W + 60 || y > H + 60) return;
                const brillo = quieto ? 1 : 0.88 + 0.12 * Math.sin(t * 1.4 + s.semilla);
                const col = colorEstrella(s);
                g.save();
                g.globalAlpha = s.vision ? brillo : brillo * 0.55;
                const variantes = estrellasImg[s.estrella];
                if (variantes && variantes.length) {
                    const v = variantes[s.semilla % variantes.length];
                    const tam = (rp * 2) / v.tamano;
                    g.drawImage(s.vision ? v.img : v.apagada, x - tam / 2, y - tam / 2, tam, tam);
                } else {
                    const h = g.createRadialGradient(x, y, 0, x, y, rp * 3);
                    h.addColorStop(0, 'rgba(255,255,255,1)');
                    h.addColorStop(0.3, rgba(col, 0.9));
                    h.addColorStop(1, rgba(col, 0));
                    g.fillStyle = h;
                    g.fillRect(x - rp * 3, y - rp * 3, rp * 6, rp * 6);
                }
                g.restore();
                if (CON_DESTELLO.has(s.estrella) && rp > 2.5) {
                    destello(g, x, y, rp * 5.5, col, (s.vision ? 0.55 : 0.3) * brillo);
                }
                dibujarMarcas(g, s, x, y, rp, t);
            });
        }

        // marcas de cada sistema: colonias (aro del dueño; doble en la natal), estación (rombo), combate (pulso)
        function dibujarMarcas(g, s, x, y, rp, t) {
            const base = Math.max(rp * 1.9, 9);
            g.save();
            s.colonias.forEach((c, i) => {
                g.strokeStyle = rgba(colores.duenos[c.dueno], 0.95);
                g.lineWidth = 1.6;
                g.beginPath();
                g.arc(x, y, base + i * 4, 0, Math.PI * 2);
                g.stroke();
            });
            if (s.natal) {
                g.strokeStyle = rgba(colores.duenos.tuyo, 0.6);
                g.lineWidth = 1;
                g.setLineDash([3, 3]);
                g.beginPath();
                g.arc(x, y, base + 7, 0, Math.PI * 2);
                g.stroke();
                g.setLineDash([]);
            }
            if (s.estacion) {
                const k = base + 3;
                g.strokeStyle = rgba(colores.estacion, 0.9);
                g.lineWidth = 1.3;
                g.beginPath();
                g.moveTo(x, y - k); g.lineTo(x + k, y); g.lineTo(x, y + k); g.lineTo(x - k, y);
                g.closePath();
                g.stroke();
            }
            if (s.combate) {
                const fase = quieto ? 0.5 : (t * 0.8) % 1;
                g.strokeStyle = rgba(colores.peligro, 1 - fase);
                g.lineWidth = 2;
                g.beginPath();
                g.arc(x, y, base + 2 + fase * 14, 0, Math.PI * 2);
                g.stroke();
            }
            if (s.id === elegido) {
                g.strokeStyle = rgba(colores.acento, 1);
                g.lineWidth = 1.5;
                g.setLineDash([5, 4]);
                g.lineDashOffset = quieto ? 0 : -t * 8;
                g.beginPath();
                g.arc(x, y, base + 12, 0, Math.PI * 2);
                g.stroke();
            }
            g.restore();
        }

        // Quieto, el mapa va a MS_POR_CUADRO (solo laten las estrellas y avanzan los envíos); al moverlo, a todo lo que dé
        let ultimoCuadro = -Infinity;
        function cuadro(ms) {
            requestAnimationFrame(cuadro);
            if (!animacion && !sucio && ms - ultimoCuadro < MS_POR_CUADRO - 1) return;
            ultimoCuadro = ms;
            const t = ms / 1000;
            if (animacion) avanzarAnimacion(ms);
            if (sucio) rehacerCache();
            ctx.setTransform(1, 0, 0, 1, 0, 0);
            ctx.drawImage(cache, 0, 0);
            ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
            if (capas.rutas) dibujarResaltes(ctx, t);
            if (capas.logistica) dibujarFlujos(ctx, t);
            dibujarEstrellas(ctx, t);
            if (capas.flotas) dibujarFlotas(ctx);
        }

        // flotas: un triángulo por flota (las tuyas con tu color, las ajenas con el de peligro). Paradas, encima de su
        // estrella y en fila si hay varias; de viaje, en su punto del tramo y apuntando a su destino.
        function dibujarFlotas(g) {
            const paradas = new Map();
            flotas.forEach(f => { if (!f.enViaje) paradas.set(f.sistema, (paradas.get(f.sistema) || 0) + 1); });
            const puestas = new Map();
            const lado = Math.max(FLOTA_PX[0], Math.min(FLOTA_PX[1], 3 + cam.z * 2.2));
            flotas.forEach(f => {
                let [x, y] = aPantalla(f.x, f.y);
                let rumbo = -Math.PI / 2;   // parada: apunta hacia arriba
                if (f.enViaje) {
                    const a = porId.get(f.sistema), b = porId.get(f.hacia);
                    if (a && b) rumbo = Math.atan2(b.y - a.y, b.x - a.x);
                } else {
                    const s = porId.get(f.sistema);
                    if (!s) return;
                    const n = paradas.get(f.sistema), k = puestas.get(f.sistema) || 0;
                    puestas.set(f.sistema, k + 1);
                    y -= Math.max(radioPantalla(s) * 1.9, 9) + lado + 5;
                    x += (k - (n - 1) / 2) * lado * 2.2;
                }
                if (x < -40 || y < -40 || x > W + 40 || y > H + 40) return;
                const col = f.propia ? (colores.duenos.tuyo || colores.acento) : colores.peligro;
                g.save();
                g.translate(x, y);
                g.rotate(rumbo + Math.PI / 2);
                g.beginPath();
                g.moveTo(0, -lado);
                g.lineTo(lado * 0.8, lado * 0.75);
                g.lineTo(0, lado * 0.35);
                g.lineTo(-lado * 0.8, lado * 0.75);
                g.closePath();
                g.lineJoin = 'round';
                trazarConBrillo(g, col, 0.35, 1, 5);
                g.fillStyle = rgba(col, 0.95);
                g.fill();
                g.lineWidth = 1;
                g.strokeStyle = 'rgba(0,0,0,0.65)';
                g.stroke();
                g.restore();
            });
        }

        // ---------- Capa HTML: nombres de sectores y estrellas ----------
        const botonesSector = datos.sectores.map(s => {
            const b = el('button', 'mp-sector-nombre');
            b.type = 'button';
            b.dataset.sector = s.id;
            const dueno = s.control && datos.duenos[s.control];
            if (s.control) b.classList.add('ctl-' + tono(s.control));
            b.append(el('span', 'nombre', s.nombre), el('span', 'tipo', s.tipoNombre + (dueno ? ' · ' + dueno.nombre : '')));
            b.setAttribute('aria-label', `${s.nombre}, ${s.tipoNombre}${dueno ? ', lo controla ' + dueno.nombre : ''}`);
            b.addEventListener('click', () => { if (!arrastrado) elegirSector(s.id); });
            capaHtml.append(b);
            return b;
        });

        const botonesSistema = sistemas.map(s => {
            const b = el('button', 'mp-sis');
            b.type = 'button';
            b.dataset.sistema = s.id;
            const propio = s.colonias.some(c => c.dueno === 'tuyo');
            if (propio || s.estacion) b.classList.add('importante');
            const duenoColonia = s.colonias[0] && s.colonias[0].dueno;
            if (duenoColonia) b.classList.add('col-' + tono(duenoColonia));
            if (!s.vision) b.classList.add('sin-vision');
            b.append(el('span', 'mp-sis-nombre', s.nombre));
            b.setAttribute('aria-label', `${s.nombre}, ${NOMBRE_ESTRELLA[s.estrella].toLowerCase()}, `
                + `${sectores.get(s.sector).nombre}${propio ? ', tu colonia' : ''}${s.estacion ? ', ' + s.estacion : ''}`);
            b.addEventListener('pointerenter', () => senalar(s.id));
            b.addEventListener('pointerleave', () => senalar(null));
            b.addEventListener('focus', () => senalar(s.id));
            b.addEventListener('blur', () => senalar(null));
            b.addEventListener('click', () => { if (!arrastrado) elegir(s.id); });
            capaHtml.append(b);
            return b;
        });

        function colocarEtiquetas() {
            raiz.classList.toggle('mp-nombres-todos', cam.z >= ZOOM_NOMBRES);
            raiz.classList.toggle('mp-cerca', cam.z >= ZOOM_CERCA);
            raiz.classList.toggle('mp-sin-nombres', !capas.nombres);
            // los botones van en el orden de sus datos (los ids pueden ser números; dataset los vuelve texto). El nombre
            // de un sector va encima de él; si pisa a otro ya puesto, debajo; si también pisa, se oculta hasta acercar
            // la vista. Se ponen antes los tuyos, después los que tienen dueño y al final el resto.
            const puestos = [];
            const pisa = (x, y, w, h) => puestos.some(p => Math.abs(p.x - x) < (p.w + w) / 2 && Math.abs(p.y - y) < (p.h + h) / 2);
            const prioridad = s => (s.control === 'tuyo' ? 0 : s.control ? 1 : 2);
            botonesSector.map((b, i) => [b, datos.sectores[i]])
                .sort(([, a], [, c]) => prioridad(a) - prioridad(c))
                .forEach(([b, s]) => {
                    b.style.setProperty('--tam', Math.max(11, Math.min(26, 9 + cam.z * 9)) + 'px');
                    const w = b.offsetWidth, h = b.offsetHeight;
                    let [x, y] = aPantalla(s.x, s.y - s.r * 0.98);
                    let tapado = false;
                    if (pisa(x, y, w, h)) {
                        const [bx, by] = aPantalla(s.x, s.y + s.r * 0.98);
                        if (pisa(bx, by, w, h)) tapado = true;
                        else [x, y] = [bx, by];
                    }
                    b.classList.toggle('mp-tapado', tapado);
                    if (!tapado) puestos.push({ x, y, w, h });
                    b.style.transform = `translate(${x}px, ${y}px) translate(-50%, -50%)`;
                });
            botonesSistema.forEach((b, i) => {
                const s = sistemas[i];
                const [x, y] = aPantalla(s.x, s.y);
                b.style.transform = `translate(${x}px, ${y}px) translate(-50%, -50%)`;
                b.style.setProperty('--r', Math.max(radioPantalla(s) * 1.9, 9) + 'px');
            });
            if (hover) colocarFicha(hover);
        }

        // ---------- Ficha corta al pasar por una estrella (el detalle va al panel de información) ----------
        function senalar(id) {
            hover = id;
            if (id) mostrarFicha(id);
            else ficha.hidden = true;
        }

        function mostrarFicha(id) {
            const s = porId.get(id), sec = sectores.get(s.sector);
            ficha.replaceChildren();
            const v = estrellasImg[s.estrella] && estrellasImg[s.estrella][s.semilla % VARIANTES];
            const img = el('span', 'mp-ficha-img');
            if (v) img.style.backgroundImage = `url("${v.url}")`;
            const cab = el('div', 'mp-ficha-cab');
            cab.append(img, el('strong', null, s.nombre),
                el('span', null, `${NOMBRE_ESTRELLA[s.estrella]} · ${sec.nombre}`));
            ficha.append(cab);
            if (s.control) ficha.append(el('p', 'mp-ficha-ctl ctl-' + tono(s.control), datos.duenos[s.control].nombre));
            const aqui = flotas.filter(f => f.sistema === id && !f.enViaje);
            if (aqui.length) {
                const tuyas = aqui.filter(f => f.propia).length, ajenas = aqui.length - tuyas;
                const partes = [];
                if (tuyas) partes.push(`${tuyas} ${tuyas === 1 ? 'flota tuya' : 'flotas tuyas'}`);
                if (ajenas) partes.push(`${ajenas} ${ajenas === 1 ? 'flota ajena' : 'flotas ajenas'}`);
                ficha.append(el('p', 'mp-ficha-flotas', partes.join(' · ')));
            }
            ficha.hidden = false;
            colocarFicha(id);
        }

        function colocarFicha(id) {
            const s = porId.get(id);
            const [x, y] = aPantalla(s.x, s.y);
            const ancho = ficha.offsetWidth || 240, alto = ficha.offsetHeight || 150;
            let fx = x + 26, fy = y - alto / 2;
            if (fx + ancho > W - 10) fx = x - 26 - ancho;
            fy = Math.max(10, Math.min(H - alto - 10, fy));
            ficha.style.transform = `translate(${fx}px, ${fy}px)`;
        }

        // ---------- Elegir una estrella o un sector (y avisar al panel) ----------
        function avisar() {
            if (!opciones.alElegir) return;
            opciones.alElegir(elegido ? { tipo: 'sistema', id: elegido }
                : sectorElegido ? { tipo: 'sector', id: sectorElegido } : null);
        }

        function elegir(id) {
            elegido = id;
            sectorElegido = null;
            const s = porId.get(id);
            irA(s.x, s.y, Math.max(cam.z, ZOOM_AL_ELEGIR));
            avisar();
        }

        function elegirSector(id) {
            elegido = null;
            sectorElegido = id;
            irASector(id);
            avisar();
        }

        function soltar() {
            if (!elegido && !sectorElegido) return;
            elegido = null;
            sectorElegido = null;
            avisar();
        }

        // ---------- Movimiento de la vista ----------
        function limitar(z) { return Math.max(ZOOM_MIN, Math.min(ZOOM_MAX, z)); }

        function mover(x, y, z) {
            cam.x = Math.max(-datos.radio, Math.min(datos.radio, x));
            cam.y = Math.max(-datos.radio, Math.min(datos.radio, y));
            cam.z = limitar(z);
            sucio = true;
        }

        function irA(x, y, z) {
            if (quieto) { mover(x, y, z); return; }
            animacion = { desde: { ...cam }, hasta: { x, y, z: limitar(z) }, inicio: performance.now() };
        }

        function avanzarAnimacion(ms) {
            const p = Math.min(1, (ms - animacion.inicio) / ANIMACION_MS);
            const e = p < 0.5 ? 2 * p * p : 1 - Math.pow(-2 * p + 2, 2) / 2;
            const { desde: a, hasta: b } = animacion;
            mover(a.x + (b.x - a.x) * e, a.y + (b.y - a.y) * e, a.z * Math.pow(b.z / a.z, e));
            if (p >= 1) animacion = null;
        }

        function irASector(id) {
            const s = sectores.get(id);
            irA(s.x, s.y, Math.min(W, H) / (s.r * 2.6));
        }

        function verGalaxia() {
            soltar();
            irA(0, 0, encajar());
        }

        function acercar(factor, px = W / 2, py = H / 2) {
            animacion = null;
            const [mx, my] = aMundo(px, py);
            const z = limitar(cam.z * factor);
            // el punto bajo el ratón se queda quieto
            mover(mx - (px - W / 2) / z, my - (py - H / 2) / z, z);
        }

        raiz.addEventListener('wheel', e => {
            e.preventDefault();
            const r = raiz.getBoundingClientRect();
            acercar(Math.pow(1.0015, -e.deltaY), e.clientX - r.left, e.clientY - r.top);
        }, { passive: false });

        let arrastre = null, arrastrado = false;
        raiz.addEventListener('pointerdown', e => {
            if (e.button !== 0 || e.target.closest('.mp-barra, .mp-minimapa, .mp-ficha')) return;
            arrastre = { x: e.clientX, y: e.clientY, id: e.pointerId };
            arrastrado = false;
        });
        raiz.addEventListener('pointermove', e => {
            if (!arrastre || e.pointerId !== arrastre.id) return;
            const dx = e.clientX - arrastre.x, dy = e.clientY - arrastre.y;
            if (!arrastrado && Math.hypot(dx, dy) < 4) return;
            if (!arrastrado) { arrastrado = true; raiz.setPointerCapture(e.pointerId); raiz.classList.add('mp-arrastrando'); }
            animacion = null;
            mover(cam.x - dx / cam.z, cam.y - dy / cam.z, cam.z);
            arrastre.x = e.clientX;
            arrastre.y = e.clientY;
        });
        const finArrastre = e => {
            if (!arrastre || e.pointerId !== arrastre.id) return;
            if (!arrastrado && e.target === canvas) soltar();   // pulsar en el vacío suelta la estrella elegida
            if (raiz.hasPointerCapture(e.pointerId)) raiz.releasePointerCapture(e.pointerId);
            raiz.classList.remove('mp-arrastrando');
            arrastre = null;
            setTimeout(() => { arrastrado = false; }, 0);
        };
        raiz.addEventListener('pointerup', finArrastre);
        raiz.addEventListener('pointercancel', finArrastre);

        raiz.addEventListener('keydown', e => {
            const paso = 80 / cam.z;
            const acciones = {
                '+': () => acercar(1.25), '=': () => acercar(1.25), '-': () => acercar(0.8),
                ArrowLeft: () => mover(cam.x - paso, cam.y, cam.z), ArrowRight: () => mover(cam.x + paso, cam.y, cam.z),
                ArrowUp: () => mover(cam.x, cam.y - paso, cam.z), ArrowDown: () => mover(cam.x, cam.y + paso, cam.z),
                '0': verGalaxia, Escape: soltar,
            };
            if (!acciones[e.key] || e.target.matches('input, select')) return;
            e.preventDefault();
            animacion = null;
            acciones[e.key]();
        });

        // ---------- Barra: zoom y capas ----------
        const barra = el('div', 'mp-barra');
        const boton = (texto, titulo, accion) => {
            const b = el('button', 'mp-boton', texto);
            b.type = 'button';
            b.title = titulo;
            b.setAttribute('aria-label', titulo);
            b.addEventListener('click', accion);
            return b;
        };
        const zoom = el('div', 'mp-grupo');
        zoom.append(boton('+', 'Acercar', () => acercar(1.3)), boton('−', 'Alejar', () => acercar(1 / 1.3)),
            boton('⌂', 'Ver toda la galaxia', verGalaxia));
        const grupoCapas = el('div', 'mp-grupo mp-capas');
        grupoCapas.setAttribute('role', 'group');
        grupoCapas.setAttribute('aria-label', 'Capas del mapa');
        [['nombres', 'Nombres'], ['territorio', 'Territorio'], ['rutas', 'Rutas'], ['logistica', 'Logística'],
            ['flotas', 'Flotas'], ['nebulosas', 'Nebulosas'], ['reticula', 'Retícula']].forEach(([clave, texto]) => {
            const b = el('button', 'mp-capa-btn', texto);
            b.type = 'button';
            b.setAttribute('aria-pressed', String(capas[clave]));
            b.addEventListener('click', () => {
                capas[clave] = !capas[clave];
                b.setAttribute('aria-pressed', String(capas[clave]));
                sucio = true;
            });
            grupoCapas.append(b);
        });
        barra.append(zoom, grupoCapas);

        // rosa de los vientos: el medallón del set de adornos
        const rosa = el('div', 'mp-rosa');
        rosa.setAttribute('aria-hidden', 'true');
        rosa.innerHTML = `<span>N</span><svg><use href="${ornamentos}${
            Object.keys(RETICULAS).find(s => document.body.classList.contains('orn-' + s)) || 'imperial'
        }/ornamentos.svg#orn-medallon"/></svg>`;

        // ---------- Minimapa ----------
        const mini = el('canvas', 'mp-minimapa');
        mini.setAttribute('aria-hidden', 'true');
        const MINI = 168;
        mini.width = MINI * 2;
        mini.height = MINI * 2;
        const mg = mini.getContext('2d');
        raiz.append(barra, rosa, mini);

        function dibujarMinimapa() {
            const esc = MINI / (datos.radio * 2);
            const m = (x, y) => [(x + datos.radio) * esc, (y + datos.radio) * esc];
            mg.setTransform(2, 0, 0, 2, 0, 0);
            mg.fillStyle = rgba(colores.fondo, 0.92);
            mg.fillRect(0, 0, MINI, MINI);
            if (galaxia) {
                mg.globalCompositeOperation = 'lighter';
                mg.drawImage(galaxia, 0, 0, MINI, MINI);
                mg.globalCompositeOperation = 'source-over';
            }
            sistemas.forEach(s => {
                const [x, y] = m(s.x, s.y);
                mg.fillStyle = s.control ? rgba(colores.duenos[s.control], 0.95) : 'rgba(220,225,240,0.6)';
                mg.fillRect(x - 1.2, y - 1.2, 2.4, 2.4);
            });
            const [x0, y0] = aMundo(0, 0), [x1, y1] = aMundo(W, H);
            const [a, b] = m(x0, y0), [c, d] = m(x1, y1);
            mg.strokeStyle = rgba(colores.acento, 0.95);
            mg.lineWidth = 1;
            mg.strokeRect(a + 0.5, b + 0.5, c - a, d - b);
        }

        let arrastreMini = false;
        const desdeMini = e => {
            const r = mini.getBoundingClientRect();
            const esc = (datos.radio * 2) / r.width;
            animacion = null;
            mover((e.clientX - r.left) * esc - datos.radio, (e.clientY - r.top) * esc - datos.radio, cam.z);
        };
        mini.addEventListener('pointerdown', e => { arrastreMini = true; mini.setPointerCapture(e.pointerId); desdeMini(e); });
        mini.addEventListener('pointermove', e => { if (arrastreMini) desdeMini(e); });
        mini.addEventListener('pointerup', () => { arrastreMini = false; });

        // ---------- Arranque ----------
        medir();
        leerTema();
        cam.z = encajar();
        new ResizeObserver(() => { medir(); }).observe(raiz);
        // el tema y el set pueden cambiar en vivo (panel de la maqueta, o la página): se vuelven a leer
        new MutationObserver(() => {
            leerTema();
            const s = Object.keys(RETICULAS).find(x => document.body.classList.contains('orn-' + x)) || 'imperial';
            rosa.querySelector('use').setAttribute('href', `${ornamentos}${s}/ornamentos.svg#orn-medallon`);
        }).observe(document.documentElement, { attributes: true, subtree: false, attributeFilter: ['style', 'class'] });
        new MutationObserver(() => leerTema()).observe(document.body, { attributes: true, attributeFilter: ['class'] });

        galaxia = discoGalaxia(datos.radio);
        imagenesEstrellas().then(r => { estrellasImg = r; });
        datos.sectores.forEach((s, i) => {
            const p = nebulosaSector(s, s.semilla ?? 31 + i * 17);
            if (p) p.then(c => { nebulosas.set(s.id, c); sucio = true; });
        });
        requestAnimationFrame(cuadro);

        return { verGalaxia, irASector, elegir, elegirSector, soltar, capas };
    }

    return { crear };
})();
