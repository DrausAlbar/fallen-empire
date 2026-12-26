// Tarjetas flotantes (.co-flotante, css/flotantes.css) de los recursos y de los edificios de la lista: se abren al señalar o
// enfocar con el teclado lo que las contiene (data-flotante), debajo de él, o encima si no caben, y siempre dentro de la
// ventana. Van en la capa de arriba (popover): no las recorta ninguna tabla. Con delegación: los trozos data-pieza se
// cambian sin recargar.
(() => {
    if (!('popover' in HTMLElement.prototype)) return;
    const MARGEN = 8;
    const HUECO = 4;
    let origen = null;
    let tarjeta = null;

    function cerrar() {
        if (tarjeta?.matches(':popover-open')) tarjeta.hidePopover();
        tarjeta?.removeAttribute('style');
        origen = tarjeta = null;
    }

    function colocar() {
        const caja = origen.getBoundingClientRect();
        const { offsetWidth: ancho, offsetHeight: alto } = tarjeta;
        const ventana = document.documentElement;
        const tope = ventana.clientWidth - MARGEN - ancho;
        const izquierda = Math.max(MARGEN, Math.min(caja.left + caja.width / 2 - ancho / 2, tope));
        const cabeDebajo = caja.bottom + HUECO + alto <= ventana.clientHeight - MARGEN;
        const arriba = cabeDebajo ? caja.bottom + HUECO : Math.max(MARGEN, caja.top - HUECO - alto);
        tarjeta.style.left = izquierda + 'px';
        tarjeta.style.top = arriba + 'px';
    }

    function abrir(nuevo) {
        if (nuevo === origen) return;
        cerrar();
        const suya = nuevo?.querySelector('.co-flotante');
        if (!suya) return;
        origen = nuevo;
        tarjeta = suya;
        tarjeta.showPopover();
        colocar();
    }

    const deEvento = e => e.target.closest?.('[data-flotante]') ?? null;

    document.addEventListener('pointerover', e => abrir(deEvento(e)));
    document.documentElement.addEventListener('pointerleave', cerrar);
    document.addEventListener('focusin', e => { if (e.target.matches(':focus-visible')) abrir(deEvento(e)); });
    document.addEventListener('focusout', () => { if (!origen?.matches(':hover')) cerrar(); });
    document.addEventListener('keydown', e => { if (e.key === 'Escape') cerrar(); });
    document.addEventListener('scroll', cerrar, { capture: true, passive: true });
})();
