// Nueva partida (game-new.html): opciones según el tipo de partida.
(function () {
    const sel = document.getElementById('gameTypeId');
    function sync() {
        const opt = sel.options[sel.selectedIndex];
        const battleTest = !!opt && opt.dataset.code === 'BATTLE_TEST';
        document.querySelectorAll('.free-option').forEach(function (el) { el.classList.toggle('d-none', battleTest); });
        document.getElementById('battle-test-note').classList.toggle('d-none', !battleTest);
        const colony = !!opt && opt.dataset.colony === 'true';
        document.querySelectorAll('.colony-option').forEach(function (el) { el.classList.toggle('d-none', !colony); });
        document.querySelectorAll('.type-objective').forEach(function (el) {
            el.classList.toggle('d-none', !opt || el.dataset.type !== opt.value);
        });
    }
    sel.addEventListener('change', sync);
    sync();
})();
