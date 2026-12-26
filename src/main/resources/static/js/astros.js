// Dibuja planetas y estrellas sin parar la página: en un hilo aparte (js/astros-hilo.js) y, si el navegador no lo
// permite, en la propia página. Va después de imagenes-guardadas.js y planeta-3d.js.
//   Astros.imagen(p, px, segundos) → promesa con la dirección de una imagen fija, guardada entre páginas.
//   Astros.girar(canvas, p, quieto) → promesa con { cambiar({ ancho, alto, visible }) }: planeta que gira en ese lienzo.
// p: lo que dan PlanetaMotor.parametros() y parametrosEstrella().
const Astros = (() => {
    const HILO = new URL('astros-hilo.js', document.currentScript.src);

    // Promesa con un hilo listo para dibujar, o null si no se puede (abierto como archivo, navegador antiguo...)
    function abrirHilo() {
        return new Promise(ok => {
            try {
                const hilo = new Worker(HILO);
                hilo.onmessage = ({ data }) => {
                    if (!data.listo) hilo.terminate();
                    ok(data.listo ? hilo : null);
                };
                hilo.onerror = () => ok(null);
            } catch (e) {
                ok(null);
            }
        });
    }

    // ---------- Imágenes fijas: un hilo para todas, que se abre con la primera ----------
    let pintor = null;

    async function abrirPintor() {
        const hilo = await abrirHilo();
        if (!hilo) {
            return (p, px, segundos) => ImagenesGuardadas.enRatoLibre(() => PlanetaMotor.imagenBlob(p, px, segundos));
        }
        const pendientes = new Map();
        let ultimo = 0;
        hilo.onmessage = ({ data }) => {
            const { ok, mal } = pendientes.get(data.id);
            pendientes.delete(data.id);
            if (data.blob) ok(data.blob);
            else mal(new Error(data.error));
        };
        return (p, px, segundos) => new Promise((ok, mal) => {
            pendientes.set(++ultimo, { ok, mal });
            hilo.postMessage({ orden: 'imagen', id: ultimo, p, px, segundos });
        });
    }

    const imagen = (p, px = 128, segundos = 0) => ImagenesGuardadas.pedir(JSON.stringify(['astro', p, px, segundos]),
        async () => (await (pintor ??= abrirPintor()))(p, px, segundos));

    // ---------- Planeta que gira: un hilo para cada uno ----------
    async function girar(canvas, p, quieto = false, alFallar = () => {}) {
        const hilo = canvas.transferControlToOffscreen ? await abrirHilo() : null;
        if (!hilo) return PlanetaMotor.girar(canvas, p, quieto);
        hilo.onmessage = ({ data }) => alFallar(new Error(data.error));
        const lienzo = canvas.transferControlToOffscreen();
        hilo.postMessage({ orden: 'girar', lienzo, p, quieto }, [lienzo]);
        return { cambiar: datos => hilo.postMessage({ orden: 'cambio', ...datos }) };
    }

    return { imagen, girar };
})();
