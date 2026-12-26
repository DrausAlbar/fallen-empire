// Pestañas de la web de colonias: cada .cw-pestanas[role=tablist] tiene botones role="tab" con aria-controls; al
// elegir uno se ve su sección (role="tabpanel") y se ocultan las demás. Teclado: flechas izquierda/derecha, Inicio y
// Fin. La pestaña elegida queda en la dirección (#ver-<id de su sección>), así que se puede enlazar y se conserva al
// recargar; el prefijo evita que el navegador salte hasta la sección al abrir la página.
(() => {
    const PREFIJO = '#ver-';

    function seccionDe(pestana) {
        return document.getElementById(pestana.getAttribute('aria-controls'));
    }

    function elegir(grupo, pestana, conFoco) {
        grupo.querySelectorAll('[role="tab"]').forEach(p => {
            const activa = p === pestana;
            p.setAttribute('aria-selected', String(activa));
            p.tabIndex = activa ? 0 : -1;
            const seccion = seccionDe(p);
            if (seccion) seccion.hidden = !activa;
        });
        if (conFoco) pestana.focus();
        history.replaceState(null, '', PREFIJO + pestana.getAttribute('aria-controls'));
    }

    document.querySelectorAll('.cw-pestanas[role="tablist"]').forEach(grupo => {
        const pestanas = [...grupo.querySelectorAll('[role="tab"]')];
        if (!pestanas.length) return;

        grupo.addEventListener('click', e => {
            const pestana = e.target.closest('[role="tab"]');
            if (pestana && grupo.contains(pestana)) elegir(grupo, pestana, false);
        });

        grupo.addEventListener('keydown', e => {
            const i = pestanas.indexOf(document.activeElement);
            if (i < 0) return;
            const destino = {
                ArrowRight: pestanas[(i + 1) % pestanas.length],
                ArrowLeft: pestanas[(i - 1 + pestanas.length) % pestanas.length],
                Home: pestanas[0],
                End: pestanas[pestanas.length - 1],
            }[e.key];
            if (!destino) return;
            e.preventDefault();
            elegir(grupo, destino, true);
        });

        // al cargar: la de la dirección si es de este grupo; si no, la marcada en el HTML (o la primera)
        const pedida = pestanas.find(p => PREFIJO + p.getAttribute('aria-controls') === location.hash);
        const inicial = pedida || pestanas.find(p => p.getAttribute('aria-selected') === 'true') || pestanas[0];
        pestanas.forEach(p => {
            const activa = p === inicial;
            p.setAttribute('aria-selected', String(activa));
            p.tabIndex = activa ? 0 : -1;
            const seccion = seccionDe(p);
            if (seccion) seccion.hidden = !activa;
        });

        // un enlace de la propia página a otra pestaña (href="#ver-<id>")
        window.addEventListener('hashchange', () => {
            const otra = pestanas.find(p => PREFIJO + p.getAttribute('aria-controls') === location.hash);
            if (otra) elegir(grupo, otra, false);
        });
    });
})();
