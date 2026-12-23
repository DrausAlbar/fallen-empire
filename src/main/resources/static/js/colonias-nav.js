// Menús desplegables de la barra de enlaces de la web de colonias (.cw-menu, estilos en css/colonias-web.css).
// Se abren con clic, o con flecha abajo desde el botón; solo uno a la vez. Se cierran con Escape, con un clic
// fuera, al sacar el foco del menú o al abrir otro.
(() => {
    const menus = [...document.querySelectorAll('.cw-menu')];
    const boton = menu => menu.querySelector('.cw-menu-btn');
    const enlaces = menu => [...menu.querySelectorAll('.cw-menu-lista a')];

    function cerrar(menu, devolverFoco) {
        if (!menu.classList.contains('abierto')) return;
        menu.classList.remove('abierto');
        boton(menu).setAttribute('aria-expanded', 'false');
        if (devolverFoco) boton(menu).focus();
    }

    function abrir(menu) {
        menus.forEach(otro => { if (otro !== menu) cerrar(otro); });
        menu.classList.add('abierto');
        boton(menu).setAttribute('aria-expanded', 'true');
    }

    // flechas arriba y abajo para moverse por los enlaces abiertos
    function mover(menu, paso) {
        const lista = enlaces(menu);
        const actual = lista.indexOf(document.activeElement);
        lista[(actual + paso + lista.length) % lista.length]?.focus();
    }

    menus.forEach(menu => {
        boton(menu).addEventListener('click', () =>
            menu.classList.contains('abierto') ? cerrar(menu) : abrir(menu));

        menu.addEventListener('keydown', e => {
            if (e.key === 'Escape') {
                cerrar(menu, true);
            } else if (e.key === 'ArrowDown') {
                e.preventDefault();
                abrir(menu);
                mover(menu, 1);
            } else if (e.key === 'ArrowUp' && menu.classList.contains('abierto')) {
                e.preventDefault();
                mover(menu, -1);
            }
        });

        menu.addEventListener('focusout', e => {
            if (e.relatedTarget && !menu.contains(e.relatedTarget)) cerrar(menu);
        });
    });

    document.addEventListener('click', e => {
        menus.forEach(menu => { if (!menu.contains(e.target)) cerrar(menu); });
    });
})();
