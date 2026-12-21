// Página de una partida (game.html): reloj de juego.
(function () {
    const el = document.getElementById('clock');
    const base = parseFloat(el.dataset.seconds);
    const speed = parseFloat(el.dataset.speed);
    const running = el.dataset.running === 'true';
    const t0 = performance.now();

    const pad = n => String(n).padStart(2, '0');
    function fmt(total) {
        total = Math.floor(total);
        const d = Math.floor(total / 86400);
        const h = Math.floor((total % 86400) / 3600);
        const m = Math.floor((total % 3600) / 60);
        const s = total % 60;
        return (d > 0 ? d + 'd ' : '') + pad(h) + ':' + pad(m) + ':' + pad(s);
    }
    function tick() {
        const elapsedReal = running ? (performance.now() - t0) / 1000 : 0;
        el.textContent = fmt(base + elapsedReal * speed);
    }
    tick();
    if (running) setInterval(tick, 250);
})();
