// Panel de información del mapa de la galaxia (a la derecha del mapa). Muestra lo elegido en el mapa:
//   nada    → estado de la galaxia: cifras, quién controla qué, tu dominio, qué se ve (nota), avisos (combates,
//             piratas), tu logística, estaciones de mercado y leyenda;
//   sistema → su estrella, sector, control, colonias (y enlaces a las tuyas), estación, combate, visión, planetas
//             (si hay visión), flotas, rutas y logística que pasa por él;
//   sector  → su imagen, control, cifras, sistemas y sectores vecinos.
// Los nombres de sistemas y sectores del panel son botones que los eligen en el mapa (y el mapa vuelve a avisar al
// panel). Uso: const panel = MapaPanel.crear(elemento, datos, mapa, { urlSistema, urlColonia }); el mapa llama a
// panel.mostrar(seleccion). urlSistema + id: detalle de un sistema por JSON (sus planetas, si hay visión); urlColonia +
// id: página de una colonia de quien mira. Sin ellas (maqueta) no salen los planetas ni los enlaces a colonias.
const MapaPanel = (() => {
    'use strict';

    const NOMBRE_ESTRELLA = {
        'enana-roja': 'Enana roja', naranja: 'Naranja', amarilla: 'Amarilla', blanca: 'Blanca',
        'gigante-azul': 'Gigante azul', 'gigante-roja': 'Gigante roja', 'enana-blanca': 'Enana blanca', pulsar: 'Púlsar',
    };
    const IMAGEN_ESTRELLA_PX = 192;
    const IMAGEN_SECTOR = [640, 220];
    // nombre en la leyenda de los tonos de jugador; los demás (facciones) llevan el nombre de su dueño
    const TONO_LEYENDA = { tuyo: 'Tu territorio', aliado: 'Aliado', rival: 'Otro jugador' };
    // resto de la leyenda del mapa: [clase de la muestra, estilo, texto]
    const LEYENDA = [
        ['linea', '', 'Ruta'],
        ['linea gruesa', '', 'Ruta entre sectores'],
        ['linea flujo', '', 'Tu logística'],
        ['linea piratas', '', 'Piratas'],
        ['aro', '--c: var(--mp-tuyo)', 'Tu colonia'],
        ['aro', '--c: var(--mp-rival)', 'Colonia ajena'],
        ['rombo', '', 'Estación de mercado'],
        ['flota', '--c: var(--mp-tuyo)', 'Tu flota'],
        ['flota', '--c: var(--orn-peligro)', 'Flota ajena'],
    ];

    function el(tag, clase, texto) {
        const e = document.createElement(tag);
        if (clase) e.className = clase;
        if (texto != null) e.textContent = texto;
        return e;
    }

    // Icono de un recurso (los mismos que el fragmento fe_rec de fragments/fe_fr.html)
    const ICONOS_RECURSOS = new URL('../images/resources/v1/', document.currentScript.src).href;
    function iconoRecurso(codigo) {
        const img = el('img', 'fe-rec');
        img.alt = '';
        img.onerror = () => { img.style.visibility = 'hidden'; };
        img.src = ICONOS_RECURSOS + encodeURIComponent(codigo) + '.svg';
        return img;
    }

    function crear(raiz, datos, mapa, opciones = {}) {
        const cuerpo = raiz.querySelector('.mp-panel-cuerpo') || raiz;
        const porId = new Map(datos.sistemas.map(s => [s.id, s]));
        const sectores = new Map(datos.sectores.map(s => [s.id, s]));
        const flotas = datos.flotas || [];
        const tono = clave => (datos.duenos[clave] && datos.duenos[clave].tono) || clave;
        const detalles = new Map();   // detalle de cada sistema ya pedido (promesa)
        let mostrado = null;          // lo que enseña el panel ahora (para no pintar un detalle que llega tarde)
        const colorEstrella = s => (typeof PlanetaMotor !== 'undefined' && PlanetaMotor.ESTRELLAS[s.estrella]
            ? PlanetaMotor.ESTRELLAS[s.estrella].color : '#fff');
        const rutasDe = id => datos.rutas.filter(r => r.a === id || r.b === id);

        // --- piezas ---
        function enlaceSistema(id) {
            const s = porId.get(id);
            const b = el('button', 'mp-enlace');
            b.type = 'button';
            const punto = el('i', 'mp-punto');
            punto.style.setProperty('--c', colorEstrella(s));
            b.append(punto, el('span', null, s.nombre));
            b.addEventListener('click', () => mapa.elegir(id));
            return b;
        }

        function enlaceSector(id) {
            const s = sectores.get(id);
            const b = el('button', 'mp-enlace' + (s.control ? ' ctl-' + tono(s.control) : ''), s.nombre);
            b.type = 'button';
            b.addEventListener('click', () => mapa.elegirSector(id));
            return b;
        }

        function seccion(titulo) {
            const s = el('section', 'mp-panel-seccion');
            s.append(el('h3', null, titulo));
            cuerpo.append(s);
            return s;
        }

        function cifras(pares) {
            const dl = el('dl', 'mp-cifras');
            pares.forEach(([n, t]) => {
                const d = el('div');
                d.append(el('dd', null, String(n)), el('dt', null, t));
                dl.append(d);
            });
            return dl;
        }

        function volver() {
            const b = el('button', 'mp-volver', '← Estado de la galaxia');
            b.type = 'button';
            b.addEventListener('click', () => mapa.soltar());
            cuerpo.append(b);
        }

        function nombreDueno(clave) {
            const d = datos.duenos[clave];
            const span = el('span', 'ctl-' + tono(clave), d.nombre);
            if (d.alianza) span.append(el('span', 'alianza', ' ' + d.alianza));
            return span;
        }

        // --- estado de la galaxia (nada elegido) ---
        function vistaGalaxia() {
            const h = el('h2', 'mp-panel-h', 'Estado de la galaxia');
            cuerpo.append(h, cifras([
                [datos.sectores.length, 'sectores'], [datos.sistemas.length, 'sistemas'],
                [datos.rutas.length, 'rutas'], [datos.rutas.filter(r => r.entreSectores).length, 'entre sectores'],
            ]));

            const control = seccion('Control');
            const total = datos.sistemas.length;
            const lista = el('ul', 'mp-control');
            Object.keys(datos.duenos).forEach(clave => {
                const nSec = datos.sectores.filter(s => s.control === clave).length;
                const nSis = datos.sistemas.filter(s => s.control === clave).length;
                if (!nSis) return;
                const li = el('li');
                const barra = el('span', 'mp-barra-control');
                barra.style.setProperty('--valor', (nSis / total * 100).toFixed(1) + '%');
                barra.style.setProperty('--c', `var(--mp-${tono(clave)})`);
                li.append(nombreDueno(clave),
                    el('small', null, `${nSec} ${nSec === 1 ? 'sector' : 'sectores'} · ${nSis} sistemas`), barra);
                lista.append(li);
            });
            const libres = datos.sectores.filter(s => !s.control);
            if (libres.length) {
                const li = el('li', 'libre');
                li.append(el('span', null, 'Sin dueño'), el('small', null, `${libres.length} sectores`));
                const enlaces = el('span', 'mp-enlaces');
                libres.forEach(s => enlaces.append(enlaceSector(s.id)));
                li.append(enlaces);
                lista.append(li);
            }
            control.append(lista);

            if (datos.duenos.tuyo) {
                const tuyos = datos.sistemas.filter(s => s.colonias.some(c => c.dueno === 'tuyo'));
                const dominio = seccion(datos.duenos.tuyo.nombre);
                dominio.append(cifras([
                    [tuyos.reduce((n, s) => n + s.colonias.filter(c => c.dueno === 'tuyo').reduce((m, c) => m + c.n, 0), 0), 'colonias'],
                    [tuyos.length, 'sistemas'],
                    [datos.sectores.filter(s => s.control === 'tuyo').length, 'sectores'],
                    [flotas.filter(f => f.propia).length, 'flotas'],
                ]));
                const enl = el('p', 'mp-enlaces');
                tuyos.forEach(s => enl.append(enlaceSistema(s.id)));
                dominio.append(enl);
            }
            if (datos.nota) cuerpo.append(el('p', 'mp-nota', datos.nota));

            const combates = datos.sistemas.filter(s => s.combate);
            const piratas = datos.rutas.filter(r => r.estado === 'piratas');
            if (combates.length || piratas.length) {
                const avisos = seccion('Avisos');
                const ul = el('ul', 'mp-avisos');
                combates.forEach(s => {
                    const li = el('li', 'peligro');
                    li.append(enlaceSistema(s.id), el('span', null, s.combate));
                    ul.append(li);
                });
                piratas.forEach(r => {
                    const li = el('li', 'peligro');
                    li.append(el('span', null, 'Piratas en la ruta '), enlaceSistema(r.a), el('span', null, ' – '), enlaceSistema(r.b));
                    ul.append(li);
                });
                avisos.append(ul);
            }

            if ((datos.flujos || []).length) {
                const log = seccion('Tu logística');
                const ul = el('ul', 'mp-flujos');
                datos.flujos.forEach(f => {
                    const li = el('li');
                    const mercancia = el('strong', null, f.nombre);
                    if (f.codigo) mercancia.prepend(iconoRecurso(f.codigo));
                    li.append(mercancia);
                    const camino = el('span', 'mp-camino');
                    f.camino.forEach((id, i) => {
                        if (i) camino.append(el('span', 'flecha', '→'));
                        camino.append(enlaceSistema(id));
                    });
                    li.append(camino);
                    ul.append(li);
                });
                log.append(ul);
            }

            const estaciones = datos.sistemas.filter(s => s.estacion);
            if (estaciones.length) {
                const est = seccion('Estaciones de mercado');
                const ul = el('ul', 'mp-lista');
                estaciones.forEach(s => {
                    const li = el('li');
                    li.append(enlaceSistema(s.id), el('span', null, s.estacion));
                    ul.append(li);
                });
                est.append(ul);
            }

            const ley = el('details', 'mp-panel-seccion mp-leyenda-panel');
            ley.append(el('summary', null, 'Leyenda'));
            const ul = el('ul', 'mp-leyenda');
            // una zona por tono de dueño, en el orden de los dueños
            const zonas = new Map();
            Object.keys(datos.duenos).forEach(clave => {
                const t = tono(clave);
                if (!zonas.has(t)) zonas.set(t, TONO_LEYENDA[t] || datos.duenos[clave].nombre);
            });
            const muestras = [...zonas].map(([t, texto]) => ['zona', `--c: var(--mp-${t})`, texto]).concat(LEYENDA);
            muestras.forEach(([clase, estilo, texto]) => {
                const li = el('li');
                const i = el('i', clase);
                if (estilo) i.setAttribute('style', estilo);
                li.append(i, el('span', null, texto));
                ul.append(li);
            });
            ley.append(ul);
            cuerpo.append(ley, el('p', 'mp-ayuda', 'Arrastra para moverte y usa la rueda para acercar. Pulsa una '
                + 'estrella o el nombre de un sector para ver aquí su información. Teclado: flechas, + y −, 0 para ver '
                + 'toda la galaxia, Escape para volver aquí.'));
        }

        // --- un sistema ---
        function vistaSistema(id) {
            const s = porId.get(id), sec = sectores.get(s.sector);
            volver();
            const cab = el('header', 'mp-panel-cab estrella');
            const img = el('span', 'mp-panel-img');
            try {
                if (typeof PlanetaMotor !== 'undefined') {
                    Astros.imagen(PlanetaMotor.parametrosEstrella(s.estrella, s.semilla), IMAGEN_ESTRELLA_PX, 2)
                        .then(url => { img.style.backgroundImage = `url("${url}")`; })
                        .catch(() => { /* sin 3D: se queda el dibujo de reserva del CSS */ });
                }
            } catch (e) { /* sin 3D: se queda el dibujo de reserva del CSS */ }
            img.style.setProperty('--c', colorEstrella(s));
            const textos = el('div');
            textos.append(el('p', 'mp-panel-etiqueta', 'Sistema'), el('h2', 'mp-panel-h', s.nombre),
                el('p', null, `${NOMBRE_ESTRELLA[s.estrella]} · energía solar ${s.energia} %`));
            cab.append(img, textos);
            cuerpo.append(cab);

            const datosSis = el('dl', 'mp-datos');
            const fila = (t, ...hijos) => {
                const d = el('div');
                const dd = el('dd');
                dd.append(...hijos);
                d.append(el('dt', null, t), dd);
                datosSis.append(d);
            };
            fila('Sector', enlaceSector(s.sector), el('span', 'suave', ' · ' + sec.tipoNombre));
            fila('Controla', s.control ? nombreDueno(s.control) : el('span', 'suave', 'Nadie'));
            if (s.colonias.length) {
                s.colonias.forEach(c => fila('Colonias', el('span', 'ctl-' + tono(c.dueno),
                    c.dueno === 'tuyo' ? `${c.n} ${c.n === 1 ? 'tuya' : 'tuyas'}${s.natal ? ' (natal)' : ''}`
                        : `${c.n} de ${datos.duenos[c.dueno].nombre}`)));
            } else {
                fila('Colonias', el('span', 'suave', s.vision ? 'Ninguna' : 'Ninguna conocida'));
            }
            if (s.estacion) fila('Estación', el('span', 'estacion', s.estacion));
            fila('Planetas', el('span', s.vision ? null : 'suave',
                s.vision ? 'Conocidos (hay visión)' : 'Desconocidos: sin visión'));
            cuerpo.append(datosSis);

            if (s.combate) {
                const aviso = el('p', 'mp-aviso peligro', s.combate);
                cuerpo.append(aviso);
            }

            if ((s.mias || []).length && opciones.urlColonia) {
                const acciones = el('div', 'mp-acciones');
                s.mias.forEach(c => {
                    const a = el('a', 'cw-boton mp-accion', 'Ver ' + c.nombre);
                    a.href = opciones.urlColonia + c.id;
                    acciones.append(a);
                });
                cuerpo.append(acciones);
            }

            if (s.vision && opciones.urlSistema) planetas(id);

            const aqui = flotas.filter(f => f.sistema === id || f.hacia === id);
            if (aqui.length) {
                const sf = seccion(`Flotas (${aqui.length})`);
                const ulf = el('ul', 'mp-lista mp-flotas');
                aqui.forEach(f => {
                    const li = el('li', f.propia ? 'propia' : 'ajena');
                    li.append(el('i', 'mp-flota-icono'), el('span', null, f.texto));
                    if (f.enViaje) {
                        const otro = porId.get(f.sistema === id ? f.hacia : f.sistema);
                        li.append(el('span', null, (f.sistema === id ? 'hacia ' : 'llega de ') + (otro ? otro.nombre : '?')));
                    } else {
                        li.append(el('span', null, 'aquí'));
                    }
                    ulf.append(li);
                });
                sf.append(ulf);
            }

            const rutas = seccion(`Rutas (${rutasDe(id).length})`);
            const ul = el('ul', 'mp-lista');
            rutasDe(id).forEach(r => {
                const otro = r.a === id ? r.b : r.a;
                const li = el('li', r.estado === 'piratas' ? 'peligro' : '');
                li.append(enlaceSistema(otro));
                const notas = [];
                if (r.entreSectores) notas.push('a ' + sectores.get(porId.get(otro).sector).nombre);
                if (r.estado === 'piratas') notas.push('piratas');
                if (notas.length) li.append(el('span', null, notas.join(' · ')));
                ul.append(li);
            });
            rutas.append(ul);

            const pasan = (datos.flujos || []).filter(f => f.camino.includes(id));
            if (pasan.length) {
                const log = seccion('Tu logística por aquí');
                const ul2 = el('ul', 'mp-lista');
                const nombre = sid => (porId.get(sid) || { nombre: sid }).nombre;
                pasan.forEach(f => {
                    const li = el('li', null, `${f.nombre}: ${nombre(f.camino[0])} → ${nombre(f.camino[f.camino.length - 1])}`);
                    if (f.codigo) li.prepend(iconoRecurso(f.codigo));
                    ul2.append(li);
                });
                log.append(ul2);
            }
        }

        // --- planetas de un sistema con visión: llegan por JSON (urlSistema) y se ponen en su sección ---
        function planetas(id) {
            const sec = seccion('Planetas');
            const caja = el('div', 'mp-planetas');
            caja.append(el('p', 'suave', 'Cargando…'));
            sec.append(caja);
            if (!detalles.has(id)) {
                detalles.set(id, fetch(opciones.urlSistema + id, { headers: { Accept: 'application/json' } })
                    .then(r => (r.ok ? r.json() : Promise.reject(r.status))));
            }
            detalles.get(id).then(d => {
                if (mostrado !== id) return;
                caja.replaceChildren();
                if (!d.visible) caja.append(el('p', 'suave', 'Sin visión: no se ven sus planetas.'));
                else if (!d.bodies.length) caja.append(el('p', 'suave', 'Este sistema no tiene planetas.'));
                else d.bodies.forEach(b => caja.append(cuerpoCeleste(b, false)));
            }).catch(() => {
                detalles.delete(id);
                if (mostrado === id) caja.replaceChildren(el('p', 'suave', 'No se han podido cargar los planetas.'));
            });
        }

        // un planeta (o luna): resumen que se despliega con sus rasgos, distritos (con sus fuentes) y lunas
        function cuerpoCeleste(b, luna) {
            const d = el('details', 'mp-cuerpo-celeste' + (luna ? ' luna' : ''));
            const sum = el('summary');
            const n = b.moons.length;
            sum.append(el('strong', null, b.name), el('span', null, `${b.typeName} · ${b.sizeName.toLowerCase()} · `
                + (b.orbitBand ? `órbita ${b.orbitBand.toLowerCase()} · ` : '')
                + `${b.habitable ? 'habitable' : 'no habitable'} · ${b.districts.length} distritos · `
                + `orbital de ${b.orbitalSlots} cupos`
                + (n ? ` · ${n} ${n === 1 ? 'luna' : 'lunas'}` : '')));
            if (b.home) sum.append(el('span', 'natal', 'planeta natal'));
            d.append(sum);
            if (b.traits.length) d.append(el('p', 'rasgos', 'Rasgos: ' + b.traits.join(', ')));
            const ul = el('ul', 'distritos');
            b.districts.forEach(dist => {
                const li = el('li');
                li.append(el('span', null, `${dist.position}. ` + [dist.zones[0], dist.kind, ...dist.zones.slice(1)].filter(Boolean).join(' · ')
                    + ` · urbanizable: ${dist.urbanizability.toLowerCase()} (${dist.slots} cupos)`));
                dist.sources.forEach(src => {
                    const f = el('span', 'fuente');
                    f.title = `${src.richness} (yacimiento del distrito ${src.kind.toLowerCase()})`;
                    if (src.code) f.append(iconoRecurso(src.code));
                    f.append(src.resource + ' ', el('span', 'estrellas', '★'.repeat(src.stars)));
                    li.append(f);
                });
                ul.append(li);
            });
            d.append(ul);
            b.moons.forEach(m => d.append(cuerpoCeleste(m, true)));
            return d;
        }

        // --- un sector ---
        function vistaSector(id) {
            const sec = sectores.get(id);
            const propios = datos.sistemas.filter(s => s.sector === id);
            volver();
            const cab = el('header', 'mp-panel-cab sector');
            const img = el('span', 'mp-panel-img');
            if (typeof SectorImagen !== 'undefined') {
                const i = datos.sectores.indexOf(sec);
                SectorImagen.imagen(sec.tipo, sec.semilla ?? 31 + i * 17,
                    IMAGEN_SECTOR[0], IMAGEN_SECTOR[1])
                    .then(url => { img.style.backgroundImage = `url("${url}")`; });
            }
            const textos = el('div');
            textos.append(el('p', 'mp-panel-etiqueta', 'Sector'), el('h2', 'mp-panel-h', sec.nombre),
                el('p', null, sec.tipoNombre));
            cab.append(img, textos);
            cuerpo.append(cab);

            const datosSec = el('dl', 'mp-datos');
            const d = el('div');
            const dd = el('dd');
            dd.append(sec.control ? nombreDueno(sec.control) : el('span', 'suave', 'Nadie'));
            d.append(el('dt', null, 'Controla'), dd);
            datosSec.append(d);
            cuerpo.append(datosSec);

            const colonias = dueno => propios.reduce((n, s) => n + s.colonias.filter(c => (dueno ? c.dueno === dueno : c.dueno !== 'tuyo'))
                .reduce((m, c) => m + c.n, 0), 0);
            cuerpo.append(cifras([
                [propios.length, 'sistemas'], [colonias('tuyo'), 'colonias tuyas'],
                [colonias(null), 'colonias ajenas'], [propios.filter(s => s.estacion).length, 'estaciones'],
            ]));

            const sis = seccion('Sistemas');
            const ul = el('ul', 'mp-lista');
            propios.forEach(s => {
                const li = el('li');
                const marcas = [NOMBRE_ESTRELLA[s.estrella]];
                if (s.colonias.some(c => c.dueno === 'tuyo')) marcas.push('tu colonia');
                else if (s.colonias.length) marcas.push('colonia ajena');
                if (s.estacion) marcas.push('estación');
                if (s.combate) marcas.push('combate');
                if (!s.vision) marcas.push('sin visión');
                li.append(enlaceSistema(s.id), el('span', null, marcas.join(' · ')));
                if (s.combate) li.classList.add('peligro');
                ul.append(li);
            });
            sis.append(ul);

            const vecinos = new Set();
            datos.rutas.filter(r => r.entreSectores).forEach(r => {
                const sa = porId.get(r.a).sector, sb = porId.get(r.b).sector;
                if (sa === id) vecinos.add(sb);
                if (sb === id) vecinos.add(sa);
            });
            if (vecinos.size) {
                const v = seccion('Sectores vecinos');
                const p = el('p', 'mp-enlaces');
                vecinos.forEach(o => p.append(enlaceSector(o)));
                v.append(p);
            }
        }

        function mostrar(seleccion) {
            mostrado = seleccion && seleccion.tipo === 'sistema' ? seleccion.id : null;
            cuerpo.replaceChildren();
            if (!seleccion) vistaGalaxia();
            else if (seleccion.tipo === 'sistema') vistaSistema(seleccion.id);
            else vistaSector(seleccion.id);
            cuerpo.scrollTop = 0;
        }

        mostrar(null);
        return { mostrar };
    }

    return { crear };
})();
