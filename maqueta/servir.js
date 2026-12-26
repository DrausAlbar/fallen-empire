// Servidor local de la maqueta de la web de colonias: `node maqueta/servir.js` y abrir http://localhost:8095/
// Sirve primero esta carpeta y después src/main/resources/static (los CSS, JS y SVG reales del juego), sin caché:
// al editar cualquiera de ellos basta con recargar. Solo escucha en el propio equipo.
const http = require('http');
const fs = require('fs');
const path = require('path');

const PUERTO = Number(process.env.PORT) || 8095;
const CARPETAS = [__dirname, path.resolve(__dirname, '../src/main/resources/static')];
const TIPOS = {
    '.html': 'text/html; charset=utf-8', '.css': 'text/css; charset=utf-8',
    '.js': 'text/javascript; charset=utf-8', '.svg': 'image/svg+xml', '.png': 'image/png', '.woff2': 'font/woff2',
    '.jpg': 'image/jpeg', '.jpeg': 'image/jpeg', '.webp': 'image/webp', '.mp3': 'audio/mpeg',
};

function buscar(ruta) {
    for (const carpeta of CARPETAS) {
        const archivo = path.join(carpeta, ruta);
        if (!archivo.startsWith(carpeta + path.sep)) continue;   // nada fuera de las carpetas
        if (fs.existsSync(archivo) && fs.statSync(archivo).isFile()) return archivo;
    }
    return null;
}

http.createServer((req, res) => {
    let ruta;
    try {
        ruta = decodeURIComponent(new URL(req.url, 'http://localhost').pathname);
    } catch {
        res.writeHead(400).end();
        return;
    }
    if (ruta.endsWith('/')) ruta += 'index.html';
    const archivo = buscar(ruta);
    if (!archivo) {
        res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' }).end('No existe: ' + ruta);
        return;
    }
    res.writeHead(200, {
        'Content-Type': TIPOS[path.extname(archivo).toLowerCase()] || 'application/octet-stream',
        'Cache-Control': 'no-store',
    });
    fs.createReadStream(archivo).pipe(res);
}).listen(PUERTO, '127.0.0.1', () => console.log(`Maqueta en http://localhost:${PUERTO}/`));
