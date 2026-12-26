// Distritos de la página de la colonia (<details data-distrito>): se abren y cierran solos sin JavaScript; esto recuerda
// los abiertos mientras dure la pestaña (al construir se recarga la página) y abre el distrito al que lleva un enlace
// #co-d-<posición>, como los de la barra de edificios, o a uno de sus edificios (#co-e-<id>).
(() => {
    const lista = document.querySelector('.co-distritos[data-colonia]');
    if (!lista) return;
    const CLAVE = 'fe-distritos-' + lista.dataset.colonia;
    const distritos = [...lista.querySelectorAll('details[data-distrito]')];

    const leer = () => {
        try {
            return JSON.parse(sessionStorage.getItem(CLAVE)) || [];
        } catch {
            return [];
        }
    };
    const guardar = () => {
        try {
            sessionStorage.setItem(CLAVE, JSON.stringify(distritos.filter(d => d.open).map(d => d.dataset.distrito)));
        } catch { /* sin almacenamiento: solo no se recuerda */ }
    };
    const abrir = id => {
        const destino = document.getElementById(id.slice(1));
        const distrito = destino && destino.closest('details[data-distrito]');
        if (!distrito) return;
        distrito.open = true;
        destino.scrollIntoView({ block: 'start' });
        if (destino !== distrito) return;
        distrito.querySelector('summary').focus({ preventScroll: true });
    };

    const abiertos = leer();
    distritos.forEach(d => {
        if (abiertos.includes(d.dataset.distrito)) d.open = true;
        d.addEventListener('toggle', guardar);
    });
    document.addEventListener('click', e => {
        const enlace = e.target.closest('a[href^="#co-d-"]');
        if (!enlace) return;
        e.preventDefault();
        abrir(enlace.getAttribute('href'));
    });
    if (location.hash) abrir(location.hash);
})();
