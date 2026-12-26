// Imágenes que se dibujan en el navegador (planetas, estrellas, sectores) y se guardan para no repetirlas en cada página:
//   ImagenesGuardadas.pedir(clave, generar) → promesa con la dirección (blob:) de la imagen.
// generar() devuelve una promesa con el Blob; solo se llama si la imagen no está guardada (IndexedDB). Si el navegador
// no deja guardar, se generan y ya está. Lo que se dibuja en la propia página (no en un hilo aparte) va además en
//   ImagenesGuardadas.enRatoLibre(generar): de una en una y en los ratos libres, para que la página no se pare.
// Si cambia el dibujo de los planetas o de los sectores, subir VERSION: se tiran las guardadas.
const ImagenesGuardadas = (() => {
    const BASE = 'fe-imagenes', ALMACEN = 'imagenes';
    const VERSION = 1;
    const MAXIMO = 400;            // imágenes guardadas; al pasarse se vacía y se empieza de nuevo
    const ESPERA_MAXIMA_MS = 400;  // si la página no descansa, se genera igual pasado este tiempo

    // ---------- Almacén ----------
    const base = new Promise(ok => {
        try {
            const p = indexedDB.open(BASE, VERSION);
            p.onupgradeneeded = () => {
                if (p.result.objectStoreNames.contains(ALMACEN)) p.result.deleteObjectStore(ALMACEN);
                p.result.createObjectStore(ALMACEN);
            };
            p.onsuccess = () => {
                p.result.onversionchange = () => p.result.close();
                ok(p.result);
            };
            p.onerror = p.onblocked = () => ok(null);
        } catch (e) {
            ok(null);
        }
    });

    async function leer(clave) {
        const db = await base;
        if (!db) return null;
        return new Promise(ok => {
            try {
                const r = db.transaction(ALMACEN).objectStore(ALMACEN).get(clave);
                r.onsuccess = () => ok(r.result || null);
                r.onerror = () => ok(null);
            } catch (e) {
                ok(null);
            }
        });
    }

    async function guardar(clave, blob) {
        const db = await base;
        if (!db) return;
        try {
            const almacen = db.transaction(ALMACEN, 'readwrite').objectStore(ALMACEN);
            const n = almacen.count();
            n.onsuccess = () => {
                if (n.result >= MAXIMO) almacen.clear();
                almacen.put(blob, clave);
            };
        } catch (e) { /* no se guarda: se volverá a generar */ }
    }

    // ---------- Cola: una imagen cada vez, en los ratos libres ----------
    const cola = [];
    let trabajando = false;
    const enUnRatoLibre = f => (window.requestIdleCallback
        ? requestIdleCallback(f, { timeout: ESPERA_MAXIMA_MS }) : setTimeout(f, 0));

    function siguiente() {
        const tarea = cola.shift();
        trabajando = !!tarea;
        if (tarea) enUnRatoLibre(() => tarea().finally(siguiente));
    }

    function enRatoLibre(generar) {
        return new Promise((ok, mal) => {
            cola.push(async () => {
                try {
                    ok(await generar());
                } catch (e) {
                    mal(e);
                }
            });
            if (!trabajando) siguiente();
        });
    }

    // ---------- Pedir ----------
    const pedidas = new Map();   // las de esta página, por clave

    async function obtener(clave, generar) {
        let blob = await leer(clave);
        if (!blob) {
            blob = await generar();
            guardar(clave, blob);
        }
        return URL.createObjectURL(blob);
    }

    function pedir(clave, generar) {
        if (!pedidas.has(clave)) pedidas.set(clave, obtener(clave, generar));
        return pedidas.get(clave);
    }

    // el lienzo a PNG, sin parar la página mientras se comprime
    const aBlob = lienzo => new Promise((ok, mal) => {
        lienzo.toBlob(b => (b ? ok(b) : mal(new Error('No se pudo guardar la imagen'))), 'image/png');
    });

    // tamaño en pasos de 32 px: así una ventana algo distinta aprovecha las mismas imágenes
    const medida = px => Math.ceil(px / 32) * 32;

    return { pedir, enRatoLibre, aBlob, medida };
})();
