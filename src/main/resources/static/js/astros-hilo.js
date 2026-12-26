// Hilo aparte donde se dibujan los astros (lo abre js/astros.js; no se incluye en las páginas). Compilar el programa de
// los planetas tarda segundos y aquí no para la página. Órdenes que atiende:
//   { orden: 'imagen', id, p, px, segundos } → { id, blob } o { id, error }
//   { orden: 'girar', lienzo, p, quieto }    → { error } si no se puede;  { orden: 'cambio', ancho, alto, visible }
// Al arrancar avisa con { listo }: si este navegador sabe dibujar en 3D en un hilo.
importScripts('planeta-3d.js');

const sabe3d = () => {
    try {
        return !!new OffscreenCanvas(1, 1).getContext('webgl');
    } catch (e) {
        return false;
    }
};

let giro = null;   // promesa con el planeta que gira en este hilo

const ORDENES = {
    imagen: ({ id, p, px, segundos }) => PlanetaMotor.imagenBlob(p, px, segundos)
        .then(blob => postMessage({ id, blob }), e => postMessage({ id, error: e.message })),
    girar: ({ lienzo, p, quieto }) => {
        giro = PlanetaMotor.girar(lienzo, p, quieto);
        giro.catch(e => postMessage({ error: e.message }));
    },
    cambio: datos => giro?.then(g => g.cambiar(datos), () => { /* ya se avisó del error */ }),
};
onmessage = ({ data }) => ORDENES[data.orden](data);

postMessage({ listo: sabe3d() });
