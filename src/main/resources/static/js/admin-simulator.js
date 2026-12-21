// Herramienta: simulador de un arma (admin.html, .sim; solo con un arma en edición y el simulador).
            (function () {
                const box = document.querySelector('.sim');
                if (!box) return;
                const $ = (k) => box.querySelector('[data-sim="' + k + '"]');
                const out = (k) => box.querySelector('[data-sim-out="' + k + '"]');
                const ship = $('ship'), dist = $('distance'), sig = $('signature'), sigRange = $('signatureRange'),
                      ships = $('ships'), intel = $('intel'), svg = box.querySelector('.sim-curve'),
                      tip = box.querySelector('.sim-tip');
                const range = Number(box.dataset.range) || 0;
                // Firma en escala logarítmica de SIG_MIN a SIG_MAX sobre el deslizador 0-1000
                const SIG_MIN = 50, SIG_MAX = 20000, SLIDER = 1000;
                const toSlider = (s) => Math.round(SLIDER * Math.log(Math.max(SIG_MIN, Math.min(SIG_MAX, s)) / SIG_MIN) / Math.log(SIG_MAX / SIG_MIN));
                const fromSlider = (v) => Math.round(SIG_MIN * Math.pow(SIG_MAX / SIG_MIN, v / SLIDER));
                const fmt = (v, d) => Number(v).toLocaleString('es-ES', { maximumFractionDigits: d === undefined ? 1 : d });
                const pct = (v) => fmt(100 * v, 1) + ' %';
                let last = null, timer = null;

                function shipDefaults() {
                    const o = ship.selectedOptions[0];
                    sig.value = o.dataset.sig;
                    sigRange.value = toSlider(Number(o.dataset.sig));
                    ships.value = o.dataset.ships;
                }

                function request() {
                    clearTimeout(timer);
                    timer = setTimeout(load, 120);
                }

                async function load() {
                    out('distance').textContent = dist.value;
                    const q = new URLSearchParams({ ship: ship.value, distance: dist.value, signature: sig.value,
                        ships: ships.value, intel: intel.value });
                    const res = await fetch(box.dataset.url + '?' + q, { headers: { 'Accept': 'application/json' } });
                    if (!res.ok) return;
                    last = await res.json();
                    render(last);
                }

                function fact(label, value) {
                    return '<div><span>' + label + '</span><b>' + value + '</b></div>';
                }

                function render(r) {
                    out('hitLabel').textContent = r.missile ? 'pasa sus bengalas e impacta' : 'acierto por disparo';
                    out('hit').textContent = r.inRange ? pct(r.hitChance) : 'fuera de alcance';
                    out('kill').textContent = r.inRange ? pct(r.killChanceInRound) : '—';
                    out('roundShots').textContent = r.shotsPerRound;
                    out('ticks').textContent = r.inRange && r.expectedTicks > 0 ? fmt(r.expectedTicks, 0) : '—';
                    const f = [];
                    if (r.missile) {
                        f.push(fact('Bengalas lo desvían', pct(r.flareStop)));
                        f.push(fact('Antiaéreo que lo atienda', r.interceptAttempts + ' intento' + (r.interceptAttempts === 1 ? '' : 's') + ' · ' + pct(r.antiAirStop)));
                    } else {
                        f.push(fact('F_tamaño', pct(r.sizeFactor)));
                        f.push(fact('F_firma', '×' + fmt(r.signatureBonus, 2)));
                        f.push(fact('Firma del grupo', fmt(r.groupSignature, 0)));
                        f.push(fact('F_inteligencia', '×' + fmt(r.intelFactor, 2)));
                        f.push(fact('F_esquive', pct(r.dodgeFactor)));
                        f.push(fact('Evasión del blanco', fmt(r.evasion, 2)));
                    }
                    f.push(fact('Impacto: escudo', fmt(r.shieldDamage, 0)));
                    f.push(fact('Impacto: casco', fmt(r.hullDamage, 0)));
                    f.push(fact('Impactos para destruirla', r.hitsToKill >= 9999 ? '—' : r.hitsToKill));
                    f.push(fact('Disparos esperados', r.expectedShots > 0 ? fmt(r.expectedShots, 1) : '—'));
                    f.push(fact('Disparos por UT (sostenido)', fmt(r.shotsPerTick, 3)));
                    f.push(fact('Daño útil por UT', fmt(r.expectedDamagePerTick, 1)));
                    out('facts').innerHTML = f.join('');
                    drawCurve(r);
                }

                // Curva de acierto por distancia: una serie, cuadrícula discreta, marcador en la distancia elegida
                const W = 520, H = 150, L = 34, R = 8, T = 8, B = 20;
                const x = (d) => L + (range > 0 ? d / range : 0) * (W - L - R);
                const y = (p) => T + (1 - p / 100) * (H - T - B);

                function drawCurve(r) {
                    const pts = r.curve;
                    let s = '';
                    [0, 25, 50, 75, 100].forEach(p => {
                        s += '<line class="grid" x1="' + L + '" x2="' + (W - R) + '" y1="' + y(p) + '" y2="' + y(p) + '"/>';
                        s += '<text class="axis" x="' + (L - 4) + '" y="' + (y(p) + 3) + '" text-anchor="end">' + p + '%</text>';
                    });
                    const step = range > 1200 ? 400 : 200;
                    for (let d = 0; d <= range; d += step) {
                        s += '<text class="axis" x="' + x(d) + '" y="' + (H - 5) + '" text-anchor="middle">' + d + '</text>';
                    }
                    s += '<polyline class="line" points="' + pts.map(p => x(p.distance) + ',' + y(p.hit)).join(' ') + '"/>';
                    const d = Number(dist.value);
                    s += '<line class="pick" x1="' + x(d) + '" x2="' + x(d) + '" y1="' + T + '" y2="' + (H - B) + '"/>';
                    if (r.inRange) {
                        s += '<circle class="dot" r="5" cx="' + x(d) + '" cy="' + y(100 * r.hitChance) + '"/>';
                    }
                    s += '<line class="hover" data-hover y1="' + T + '" y2="' + (H - B) + '" visibility="hidden"/>';
                    svg.innerHTML = s;
                }

                // Distancia bajo el ratón (redondeada al paso de la curva)
                function distanceAt(ev) {
                    const box2 = svg.getBoundingClientRect();
                    const vx = (ev.clientX - box2.left) / box2.width * W;
                    const t = Math.max(0, Math.min(1, (vx - L) / (W - L - R)));
                    return Math.round(t * range / 10) * 10;
                }

                svg.addEventListener('mousemove', (ev) => {
                    if (!last) return;
                    const d = distanceAt(ev);
                    const p = last.curve.reduce((a, b) => Math.abs(b.distance - d) < Math.abs(a.distance - d) ? b : a);
                    const line = svg.querySelector('[data-hover]');
                    line.setAttribute('x1', x(p.distance));
                    line.setAttribute('x2', x(p.distance));
                    line.setAttribute('visibility', 'visible');
                    tip.hidden = false;
                    tip.textContent = p.distance + ' u · ' + fmt(p.hit, 1) + ' %';
                    const rect = svg.getBoundingClientRect();
                    tip.style.left = Math.min(rect.width - 110, x(p.distance) / W * rect.width + 8) + 'px';
                    tip.style.top = (svg.offsetTop + 4) + 'px';
                });
                svg.addEventListener('mouseleave', () => {
                    tip.hidden = true;
                    const line = svg.querySelector('[data-hover]');
                    if (line) line.setAttribute('visibility', 'hidden');
                });
                svg.addEventListener('click', (ev) => { dist.value = distanceAt(ev); request(); });

                ship.addEventListener('change', () => { shipDefaults(); request(); });
                box.querySelector('[data-sim-reset]').addEventListener('click', () => {
                    const o = ship.selectedOptions[0];
                    sig.value = o.dataset.sig;
                    sigRange.value = toSlider(Number(o.dataset.sig));
                    request();
                });
                sigRange.addEventListener('input', () => { sig.value = fromSlider(Number(sigRange.value)); request(); });
                sig.addEventListener('input', () => { sigRange.value = toSlider(Number(sig.value) || SIG_MIN); request(); });
                [dist, ships, intel].forEach(el => el.addEventListener('input', request));

                shipDefaults();
                load();
            })();
