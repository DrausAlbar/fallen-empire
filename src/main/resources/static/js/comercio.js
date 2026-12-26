// Comercio de una colonia: dice lo que cuesta o da la operación y lo más que se puede mover (el sitio o lo guardado, la
// capacidad de la ruta y, al comprar, los créditos). Cada recurso trae su precio y su máximo (data-precio, data-max).
// Las cuentas son las de MarketRules (compra hacia arriba, venta hacia abajo); quien decide es el servidor.
(() => {
    const RESTO = 1e-9;
    const miles = n => n >= 10000 ? n.toLocaleString('es-ES').replace(/\./g, '\u00a0') : String(n); // como DomainText

    document.querySelectorAll('form[data-comercio]').forEach(form => {
        const compra = form.dataset.comercio === 'compra';
        const { resource, amount } = form.elements;
        const cuenta = form.querySelector('.cm-cuenta');
        const boton = form.querySelector('[data-maximo]');
        const creditos = compra ? Number(form.dataset.creditos) : Infinity;

        const elegido = () => {
            const o = resource.selectedOptions[0];
            return { nombre: o.text.split(' · ')[0], precio: Number(o.dataset.precio), max: Number(o.dataset.max) };
        };
        const total = (n, precio) => compra ? Math.ceil(n * precio - RESTO) : Math.floor(n * precio + RESTO);

        /** Lo más que se puede encargar: 0 si no hay sitio, mercancía o créditos. */
        function maximo({ precio, max }) {
            const pagable = precio > 0 ? Math.floor(Math.max(0, creditos) / precio + RESTO) : max;
            return Math.min(max, pagable, Number(form.dataset.capacidad));
        }

        function problema(e, n) {
            if (compra && e.max <= 0) return `No hay sitio libre para ${e.nombre}: asígnale espacio en el almacén.`;
            if (!Number.isInteger(n) || n < 1) return 'Elige una cantidad entera.';
            if (n > Number(form.dataset.capacidad)) return `Una ruta lleva hasta ${form.dataset.capacidad}.`;
            if (n > e.max) return compra ? `Solo caben ${miles(e.max)}.` : `Solo hay ${miles(e.max)}.`;
            if (total(n, e.precio) > creditos) return `Cuesta ${miles(total(n, e.precio))} cr y tienes ${miles(creditos)}.`;
            return '';
        }

        function contar() {
            const e = elegido();
            const n = Number(amount.value);
            const mal = problema(e, n);
            cuenta.hidden = false;
            cuenta.classList.toggle('aviso', !!mal);
            cuenta.textContent = mal
                || `${compra ? 'Cuesta' : 'Cobrarás'} ${miles(total(n, e.precio))} cr. Como mucho, ${miles(maximo(e))} en esta ruta.`;
            boton.disabled = maximo(e) < 1;
        }

        // de entrada, el primer recurso que se puede mover: sin esto, comprar empezaría por uno sin sitio
        const posible = [...resource.options].find(o => Number(o.dataset.max) > 0);
        if (posible) posible.selected = true;

        boton.hidden = false;
        boton.addEventListener('click', () => {
            amount.value = maximo(elegido());
            contar();
        });
        resource.addEventListener('change', contar);
        amount.addEventListener('input', contar);
        contar();
    });
})();
