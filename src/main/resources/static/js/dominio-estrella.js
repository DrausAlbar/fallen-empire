// Tarjeta de la estrella en las páginas Sectores y Sistemas (misma idea y estilos que la tarjeta del planeta de la página del
// sector, css/sector.css). Muestra el sistema elegido: se elige pulsando su franja (o Intro / espacio con el foco);
// el botón de la tarjeta lleva a su página. Lee los datos de la propia fila:
//   <li class="dr-sistema" data-control="tuyo|OtroJugador|…" data-saltos="A-05, A-15, I-23 (Sector 9)"
//       data-estrella-nombre="Amarilla" tabindex="0">  con dentro .dr-estrella (data-estrella-tipo/-semilla),
//       .dr-sistema-nombre (data-enlace: su página, si la tiene; data-enlace-texto: el texto del botón) y los planetas.
//       Fuera de un .dr-sector, su sector va en data-sector.
//   DominioEstrella.crear(tarjeta, contenedor); la tarjeta puede llevar data-energia-max (la estrella más fuerte del
//   catálogo, escala de la barra). El rombo de las listas se copia de uno de la página (set y ruta del juego).
(() => {
    /** Datos fijos de cada tipo de estrella del catálogo: clase espectral, temperatura y una descripción corta. */
    const ESTRELLAS = {
        'enana-roja':   { nombre: 'Enana roja', clase: 'M V', temperatura: 3200,
            texto: 'Tenue y longeva. Poca energía solar: las colonias necesitan más plantas eléctricas.' },
        'naranja':      { nombre: 'Estrella naranja', clase: 'K V', temperatura: 4500,
            texto: 'Estable y algo más fría que una amarilla. Buena para colonias de larga vida.' },
        'amarilla':     { nombre: 'Estrella amarilla', clase: 'G V', temperatura: 5800,
            texto: 'Estable y equilibrada: es la referencia de la energía solar (100 %).' },
        'blanca':       { nombre: 'Estrella blanca', clase: 'A V', temperatura: 8500,
            texto: 'Caliente y brillante. Más energía solar que una amarilla.' },
        'gigante-azul': { nombre: 'Gigante azul', clase: 'B III', temperatura: 22000,
            texto: 'Enorme y muy caliente. La mayor energía solar, con radiación intensa.' },
        'gigante-roja': { nombre: 'Gigante roja', clase: 'M III', temperatura: 3500,
            texto: 'Hinchada al final de su vida. Energía algo por debajo de la referencia.' },
        'enana-blanca': { nombre: 'Enana blanca', clase: 'D', temperatura: 9000,
            texto: 'Resto pequeño y denso de una estrella muerta. Muy poca energía solar.' },
        'pulsar':       { nombre: 'Púlsar', clase: 'Neutrones', temperatura: null,
            texto: 'Estrella de neutrones que gira y barre el sistema con haces de radiación.' }
    };
    /** Energía solar máxima del catálogo (gigante azul) si la tarjeta no la trae en data-energia-max. */
    const ENERGIA_MAX = 160;
    const NOMBRE_TUYO = 'tuyo';

    const esc = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]);
    const miles = n => n >= 10000 ? n.toLocaleString('es-ES').replace(/\./g, '\u202f') : String(n);
    // el rombo de los adornos, copiado de uno de la página: así sale del set y de la ruta que use la página
    const rombo = () => document.querySelector('svg.orn-rombo')?.outerHTML || '';
    const dato = (nombre, valor) => `<div><dt>${nombre}</dt><dd>${valor}</dd></div>`;

    /** Lo que la tarjeta necesita, sacado de la fila del sistema. */
    function leerFila(li) {
        const estrella = li.querySelector('.dr-estrella');
        const tipo = estrella.dataset.estrellaTipo;
        const energia = Number((li.querySelector('.dr-sistema-tipo').textContent.match(/(\d+)\s*%/) || [])[1]) || 0;
        const planetas = [...li.querySelectorAll('.dr-planeta')];
        const nombre = li.querySelector('.dr-sistema-nombre');
        return {
            nombre: nombre.textContent.trim(),
            tipo, semilla: estrella.dataset.estrellaSemilla, energia,
            tipoNombre: li.dataset.estrellaNombre || '',
            sector: li.closest('.dr-sector')?.querySelector('h4')?.textContent.trim() || li.dataset.sector || '',
            explorado: !li.querySelector('.dr-sin-explorar'),
            planetas: planetas.length,
            tuyas: planetas.filter(p => p.classList.contains('tuyo')).map(p => p.querySelector('.dr-planeta-dueno').textContent),
            ajenas: planetas.filter(p => p.classList.contains('otro')).length,
            control: li.dataset.control || '',
            saltos: (li.dataset.saltos || '').split(',').map(s => s.trim()).filter(Boolean),
            enlace: nombre.dataset.enlace || null,
            enlaceTexto: nombre.dataset.enlaceTexto || 'Ver el sistema en su sector'
        };
    }

    function pintar(tarjeta, s) {
        const e = ESTRELLAS[s.tipo] || { nombre: s.tipo, clase: '—', temperatura: null, texto: '' };
        const energiaMax = Number(tarjeta.dataset.energiaMax) || ENERGIA_MAX;
        const control = s.control === NOMBRE_TUYO ? 'Tu dominio'
            : s.control ? `<span class="sc-mal">${esc(s.control)}</span>` : 'Nadie';
        const etiqueta = s.control === NOMBRE_TUYO ? '<span class="sc-etq">Tuyo</span>'
            : s.control ? '<span class="sc-etq peligro">Ajeno</span>' : '<span class="sc-etq libre">Sin dueño</span>';
        const colonias = s.tuyas.length || s.ajenas
            ? [s.tuyas.length ? `${s.tuyas.map(esc).join(', ')}` : '', s.ajenas ? `${s.ajenas} de otro jugador` : '']
                .filter(Boolean).join(' · ')
            : 'Ninguna';

        tarjeta.innerHTML = `
            <header class="sc-pl-cab">
                <span class="sc-pl-img de-estrella" data-estrella-tipo="${esc(s.tipo)}" data-estrella-semilla="${esc(s.semilla)}" aria-hidden="true"></span>
                <p class="sc-pl-etiqueta">Estrella ${etiqueta}</p>
                <h3>${esc(s.nombre)}</h3>
            </header>
            <p class="de-texto">${esc(e.texto)}</p>
            <dl class="sc-pl-datos">
                ${dato('Tipo', esc(s.tipoNombre || e.nombre))}
                ${dato('Clase', esc(e.clase))}
                ${dato('Temperatura', e.temperatura ? `${miles(e.temperatura)} K` : '—')}
                ${dato('Energía solar', `${s.energia} %`)}
            </dl>
            <div class="sc-barra" style="--valor: ${Math.min(100, s.energia / energiaMax * 100).toFixed(1)}%" role="img"
                aria-label="Energía solar ${s.energia} % (máximo del catálogo ${energiaMax} %)"></div>
            <p class="sc-tenue de-nota">Las plantas eléctricas y el distrito orbital de sus colonias rinden al ${s.energia} %.</p>

            <section class="sc-pl-bloque">
                <h4>Sistema</h4>
                <dl class="sc-pl-datos">
                    ${dato('Sector', esc(s.sector))}
                    ${dato('Controla', control)}
                    ${dato('Planetas', s.explorado ? String(s.planetas) : '<span class="sc-tenue">Sin visión</span>')}
                    ${dato('Colonias', colonias)}
                </dl>
            </section>
            ${s.saltos.length ? `<section class="sc-pl-bloque">
                <h4>Puntos de salto</h4>
                <ul class="sc-pl-lista">${s.saltos.map(x => `<li>${rombo()}${esc(x)}</li>`).join('')}</ul>
            </section>` : ''}
            ${s.enlace
                ? `<a class="sc-boton" href="${esc(s.enlace)}">${esc(s.enlaceTexto)} →</a>`
                : ''}`;
        window.Miniaturas?.observar(tarjeta);
    }

    function crear(tarjeta, contenedor) {
        const filas = [...contenedor.querySelectorAll('.dr-sistema')];
        if (!filas.length) return;
        let actual = null;
        const mostrar = li => {
            if (li === actual) return;
            actual = li;
            filas.forEach(f => {
                f.classList.toggle('senalado', f === li);
                f.setAttribute('aria-pressed', String(f === li));
            });
            pintar(tarjeta, leerFila(li));
        };
        filas.forEach(li => {
            li.setAttribute('aria-pressed', 'false');
            li.setAttribute('role', 'button');
            li.addEventListener('click', () => mostrar(li));
            li.addEventListener('keydown', e => {
                if (e.key !== 'Enter' && e.key !== ' ') return;
                e.preventDefault();
                mostrar(li);
            });
        });
        mostrar(filas[0]);
    }

    window.DominioEstrella = { crear };
})();
