// Controles del generador de planetas y estrellas de la maqueta (planetas.html): selector de modo, visor vivo que se
// puede girar arrastrando, un control por capa o rasgo y galería de miniaturas. El motor está en
// static/js/planeta-3d.js. Cada modo guarda sus propios valores, así que al volver a uno se recupera lo que había.
(() => {
    const { Motor, TIPOS, ESTRELLAS, parametros, parametrosEstrella, instantanea } = PlanetaMotor;
    const lienzo = document.getElementById('pl-lienzo');
    const formulario = document.getElementById('pl-controles');
    const galeria = document.getElementById('pl-galeria');

    let motor;
    try {
        motor = new Motor(lienzo);
    } catch (e) {
        lienzo.replaceWith(Object.assign(document.createElement('p'), { textContent: 'No se pudo iniciar el 3D: ' + e.message }));
        return;
    }

    const azar = () => Math.floor(Math.random() * 100000);
    let modo = 'planeta';
    const valores = { planeta: parametros('continental', 1234), estrella: parametrosEstrella('amarilla', 12) };
    let p = valores.planeta;

    const listaEstrellas = Object.entries(ESTRELLAS).map(([k, e]) => [k, e.nombre]);

    // --- controles: [clave, etiqueta, tipo, extra]; sin etiqueta = encabezado de grupo ---
    const CONTROLES_PLANETA = [
        ['Planeta'],
        ['tipo', 'Tipo', 'lista', Object.entries(TIPOS).map(([k, t]) => [k, t.nombre])],
        ['semilla', 'Semilla', 'semilla'],
        ['estrella', 'Estrella', 'lista', listaEstrellas],
        ['Superficie'],
        ['nivelMar', 'Nivel del mar', 'barra'],
        ['polos', 'Polos', 'barra'],
        ['crateres', 'Cráteres', 'barra'],
        ['dunas', 'Dunas', 'barra'],
        ['lava', 'Lava', 'barra'],
        ['luces', 'Ciudades', 'barra'],
        ['Cielo'],
        ['nubes', 'Nubes', 'barra'],
        ['nubesColor', 'Color nubes', 'color'],
        ['atmGrosor', 'Atmósfera', 'barra'],
        ['atmColor', 'Color atmósfera', 'color'],
        ['Órbita'],
        ['anillos', 'Anillos', 'casilla'],
        ['apertura', 'Apertura', 'barra'],
        ['inclinacion', 'Inclinación', 'barra'],
        ['velocidad', 'Giro', 'barra', 0.5],
    ];
    const CONTROLES_ESTRELLA = [
        ['Estrella'],
        ['estrella', 'Tipo', 'lista', listaEstrellas],
        ['semilla', 'Semilla', 'semilla'],
        ['color', 'Color', 'color'],
        ['tamano', 'Tamaño', 'barra', 0.6],
        ['Superficie'],
        ['granulado', 'Granulado', 'barra'],
        ['manchas', 'Manchas', 'barra'],
        ['Corona'],
        ['corona', 'Alcance', 'barra'],
        ['rayos', 'Rayos', 'barra'],
        ['haces', 'Haces (púlsar)', 'barra'],
        ['velocidad', 'Movimiento', 'barra'],
    ];

    // Selector de modo, encima de los controles.
    function selectorModo() {
        const campo = document.createElement('label');
        campo.className = 'pl-campo pl-modo';
        campo.append(Object.assign(document.createElement('span'), { textContent: 'Generar' }));
        const control = document.createElement('select');
        control.append(new Option('Planeta', 'planeta'), new Option('Estrella', 'estrella'));
        control.value = modo;
        control.addEventListener('change', () => cambiarModo(control.value));
        campo.append(control);
        return campo;
    }

    function cambiarModo(nuevo) {
        modo = nuevo;
        p = valores[modo];
        lienzo.setAttribute('aria-label', modo === 'estrella' ? 'Estrella generada' : 'Planeta generado');
        document.querySelector('.pl-pista').hidden = modo === 'estrella';   // la estrella no se gira a mano
        construir();
        tanda();
    }

    function construir() {
        formulario.innerHTML = '';
        formulario.append(selectorModo());
        (modo === 'estrella' ? CONTROLES_ESTRELLA : CONTROLES_PLANETA).forEach(([clave, etiqueta, tipo, extra]) => {
            if (!etiqueta) {
                formulario.append(Object.assign(document.createElement('h3'), { textContent: clave }));
                return;
            }
            const campo = document.createElement('label');
            campo.className = 'pl-campo';
            campo.append(Object.assign(document.createElement('span'), { textContent: etiqueta }));
            let control;
            if (tipo === 'lista') {
                control = document.createElement('select');
                extra.forEach(([v, n]) => control.append(new Option(n, v)));
                control.value = p[clave];
                control.addEventListener('change', () => {
                    if (clave === 'tipo') {
                        // al cambiar de tipo, los valores de partida de ese tipo (se conservan semilla y estrella)
                        p = valores.planeta = Object.assign(parametros(control.value, p.semilla), { estrella: p.estrella });
                        construir();
                    } else if (clave === 'estrella' && modo === 'estrella') {
                        // en el modo estrella, el tipo trae sus valores de partida (se conserva la semilla)
                        p = valores.estrella = parametrosEstrella(control.value, p.semilla);
                        construir();
                    } else {
                        p[clave] = control.value;
                    }
                });
                campo.append(control);
            } else if (tipo === 'semilla') {
                const caja = document.createElement('span');
                caja.className = 'pl-semilla';
                control = Object.assign(document.createElement('input'), { type: 'number', value: p.semilla });
                control.addEventListener('input', () => { p.semilla = Number(control.value) || 0; });
                const otra = Object.assign(document.createElement('button'), { type: 'button', textContent: 'Otra' });
                otra.addEventListener('click', () => { p.semilla = azar(); control.value = p.semilla; });
                caja.append(control, otra);
                campo.append(caja);
            } else if (tipo === 'barra') {
                const max = extra || 1;
                control = Object.assign(document.createElement('input'), { type: 'range', min: 0, max, step: max / 100, value: p[clave] });
                const salida = document.createElement('output');
                const mostrar = () => { salida.textContent = Math.round(p[clave] / max * 100); };
                control.addEventListener('input', () => { p[clave] = Number(control.value); mostrar(); });
                mostrar();
                campo.append(control, salida);
            } else if (tipo === 'color') {
                control = Object.assign(document.createElement('input'), { type: 'color', value: p[clave] });
                control.addEventListener('input', () => { p[clave] = control.value; });
                campo.append(control);
            } else if (tipo === 'casilla') {
                control = Object.assign(document.createElement('input'), { type: 'checkbox', checked: p[clave] });
                control.addEventListener('change', () => { p[clave] = control.checked; });
                campo.append(control);
            }
            formulario.append(campo);
        });
    }

    // --- visor: animación y giro a mano ---
    let giroMano = 0, arrastre = null;
    lienzo.addEventListener('pointerdown', e => { arrastre = e.clientX; lienzo.setPointerCapture(e.pointerId); });
    lienzo.addEventListener('pointermove', e => {
        if (arrastre === null) return;
        giroMano += (e.clientX - arrastre) * 0.01;
        arrastre = e.clientX;
    });
    lienzo.addEventListener('pointerup', () => { arrastre = null; });

    const quieto = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    const inicio = performance.now();
    function cuadro(ahora) {
        motor.ajustar();
        motor.dibujar(p, quieto ? 0 : (ahora - inicio) / 1000, giroMano);
        requestAnimationFrame(cuadro);
    }

    // --- galería: dos de cada tipo (planetas o estrellas, según el modo), cada uno con su semilla ---
    function tanda() {
        galeria.innerHTML = '';
        const tipos = modo === 'estrella' ? ESTRELLAS : TIPOS;
        const crear = modo === 'estrella' ? parametrosEstrella : parametros;
        Object.entries(tipos).forEach(([tipo, t]) => {
            for (let i = 0; i < 2; i++) {
                const pm = crear(tipo, azar());
                const boton = document.createElement('button');
                boton.type = 'button';
                boton.className = 'pl-mini';
                boton.innerHTML = `<img alt="" src="${instantanea(pm, 224, 3)}"><span>${t.nombre}</span><small>semilla ${pm.semilla}</small>`;
                boton.addEventListener('click', () => {
                    p = valores[modo] = pm;
                    construir();
                    window.scrollTo({ top: 0, behavior: 'smooth' });
                });
                galeria.append(boton);
            }
        });
    }

    document.getElementById('pl-tanda').addEventListener('click', tanda);
    construir();
    tanda();
    requestAnimationFrame(cuadro);
})();
