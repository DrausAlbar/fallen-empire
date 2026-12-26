// Miniaturas de astros en la página, generadas una vez con static/js/astros.js:
//   data-planeta-tipo + data-planeta-semilla → planeta;  data-estrella-tipo + data-estrella-semilla → estrella.
// Cada una se genera cuando su elemento se ve (IntersectionObserver), de una en una y en los ratos libres, y se guarda
// para las siguientes páginas (js/imagenes-guardadas.js). El elemento recibe la imagen en la variable CSS
// --astro-img y la clase con-imagen. Sin WebGL se queda como está (el CSS pone un dibujo de reserva).
// Lo que una página pinta después de cargar se añade con Miniaturas.observar(raiz).
(() => {
    if (typeof Astros === 'undefined') return;
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    const poner = async (el, p) => {
        el.classList.add('con-imagen');   // antes de medir: la clase puede cambiar el tamaño
        const px = ImagenesGuardadas.medida((el.clientWidth || 230) * dpr * 1.5);
        el.classList.remove('con-imagen');   // hasta que llega la imagen, el dibujo de reserva
        const url = `url("${await Astros.imagen(p, Math.min(px, 1024), 3)}")`;
        el.classList.add('con-imagen');
        el.style.setProperty('--astro-img', url);
        el.style.setProperty('--planeta-img', url);   // nombre antiguo, usado por colonias-lista.css
    };
    const parametrosDe = el => el.dataset.planetaTipo
        ? PlanetaMotor.parametros(el.dataset.planetaTipo, Number(el.dataset.planetaSemilla) || 0)
        : PlanetaMotor.parametrosEstrella(el.dataset.estrellaTipo, Number(el.dataset.estrellaSemilla) || 0);
    let sin3d = false;
    const vistos = new WeakSet();   // elementos con su imagen ya pedida
    const generar = async el => {
        if (sin3d || vistos.has(el)) return;
        vistos.add(el);
        try {
            await poner(el, parametrosDe(el));
        } catch (e) {
            sin3d = true;
            console.warn('Miniaturas de astros sin 3D:', e.message);
        }
    };

    // Cada miniatura se genera cuando su elemento se ve (no antes): así se mide bien aunque esté en una pestaña o un
    // bloque oculto al cargar, y las páginas largas no generan de golpe lo que no se ve.
    const SELECTOR = '[data-planeta-tipo], [data-estrella-tipo]';
    const vigia = 'IntersectionObserver' in window
        ? new IntersectionObserver(entradas => entradas.forEach(e => {
            if (!e.isIntersecting) return;
            vigia.unobserve(e.target);
            generar(e.target);
        }), { rootMargin: '200px' })
        : null;
    const observar = (raiz = document) => {
        const elementos = [...raiz.querySelectorAll(SELECTOR)];
        if (raiz.matches?.(SELECTOR)) elementos.push(raiz);
        elementos.filter(el => !el.classList.contains('con-imagen'))
            .forEach(el => (vigia ? vigia.observe(el) : generar(el)));
    };
    window.Miniaturas = { observar };
    observar();
})();
