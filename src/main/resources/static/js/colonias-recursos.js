// Categorías de recursos de la web de colonias (.cw-cats, estilos en css/colonias-web.css): cada botón abre una
// tarjeta flotante con la suma de esos recursos en todo el dominio. Solo una abierta a la vez. Se cierra con el
// mismo botón, con su ×, con Escape o con un clic fuera.
(() => {
    const zona = document.querySelector('.cw-cats');
    if (!zona) return;
    const botones = [...zona.querySelectorAll('.cw-cat-btn')];
    const panel = boton => document.getElementById(boton.getAttribute('aria-controls'));
    const abierto = () => botones.find(b => b.getAttribute('aria-expanded') === 'true');

    function poner(boton, abrir) {
        boton.setAttribute('aria-expanded', String(abrir));
        panel(boton).hidden = !abrir;
    }

    function cerrar(devolverFoco) {
        const boton = abierto();
        if (!boton) return;
        poner(boton, false);
        if (devolverFoco) boton.focus();
    }

    botones.forEach(boton => boton.addEventListener('click', () => {
        const abrir = boton.getAttribute('aria-expanded') !== 'true';
        botones.forEach(otro => poner(otro, false));
        if (abrir) poner(boton, true);
    }));

    zona.querySelectorAll('.cw-cat-cerrar').forEach(x => x.addEventListener('click', () => cerrar(true)));

    document.addEventListener('keydown', e => { if (e.key === 'Escape') cerrar(true); });
    document.addEventListener('click', e => { if (!zona.contains(e.target)) cerrar(false); });
})();
