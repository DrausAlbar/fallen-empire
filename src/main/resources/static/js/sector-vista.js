// Página de un sector (css/sector.css): balance de recursos del sector arriba, selector de sistemas, vista ampliada del
// sistema elegido (estrella, planetas en orden con sus lunas y ubicaciones) y, a la derecha, el resumen del planeta
// elegido con el botón para entrar en su página.
//
//   SectorVista.crear(datos, { balance, selector, sistema, planeta })   // cada uno, el elemento donde se pinta
//
// La forma de los datos está en maqueta/sector-datos.js. Lo elegido queda en la dirección (#sis-A-12/III), para
// enlazar a un sistema o planeta y conservarlo al recargar. Las imágenes de astros las pone planetas-miniaturas.js.
(() => {
    const PREFIJO = '#sis-';
    /** Por encima de este cociente producción / demanda hay excedente; por debajo de su inverso, déficit. */
    const MARGEN_JUSTO = 1.02;
    /** Por debajo de este cociente el déficit es grave (rojo); entre él y el justo, aviso (ámbar). */
    const DEFICIT_GRAVE = 0.75;
    /** El indicador llega hasta 1,5 veces la demanda; la marca de la demanda queda a 2/3. */
    const ESCALA_BARRA = 1.5;
    /** Tamaño de un planeta de t = 1 en la vista del sistema (px). */
    const PLANETA_PX = 96;

    const NOMBRES_TIPO = {
        continental: 'Continental', oceanico: 'Oceánico', desertico: 'Desértico', helado: 'Helado',
        volcanico: 'Volcánico', rocoso: 'Rocoso', gaseoso: 'Gaseoso', cinturon: 'Cinturón', luna: 'Luna'
    };
    const NOMBRE_RIVAL = 'OtroJugador';

    const esc = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]);
    /** Miles con espacio fino a partir de 10 000, como en el resto de la web (3480, 12 400). */
    const num = n => {
        const a = Math.abs(Math.round(n));
        return a >= 10000 ? a.toLocaleString('es-ES').replace(/\./g, '\u202f') : String(a);
    };
    const conSigno = n => (n > 0 ? '+' : n < 0 ? '−' : '±') + num(n);
    const rombo = '<svg class="orn-rombo" aria-hidden="true"><use href="/images/ornaments/imperial/ornamentos.svg#orn-rombo"/></svg>';

    // ---------- Balance de recursos del sector ----------

    const estadoDe = r => {
        if (r.d === 0) return { clase: 'ok', filtro: 'excedente' };
        const c = r.p / r.d;
        if (c >= MARGEN_JUSTO) return { clase: 'ok', filtro: 'excedente' };
        if (c > 1 / MARGEN_JUSTO) return { clase: 'justo', filtro: 'justo' };
        return { clase: c < DEFICIT_GRAVE ? 'peligro' : 'aviso', filtro: 'deficit' };
    };

    const filaBalance = r => {
        const e = estadoDe(r);
        const cubre = r.d === 0 ? 1 : Math.min(r.p / r.d, ESCALA_BARRA) / ESCALA_BARRA;
        const titulo = r.nota ? ` title="${esc(r.nota)}"` : '';
        return `<li class="sc-bal ${e.clase}${r.local ? ' local' : ''}" data-filtro="${e.filtro}"${titulo}>
            <span class="sc-bal-nombre">${esc(r.nombre)}${r.local ? ' <span class="sc-local">local</span>' : ''}</span>
            <span class="sc-bal-neto">${conSigno(r.p - r.d)}</span>
            <span class="sc-bal-barra" style="--valor: ${(cubre * 100).toFixed(1)}%" role="img"
                aria-label="Producción ${num(r.p)}, demanda ${num(r.d)}"></span>
            <span class="sc-bal-cifras">+${num(r.p)} · −${num(r.d)} ${esc(r.unidad)}/d</span>
        </li>`;
    };

    function pintarBalance(raiz, balance) {
        const todos = balance.flatMap(c => c.recursos);
        const deficit = todos.filter(r => estadoDe(r).filtro === 'deficit');
        const excedente = todos.filter(r => estadoDe(r).filtro === 'excedente');
        const importados = todos.filter(r => r.p === 0 && r.d > 0);
        // número de la pestaña, si la página la tiene
        document.querySelectorAll('[data-sc-deficit]').forEach(n => {
            n.textContent = deficit.length;
            n.setAttribute('aria-label', `${deficit.length} recursos con déficit`);
            n.hidden = !deficit.length;
        });
        raiz.innerHTML = `
            <div class="sc-bal-resumen">
                <span class="peligro"><strong>${deficit.length}</strong> con déficit</span>
                <span class="ok"><strong>${excedente.length}</strong> con excedente</span>
                <span><strong>${importados.length}</strong> solo importados${importados.length
                    ? ` (${importados.map(r => esc(r.nombre)).join(', ')})` : ''}</span>
                <div class="sc-filtros" role="group" aria-label="Filtrar recursos">
                    <button type="button" aria-pressed="true" data-filtro="">Todos</button>
                    <button type="button" aria-pressed="false" data-filtro="deficit">Déficit</button>
                    <button type="button" aria-pressed="false" data-filtro="excedente">Excedente</button>
                </div>
            </div>
            <div class="sc-bal-grupos">
                ${balance.map(c => `<section class="sc-bal-grupo cw-franja" data-tier="${c.tier}">
                    <h4>${esc(c.categoria)}</h4>
                    <ul>${c.recursos.map(filaBalance).join('')}</ul>
                </section>`).join('')}
            </div>`;
        raiz.querySelectorAll('.sc-filtros button').forEach(b => b.addEventListener('click', () => {
            const f = b.dataset.filtro;
            raiz.querySelectorAll('.sc-filtros button').forEach(o => o.setAttribute('aria-pressed', String(o === b)));
            raiz.querySelectorAll('.sc-bal').forEach(li => { li.hidden = !!f && li.dataset.filtro !== f; });
            raiz.querySelectorAll('.sc-bal-grupo').forEach(g => {
                g.hidden = ![...g.querySelectorAll('.sc-bal')].some(li => !li.hidden);
            });
        }));
    }

    // ---------- Selector de sistemas ----------

    const coloniasDe = s => (s.planetas || []).filter(p => p.dueno);

    function pintarSelector(raiz, sistemas, alElegir) {
        raiz.innerHTML = sistemas.map(s => {
            const tuyas = coloniasDe(s).filter(p => p.dueno === 'tuyo').length;
            const ajenas = coloniasDe(s).filter(p => p.dueno === 'rival').length;
            const marcas = [
                tuyas ? `<span class="tuyo">${tuyas} tuya${tuyas > 1 ? 's' : ''}</span>` : '',
                ajenas ? `<span class="otro">${ajenas} ajena${ajenas > 1 ? 's' : ''}</span>` : '',
                s.combate ? '<span class="combate">Combate</span>' : '',
                s.explorado ? '' : '<span class="niebla">Sin explorar</span>'
            ].join('');
            return `<button type="button" class="sc-sis-btn cw-franja ${s.control}" data-brillo="${esc(s.estrella)}" data-sistema="${esc(s.id)}" aria-pressed="false">
                <span class="sc-sis-estrella" data-estrella-tipo="${esc(s.estrella)}" data-estrella-semilla="${s.semilla}" aria-hidden="true"></span>
                <span class="sc-sis-nombre">${esc(s.id)}</span>
                <span class="sc-sis-marcas">${marcas}</span>
            </button>`;
        }).join('');
        raiz.addEventListener('click', e => {
            const b = e.target.closest('[data-sistema]');
            if (b) alElegir(b.dataset.sistema);
        });
    }

    // ---------- Vista del sistema ----------

    const imagenAstro = (p, clase, extra = '') => p.tipo === 'cinturon'
        ? `<span class="${clase} sc-cinturon" ${extra} aria-hidden="true"></span>`
        : `<span class="${clase}" data-planeta-tipo="${esc(p.tipo)}" data-planeta-semilla="${p.semilla}" ${extra} aria-hidden="true"></span>`;

    const duenoTexto = p => p.dueno === 'tuyo' ? p.colonia : p.dueno === 'rival' ? NOMBRE_RIVAL : '';

    const botonPlaneta = (s, p) => `
        <li class="sc-orbita${p.dueno ? ' ' + (p.dueno === 'tuyo' ? 'tuyo' : 'otro') : ''}">
            <button type="button" class="sc-planeta cw-franja centro" data-brillo="${esc(p.tipo)}" data-planeta="${esc(p.num)}" aria-pressed="false"
                style="--t: ${p.t}" aria-label="${esc(s.id)} ${esc(p.num)}, ${NOMBRES_TIPO[p.tipo]}${p.dueno ? ', ' + esc(duenoTexto(p)) : ''}">
                ${imagenAstro(p, 'sc-planeta-img')}
                <span class="sc-planeta-nombre">${esc(p.num)}</span>
                <span class="sc-planeta-tipo">${NOMBRES_TIPO[p.tipo]}</span>
                ${p.dueno ? `<span class="sc-planeta-dueno">${esc(duenoTexto(p))}</span>` : ''}
            </button>
            ${(p.lunas || []).length ? `<ul class="sc-lunas" aria-label="Lunas">${p.lunas.map(l => `
                <li><button type="button" class="sc-luna-btn" data-planeta="${esc(l.num)}" aria-pressed="false"
                    title="Luna ${esc(l.num)} · ${NOMBRES_TIPO[l.tipo] || ''}" aria-label="Luna ${esc(s.id)} ${esc(l.num)}">${imagenAstro(l, 'sc-luna')}<span>${esc(l.num)}</span></button></li>`).join('')}
            </ul>` : ''}
        </li>`;

    const enlaceSalto = (sistemas, x) => {
        const dentro = sistemas.some(s => s.id === x.a);
        const nombre = esc(x.a) + (x.sector ? ` <span class="sc-tenue">(${esc(x.sector)})</span>` : '');
        const piratas = x.piratas ? ' <span class="sc-etq peligro">Piratas</span>' : '';
        return dentro
            ? `<li><button type="button" class="sc-enlace" data-ir="${esc(x.a)}">${rombo}${nombre}</button>${piratas}</li>`
            : `<li><a class="sc-enlace" href="/mapa.html">${rombo}${nombre}</a>${piratas}</li>`;
    };

    const bloqueUbicacion = (titulo, cuerpo) => `<section class="sc-ubi cw-franja"><h4>${titulo}</h4>${cuerpo}</section>`;
    const listaOVacio = (items, vacio) => items.length
        ? `<ul>${items.join('')}</ul>` : `<p class="sc-tenue">${vacio}</p>`;

    function pintarSistema(raiz, sistemas, s, eventos) {
        const tuyas = coloniasDe(s).filter(p => p.dueno === 'tuyo').length;
        const cabecera = `
            <header class="sc-sistema-cab">
                <h3>${esc(s.id)}${s.natal ? ' <span class="sc-etq">Sistema natal</span>' : ''}</h3>
                <p>${esc(s.estrellaNombre)} · energía solar ${s.energia} % ·
                    ${s.explorado ? `${s.planetas.length} cuerpos` : 'planetas desconocidos'} ·
                    controla <strong class="${s.control === 'tuyo' ? '' : 'sc-rival'}">${s.control === 'tuyo' ? 'tu dominio' : NOMBRE_RIVAL}</strong>
                    ${tuyas ? ` · ${tuyas} colonia${tuyas > 1 ? 's' : ''} tuya${tuyas > 1 ? 's' : ''}` : ''}</p>
            </header>
            ${s.combate ? `<p class="sc-alerta peligro">${esc(s.combate)}</p>` : ''}`;

        const diagrama = `
            <div class="sc-diagrama${s.explorado ? '' : ' niebla'}" data-brillo="${esc(s.estrella)}">
                <span class="sc-estrella-grande" data-estrella-tipo="${esc(s.estrella)}" data-estrella-semilla="${s.semilla}" aria-hidden="true"></span>
                ${s.explorado
                    ? `<ol class="sc-orbitas" aria-label="Planetas en orden desde la estrella">${s.planetas.map(p => botonPlaneta(s, p)).join('')}</ol>`
                    : '<p class="sc-sin-explorar">Sin explorar: se conocen sus puntos de salto, no sus planetas.<br>Envía una flota o una sonda para verlos.</p>'}
            </div>`;

        const flotas = (s.flotas || []).map(f => `<li class="${f.dueno === 'tuyo' ? 'tuyo' : 'otro'}">
            <strong>${esc(f.nombre)}</strong>${f.dueno === 'tuyo' ? '' : ` <span class="sc-tenue">(${NOMBRE_RIVAL})</span>`}
            <span class="sc-tenue">${esc(f.donde)} · ${esc(f.postura)}</span></li>`);
        const instalaciones = (s.instalaciones || []).map(i => `<li class="sc-inst">${rombo}<span>${esc(i)}</span></li>`);
        const ubicaciones = `
            <div class="sc-ubicaciones">
                ${bloqueUbicacion('Puntos de salto', `<ul>${s.saltos.map(x => enlaceSalto(sistemas, x)).join('')}</ul>`)}
                ${bloqueUbicacion('Flotas', s.explorado ? listaOVacio(flotas, 'Ninguna a la vista.') : '<p class="sc-tenue">Sin visión.</p>')}
                ${bloqueUbicacion('Instalaciones', s.explorado ? listaOVacio(instalaciones, 'Ninguna conocida.') : '<p class="sc-tenue">Sin visión.</p>')}
            </div>`;

        raiz.innerHTML = cabecera + diagrama + ubicaciones;
        raiz.querySelectorAll('[data-planeta]').forEach(b =>
            b.addEventListener('click', () => eventos.alElegirPlaneta(b.dataset.planeta)));
        raiz.querySelectorAll('[data-ir]').forEach(b =>
            b.addEventListener('click', () => eventos.alIrASistema(b.dataset.ir)));
    }

    // ---------- Resumen del planeta ----------

    const dato = (nombre, valor) => `<div><dt>${nombre}</dt><dd>${valor}</dd></div>`;

    function bloqueNecesidades(p) {
        const sinCubrir = p.necesidades.filter(n => n.estado !== 'ok');
        const graves = sinCubrir.filter(n => n.estado === 'peligro').length;
        const aviso = !sinCubrir.length
            ? '<p class="sc-necesidades-resumen ok">Todas las necesidades cubiertas</p>'
            : `<p class="sc-necesidades-resumen ${graves ? 'peligro' : 'aviso'}">${sinCubrir.length} sin cubrir${graves ? ` · ${graves} urgente${graves > 1 ? 's' : ''}` : ''}</p>`;
        const grupos = [...new Set(p.necesidades.map(n => n.grupo))];
        return `<section class="sc-pl-bloque">
            <h4>Necesidades</h4>
            ${aviso}
            ${grupos.map(g => `<h5>${esc(g)}</h5><ul class="sc-necesidades">${p.necesidades.filter(n => n.grupo === g).map(n => `
                <li class="${n.estado}"><span class="sc-led" aria-hidden="true"></span><span>${esc(n.nombre)}</span><span class="sc-tenue">${esc(n.texto)}</span></li>`).join('')}
            </ul>`).join('')}
        </section>`;
    }

    const bloqueDistritos = p => `<section class="sc-pl-bloque">
        <h4>Distritos${p.ranuras ? ` <span class="sc-tenue">· ranuras ${p.ranuras[0]} / ${p.ranuras[1]}</span>` : ''}</h4>
        ${Object.keys(p.distritos).length ? '' : '<p class="sc-tenue">Sin datos: hace falta explorarla.</p>'}
        <ul class="sc-distritos">${Object.entries(p.distritos).map(([n, c]) =>
            `<li class="d-${n.toLowerCase().normalize('NFD').replace(/\p{M}/gu, '')}"><strong>${c}</strong> ${esc(n)}</li>`).join('')}</ul>
    </section>`;

    const bloqueLista = (titulo, items) => items && items.length ? `<section class="sc-pl-bloque">
        <h4>${titulo}</h4><ul class="sc-pl-lista">${items.map(i => `<li>${rombo}${esc(i)}</li>`).join('')}</ul>
    </section>` : '';

    function pintarPlaneta(raiz, s, p) {
        if (!p) {
            raiz.innerHTML = `<p class="sc-pl-vacio">${s.explorado
                ? 'Elige un planeta del sistema para ver su resumen.'
                : `No se conocen los planetas de ${esc(s.id)}.`}</p>`;
            return;
        }
        const tuyo = p.dueno === 'tuyo';
        const nombre = `${s.id} ${p.num}`;
        const etiqueta = tuyo ? `<span class="sc-etq">${esc(p.colonia)}</span>`
            : p.dueno === 'rival' ? `<span class="sc-etq peligro">${NOMBRE_RIVAL}</span>`
            : '<span class="sc-etq libre">Sin colonizar</span>';

        const datos = [
            dato('Tipo', `${NOMBRES_TIPO[p.tipo]} · ${esc(p.tamano)}`),
            dato('Habitabilidad', `${p.habitabilidad} %`),
            p.poblacion ? dato('Población', `${p.estimado ? '≈ ' : ''}${num(p.poblacion)}${p.capacidad ? ` <span class="sc-tenue">de ${num(p.capacidad)}</span>` : ''}`) : '',
            p.estabilidad ? dato('Estabilidad', `${p.estabilidad} %`) : '',
            p.energia !== undefined ? dato('Energía', `<span class="${p.energia >= 0 ? 'sc-ok' : 'sc-mal'}">${conSigno(p.energia)} MW</span>`) : ''
        ].join('');
        const ocupacion = p.capacidad
            ? `<div class="sc-barra" style="--valor: ${(p.poblacion / p.capacidad * 100).toFixed(1)}%" role="img"
                aria-label="Ocupación: ${num(p.poblacion)} de ${num(p.capacidad)}"></div>` : '';

        raiz.innerHTML = `
            <header class="sc-pl-cab">
                ${imagenAstro(p, 'sc-pl-img')}
                <p class="sc-pl-etiqueta">${p.esLuna ? `Luna de ${esc(s.id)} ${esc(p.de)}` : 'Planeta'} ${etiqueta}</p>
                <h3>${esc(nombre)}</h3>
            </header>
            <dl class="sc-pl-datos">${datos}</dl>
            ${ocupacion}
            ${p.nota ? `<p class="sc-alerta ${p.dueno === 'rival' ? 'info' : 'ok'}">${esc(p.nota)}</p>` : ''}
            ${p.estimado ? '<p class="sc-tenue sc-pl-estimado">Datos estimados por tu inteligencia.</p>' : ''}
            ${tuyo ? bloqueNecesidades(p) : ''}
            ${bloqueDistritos(p)}
            ${tuyo ? bloqueLista('Producción principal <span class="sc-tenue">· por día</span>', p.produccion) : bloqueLista('Yacimientos', p.yacimientos)}
            ${tuyo ? bloqueLista('Obras', p.obras) : ''}
            ${(p.lunas || []).length ? bloqueLista('Lunas', p.lunas.map(l => `${s.id} ${l.num} · ${NOMBRES_TIPO[l.tipo]}`)) : ''}
            <a class="sc-boton" href="/planeta.html#${encodeURIComponent(nombre.replace(' ', '-'))}">${tuyo ? 'Entrar al planeta' : p.esLuna ? 'Ver luna' : 'Ver planeta'} →</a>`;
        window.Miniaturas?.observar(raiz);
    }

    /** Planetas y lunas del sistema: las lunas llevan de qué planeta son (de) y valores por defecto. */
    const cuerpos = s => (s.planetas || []).flatMap(p => [p, ...(p.lunas || []).map(l => ({
        tamano: 'Luna', habitabilidad: 0, distritos: {}, ...l, de: p.num, esLuna: true
    }))]);

    // ---------- Junta las piezas ----------

    function crear(datos, el) {
        const sistemas = datos.sistemas;
        let actual = null;

        const marcar = (raiz, atributo, valor) => raiz.querySelectorAll(`[${atributo}]`).forEach(b =>
            b.setAttribute('aria-pressed', String(b.getAttribute(atributo) === valor)));

        const elegirPlaneta = num => {
            const p = cuerpos(actual).find(x => x.num === num) || null;
            marcar(el.sistema, 'data-planeta', p ? p.num : '');
            pintarPlaneta(el.planeta, actual, p);
            history.replaceState(null, '', PREFIJO + actual.id + (p ? '/' + p.num : ''));
        };

        const elegirSistema = (id, num) => {
            actual = sistemas.find(s => s.id === id) || sistemas[0];
            marcar(el.selector, 'data-sistema', actual.id);
            pintarSistema(el.sistema, sistemas, actual, { alElegirPlaneta: elegirPlaneta, alIrASistema: i => elegirSistema(i) });
            window.Miniaturas?.observar(el.sistema);
            // por defecto, tu colonia más poblada; si no hay, el primer planeta
            const planetas = actual.planetas || [];
            const masPoblada = planetas.filter(p => p.dueno === 'tuyo').sort((x, y) => y.poblacion - x.poblacion)[0];
            const inicial = cuerpos(actual).find(p => p.num === num) || masPoblada || planetas[0];
            elegirPlaneta(inicial ? inicial.num : '');
        };

        pintarBalance(el.balance, datos.balance);
        pintarSelector(el.selector, sistemas, id => elegirSistema(id));
        window.Miniaturas?.observar(el.selector);

        const [id, num] = decodeURIComponent(location.hash.startsWith(PREFIJO) ? location.hash.slice(PREFIJO.length) : '').split('/');
        elegirSistema(id || (sistemas.find(s => s.natal) || sistemas[0]).id, num);
        return { elegirSistema, elegirPlaneta };
    }

    window.SectorVista = { crear };
})();
