// Construir en un espacio libre de un distrito: al pulsar su parcela (<button data-parcela>) sale encima el menú de su
// distrito (<template data-menu-construir>, uno por yacimiento que tengan sus espacios y otro para los demás; el de cada
// parcela, en data-menu) con las categorías; al elegir una, sus edificios. Cada edificio
// es un botón de enviar del formulario del menú. Solo hay un menú abierto. Escape vuelve a las categorías y luego cierra.
(() => {
    const TITULO = 'Construir';
    let abierto = null;   // { menu, parcela, categoria }

    function abrir(parcela) {
        cerrar();
        const plantilla = [...parcela.closest('[data-distrito]').querySelectorAll('template[data-menu-construir]')]
            .find(t => t.dataset.menuConstruir === parcela.dataset.menu);
        if (!plantilla) return;
        const menu = document.importNode(plantilla.content, true).querySelector('form');
        menu.elements.slot.value = parcela.dataset.ranura;
        parcela.after(menu);
        parcela.inert = true;
        abierto = { menu, parcela, categoria: null };
        menu.querySelector('[data-categoria]').focus({ preventScroll: true });
        parcela.parentElement.scrollIntoView({ block: 'nearest' });
    }

    function cerrar(conFoco = false) {
        if (!abierto) return;
        const { menu, parcela } = abierto;
        abierto = null;
        menu.remove();
        parcela.inert = false;
        if (conFoco) parcela.focus({ preventScroll: true });
    }

    /** Enseña los edificios de una categoría (su botón) o, sin ella, las categorías. */
    function mostrar(boton) {
        const { menu } = abierto;
        const codigo = boton?.dataset.categoria;
        menu.querySelector('[data-categorias]').hidden = !!boton;
        menu.querySelectorAll('[data-edificios]').forEach(l => {
            l.hidden = l.dataset.edificios !== codigo;
        });
        menu.querySelector('[data-titulo]').textContent = boton ? boton.dataset.nombre : TITULO;
        const volver = menu.querySelector('[data-volver]');
        volver.hidden = !boton;
        (boton ? volver : abierto.categoria)?.focus({ preventScroll: true });
        abierto.categoria = boton || null;
    }

    document.addEventListener('click', e => {
        const parcela = e.target.closest('[data-parcela]');
        if (parcela) {
            abrir(parcela);
            return;
        }
        if (!abierto) return;
        if (!abierto.menu.contains(e.target)) {
            cerrar();
            return;
        }
        const boton = e.target.closest('button');
        if (!boton) return;
        if (boton.dataset.categoria) mostrar(boton);
        else if ('volver' in boton.dataset) mostrar(null);
        else if ('cerrar' in boton.dataset) cerrar(true);
    });

    document.addEventListener('keydown', e => {
        if (e.key !== 'Escape' || !abierto) return;
        if (abierto.categoria) mostrar(null);
        else cerrar(true);
    });
})();
