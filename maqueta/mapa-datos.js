// Datos de prueba del mapa de la maqueta (mapa.html): una galaxia inventada con semilla fija, con la misma forma de
// datos que recibiría el mapa en el juego (MapaGalaxia.crear). Coherente con las otras páginas de la maqueta: Sector 4
// (brazo espiral, lo domina OtroJugador) con A-12 (tu colonia natal), A-09 y A-15 (colonias de OtroJugador) y A-17
// (sin explorar); Sector 5 (periferia, lo dominas tú) con C-07 (tu colonia), C-02, C-03 y C-11; el Mercado imperial
// en B-01 (núcleo). El resto de nombres, tipos y posiciones sale de la semilla. No va al juego.
const MapaDatos = (() => {
    'use strict';

    // generador pseudoaleatorio con semilla (mulberry32)
    function azarCon(semilla) {
        let a = semilla >>> 0;
        return () => {
            a = (a + 0x6D2B79F5) >>> 0;
            let t = a;
            t = Math.imul(t ^ (t >>> 15), t | 1);
            t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
            return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
        };
    }
    const azar = azarCon(20261223);

    const NOMBRE_TIPO = {
        'brazo-espiral': 'Brazo espiral', 'nucleo-denso': 'Núcleo denso', nebulosa: 'Nebulosa',
        'marca-minera': 'Marca minera', periferia: 'Periferia', inicial: 'Inicial de jugador',
        'nucleo-imperial': 'Núcleo imperial', faccion: 'Zona de facción',
    };

    // energía solar por tipo de estrella (catálogo de lugares, EST01–EST08)
    const ENERGIA = {
        'enana-roja': 60, naranja: 85, amarilla: 100, blanca: 120,
        'gigante-azul': 160, 'gigante-roja': 90, 'enana-blanca': 50, pulsar: 70,
    };
    const PESOS_ESTRELLA = [
        ['enana-roja', 30], ['naranja', 20], ['amarilla', 17], ['blanca', 10],
        ['gigante-azul', 6], ['gigante-roja', 7], ['enana-blanca', 6], ['pulsar', 4],
    ];

    const DUENOS = {
        tuyo: { nombre: 'Tu dominio' },
        rival: { nombre: 'OtroJugador', alianza: '[ALI] Alianza rival' },
        imperio: { nombre: 'Imperio Caído' },
        legitimistas: { nombre: 'Legitimistas' },
        constitucionalistas: { nombre: 'Constitucionalistas' },
        autonomistas: { nombre: 'Autonomistas Económicos' },
    };

    // el núcleo en el centro y ocho sectores en anillo (en este orden, empezando arriba a la izquierda)
    const SECTORES = [
        { id: 'B', nombre: 'Sector 1', tipo: 'nucleo-imperial', control: 'imperio', n: 5 },
        { id: 'A', nombre: 'Sector 4', tipo: 'brazo-espiral', control: 'rival', n: 7 },
        { id: 'C', nombre: 'Sector 5', tipo: 'periferia', control: 'tuyo', n: 5 },
        { id: 'D', nombre: 'Sector 6', tipo: 'nebulosa', control: null, n: 6 },
        { id: 'E', nombre: 'Sector 2', tipo: 'faccion', control: 'legitimistas', n: 6, estacion: 'Estación legitimista' },
        { id: 'F', nombre: 'Sector 7', tipo: 'marca-minera', control: null, n: 6 },
        { id: 'G', nombre: 'Sector 3', tipo: 'faccion', control: 'constitucionalistas', n: 6, estacion: 'Estación constitucionalista' },
        { id: 'H', nombre: 'Sector 8', tipo: 'nucleo-denso', control: null, n: 7 },
        { id: 'I', nombre: 'Sector 9', tipo: 'faccion', control: 'autonomistas', n: 6, estacion: 'Estación autonomista' },
    ];
    const RADIO_ANILLO = 390;
    const DISTANCIA_MINIMA = 44;     // entre dos sistemas
    const RUTA_EXTRA_MAX = 92;       // rutas de más dentro de un sector: solo entre sistemas cercanos
    const ENLACES_AL_NUCLEO = ['A', 'D', 'F', 'H'];

    const dist = (a, b) => Math.hypot(a.x - b.x, a.y - b.y);

    // --- sectores y sistemas ---
    function colocarSectores() {
        SECTORES.forEach((s, i) => {
            s.tipoNombre = NOMBRE_TIPO[s.tipo];
            s.semilla = 31 + i * 17;   // semilla de su imagen (nebulosa en el mapa, cabecera en el panel)
            if (i === 0) {
                Object.assign(s, { x: 0, y: 0, r: 118 });
                return;
            }
            const ang = (-150 + (i - 1) * 45 + (azar() - 0.5) * 10) * Math.PI / 180;
            const radio = RADIO_ANILLO + (azar() - 0.5) * 50;
            Object.assign(s, { x: Math.cos(ang) * radio, y: Math.sin(ang) * radio, r: 128 + azar() * 18 });
        });
    }

    function tipoEstrella() {
        let t = azar() * PESOS_ESTRELLA.reduce((s, [, p]) => s + p, 0);
        for (const [tipo, p] of PESOS_ESTRELLA) if ((t -= p) < 0) return tipo;
        return 'enana-roja';
    }

    function colocarSistemas() {
        const sistemas = [];
        SECTORES.forEach(sec => {
            let puestos = 0;
            for (let intento = 0; intento < 500 && puestos < sec.n; intento++) {
                const a = azar() * Math.PI * 2, d = Math.sqrt(azar()) * sec.r * 0.84;
                const p = { x: sec.x + Math.cos(a) * d, y: sec.y + Math.sin(a) * d };
                if (sistemas.some(o => dist(o, p) < DISTANCIA_MINIMA)) continue;
                sistemas.push({ ...p, sector: sec.id, estrella: tipoEstrella(), semilla: Math.floor(azar() * 100000) });
                puestos++;
            }
        });
        return sistemas;
    }

    // --- rutas ---
    function seCruzan(p1, p2, p3, p4) {
        const d = (a, b, c) => (c.x - a.x) * (b.y - a.y) - (c.y - a.y) * (b.x - a.x);
        const d1 = d(p3, p4, p1), d2 = d(p3, p4, p2), d3 = d(p1, p2, p3), d4 = d(p1, p2, p4);
        return ((d1 > 0) !== (d2 > 0)) && ((d3 > 0) !== (d4 > 0));
    }

    function trazarRutas(sistemas) {
        const rutas = [];
        const hay = (a, b) => rutas.some(r => (r.a === a && r.b === b) || (r.a === b && r.b === a));
        const cruza = (a, b) => rutas.some(r => r.a !== a && r.a !== b && r.b !== a && r.b !== b
            && seCruzan(a, b, r.a, r.b));
        // dentro de cada sector: árbol mínimo (todo conectado) y algunas rutas de más entre vecinos cercanos
        SECTORES.forEach(sec => {
            const propios = sistemas.filter(s => s.sector === sec.id);
            const dentro = [propios[0]];
            while (dentro.length < propios.length) {
                let mejor = null;
                dentro.forEach(a => propios.filter(b => !dentro.includes(b)).forEach(b => {
                    if (!mejor || dist(a, b) < dist(mejor[0], mejor[1])) mejor = [a, b];
                }));
                rutas.push({ a: mejor[0], b: mejor[1], entreSectores: false });
                dentro.push(mejor[1]);
            }
            propios.forEach((a, i) => propios.slice(i + 1).forEach(b => {
                if (dist(a, b) < RUTA_EXTRA_MAX && !hay(a, b) && azar() < 0.45 && !cruza(a, b)) {
                    rutas.push({ a, b, entreSectores: false });
                }
            }));
        });
        // entre sectores: los vecinos del anillo y cuatro sectores con el núcleo, por su par de sistemas más cercano
        const pares = [];
        for (let i = 1; i < SECTORES.length; i++) {
            pares.push([SECTORES[i].id, SECTORES[i === SECTORES.length - 1 ? 1 : i + 1].id]);
        }
        ENLACES_AL_NUCLEO.forEach(id => pares.push(['B', id]));
        pares.forEach(([s1, s2]) => {
            let mejor = null;
            sistemas.filter(a => a.sector === s1).forEach(a => sistemas.filter(b => b.sector === s2).forEach(b => {
                if (!mejor || dist(a, b) < dist(mejor[0], mejor[1])) mejor = [a, b];
            }));
            rutas.push({ a: mejor[0], b: mejor[1], entreSectores: true });
        });
        return rutas;
    }

    // --- nombres: los que usan las otras páginas, en sitios con sentido; el resto, al azar ---
    function nombrar(sistemas, rutas) {
        const vecinos = s => rutas.filter(r => r.a === s || r.b === s).map(r => (r.a === s ? r.b : r.a));
        const extremo = (s1, s2) => {
            const r = rutas.find(r => r.entreSectores && ((r.a.sector === s1 && r.b.sector === s2)
                || (r.a.sector === s2 && r.b.sector === s1)));
            return r.a.sector === s1 ? r.a : r.b;
        };
        const deSector = id => sistemas.filter(s => s.sector === id);
        const libres = id => deSector(id).filter(s => !s.nombre);
        const porGrado = lista => [...lista].sort((x, y) => vecinos(y).length - vecinos(x).length);

        extremo('A', 'B').nombre = 'A-15';
        extremo('B', 'A').nombre = 'B-01';
        const aC = extremo('A', 'C');
        (aC.nombre ? porGrado(libres('A'))[0] : aC).nombre = 'A-14';
        const a12 = porGrado(libres('A')).find(s => vecinos(s).some(v => v.nombre === 'A-15' || v.nombre === 'A-14'))
            || porGrado(libres('A'))[0];
        a12.nombre = 'A-12';
        libres('A')[0].nombre = 'A-09';
        libres('A')[0].nombre = 'A-17';
        extremo('C', 'A').nombre = 'C-03';
        const c07 = porGrado(libres('C')).find(s => vecinos(s).some(v => v.nombre === 'C-03')) || libres('C')[0];
        c07.nombre = 'C-07';
        libres('C')[0].nombre = 'C-02';
        libres('C')[0].nombre = 'C-11';

        const usados = new Set(sistemas.filter(s => s.nombre).map(s => s.nombre));
        sistemas.filter(s => !s.nombre).forEach(s => {
            let n;
            do { n = `${s.sector}-${String(1 + Math.floor(azar() * 29)).padStart(2, '0')}`; } while (usados.has(n));
            usados.add(n);
            s.nombre = n;
        });
    }

    // --- quién está dónde (relleno coherente con las otras páginas) ---
    const FIJOS = {
        'A-12': { estrella: 'amarilla', control: 'tuyo', colonias: [{ dueno: 'tuyo', n: 2 }], natal: true },
        'A-09': { estrella: 'enana-roja', colonias: [{ dueno: 'rival', n: 1 }] },
        'A-15': { estrella: 'naranja', colonias: [{ dueno: 'rival', n: 1 }], combate: 'Combate y bloqueo en curso' },
        'A-17': { estrella: 'gigante-azul' },
        'C-07': { estrella: 'enana-blanca', colonias: [{ dueno: 'tuyo', n: 1 }] },
        'C-02': { estrella: 'gigante-roja' },
        'C-11': { estrella: 'enana-roja' },
        'B-01': { estacion: 'Mercado imperial' },
    };
    const CON_VISION = ['A-12', 'A-09', 'A-14', 'A-15', 'C-03', 'C-07', 'C-02', 'B-01'];

    function completar(sistemas) {
        sistemas.forEach(s => {
            s.id = s.nombre;
            s.control = SECTORES.find(sec => sec.id === s.sector).control;
            Object.assign(s, FIJOS[s.nombre] || {});
            s.energia = ENERGIA[s.estrella];
            s.vision = CON_VISION.includes(s.nombre);
            s.colonias = s.colonias || [];
        });
        // estación de mercado de cada zona de facción: su sistema más cercano al centro del sector
        SECTORES.filter(sec => sec.estacion).forEach(sec => {
            const propios = sistemas.filter(s => s.sector === sec.id);
            propios.sort((x, y) => dist(x, sec) - dist(y, sec))[0].estacion = sec.estacion;
        });
    }

    // camino más corto (en saltos) entre dos sistemas
    function camino(rutas, desde, hasta) {
        const previo = new Map([[desde, null]]);
        const cola = [desde];
        while (cola.length) {
            const s = cola.shift();
            if (s === hasta) break;
            rutas.forEach(r => {
                const o = r.a === s ? r.b : r.b === s ? r.a : null;
                if (o && !previo.has(o)) { previo.set(o, s); cola.push(o); }
            });
        }
        const c = [];
        for (let s = hasta; s; s = previo.get(s)) c.unshift(s);
        return c;
    }

    colocarSectores();
    const sistemas = colocarSistemas();
    const rutasObj = trazarRutas(sistemas);
    nombrar(sistemas, rutasObj);
    completar(sistemas);
    const rutas = rutasObj.map(r => ({ a: r.a.id, b: r.b.id, entreSectores: r.entreSectores }));
    const piratas = rutas.find(r => [r.a, r.b].includes('A-15') && [r.a, r.b].includes('B-01'));
    if (piratas) piratas.estado = 'piratas';

    return {
        radio: 700,
        sectores: SECTORES.map(({ n, ...s }) => s),
        sistemas,
        rutas,
        duenos: DUENOS,
        flujos: [
            { nombre: 'Alimentos procesados', camino: camino(rutas, 'A-12', 'C-07') },
            { nombre: 'Hidrógeno', camino: camino(rutas, 'C-07', 'A-12') },
            { nombre: 'Combustible', camino: camino(rutas, 'A-12', 'B-01') },
        ],
        inicio: 'A-12',
    };
})();
