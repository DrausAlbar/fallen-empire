// Página de un sistema (templates/system.html): al pulsar un planeta o una luna (data-cuerpo) se enseña su ficha a la
// derecha y queda marcado. Lo elegido queda en la dirección (#cuerpo-p12) para enlazarlo y conservarlo al recargar.
// Por defecto, tu primera colonia del sistema; si no hay, el primer planeta.
(() => {
    const PREFIJO = '#cuerpo-';

    function crear(raiz) {
        const botones = [...raiz.querySelectorAll('button[data-cuerpo]')];
        const fichas = [...raiz.querySelectorAll('.si-ficha[data-cuerpo]')];
        if (!fichas.length) return;

        const elegir = clave => {
            const ficha = fichas.find(f => f.dataset.cuerpo === clave) || fichas[0];
            fichas.forEach(f => { f.hidden = f !== ficha; });
            botones.forEach(b => b.setAttribute('aria-pressed', String(b.dataset.cuerpo === ficha.dataset.cuerpo)));
            history.replaceState(null, '', PREFIJO + ficha.dataset.cuerpo);
            window.Miniaturas?.observar(ficha);
        };

        botones.forEach(b => b.addEventListener('click', () => elegir(b.dataset.cuerpo)));
        const pedido = location.hash.startsWith(PREFIJO) ? location.hash.slice(PREFIJO.length) : '';
        const tuya = fichas.find(f => f.dataset.tuyo === 'true');
        elegir(pedido || (tuya || fichas[0]).dataset.cuerpo);
    }

    document.addEventListener('DOMContentLoaded', () => {
        const raiz = document.querySelector('.si-cuerpo');
        if (raiz) crear(raiz);
    });
})();
