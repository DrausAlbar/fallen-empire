// Pantalla previa de la batalla (battle-ready.html): selector de flota.
// Selector de flota: muestra la lista de la flota elegida en el desplegable y avisa si aún no se ha seleccionado.
(function () {
    const pick = document.getElementById('fleet-pick');
    const select = document.getElementById('fleet-select');
    if (!pick || !select) return;
    const current = document.getElementById('fleet-current');
    const label = current.querySelector('span');
    const savedText = label ? label.textContent : '';
    function show() {
        pick.querySelectorAll('.fleet-option').forEach(function (o) {
            o.classList.toggle('d-none', o.dataset.fleet !== select.value);
        });
        const changed = select.value !== pick.dataset.current;
        current.classList.toggle('is-changed', changed);
        current.querySelector('i').className = 'fa-solid ' + (changed ? 'fa-triangle-exclamation' : 'fa-check');
        if (label) label.textContent = changed ? savedText + ' · pulsa Seleccionar flota para cambiarla' : savedText;
    }
    select.addEventListener('change', show);
    show();
})();

// Se recarga cuando el rival pulsa "Empezar" o empieza la batalla (cambia la marca de estado).
(function () {
    const state = document.getElementById('ready-state');
    if (!state) return;
    const stamp = state.dataset.stamp;
    setInterval(function () {
        if (document.hidden) return;
        fetch(state.dataset.stateUrl, { headers: { 'Accept': 'application/json' } })
            .then(function (r) { return r.ok ? r.json() : null; })
            .then(function (d) { if (d && d.stamp !== stamp) location.reload(); })
            .catch(function () { });
    }, 3000);
})();
