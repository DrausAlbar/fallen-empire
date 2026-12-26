// El planeta que gira en la página de la colonia: <canvas data-planeta-vivo="continental" data-semilla="12"
// data-estrella="amarilla">. Lo dibuja astros.js; gira solo y no responde al ratón. Se para cuando no se ve y, con
// "reducir movimiento" en el sistema, se queda quieto. Sin WebGL, su caja recibe la clase sin-3d (dibujo con CSS).
(() => {
    const dpr = Math.min(window.devicePixelRatio || 1, 2);

    function sin3d(canvas, e) {
        canvas.parentElement.classList.add('sin-3d');
        console.warn('Planeta sin 3D:', e.message);
    }

    async function poner(canvas) {
        const p = PlanetaMotor.parametros(canvas.dataset.planetaVivo, Number(canvas.dataset.semilla) || 0);
        p.estrella = canvas.dataset.estrella || p.estrella;
        const quieto = matchMedia('(prefers-reduced-motion: reduce)').matches;
        const giro = await Astros.girar(canvas, p, quieto, e => sin3d(canvas, e));
        new ResizeObserver(() => giro.cambiar({
            ancho: Math.round(canvas.clientWidth * dpr), alto: Math.round(canvas.clientHeight * dpr),
        })).observe(canvas);
        new IntersectionObserver(([e]) => giro.cambiar({ visible: e.isIntersecting })).observe(canvas);
    }

    document.querySelectorAll('canvas[data-planeta-vivo]').forEach(canvas => {
        poner(canvas).catch(e => sin3d(canvas, e));
    });
})();
