// Formularios que se envían por detrás: trabajadores de los edificios (<form data-trabajadores>) y almacenes
// (<form data-por-detras>; los + y − están fuera de él y lo señalan con form): sin JavaScript, cada + o − recarga la página. Con él, se envía
// por detrás y se cambian solo los trozos data-pieza que son distintos (el balance, los datos del planeta, las tarjetas),
// así no se pierde el sitio ni se reinicia el planeta. Un clic mientras se envía otro no cuenta.
(() => {
    const CORRECTO = '.cw-aviso.ok';   // el aviso de que ha ido bien sobra: el número ya ha cambiado
    let ocupado = false;

    function cambiar(nueva) {
        const actuales = [...document.querySelectorAll('[data-pieza]')];
        const piezas = new Map([...nueva.querySelectorAll('[data-pieza]')].map(p => [p.dataset.pieza, p]));
        if (!piezas.size) throw new Error('la respuesta no es la página de la colonia');
        piezas.get('avisos')?.querySelectorAll(CORRECTO).forEach(a => a.remove());
        actuales.forEach(p => {
            const otra = piezas.get(p.dataset.pieza);
            if (otra && !otra.isEqualNode(p)) p.replaceWith(document.importNode(otra, true));
        });
    }

    /** El foco vuelve al mismo botón de la tarjeta nueva o, si se ha apagado, a su pareja (data-otro) o a otro de los suyos. */
    function enfocar(pieza, foco, otro) {
        const tarjeta = document.querySelector(`[data-pieza="${pieza}"]`);
        if (!tarjeta) return;
        const boton = tarjeta.querySelector(`[data-foco="${foco}"]:not(:disabled)`)
            || tarjeta.querySelector(`[data-foco="${otro}"]:not(:disabled)`)
            || tarjeta.querySelector('[data-foco]:not(:disabled)');
        boton?.focus({ preventScroll: true });
    }

    document.addEventListener('submit', async e => {
        const form = e.target.closest('form[data-trabajadores], form[data-por-detras]');
        if (!form || !e.submitter) return;
        e.preventDefault();
        if (ocupado) return;
        ocupado = true;
        const boton = e.submitter;
        const pieza = (form.closest('[data-pieza]') || boton.closest('[data-pieza]')).dataset.pieza;
        form.setAttribute('aria-busy', 'true');
        try {
            const r = await fetch(boton.getAttribute('formaction') || form.action, {
                method: 'POST', body: new URLSearchParams(new FormData(form, boton)), credentials: 'same-origin',
            });
            if (!r.ok) throw new Error('respuesta ' + r.status);
            cambiar(new DOMParser().parseFromString(await r.text(), 'text/html'));
            enfocar(pieza, boton.dataset.foco, boton.dataset.otro);
        } catch (error) {
            console.warn('Envío por detrás:', error.message);
            location.reload();
        } finally {
            ocupado = false;
            form.removeAttribute('aria-busy');
        }
    });
})();
