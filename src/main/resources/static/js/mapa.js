// Página del mapa de la galaxia del juego (galaxy.html): pide los datos del mapa (data-datos del elemento #mapa, JSON
// de colony/view/GalaxyMapService) y junta el mapa (js/mapa-galaxia.js) con el panel de información
// (js/mapa-galaxia-panel.js): el mapa avisa al panel de lo que se elige y el panel elige en el mapa al pulsar sus
// enlaces. Los botones con data-ver-sector (elección del sector inicial) llevan el mapa a ese sector.
(() => {
    'use strict';

    function arrancar() {
        const raiz = document.getElementById('mapa');
        const panelEl = document.getElementById('mapa-panel');
        if (!raiz || !panelEl) return;
        const cuerpo = panelEl.querySelector('.mp-panel-cuerpo');
        fetch(raiz.dataset.datos, { headers: { Accept: 'application/json' } })
            .then(r => (r.ok ? r.json() : Promise.reject(r.status)))
            .then(datos => {
                let panel = null;
                const mapa = MapaGalaxia.crear(raiz, datos, {
                    alElegir: seleccion => panel && panel.mostrar(seleccion),
                    ornamentos: raiz.dataset.ornamentos,
                });
                panel = MapaPanel.crear(panelEl, datos, mapa, {
                    urlSistema: raiz.dataset.sistema,
                    urlColonia: raiz.dataset.colonia,
                });
                document.querySelectorAll('[data-ver-sector]').forEach(b => b.addEventListener('click',
                    () => mapa.elegirSector(Number(b.dataset.verSector))));
            })
            .catch(() => {
                if (cuerpo) cuerpo.textContent = 'No se ha podido cargar el mapa. Vuelve a cargar la página.';
            });
    }

    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', arrancar);
    else arrancar();
})();
