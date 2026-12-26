// Panel de pruebas de la maqueta (no va al juego): set de adornos, color del tema e imagen del banner. Guarda lo
// elegido en localStorage para que siga igual al recargar tras editar un archivo.
(() => {
    const SETS = ['imperial', 'industrial', 'cientifico', 'militar'];
    // los temas del perfil de la web (copiados de player/WebProfile.THEMES, mismo orden)
    const TEMAS = [
        ['Cielo', '#38BDF8', '#0F172A'], ['Esmeralda', '#34D399', '#0A1A15'], ['Ámbar', '#FBBF24', '#19130A'],
        ['Rosa', '#F472B6', '#1B0F17'], ['Violeta', '#A78BFA', '#130F24'], ['Coral', '#FB7185', '#1C0D11'],
        ['Océano', '#22D3EE', '#04161C'], ['Volcán', '#FB923C', '#180A05'], ['Lima', '#A3E635', '#0D1407'],
        ['Medianoche', '#818CF8', '#07080F'], ['Grafito', '#E2E8F0', '#121315'],
    ];
    // colores que se derivan del tema (fe-ornaments.css), para verlos de un vistazo
    const PALETA = [
        ['orn', 'Acento'], ['orn-claro', 'Acento claro'], ['orn-oscuro', 'Acento oscuro'],
        ['orn-2', 'Acento 2 (vecino)'], ['orn-3', 'Acento 3 (opuesto)'],
        ['orn-superficie', 'Superficie'], ['orn-superficie-alta', 'Superficie alta'],
        ['orn-texto', 'Texto'], ['orn-texto-fuerte', 'Texto fuerte'],
        ['orn-ok', 'Bien'], ['orn-aviso', 'Aviso'], ['orn-peligro', 'Peligro'], ['orn-info', 'Información'],
        ['rec-creditos', 'Créditos'], ['rec-investigacion', 'Investigación'],
        ['rec-politico', 'Control político'], ['rec-diplomatico', 'Influencia diplomática'],
        ['tier-0', 'Tier 0 · Infraestructura'], ['tier-1', 'Tier 1 · Materias primas'],
        ['tier-2', 'Tier 2 · Refinados'], ['tier-3', 'Tier 3 · Componentes'],
        ['tier-4', 'Tier 4 · Manufacturados'],
    ];
    const CLAVE = 'fe-maqueta';
    const estado = Object.assign({ set: 'imperial', acento: TEMAS[2][1], base: TEMAS[2][2] },
        JSON.parse(localStorage.getItem(CLAVE) || '{}'));
    const guardar = () => localStorage.setItem(CLAVE, JSON.stringify(estado));
    const raiz = document.documentElement;
    const fondo = document.getElementById('cw-banner-fondo');

    // el set de las máscaras es la clase de <body>; el de las piezas fijas, la carpeta del sprite en cada <use>
    function aplicarSet(set) {
        SETS.forEach(s => document.body.classList.remove('orn-' + s));
        document.body.classList.add('orn-' + set);
        document.querySelectorAll('use').forEach(u => u.setAttribute('href',
            u.getAttribute('href').replace(/\/ornaments\/[\w-]+\//, `/ornaments/${set}/`)));
        estado.set = set;
    }

    function aplicarTema(acento, base) {
        raiz.style.setProperty('--mg-accent', acento);
        raiz.style.setProperty('--mg-base', base);
        Object.assign(estado, { acento, base });
    }

    function aplicarImagen(url) {
        if (!fondo) return;
        fondo.classList.toggle('con-imagen', !!url);
        fondo.style.setProperty('--cw-banner-img', url ? `url("${url}")` : '');
    }

    const panel = document.createElement('aside');
    panel.className = 'mq-panel';
    panel.innerHTML = `
        <button type="button" class="mq-plegar" title="Plegar">Maqueta ▾</button>
        <div class="mq-cuerpo">
            <label>Set de adornos
                <select class="mq-set">${SETS.map(s => `<option>${s}</option>`).join('')}</select></label>
            <div class="mq-fila">Tema de la web</div>
            <div class="mq-fila mq-temas">${TEMAS.map(([n, a, b]) =>
                `<button type="button" class="mq-tema" title="${n}" data-a="${a}" data-b="${b}" style="background:${a}"></button>`).join('')}</div>
            <label>Acento <input type="color" class="mq-acento"></label>
            <div>Paleta derivada
                <div class="mq-paleta">${PALETA.map(([v, n]) =>
                    `<span title="${n} (--${v})" style="background:var(--${v})"></span>`).join('')}</div>
            </div>
            ${document.querySelector('.cw-lugar') ? `<label>Lugar de la cabecera
                <select class="mq-lugar">${[...document.querySelectorAll('.cw-lugar')].map(l =>
                    `<option>${l.dataset.lugar}</option>`).join('')}</select></label>` : ''}
            <label>Imagen del banner <input type="file" accept="image/*" class="mq-imagen"></label>
            <button type="button" class="mq-quitar">Quitar imagen</button>
        </div>`;
    document.body.append(panel);

    const $ = sel => panel.querySelector(sel);
    $('.mq-set').value = estado.set;
    $('.mq-acento').value = estado.acento.toLowerCase();
    $('.mq-set').addEventListener('change', e => { aplicarSet(e.target.value); guardar(); });
    panel.querySelectorAll('.mq-tema').forEach(b => b.addEventListener('click', () => {
        aplicarTema(b.dataset.a, b.dataset.b);
        $('.mq-acento').value = b.dataset.a.toLowerCase();
        guardar();
    }));
    $('.mq-acento').addEventListener('input', e => { aplicarTema(e.target.value, estado.base); guardar(); });
    // la imagen no se guarda: es un archivo local del navegador y se pierde al recargar
    $('.mq-imagen').addEventListener('change', e => {
        const archivo = e.target.files[0];
        if (archivo) aplicarImagen(URL.createObjectURL(archivo));
    });
    $('.mq-quitar').addEventListener('click', () => { aplicarImagen(null); $('.mq-imagen').value = ''; });
    // qué lugar se ve a la derecha de la cabecera (en el juego lo decide la página)
    $('.mq-lugar')?.addEventListener('change', e => {
        document.querySelectorAll('.cw-lugar').forEach(l => { l.hidden = l.dataset.lugar !== e.target.value; });
    });
    $('.mq-plegar').addEventListener('click', () => panel.classList.toggle('plegado'));

    aplicarSet(estado.set);
    aplicarTema(estado.acento, estado.base);
})();
