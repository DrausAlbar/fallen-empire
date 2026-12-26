// Motor de planetas en 3D (WebGL, sin librerías). Cada planeta se genera por procedimiento en la tarjeta gráfica a
// partir de su tipo y de una semilla: la misma semilla da siempre el mismo planeta. Se pinta por capas:
//   relieve (ruido fractal) → agua bajo el nivel del mar → tierras según altura y humedad → cráteres, dunas, lava →
//   casquetes polares → luz de la estrella (con brillo en el agua) → luces de ciudades en la cara nocturna →
//   nubes → atmósfera (borde y halo) → anillos (con la sombra del planeta).
// La esfera no es una malla: cada píxel calcula si cae en el planeta, en el halo o en los anillos.
//
// Uso:
//   const motor = new PlanetaMotor.Motor(canvas);          // un lienzo vivo (se puede girar)
//   motor.dibujar(PlanetaMotor.parametros('continental', 42), segundos);
//   const motor = await PlanetaMotor.Motor.crear(canvas);   // lo mismo sin parar la página mientras se compila
//   const url = PlanetaMotor.instantanea(parametros, 128);  // imagen fija (para listas: un solo lienzo para todas)
// Las páginas del juego lo usan a través de js/astros.js, que dibuja en un hilo aparte y guarda las imágenes. Este
// archivo se carga también en ese hilo: fuera de crearLienzo no debe tocar la página.
// Al cambiar cómo se dibuja un astro, subir VERSION en js/imagenes-guardadas.js.
//   PlanetaMotor.parametrosEstrella('gigante-azul', 7)        // también dibuja estrellas
const PlanetaMotor = (() => {
    'use strict';

    const VERTICES = 'attribute vec2 a; void main() { gl_Position = vec4(a, 0.0, 1.0); }';

    const FRAGMENTOS = `
precision highp float;
uniform vec2 uRes;
uniform float uTiempo, uGiro, uR, uGas, uNivelMar, uPolos, uNubes, uAtmGrosor, uLuces, uCrateres, uLava, uDunas;
uniform float uAnillos, uAbre, uInclina, uModo, uHaces, uEGrano, uEManchas, uECorona, uERayos;
uniform vec3 uSemilla, uC0, uC1, uC2, uC3, uC4, uC5, uAtmColor, uNubesColor, uLuz, uAnilloColor;

// --- ruido simplex 3D (Ashima Arts / Stefan Gustavson, licencia MIT) ---
vec3 mod289(vec3 x) { return x - floor(x * (1.0 / 289.0)) * 289.0; }
vec4 mod289(vec4 x) { return x - floor(x * (1.0 / 289.0)) * 289.0; }
vec4 permute(vec4 x) { return mod289(((x * 34.0) + 1.0) * x); }
vec4 taylorInvSqrt(vec4 r) { return 1.79284291400159 - 0.85373472095314 * r; }
float snoise(vec3 v) {
    const vec2 C = vec2(1.0 / 6.0, 1.0 / 3.0);
    const vec4 D = vec4(0.0, 0.5, 1.0, 2.0);
    vec3 i = floor(v + dot(v, C.yyy));
    vec3 x0 = v - i + dot(i, C.xxx);
    vec3 g = step(x0.yzx, x0.xyz);
    vec3 l = 1.0 - g;
    vec3 i1 = min(g.xyz, l.zxy);
    vec3 i2 = max(g.xyz, l.zxy);
    vec3 x1 = x0 - i1 + C.xxx;
    vec3 x2 = x0 - i2 + C.yyy;
    vec3 x3 = x0 - D.yyy;
    i = mod289(i);
    vec4 p = permute(permute(permute(i.z + vec4(0.0, i1.z, i2.z, 1.0))
                                   + i.y + vec4(0.0, i1.y, i2.y, 1.0))
                                   + i.x + vec4(0.0, i1.x, i2.x, 1.0));
    float n_ = 0.142857142857;
    vec3 ns = n_ * D.wyz - D.xzx;
    vec4 j = p - 49.0 * floor(p * ns.z * ns.z);
    vec4 x_ = floor(j * ns.z);
    vec4 y_ = floor(j - 7.0 * x_);
    vec4 x = x_ * ns.x + ns.yyyy;
    vec4 y = y_ * ns.x + ns.yyyy;
    vec4 h = 1.0 - abs(x) - abs(y);
    vec4 b0 = vec4(x.xy, y.xy);
    vec4 b1 = vec4(x.zw, y.zw);
    vec4 s0 = floor(b0) * 2.0 + 1.0;
    vec4 s1 = floor(b1) * 2.0 + 1.0;
    vec4 sh = -step(h, vec4(0.0));
    vec4 a0 = b0.xzyw + s0.xzyw * sh.xxyy;
    vec4 a1 = b1.xzyw + s1.xzyw * sh.zzww;
    vec3 p0 = vec3(a0.xy, h.x);
    vec3 p1 = vec3(a0.zw, h.y);
    vec3 p2 = vec3(a1.xy, h.z);
    vec3 p3 = vec3(a1.zw, h.w);
    vec4 norm = taylorInvSqrt(vec4(dot(p0, p0), dot(p1, p1), dot(p2, p2), dot(p3, p3)));
    p0 *= norm.x; p1 *= norm.y; p2 *= norm.z; p3 *= norm.w;
    vec4 m = max(0.6 - vec4(dot(x0, x0), dot(x1, x1), dot(x2, x2), dot(x3, x3)), 0.0);
    m = m * m;
    return 42.0 * dot(m * m, vec4(dot(p0, x0), dot(p1, x1), dot(p2, x2), dot(p3, x3)));
}

// ruido fractal: varias capas de ruido, cada una al doble de detalle y la mitad de fuerza
float fbm(vec3 p) {
    float s = 0.0, a = 0.5;
    for (int i = 0; i < 5; i++) { s += a * snoise(p); p = p * 2.03 + vec3(17.1, 3.7, 9.2); a *= 0.5; }
    return s;
}

// ruido de crestas: líneas finas (grietas de lava)
float crestas(vec3 p) {
    float s = 0.0, a = 0.5;
    for (int i = 0; i < 4; i++) { float n = 1.0 - abs(snoise(p)); s += a * n * n; p *= 2.1; a *= 0.5; }
    return s;
}

vec3 hash33(vec3 p) {
    p = vec3(dot(p, vec3(127.1, 311.7, 74.7)), dot(p, vec3(269.5, 183.3, 246.1)), dot(p, vec3(113.5, 271.9, 124.6)));
    return fract(sin(p) * 43758.5453123);
}

// cráteres: celdas (Worley); cada celda tiene o no cráter y su propio tamaño. Hundido en el centro, borde alzado.
float crater(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    float d = 8.0, id = 0.0;
    for (int x = -1; x <= 1; x++)
    for (int y = -1; y <= 1; y++)
    for (int z = -1; z <= 1; z++) {
        vec3 o = vec3(float(x), float(y), float(z));
        vec3 h = hash33(i + o);
        vec3 r = o + h - f;
        float dd = dot(r, r);
        if (dd < d) { d = dd; id = h.x; }
    }
    d = sqrt(d);
    float k = 0.22 + 0.25 * fract(id * 7.0);
    float hoyo = 1.0 - smoothstep(0.0, k, d);
    float borde = smoothstep(k * 0.75, k, d) * (1.0 - smoothstep(k, k * 1.35, d));
    return (borde * 0.6 - hoyo * 0.8) * step(0.45, id);
}

// Modo estrella: superficie granulada con manchas y el borde más oscuro; corona con rayos que se mueven; haces de
// púlsar que giran. uLuz es aquí el color de la estrella y uR su radio. Cada rasgo tiene su barra (0..1):
// uEGrano (granulado), uEManchas (cuántas manchas), uECorona (alcance y fuerza), uERayos (lo marcados que están los
// rayos), uHaces (fuerza de los haces; 0 = sin haces).
vec4 estrella(vec2 p) {
    float r = length(p);
    vec3 base = uLuz;
    if (r < uR) {
        float z = sqrt(uR * uR - r * r);
        vec3 n = vec3(p, z) / uR;
        float cg = cos(uTiempo * 0.03), sg = sin(uTiempo * 0.03);
        vec3 q = vec3(cg * n.x + sg * n.z, n.y, -sg * n.x + cg * n.z);
        float grano = fbm(q * mix(5.0, 14.0, uEGrano) + uSemilla + vec3(0.0, 0.0, uTiempo * 0.04));
        float limite = mix(0.97, 0.62, uEManchas);
        float manchas = uEManchas > 0.001
            ? smoothstep(limite, limite + 0.08, snoise(q * 3.0 + uSemilla.zxy) * 0.5 + 0.5) : 0.0;
        vec3 col = mix(base, vec3(1.0), 0.6) * (1.0 + uEGrano * 0.35 * grano);
        col = mix(col, base * 0.5, manchas * 0.65);
        col = mix(base * 0.75, col, pow(n.z, 0.45));
        return vec4(min(col * 1.1, vec3(1.0)), 1.0);
    }
    float d = (r - uR) / uR;
    float ang = atan(p.y, p.x);
    float rayos = snoise(vec3(cos(ang) * 2.5, sin(ang) * 2.5, d * 1.5 - uTiempo * 0.08) + uSemilla);
    float g = exp(-d * mix(7.0, 1.8, uECorona)) * (0.55 + 0.6 * uERayos * rayos) * mix(0.4, 1.2, uECorona)
            + exp(-d * 14.0) * 0.8;
    if (uHaces > 0.0) {
        float a = uTiempo * 0.6 + uSemilla.x;
        vec2 dir = vec2(cos(a), sin(a));
        g += exp(-abs(p.x * dir.y - p.y * dir.x) * 45.0) * exp(-d * 0.5) * 0.9 * uHaces;
    }
    g *= 1.0 - smoothstep(0.7, 1.0, r);   // la corona se apaga antes del borde de la imagen (sin recuadro)
    float al = clamp(g, 0.0, 1.0);
    return vec4(mix(base, vec3(1.0), 0.25) * al, al);
}

void main() {
    vec2 p = (gl_FragCoord.xy * 2.0 - uRes) / min(uRes.x, uRes.y);
    if (uModo > 0.5) { gl_FragColor = estrella(p); return; }
    vec3 L = normalize(vec3(-0.55, 0.35, 0.75));          // luz de la estrella: arriba a la izquierda, por delante

    // eje del planeta (y de los anillos): inclinado en pantalla y abierto hacia quien mira
    vec3 eje = normalize(vec3(-sin(uInclina) * cos(uAbre), cos(uInclina) * cos(uAbre), sin(uAbre)));
    vec3 der = normalize(cross(eje, vec3(0.0, 0.0, 1.0)));
    vec3 fre = cross(der, eje);
    float cg = cos(uGiro), sg = sin(uGiro);

    float r = length(p);
    vec4 res = vec4(0.0);
    float zP = -10.0;

    if (r < uR) {
        float z = sqrt(uR * uR - r * r);
        zP = z;
        vec3 n = vec3(p, z) / uR;
        // punto en coordenadas del planeta (girando sobre su eje)
        vec3 q0 = vec3(dot(n, der), dot(n, eje), dot(n, fre));
        vec3 q = vec3(cg * q0.x + sg * q0.z, q0.y, -sg * q0.x + cg * q0.z);
        vec3 l0 = vec3(dot(L, der), dot(L, eje), dot(L, fre));
        vec3 Lp = vec3(cg * l0.x + sg * l0.z, l0.y, -sg * l0.x + cg * l0.z);

        vec3 col;
        bool agua = false;
        float tierra = 0.0, lava = 0.0, hielo = 0.0, luzCiudad = 0.0;

        if (uGas > 0.5) {
            // gigante gaseoso: bandas por latitud, retorcidas por turbulencia que avanza con el tiempo
            float y = q.y * 3.2 + fbm(vec3(q.x * 2.0, q.y * 9.0, q.z * 2.0) + uSemilla + vec3(uTiempo * 0.01, 0.0, 0.0)) * 0.28;
            float b = 0.5 + 0.5 * sin(y * 8.17 + snoise(vec3(y * 1.7, uSemilla.x, 0.0)) * 2.0);
            float b2 = 0.5 + 0.5 * sin(y * 19.5 + 1.7);
            col = mix(mix(uC2, uC3, b), mix(uC4, uC5, b2), 0.35 + 0.3 * snoise(vec3(y * 0.8, uSemilla.y, 1.0)));
            col = mix(col, uC1, 0.25 * (1.0 - smoothstep(0.0, 0.35, abs(q.y))));
        } else {
            // relieve
            vec3 s = q * 1.6 + uSemilla;
            float hBase = fbm(s) * 0.5 + 0.5;
            float h = hBase;
            float cr = 0.0;
            if (uCrateres > 0.0) {
                cr = crater(q * 4.0 + uSemilla) * 0.6 + crater(q * 9.0 + uSemilla.yzx) * 0.4;
                h += cr * uCrateres * 0.18;
            }
            // relieve sombreado: compara la altura con la de un punto un poco hacia la estrella
            float hLuz = fbm(s + Lp * 0.02) * 0.5 + 0.5;
            float bulto = clamp((hBase - hLuz) * 14.0, -0.45, 0.45);

            float mar = uNivelMar < 0.001 ? -1.0 : mix(0.30, 0.72, uNivelMar);
            if (h < mar) {
                agua = true;
                col = mix(uC1, uC0, clamp((mar - h) / 0.16, 0.0, 1.0));
            } else {
                tierra = 1.0;
                float base = max(mar, 0.25);
                float t = clamp((h - base) / (0.85 - base), 0.0, 1.0);
                float humedad = fbm(q * 1.3 + uSemilla.zxy) * 0.5 + 0.5;
                vec3 llano = mix(uC3, uC2, smoothstep(0.45, 0.68, humedad));
                col = mix(uC2, llano, smoothstep(0.0, 0.07, t));
                col = mix(col, uC4, smoothstep(0.35, 0.72, t));
                col = mix(col, uC5, smoothstep(0.80, 0.96, t));
                col *= 1.0 + bulto;
                col *= 1.0 + cr * uCrateres * 0.45;
                // dunas: mares de arena en zonas bajas; la barra decide cuánta superficie cubren y lo marcadas que son
                if (uDunas > 0.0) {
                    float campo = fbm(q * 1.8 + uSemilla.yzx + 11.0) * 0.5 + 0.5;
                    float limiteD = 1.0 - sqrt(uDunas) * 0.85;           // superficie cubierta: crece deprisa al principio
                    float zonaDunas = smoothstep(limiteD, limiteD + 0.08, campo) * (1.0 - smoothstep(0.45, 0.75, t));
                    // ondas cortas y retorcidas, en dos direcciones, para que no salgan rayas regulares
                    vec3 qd = q + 0.12 * vec3(snoise(q * 6.0 + 1.3), snoise(q * 6.0 + 4.1), snoise(q * 6.0 + 8.7));
                    float ola = sin(dot(qd, vec3(95.0, 30.0, 52.0)) + fbm(q * 4.0) * 5.0)
                              + 0.5 * sin(dot(qd, vec3(-40.0, 70.0, 25.0)));
                    float cresta = pow(clamp(0.5 + 0.35 * ola, 0.0, 1.0), 2.0);
                    vec3 arena = mix(uC2, vec3(0.93, 0.78, 0.5), 0.3);
                    col = mix(col, arena * (0.8 + 0.32 * cresta), zonaDunas * (0.55 + 0.45 * uDunas));
                }
                // ciudades: de día, manchas grises de construcciones en los llanos; de noche, sus luces (más abajo)
                if (uLuces > 0.0) {
                    float fuerza = min(1.0, uLuces * 1.5);
                    float zonaC = smoothstep(0.5, 0.72, fbm(q * 3.0 + uSemilla.yxz) * 0.5 + 0.5 + uLuces * 0.25)
                                * (1.0 - smoothstep(0.55, 0.8, t));
                    // manchas urbanas: núcleo claro y denso, con calles (ruido fino) que lo rompen
                    float trama = smoothstep(-0.1, 0.5, snoise(q * 55.0 + uSemilla));
                    float calles = 0.75 + 0.45 * smoothstep(0.0, 0.6, snoise(q * 220.0 + uSemilla.zxy));
                    vec3 gris = vec3(0.66, 0.63, 0.58) * calles;
                    col = mix(col, gris, zonaC * trama * fuerza * 0.85);
                    luzCiudad = zonaC * smoothstep(0.5, 0.9, snoise(q * 70.0 + uSemilla)) * fuerza;
                }
            }
            // lava: la barra decide la extensión. Poca: algunas grietas sueltas; más: grietas más anchas y numerosas;
            // por encima de la mitad, además, llena las zonas más bajas (mares de lava). Nunca bajo el agua.
            if (uLava > 0.0 && !agua) {
                float grieta = crestas(q * 2.4 + uSemilla);
                float umbral = mix(0.86, 0.5, uLava);
                float fisura = smoothstep(umbral, umbral + 0.05, grieta);
                float nivelLava = clamp(uLava * 1.6 - 0.6, 0.0, 1.0) * 0.5;
                float mares = 1.0 - smoothstep(nivelLava - 0.03, nivelLava, h);
                lava = max(fisura, mares);
                float costra = smoothstep(umbral - 0.12, umbral, grieta);   // roca quemada alrededor de las grietas
                col = mix(col, vec3(0.1, 0.07, 0.06), max(costra * 0.8, lava));
                lava *= 0.8 + 0.2 * snoise(q * 12.0 + vec3(uTiempo * 0.05));
            }
            // casquetes polares
            if (uPolos > 0.001) {
                float lat = abs(q.y);
                float limite = 1.0 - uPolos * 0.5 + fbm(q * 4.0 + 7.0) * 0.07;
                hielo = smoothstep(limite, limite + 0.035, lat);
                col = mix(col, vec3(0.93, 0.96, 1.0), hielo);
            }
        }

        // luz de la estrella, con el paso al lado nocturno suavizado
        float ndl = dot(n, L);
        float luz = smoothstep(-0.12, 0.55, ndl);
        vec3 c = col * (0.025 + luz * 0.92) * uLuz;
        if (agua) {
            vec3 hv = normalize(L + vec3(0.0, 0.0, 1.0));
            c += uLuz * pow(max(dot(n, hv), 0.0), 60.0) * 0.55 * luz * (1.0 - hielo);
        }
        c += vec3(1.0, 0.36, 0.06) * lava * 1.5;

        // luces de las ciudades en la cara nocturna
        if (luzCiudad > 0.0) {
            float noche = 1.0 - smoothstep(-0.15, 0.12, ndl);
            c += vec3(1.0, 0.72, 0.38) * luzCiudad * noche * (1.0 - hielo) * 1.7;
        }

        // nubes: otra capa que gira un poco más deprisa que la superficie
        if (uNubes > 0.001) {
            float cn = cos(uTiempo * 0.025), sn = sin(uTiempo * 0.025);
            vec3 qc = vec3(cn * q.x + sn * q.z, q.y, -sn * q.x + cn * q.z);
            vec3 w = qc * 2.2 + uSemilla.zyx;
            w += 0.5 * vec3(snoise(w + 3.1), snoise(w + 5.3), snoise(w + 7.7));
            float d = fbm(w) * 0.5 + 0.5;
            float cubre = smoothstep(1.0 - uNubes, 1.0 - uNubes + 0.3, d + 0.04);
            c = mix(c, uNubesColor * (0.03 + luz * 0.95) * uLuz, cubre * 0.88);
        }

        // atmósfera vista de frente: más fuerte en el borde
        float borde = pow(1.0 - n.z, 3.0);
        c += uAtmColor * uAtmGrosor * (borde * 1.05 + 0.02) * smoothstep(-0.35, 0.6, ndl) * uLuz;

        res = vec4(min(c, vec3(1.0)), 1.0);
    } else if (uAtmGrosor > 0.0) {
        // halo de la atmósfera fuera del disco, solo del lado iluminado
        float d = (r - uR) / uR;
        float g = exp(-d * mix(32.0, 9.0, uAtmGrosor)) * uAtmGrosor;
        float cara = smoothstep(-0.5, 0.7, dot(normalize(vec3(p, 0.0)), L));
        float a = clamp(g * cara * 1.3, 0.0, 1.0);
        res = vec4(uAtmColor * uLuz * a, a);
    }

    // anillos: plano del ecuador; delante o detrás del planeta según la profundidad
    if (uAnillos > 0.5) {
        vec3 o = vec3(p, 5.0);
        float den = -eje.z;
        if (abs(den) > 1e-4) {
            float t = -dot(o, eje) / den;
            vec3 P = o + t * vec3(0.0, 0.0, -1.0);
            float rr = length(P) / uR;
            if (rr > 1.35 && rr < 2.25) {
                float x = (rr - 1.35) / 0.9;
                float dens = 0.55 + 0.45 * snoise(vec3(rr * 22.0, uSemilla.x, 0.0));
                dens *= 0.7 + 0.3 * snoise(vec3(rr * 90.0, uSemilla.y, 0.0));
                dens *= smoothstep(0.0, 0.06, x) * (1.0 - smoothstep(0.9, 1.0, x));
                dens *= 1.0 - (1.0 - smoothstep(0.0, 0.018, abs(x - 0.62))) * 0.92;
                float a = dot(P, L);
                float sombra = (a < 0.0 && length(P - a * L) < uR) ? 0.12 : 1.0;
                float al = clamp(dens, 0.0, 1.0) * 0.85;
                vec4 an = vec4(uAnilloColor * (0.2 + 0.85 * sombra) * uLuz * al, al);
                bool delante = r >= uR || P.z > zP;
                res = delante ? an + res * (1.0 - an.a) : res + an * (1.0 - res.a);
            }
        }
    }

    gl_FragColor = res;
}`;

    // Tipos de planeta (los del catálogo de lugares, sin el cinturón, que no es una esfera). Paleta de 6 colores:
    // agua profunda, agua somera, costa/seco, llano, alto, cumbre. Los valores son los de partida de cada capa.
    const TIPOS = {
        continental: { nombre: 'Continental', paleta: ['#0b2a5a', '#1f6fa8', '#c8b27a', '#3f7d3a', '#6b5a3c', '#ececec'],
            nivelMar: 0.5, polos: 0.35, nubes: 0.5, atmColor: '#6fb6ff', atmGrosor: 0.6, luces: 0.45, anillo: '#d8cdb8' },
        oceanico: { nombre: 'Oceánico', paleta: ['#062a4f', '#1b8fb8', '#d8c99a', '#2f8a55', '#5d6b4a', '#f0f0f0'],
            nivelMar: 0.88, polos: 0.25, nubes: 0.42, atmColor: '#7cc4ff', atmGrosor: 0.7, luces: 0.2, anillo: '#c9d8e0' },
        desertico: { nombre: 'Desértico', paleta: ['#5a3d1f', '#8a6a3a', '#e3c07a', '#c9934f', '#9a5f33', '#6e4127'],
            nivelMar: 0, polos: 0.08, nubes: 0.1, atmColor: '#e8b27a', atmGrosor: 0.35, luces: 0.12, dunas: 1, anillo: '#e0c49a' },
        helado: { nombre: 'Helado', paleta: ['#4f7a9a', '#a9d3ea', '#dfeef7', '#c3d7e3', '#9fb3c2', '#ffffff'],
            nivelMar: 0.55, polos: 0.95, nubes: 0.25, atmColor: '#bfe3ff', atmGrosor: 0.35, luces: 0, anillo: '#dfe9f0' },
        volcanico: { nombre: 'Volcánico', paleta: ['#2a0d05', '#3a1408', '#2b2422', '#3a302c', '#4a3d36', '#6a5a50'],
            nivelMar: 0, polos: 0, nubes: 0.3, nubesColor: '#6b625d', atmColor: '#ff7a3a', atmGrosor: 0.4, luces: 0, lava: 0.55,
            anillo: '#8a7a70' },
        rocoso: { nombre: 'Rocoso', paleta: ['#3a3633', '#55504c', '#6e6a66', '#8c8782', '#a8a39d', '#c9c4be'],
            nivelMar: 0, polos: 0.12, nubes: 0, atmColor: '#c9c0b5', atmGrosor: 0.12, luces: 0, crateres: 0.7, anillo: '#b5aca2' },
        gaseoso: { nombre: 'Gaseoso', paleta: ['#7a4a2a', '#b57a45', '#c99a5b', '#e8d3a8', '#a3623a', '#f3e7cf'],
            nivelMar: 0, polos: 0, nubes: 0, atmColor: '#f0c890', atmGrosor: 0.45, luces: 0, gas: 1, anillos: true,
            anillo: '#d9c7a5' },
        luna: { nombre: 'Luna', paleta: ['#3d3d3d', '#5a5a5a', '#8f8f8f', '#a9a9a9', '#c2c2c2', '#dadada'],
            nivelMar: 0, polos: 0, nubes: 0, atmColor: '#ffffff', atmGrosor: 0, luces: 0, crateres: 1, anillo: '#aaaaaa' },
    };

    // Color de la luz según el tipo de estrella del sistema. Solo tiñe: la luz es blanca con esta parte del color de la
    // estrella, para que el planeta conserve sus colores.
    const TINTE_ESTRELLA = 0.3;
    // Tipos de estrella del catálogo de lugares (EST01–EST08): color (también tiñe la luz de sus planetas) y valores
    // de partida para dibujarla: tamano (radio), granulado, manchas, corona, rayos, haces y velocidad (0..1).
    const ESTRELLAS = {
        'enana-roja': { nombre: 'Enana roja', color: '#E57373', tamano: 0.3, granulado: 0.55, manchas: 0.45, corona: 0.35, rayos: 0.4 },
        naranja: { nombre: 'Naranja', color: '#FFB74D', tamano: 0.34, granulado: 0.5, manchas: 0.35, corona: 0.45, rayos: 0.5 },
        amarilla: { nombre: 'Amarilla', color: '#FFF176', tamano: 0.36, granulado: 0.5, manchas: 0.3, corona: 0.5, rayos: 0.5 },
        blanca: { nombre: 'Blanca', color: '#F5F5F5', tamano: 0.36, granulado: 0.4, manchas: 0.15, corona: 0.6, rayos: 0.55 },
        'gigante-azul': { nombre: 'Gigante azul', color: '#64B5F6', tamano: 0.45, granulado: 0.35, manchas: 0.1, corona: 0.8, rayos: 0.7 },
        'gigante-roja': { nombre: 'Gigante roja', color: '#EF5350', tamano: 0.47, granulado: 0.8, manchas: 0.5, corona: 0.55, rayos: 0.35 },
        'enana-blanca': { nombre: 'Enana blanca', color: '#E0E0E0', tamano: 0.2, granulado: 0.2, manchas: 0, corona: 0.65, rayos: 0.6 },
        pulsar: { nombre: 'Púlsar', color: '#CE93D8', tamano: 0.13, granulado: 0.2, manchas: 0, corona: 0.55, rayos: 0.7, haces: 0.9, velocidad: 0.5 },
    };

    // Parámetros completos para dibujar una estrella (no un planeta) con el mismo motor: los valores de su tipo, que
    // luego se pueden cambiar uno a uno.
    function parametrosEstrella(tipo, semilla) {
        const clave = ESTRELLAS[tipo] ? tipo : 'amarilla';
        const e = ESTRELLAS[clave];
        return {
            modo: 'estrella', estrella: clave, semilla, color: e.color, tamano: e.tamano,
            granulado: e.granulado, manchas: e.manchas, corona: e.corona, rayos: e.rayos,
            haces: e.haces || 0, velocidad: e.velocidad ?? 0.33,
        };
    }

    // Parámetros completos de un planeta: los valores de su tipo, que luego se pueden cambiar uno a uno.
    function parametros(tipo, semilla) {
        const t = TIPOS[tipo] || TIPOS.continental;
        return {
            tipo, semilla,
            nivelMar: t.nivelMar, polos: t.polos, nubes: t.nubes, nubesColor: t.nubesColor || '#ffffff',
            atmColor: t.atmColor, atmGrosor: t.atmGrosor, luces: t.luces,
            crateres: t.crateres || 0, lava: t.lava || 0, dunas: t.dunas || 0,
            anillos: !!t.anillos, apertura: 0.35, inclinacion: 0.35, velocidad: 0.12, estrella: 'amarilla',
        };
    }

    const rgb = hex => [1, 3, 5].map(i => parseInt(hex.slice(i, i + 2), 16) / 255);

    // la semilla (un número entero) pasa a un desplazamiento en el espacio del ruido
    const desplazamiento = s => [((s * 12.9898) % 97) + 0.31, ((s * 78.233) % 89) + 0.57, ((s * 37.719) % 83) + 0.13];

    const MS_ENTRE_CONSULTAS = 30;   // cada cuánto se mira si la tarjeta gráfica ha terminado de compilar

    class Motor {
        // Compila el programa parando la página hasta que acaba (la primera vez pueden ser segundos). En las páginas del
        // juego se usa Motor.crear, que espera sin pararla.
        constructor(canvas, opciones = {}) {
            this.encargarPrograma(canvas, opciones);
            this.prepararPrograma();
        }

        // Promesa con un motor listo. La tarjeta compila por su cuenta y aquí solo se pregunta de vez en cuando; en un
        // navegador que no lo permita, se compila como en el constructor.
        static async crear(canvas, opciones = {}) {
            const motor = Object.create(Motor.prototype);
            motor.encargarPrograma(canvas, opciones);
            await motor.programaCompilado();
            motor.prepararPrograma();
            return motor;
        }

        // encarga compilar y enlazar sin preguntar por el resultado: preguntar es lo que obliga a esperar
        encargarPrograma(canvas, opciones) {
            this.canvas = canvas;
            const gl = canvas.getContext('webgl', { premultipliedAlpha: true, alpha: true,
                preserveDrawingBuffer: !!opciones.conservar, antialias: false });
            if (!gl) throw new Error('Este navegador no tiene WebGL');
            this.gl = gl;
            this.enParalelo = gl.getExtension('KHR_parallel_shader_compile');
            const programa = this.programa = gl.createProgram();
            this.sombreadores = [[gl.VERTEX_SHADER, VERTICES], [gl.FRAGMENT_SHADER, FRAGMENTOS]].map(([tipo, codigo]) => {
                const s = gl.createShader(tipo);
                gl.shaderSource(s, codigo);
                gl.compileShader(s);
                gl.attachShader(programa, s);
                return s;
            });
            gl.linkProgram(programa);
        }

        async programaCompilado() {
            const { gl, programa, enParalelo } = this;
            while (enParalelo && !gl.isContextLost()
                    && !gl.getProgramParameter(programa, enParalelo.COMPLETION_STATUS_KHR)) {
                await new Promise(listo => setTimeout(listo, MS_ENTRE_CONSULTAS));
            }
        }

        prepararPrograma() {
            const { gl, programa } = this;
            if (!gl.getProgramParameter(programa, gl.LINK_STATUS)) {
                const errores = this.sombreadores.map(s => gl.getShaderInfoLog(s)).filter(Boolean);
                throw new Error(errores.join('\n') || gl.getProgramInfoLog(programa) || 'No se pudo compilar el planeta');
            }
            gl.useProgram(programa);
            // un triángulo que cubre todo el lienzo
            gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
            gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
            const a = gl.getAttribLocation(programa, 'a');
            gl.enableVertexAttribArray(a);
            gl.vertexAttribPointer(a, 2, gl.FLOAT, false, 0, 0);
            this.u = {};
            const n = gl.getProgramParameter(programa, gl.ACTIVE_UNIFORMS);
            for (let i = 0; i < n; i++) {
                const nombre = gl.getActiveUniform(programa, i).name;
                this.u[nombre] = gl.getUniformLocation(programa, nombre);
            }
        }

        // ajusta el tamaño interno del lienzo a su tamaño en pantalla (con la densidad de píxeles, máximo 2)
        ajustar() {
            const dpr = Math.min(window.devicePixelRatio || 1, 2);
            const w = Math.round(this.canvas.clientWidth * dpr), h = Math.round(this.canvas.clientHeight * dpr);
            if (w && h && (this.canvas.width !== w || this.canvas.height !== h)) {
                this.canvas.width = w;
                this.canvas.height = h;
            }
        }

        // p: parámetros (parametros()); segundos: tiempo de la animación; giroExtra: giro a mano (radianes)
        dibujar(p, segundos = 0, giroExtra = 0) {
            const { gl, u } = this;
            const t = TIPOS[p.tipo] || TIPOS.continental;
            const f1 = (k, v) => u[k] && gl.uniform1f(u[k], v);
            const f3 = (k, v) => u[k] && gl.uniform3fv(u[k], v);
            gl.viewport(0, 0, this.canvas.width, this.canvas.height);
            gl.clearColor(0, 0, 0, 0);
            gl.clear(gl.COLOR_BUFFER_BIT);
            gl.uniform2f(u.uRes, this.canvas.width, this.canvas.height);
            f1('uTiempo', segundos);
            const estrella = ESTRELLAS[p.estrella] || ESTRELLAS.amarilla;
            if (p.modo === 'estrella') {
                f1('uModo', 1);
                f1('uTiempo', segundos * (p.velocidad ?? 0.33) * 3);
                f1('uR', p.tamano ?? estrella.tamano);
                f1('uHaces', p.haces ?? 0);
                f1('uEGrano', p.granulado ?? estrella.granulado);
                f1('uEManchas', p.manchas ?? estrella.manchas);
                f1('uECorona', p.corona ?? estrella.corona);
                f1('uERayos', p.rayos ?? estrella.rayos);
                f3('uLuz', rgb(p.color || estrella.color));
                f3('uSemilla', desplazamiento(p.semilla));
                gl.drawArrays(gl.TRIANGLES, 0, 3);
                return;
            }
            f1('uModo', 0);
            f1('uGiro', segundos * p.velocidad + giroExtra);
            f1('uR', p.anillos ? 0.43 : 0.62);
            f1('uGas', t.gas ? 1 : 0);
            f1('uNivelMar', p.nivelMar);
            f1('uPolos', p.polos);
            f1('uNubes', p.nubes);
            f1('uAtmGrosor', p.atmGrosor);
            f1('uLuces', p.luces);
            f1('uCrateres', p.crateres);
            f1('uLava', p.lava);
            f1('uDunas', p.dunas);
            f1('uAnillos', p.anillos ? 1 : 0);
            f1('uAbre', 0.12 + p.apertura * 0.9);
            f1('uInclina', (p.inclinacion - 0.5) * 1.2);
            f3('uSemilla', desplazamiento(p.semilla));
            t.paleta.forEach((c, i) => f3('uC' + i, rgb(c)));
            f3('uAtmColor', rgb(p.atmColor));
            f3('uNubesColor', rgb(p.nubesColor));
            f3('uLuz', rgb(estrella.color).map(v => 1 - TINTE_ESTRELLA * (1 - v)));
            f3('uAnilloColor', rgb(t.anillo));
            gl.drawArrays(gl.TRIANGLES, 0, 3);
        }
    }

    // Imagen fija de un planeta (PNG en data URL). Usa un único lienzo oculto para todas: así una lista de cien
    // planetas no abre cien contextos WebGL (los navegadores admiten unos 16 por página).
    const crearLienzo = () => (typeof document === 'undefined'
        ? new OffscreenCanvas(1, 1) : document.createElement('canvas'));
    const OPCIONES_OCULTO = { conservar: true };
    let oculto = null, ocultoPedido = null;

    // el motor oculto, creado sin parar la página; quien lo pida a la vez espera al mismo
    function prepararOculto() {
        ocultoPedido ??= Motor.crear(crearLienzo(), OPCIONES_OCULTO)
            .then(motor => { oculto ??= motor; });
        return ocultoPedido;
    }

    function pintarOculto(p, px, segundos) {
        oculto ??= new Motor(crearLienzo(), OPCIONES_OCULTO);
        oculto.canvas.width = px;
        oculto.canvas.height = px;
        oculto.dibujar(p, segundos);
        return oculto.canvas;
    }

    function instantanea(p, px = 128, segundos = 0) {
        return pintarOculto(p, px, segundos).toDataURL('image/png');
    }

    // Lo mismo en un Blob y compilando sin esperas (sirve también en un hilo aparte)
    async function imagenBlob(p, px, segundos) {
        await prepararOculto();
        const lienzo = pintarOculto(p, px, segundos);
        return lienzo.convertToBlob ? lienzo.convertToBlob({ type: 'image/png' }) : ImagenesGuardadas.aBlob(lienzo);
    }

    // Planeta que gira solo en un lienzo: promesa con { cambiar({ ancho, alto, visible }) }, para avisarle de su tamaño
    // en píxeles y de si se ve (si no, se para). quieto: un solo dibujo, sin girar.
    const MS_POR_CUADRO = 1000 / 30;   // 30 cuadros por segundo bastan y gastan la mitad
    async function girar(canvas, p, quieto = false) {
        const motor = await Motor.crear(canvas);
        let visible = true, pedido = 0, ultimo = -Infinity;
        const pintar = ahora => {
            ultimo = ahora;
            motor.dibujar(p, quieto ? 0 : ahora / 1000);
        };
        const cuadro = ahora => {
            pedido = visible ? requestAnimationFrame(cuadro) : 0;
            if (ahora - ultimo >= MS_POR_CUADRO - 1) pintar(ahora);
        };
        const seguir = () => {
            if (visible && !quieto && !pedido) pedido = requestAnimationFrame(cuadro);
        };
        const medir = (ancho, alto) => {
            if (!ancho || !alto || (canvas.width === ancho && canvas.height === alto)) return;
            canvas.width = ancho;
            canvas.height = alto;
            pintar(performance.now());   // cambiar el tamaño borra el lienzo
        };
        seguir();
        return {
            cambiar(datos) {
                medir(datos.ancho, datos.alto);
                visible = datos.visible ?? visible;
                seguir();
            },
        };
    }

    return { Motor, TIPOS, ESTRELLAS, parametros, parametrosEstrella, instantanea, imagenBlob, girar };
})();
