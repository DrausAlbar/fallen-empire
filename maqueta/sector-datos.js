// Datos de relleno de la página del sector (maqueta/sector.html): el Sector 4 del mapa (maqueta/mapa-datos.js), con
// sus 7 sistemas, las rutas del mapa como puntos de salto y los planetas que ya salen en dominio.html. En el juego
// vendrán del modelo; la forma es la que lee static/js/sector-vista.js.
//
// Cifras por día de juego. Solo cuenta lo del jugador: sus colonias del sector (de las ajenas no se sabe).
const SectorDatos = {
    sector: {
        nombre: 'Sector 4', tipo: 'brazo-espiral', tipoNombre: 'Brazo espiral', semilla: 4,
        domina: { nombre: 'OtroJugador', alianza: '[ALI] Alianza rival' },
        poder: { tuyo: 46, max: 120 },
        colonias: 'Colonia natal y Colonia 2 (A-12)'
    },

    // Producción (p) y demanda (d) de las colonias del jugador en el sector. local: no se transporta (energía).
    balance: [
        { categoria: 'Infraestructura', tier: 0, recursos: [
            { nombre: 'Agua', unidad: 'u', p: 2100, d: 2350 },
            { nombre: 'Energía', unidad: 'MW', p: 940, d: 780, local: true,
              nota: 'Por colonia: natal +120, Colonia 2 +40. No se transporta.' }
        ] },
        { categoria: 'Materias primas', tier: 1, recursos: [
            { nombre: 'Hematita', unidad: 't', p: 1800, d: 1250 },
            { nombre: 'Bauxita', unidad: 't', p: 300, d: 350 },
            { nombre: 'Cuarzo', unidad: 't', p: 600, d: 420 },
            { nombre: 'Azufre', unidad: 't', p: 0, d: 120, nota: 'Se importa del Mercado imperial (B-01).' },
            { nombre: 'Hidrógeno', unidad: 'u', p: 0, d: 300, nota: 'Llega de C-07 por orden logística.' },
            { nombre: 'Vegetal', unidad: 't', p: 1500, d: 1400 },
            { nombre: 'Animal', unidad: 't', p: 400, d: 380 }
        ] },
        { categoria: 'Materiales refinados', tier: 2, recursos: [
            { nombre: 'Acero', unidad: 't', p: 520, d: 480 },
            { nombre: 'Aluminio', unidad: 't', p: 140, d: 160 },
            { nombre: 'Polímeros', unidad: 'u', p: 90, d: 110 },
            { nombre: 'Alimentos procesados', unidad: 't', p: 1300, d: 1050, nota: 'El excedente va a C-07.' }
        ] },
        { categoria: 'Componentes industriales', tier: 3, recursos: [
            { nombre: 'Materiales estructurales', unidad: 'u', p: 110, d: 90 },
            { nombre: 'Piezas mecánicas', unidad: 'u', p: 60, d: 75 },
            { nombre: 'Combustible', unidad: 'u', p: 380, d: 220, nota: 'El excedente va a B-01.' }
        ] },
        { categoria: 'Productos manufacturados', tier: 4, recursos: [
            { nombre: 'Raciones', unidad: 'u', p: 800, d: 860 },
            { nombre: 'Bienes de consumo', unidad: 'u', p: 210, d: 290 },
            { nombre: 'Medicamentos', unidad: 'u', p: 40, d: 35 }
        ] }
    ],

    // Sistemas en el orden del mapa. control: tuyo | rival. explorado: se conocen sus planetas.
    // Planetas: t = tamaño en la vista (0.5 … 1); dueno: tuyo | rival | null.
    sistemas: [
        {
            id: 'A-12', estrella: 'amarilla', estrellaNombre: 'Estrella amarilla', semilla: 12, energia: 100,
            control: 'tuyo', explorado: true, natal: true,
            saltos: [{ a: 'A-05' }, { a: 'A-15' }, { a: 'I-23', sector: 'Sector 9' }],
            flotas: [
                { nombre: '1.ª Flota', dueno: 'tuyo', donde: 'En órbita de A-12 III', postura: 'Defensa' },
                { nombre: 'Cargueros (6)', dueno: 'tuyo', donde: 'Ruta A-12 → A-15', postura: 'Logística' }
            ],
            instalaciones: ['Astillero civil (Colonia natal)', 'Almacén orbital (Colonia 2) al 96 %'],
            planetas: [
                { num: 'I', tipo: 'volcanico', semilla: 1201, t: 0.55, tamano: 'Pequeño', habitabilidad: 0,
                  distritos: { Yacimiento: 3, Yermo: 2 }, yacimientos: ['Azufre', 'Hematita'] },
                { num: 'II', tipo: 'desertico', semilla: 8284, t: 0.75, tamano: 'Mediano', habitabilidad: 45,
                  dueno: 'tuyo', colonia: 'Colonia 2',
                  distritos: { Orbital: 1, Habitable: 3, Yacimiento: 4, Yermo: 2 }, ranuras: [21, 30],
                  poblacion: 4850, capacidad: 5600, estabilidad: 84, energia: 40,
                  necesidades: [
                      { grupo: 'Básicas', nombre: 'Agua', estado: 'aviso', texto: 'Cubre el 88 %: falta un pozo' },
                      { grupo: 'Básicas', nombre: 'Alimentos', estado: 'peligro', texto: 'Reserva para 9 h' },
                      { grupo: 'Confort', nombre: 'Bienes de consumo', estado: 'ok', texto: 'Cubiertos' },
                      { grupo: 'Confort', nombre: 'Medicamentos', estado: 'ok', texto: 'Cubiertos' },
                      { grupo: 'Lujo', nombre: 'Drogas recreativas', estado: 'aviso', texto: 'Sin suministro' }
                  ],
                  produccion: ['Hematita +1100', 'Cuarzo +600', 'Bauxita +300'],
                  obras: ['Pozo, nivel 2 · faltan 3 h'] },
                { num: 'III', tipo: 'continental', semilla: 1234, t: 0.9, tamano: 'Grande', habitabilidad: 80,
                  dueno: 'tuyo', colonia: 'Colonia natal',
                  distritos: { Orbital: 1, Habitable: 6, Fértil: 4, Yacimiento: 2 }, ranuras: [31, 42],
                  poblacion: 12400, capacidad: 14000, estabilidad: 92, energia: 120,
                  necesidades: [
                      { grupo: 'Básicas', nombre: 'Agua', estado: 'ok', texto: 'Cubierta' },
                      { grupo: 'Básicas', nombre: 'Alimentos', estado: 'ok', texto: 'Cubiertos · 6 d de reserva' },
                      { grupo: 'Confort', nombre: 'Bienes de consumo', estado: 'aviso', texto: 'Cubre el 72 %' },
                      { grupo: 'Confort', nombre: 'Medicamentos', estado: 'ok', texto: 'Cubiertos' },
                      { grupo: 'Lujo', nombre: 'Alimentos enriquecidos', estado: 'ok', texto: 'Cubiertos' }
                  ],
                  produccion: ['Alimentos procesados +1300', 'Acero +520', 'Combustible +380', 'Vegetal +1500'],
                  obras: ['Refinería metalúrgica, nivel 3 · faltan 1 d 4 h'],
                  lunas: [{ num: 'III-a', tipo: 'luna', semilla: 1238, tamano: 'Pequeña', habitabilidad: 5,
                      distritos: { Yacimiento: 2, Yermo: 1 }, yacimientos: ['Cuarzo'],
                      nota: 'Una subcolonia aquí compartiría el almacén de la Colonia natal.' }] },
                { num: 'IV', tipo: 'cinturon', t: 0.95, tamano: 'Cinturón', habitabilidad: 0,
                  distritos: { Yacimiento: 5 }, yacimientos: ['Hematita', 'Bauxita', 'Calcopirita'] },
                { num: 'V', tipo: 'gaseoso', semilla: 1205, t: 1, tamano: 'Gigante', habitabilidad: 0,
                  distritos: { Yacimiento: 4 }, yacimientos: ['Hidrógeno', 'Helio'],
                  lunas: [{ num: 'V-a', tipo: 'luna', semilla: 1251, tamano: 'Pequeña',
                      distritos: { Yacimiento: 1, Yermo: 2 }, yacimientos: ['Grafito'] }, { num: 'V-b', tipo: 'helado', semilla: 1252, tamano: 'Pequeña', habitabilidad: 8,
                      distritos: { Habitable: 1, Yacimiento: 2 }, yacimientos: ['Agua', 'Nitrógeno'] }] },
                { num: 'VI', tipo: 'helado', semilla: 1206, t: 0.6, tamano: 'Pequeño', habitabilidad: 10,
                  distritos: { Habitable: 1, Yacimiento: 2, Yermo: 2 }, yacimientos: ['Agua', 'Nitrógeno'] },
                { num: 'VII', tipo: 'rocoso', semilla: 1207, t: 0.5, tamano: 'Pequeño', habitabilidad: 0,
                  distritos: { Yacimiento: 2, Yermo: 3 }, yacimientos: ['Cuarzo', 'Grafito'] }
            ]
        },
        {
            id: 'A-15', estrella: 'naranja', estrellaNombre: 'Estrella naranja', semilla: 15, energia: 85,
            control: 'rival', explorado: true, combate: 'Combate y bloqueo en curso: tu 2.ª Flota bloquea A-15 III.',
            saltos: [{ a: 'A-12' }, { a: 'C-03', sector: 'Sector 5' }, { a: 'B-01', sector: 'Sector 1', piratas: true }],
            flotas: [
                { nombre: '2.ª Flota', dueno: 'tuyo', donde: 'Bloqueo de A-15 III', postura: 'Bloquear' },
                { nombre: 'Flota de defensa', dueno: 'rival', donde: 'En órbita de A-15 III', postura: 'Estimada: 14 naves' }
            ],
            instalaciones: ['Astillero (OtroJugador), según la última visión'],
            planetas: [
                { num: 'I', tipo: 'rocoso', semilla: 1501, t: 0.5, tamano: 'Pequeño', habitabilidad: 0,
                  distritos: { Yacimiento: 2, Yermo: 2 }, yacimientos: ['Grafito'] },
                { num: 'II', tipo: 'desertico', semilla: 1502, t: 0.7, tamano: 'Mediano', habitabilidad: 35,
                  distritos: { Habitable: 2, Yacimiento: 3, Yermo: 2 }, yacimientos: ['Cuarzo', 'Azufre'] },
                { num: 'III', tipo: 'continental', semilla: 1503, t: 0.8, tamano: 'Grande', habitabilidad: 75,
                  dueno: 'rival', colonia: 'Colonia de OtroJugador', poblacion: 6000, estimado: true,
                  distritos: { Orbital: 1, Habitable: 5, Fértil: 3 },
                  nota: 'Bloqueada por tu 2.ª Flota: sin comercio desde hace 2 d.' },
                { num: 'IV', tipo: 'cinturon', t: 0.95, tamano: 'Cinturón', habitabilidad: 0,
                  distritos: { Yacimiento: 4 }, yacimientos: ['Hematita', 'Calcopirita'] },
                { num: 'V', tipo: 'gaseoso', semilla: 1505, t: 1, tamano: 'Gigante', habitabilidad: 0,
                  distritos: { Yacimiento: 4 }, yacimientos: ['Hidrógeno', 'Nitrógeno'] }
            ]
        },
        {
            id: 'A-09', estrella: 'enana-roja', estrellaNombre: 'Enana roja', semilla: 9, energia: 60,
            control: 'rival', explorado: true,
            saltos: [{ a: 'A-07' }, { a: 'A-14' }, { a: 'A-17' }],
            flotas: [],
            instalaciones: [],
            planetas: [
                { num: 'I', tipo: 'rocoso', semilla: 901, t: 0.55, tamano: 'Pequeño', habitabilidad: 0,
                  distritos: { Yacimiento: 2, Yermo: 2 }, yacimientos: ['Bauxita'] },
                { num: 'II', tipo: 'oceanico', semilla: 902, t: 0.8, tamano: 'Grande', habitabilidad: 70,
                  dueno: 'rival', colonia: 'Colonia de OtroJugador', poblacion: 3000, estimado: true,
                  distritos: { Orbital: 1, Habitable: 4, Fértil: 2 } },
                { num: 'III', tipo: 'gaseoso', semilla: 903, t: 1, tamano: 'Gigante', habitabilidad: 0,
                  distritos: { Yacimiento: 3 }, yacimientos: ['Hidrógeno', 'Helio'] }
            ]
        },
        {
            id: 'A-17', estrella: 'gigante-azul', estrellaNombre: 'Gigante azul', semilla: 17, energia: 160,
            control: 'rival', explorado: false,
            saltos: [{ a: 'A-14' }, { a: 'A-09' }]
        },
        {
            id: 'A-05', estrella: 'gigante-azul', estrellaNombre: 'Gigante azul', semilla: 5, energia: 160,
            control: 'rival', explorado: false,
            saltos: [{ a: 'A-12' }, { a: 'A-07' }, { a: 'A-14' }]
        },
        {
            id: 'A-14', estrella: 'amarilla', estrellaNombre: 'Estrella amarilla', semilla: 14, energia: 100,
            control: 'rival', explorado: true,
            saltos: [{ a: 'A-09' }, { a: 'A-17' }, { a: 'A-05' }, { a: 'A-07' }],
            flotas: [],
            instalaciones: [],
            planetas: [
                { num: 'I', tipo: 'desertico', semilla: 1401, t: 0.6, tamano: 'Pequeño', habitabilidad: 30,
                  distritos: { Habitable: 1, Yacimiento: 3, Yermo: 1 }, yacimientos: ['Cuarzo'] },
                { num: 'II', tipo: 'continental', semilla: 1402, t: 0.85, tamano: 'Grande', habitabilidad: 65,
                  distritos: { Habitable: 5, Fértil: 3, Yacimiento: 2 }, yacimientos: ['Hematita'],
                  nota: 'Sin colonizar y habitable: buen destino para la próxima colonia.' },
                { num: 'III', tipo: 'gaseoso', semilla: 1403, t: 1, tamano: 'Gigante', habitabilidad: 0,
                  distritos: { Yacimiento: 4 }, yacimientos: ['Hidrógeno'],
                  lunas: [{ num: 'III-a', tipo: 'rocoso', semilla: 1431 }] }
            ]
        },
        {
            id: 'A-07', estrella: 'enana-roja', estrellaNombre: 'Enana roja', semilla: 7, energia: 60,
            control: 'rival', explorado: false,
            saltos: [{ a: 'A-05' }, { a: 'A-09' }, { a: 'A-14' }]
        }
    ]
};
