// Imagen de un sector (canvas 2D, sin WebGL): nubes de nebulosa y estrellas, según el tipo de sector del catálogo
// de lugares (SEC01–SEC08) y una semilla: la misma semilla da siempre la misma imagen.
// Los elementos con data-sector-tipo + data-sector-semilla reciben la imagen en --astro-img y la clase con-imagen.
const SectorImagen = (() => {
    'use strict';

    // tinte de las nubes, cantidad de estrellas (por 10 000 px²) y fuerza de la nebulosa de cada tipo
    const TIPOS = {
        'brazo-espiral': { nombre: 'Brazo espiral', nubes: ['#4f7bd9', '#8fb4ff'], estrellas: 14, nebulosa: 0.45, brazo: true },
        'nucleo-denso': { nombre: 'Núcleo denso', nubes: ['#e0a050', '#ffd58a'], estrellas: 30, nebulosa: 0.55 },
        nebulosa: { nombre: 'Nebulosa', nubes: ['#b04fd0', '#ff7fb0', '#5f8fff'], estrellas: 10, nebulosa: 0.9 },
        'marca-minera': { nombre: 'Marca minera', nubes: ['#8a6a4a', '#c09060'], estrellas: 9, nebulosa: 0.35 },
        periferia: { nombre: 'Periferia', nubes: ['#405070'], estrellas: 4, nebulosa: 0.15 },
        inicial: { nombre: 'Inicial de jugador', nubes: ['#4fa0c0', '#80d0b0'], estrellas: 12, nebulosa: 0.4 },
        'nucleo-imperial': { nombre: 'Núcleo imperial', nubes: ['#d4a72c', '#fff0b0'], estrellas: 24, nebulosa: 0.5 },
        faccion: { nombre: 'Zona de facción', nubes: ['#c05050', '#f0a070'], estrellas: 12, nebulosa: 0.45 },
    };

    // generador de números al azar con semilla (mulberry32)
    function azar(semilla) {
        let a = semilla >>> 0;
        return () => {
            a = (a + 0x6D2B79F5) >>> 0;
            let t = a;
            t = Math.imul(t ^ (t >>> 15), t | 1);
            t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
            return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
        };
    }

    // dibuja el sector en un lienzo nuevo, con el fondo transparente
    function dibujar(tipo, semilla, ancho = 256, alto = ancho) {
        const t = TIPOS[tipo] || TIPOS.periferia;
        const r = azar(semilla * 2654435761);
        const c = document.createElement('canvas');
        c.width = ancho;
        c.height = alto;
        const g = c.getContext('2d');
        g.globalCompositeOperation = 'lighter';

        // nubes: manchas suaves superpuestas; en el brazo espiral, alineadas en una banda diagonal
        const nubes = Math.round(10 + t.nebulosa * 22);
        for (let i = 0; i < nubes; i++) {
            const u = r();
            const x = t.brazo ? ancho * u : ancho * r();
            const y = t.brazo ? alto * (0.75 - u * 0.5) + (r() - 0.5) * alto * 0.25 : alto * r();
            const rad = Math.min(ancho, alto) * (0.12 + r() * 0.3);
            const color = t.nubes[Math.floor(r() * t.nubes.length)];
            const fuerza = Math.round(t.nebulosa * (20 + r() * 40)).toString(16).padStart(2, '0');
            const grad = g.createRadialGradient(x, y, 0, x, y, rad);
            grad.addColorStop(0, color + fuerza);
            grad.addColorStop(1, color + '00');
            g.fillStyle = grad;
            g.fillRect(x - rad, y - rad, rad * 2, rad * 2);
        }

        // estrellas: muchas pequeñas y unas pocas brillantes con halo
        const n = Math.round(ancho * alto / 10000 * t.estrellas);
        for (let i = 0; i < n; i++) {
            const x = ancho * r(), y = alto * r();
            const brillo = r();
            const rad = brillo > 0.97 ? 1.6 + r() * 1.2 : 0.4 + brillo * 0.9;
            g.fillStyle = `rgba(255,${235 + Math.round(r() * 20)},${210 + Math.round(r() * 45)},${0.35 + brillo * 0.65})`;
            g.beginPath();
            g.arc(x, y, rad, 0, Math.PI * 2);
            g.fill();
            if (brillo > 0.97) {
                const halo = g.createRadialGradient(x, y, 0, x, y, rad * 6);
                halo.addColorStop(0, 'rgba(255,255,255,0.35)');
                halo.addColorStop(1, 'rgba(255,255,255,0)');
                g.fillStyle = halo;
                g.fillRect(x - rad * 6, y - rad * 6, rad * 12, rad * 12);
            }
        }
        return c;
    }

    // la imagen, guardada para las siguientes páginas (js/imagenes-guardadas.js, que va antes): promesa con su dirección
    function imagen(tipo, semilla, ancho, alto) {
        return ImagenesGuardadas.pedir(JSON.stringify(['sector', tipo, semilla, ancho, alto]),
            () => ImagenesGuardadas.enRatoLibre(
                () => ImagenesGuardadas.aBlob(dibujar(tipo, semilla, ancho, alto))));
    }

    async function poner(el) {
        const dpr = Math.min(window.devicePixelRatio || 1, 2);
        el.classList.add('con-imagen');
        const w = ImagenesGuardadas.medida((el.clientWidth || 200) * dpr);
        const h = ImagenesGuardadas.medida((el.clientHeight || 200) * dpr);
        el.style.setProperty('--astro-img',
            `url("${await imagen(el.dataset.sectorTipo, Number(el.dataset.sectorSemilla) || 0, w, h)}")`);
    }

    // Cada imagen se genera cuando su elemento se ve (no antes): así se mide bien aunque esté en una pestaña o un
    // bloque oculto al cargar, y las páginas largas no generan de golpe lo que no se ve.
    function aplicar() {
        const elementos = document.querySelectorAll('[data-sector-tipo]');
        if (!('IntersectionObserver' in window)) { elementos.forEach(poner); return; }
        const vigia = new IntersectionObserver(entradas => entradas.forEach(e => {
            if (!e.isIntersecting) return;
            vigia.unobserve(e.target);
            poner(e.target);
        }), { rootMargin: '200px' });
        elementos.forEach(el => vigia.observe(el));
    }

    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', aplicar);
    else aplicar();

    return { TIPOS, imagen };
})();
