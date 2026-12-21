// Herramienta: simulador de duelos (admin.html, .duel).
            (function () {
                const box = document.querySelector('.duel');
                if (!box) return;
                const $ = (k) => box.querySelector('[data-duel="' + k + '"]');
                const out = (k) => box.querySelector('[data-duel-out="' + k + '"]');
                const ships = $('ships'), vs = $('vs'), enemy = $('enemyShips'), dist = $('distance'), intel = $('intel'),
                      svg = box.querySelector('.sim-curve'), tip = box.querySelector('.sim-tip');
                const fmt = (v, d) => Number(v).toLocaleString('es-ES', { maximumFractionDigits: d === undefined ? 1 : d });
                const pct = (v) => fmt(100 * v, 1) + ' %';
                const esc = (s) => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]);
                const TICK_SECONDS = 5;
                let last = null, timer = null;

                const own = [...vs.options].find(o => o.value === box.dataset.own);
                ships.value = own ? own.dataset.ships : 1;
                enemy.value = vs.selectedOptions[0].dataset.ships;

                function request() { clearTimeout(timer); timer = setTimeout(load, 150); }

                async function load() {
                    out('distance').textContent = dist.value;
                    const q = new URLSearchParams({ vs: vs.value, ships: ships.value, enemyShips: enemy.value,
                        distance: dist.value, intel: intel.value });
                    const res = await fetch(box.dataset.url + '?' + q, { headers: { 'Accept': 'application/json' } });
                    if (!res.ok) return;
                    last = await res.json();
                    render(last);
                }

                function minutes(ticks) { return fmt(ticks * TICK_SECONDS / 60, 1) + ' min'; }

                function render(r) {
                    const names = { A: r.a.name + ' (' + r.a.shipsStart + ')', B: r.b.name + ' (' + r.b.shipsStart + ')' };
                    out('nameA').textContent = names.A + (r.a.name === r.b.name ? ' · propio' : '');
                    out('nameB').textContent = names.B + (r.a.name === r.b.name ? ' · rival' : '');
                    const winner = r.outcome === 'A' ? r.a : r.outcome === 'B' ? r.b : null;
                    out('outcome').textContent = r.outcome === 'A' ? 'Gana ' + (r.a.name === r.b.name ? 'el propio' : r.a.name)
                        : r.outcome === 'B' ? 'Gana ' + (r.a.name === r.b.name ? 'el rival' : r.b.name)
                        : r.outcome === 'EMPATE' ? 'Empate' : 'Nadie cae';
                    out('outcomeNote').textContent = winner
                        ? 'le quedan ' + winner.shipsLeft + ' de ' + winner.shipsStart + ' naves (' + fmt(winner.lifePercent, 1) + ' % de vida)'
                        : r.timeLimit ? 'tope de 20 rondas' : (r.outcome === 'EMPATE' ? 'caen los dos a la vez' : 'ninguno puede hacer más daño');
                    out('ticks').textContent = fmt(r.ticks, 0);
                    out('ticksNote').textContent = 'UT (' + minutes(r.ticks) + ')';
                    out('sideA').innerHTML = side(r.a, 'duel-a', r.b);
                    out('sideB').innerHTML = side(r.b, 'duel-b', r.a);
                    draw(r);
                }

                function side(s, cls, other) {
                    let h = '<div class="duel-side-title"><span class="duel-key ' + cls + '"></span>' + esc(s.name)
                        + ': ' + s.shipsLeft + ' / ' + s.shipsStart + ' naves · ' + fmt(s.lifePercent, 1) + ' % de vida'
                        + (s.destroyedAt > 0 ? ' · cae en ' + s.destroyedAt + ' UT' : '') + '</div>';
                    h += '<table class="table table-dark table-sm adm-table mb-0"><thead><tr><th>Arma</th><th>Acierto</th>'
                        + '<th>Disparos<br><small>por montura</small></th><th>Daño causado</th><th>Sin munición</th></tr></thead><tbody>';
                    s.weapons.forEach(w => {
                        const share = s.damageDealt > 0 ? ' <small>(' + fmt(100 * w.damage / s.damageDealt, 0) + ' %)</small>' : '';
                        h += '<tr><td>' + w.mounts + '× ' + esc(w.name) + (w.missile ? ' <small>misil</small>' : '') + '</td>'
                            + '<td>' + (w.inRange ? pct(w.startHit) : '<span class="adm-off">fuera de alcance</span>') + '</td>'
                            + '<td>' + w.shotsPerMount + '</td><td>' + fmt(w.damage, 0) + share + '</td>'
                            + '<td>' + (w.dryAt >= 0 ? 'en ' + w.dryAt + ' UT' : '—') + '</td></tr>';
                    });
                    if (!s.weapons.length) h += '<tr><td colspan="5" class="adm-off">Sin armas que disparen</td></tr>';
                    h += '</tbody></table>';
                    return h;
                }

                // Vida (%) de cada grupo por UT: dos series, leyenda arriba y nombre al final de cada línea
                const W = 520, H = 150, L = 34, R = 8, T = 8, B = 20;
                let maxT = 1;
                const x = (t) => L + t / maxT * (W - L - R);
                const y = (p) => T + (1 - p / 100) * (H - T - B);

                function draw(r) {
                    maxT = Math.max(1, r.ticks);
                    let s = '';
                    [0, 25, 50, 75, 100].forEach(p => {
                        s += '<line class="grid" x1="' + L + '" x2="' + (W - R) + '" y1="' + y(p) + '" y2="' + y(p) + '"/>';
                        s += '<text class="axis" x="' + (L - 4) + '" y="' + (y(p) + 3) + '" text-anchor="end">' + p + '%</text>';
                    });
                    const step = niceStep(maxT);
                    for (let t = 0; t <= maxT; t += step) {
                        s += '<text class="axis" x="' + x(t) + '" y="' + (H - 5) + '" text-anchor="middle">' + t + '</text>';
                    }
                    s += '<polyline class="line duel-line-b" points="' + r.curve.map(p => x(p.tick) + ',' + y(p.b)).join(' ') + '"/>';
                    s += '<polyline class="line duel-line-a" points="' + r.curve.map(p => x(p.tick) + ',' + y(p.a)).join(' ') + '"/>';
                    s += '<line class="hover" data-hover y1="' + T + '" y2="' + (H - B) + '" visibility="hidden"/>';
                    svg.innerHTML = s;
                }

                function niceStep(max) {
                    const raw = max / 6;
                    const p = Math.pow(10, Math.floor(Math.log10(raw)));
                    return [1, 2, 5, 10].map(m => m * p).find(v => v >= raw) || raw;
                }

                svg.addEventListener('mousemove', (ev) => {
                    if (!last) return;
                    const rect = svg.getBoundingClientRect();
                    const vx = (ev.clientX - rect.left) / rect.width * W;
                    const t = Math.max(0, Math.min(1, (vx - L) / (W - L - R))) * maxT;
                    const p = last.curve.reduce((a, b) => Math.abs(b.tick - t) < Math.abs(a.tick - t) ? b : a);
                    const line = svg.querySelector('[data-hover]');
                    line.setAttribute('x1', x(p.tick));
                    line.setAttribute('x2', x(p.tick));
                    line.setAttribute('visibility', 'visible');
                    tip.hidden = false;
                    tip.textContent = p.tick + ' UT · ' + last.a.name + ' ' + fmt(p.a, 1) + ' % · ' + last.b.name + ' ' + fmt(p.b, 1) + ' %';
                    tip.style.left = Math.max(0, Math.min(rect.width - 260, x(p.tick) / W * rect.width + 8)) + 'px';
                    tip.style.top = (svg.offsetTop + 4) + 'px';
                });
                svg.addEventListener('mouseleave', () => {
                    tip.hidden = true;
                    const line = svg.querySelector('[data-hover]');
                    if (line) line.setAttribute('visibility', 'hidden');
                });

                vs.addEventListener('change', () => { enemy.value = vs.selectedOptions[0].dataset.ships; request(); });
                [ships, enemy, dist, intel].forEach(el => el.addEventListener('input', request));
                load();
            })();
