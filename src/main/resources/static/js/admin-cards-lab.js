// Herramienta: zona de pruebas de la tarjeta grande (admin.html, .gp-lab).
            // Zona de pruebas de la tarjeta grande: todo en el navegador, no envía nada. fuelState repite
            // BattleView.GroupPanel.fuelState (solo para esta demostración).
            (function () {
                const lab = document.querySelector('.gp-lab');
                feGroupPanel.bind(document);
                if (!lab) { return; }
                const LOW = 10;
                const ui = {
                    status: lab.querySelector('[data-lab="status"]'),
                    fuel: lab.querySelector('[data-lab="fuel"]'),
                    fuelText: lab.querySelector('[data-lab="fuel-text"]'),
                    auto: lab.querySelector('[data-lab="auto"]'),
                    combat: lab.querySelector('[data-lab="combat"]')
                };
                const card = function () { return lab.querySelector('.gp'); };
                const state = { on: { afterburner: false, emergency: false } };

                function fuelState(available, on, fuel) {
                    if (!available) { return 'off'; }
                    if (fuel <= 0) { return 'empty'; }
                    if (fuel <= LOW) { return 'low'; }
                    return on ? 'on' : 'ready';
                }
                // Lo que dice la tarjeta al cargar: situación, combustible y botones encendidos.
                (function read() {
                    const c = card();
                    const st = Array.from(c.classList).find(function (k) { return k.indexOf('gp-st-') === 0; });
                    if (st) { ui.status.value = st.substring(6); }
                    ui.fuel.value = c.querySelector('.gp-engine').dataset.fuel;
                    ui.combat.checked = c.querySelector('.gp-combat').classList.contains('on');
                    // velocidad de la clase al 100 %, sacada de la inicial (la muestra va sin postquemadores); con
                    // postquemadores, ×1,5 (aproximado: empuje ×2,25 de los propulsores estándar)
                    const thr = c.querySelector('[data-throttle].active');
                    state.base = parseInt(c.querySelector('.gp-speed span').textContent, 10) * 100 / (thr ? parseInt(thr.dataset.throttle, 10) : 75);
                    c.querySelectorAll('[data-fuel-btn]').forEach(function (b) {
                        b.dataset.available = !b.classList.contains('fs-off');
                        state.on[b.dataset.fuelBtn] = b.classList.contains('fs-on');
                    });
                })();
                function render() {
                    const c = card();
                    const fuel = parseInt(ui.fuel.value, 10);
                    ui.fuelText.textContent = fuel + ' %';
                    c.className = c.className.replace(/\bgp-st-\S+/g, '').trim() + ' gp-st-' + ui.status.value;
                    // orden actual: el texto de la situación elegida (los estados de BattleViewService.statusLabel)
                    const opt = ui.status.selectedOptions[0];
                    const now = c.querySelector('.gp-now');
                    if (now && opt) {
                        now.querySelector('b').textContent = opt.dataset.label;
                        let small = now.querySelector('small');
                        if (!small) { small = document.createElement('small'); now.appendChild(small); }
                        small.textContent = opt.dataset.detail;
                        small.hidden = !opt.dataset.detail;
                    }
                    c.querySelector('.gp-combat').classList.toggle('on', ui.combat.checked);
                    c.querySelectorAll('[data-fuel-btn]').forEach(function (b) {
                        const s = fuelState(b.dataset.available === 'true', state.on[b.dataset.fuelBtn], fuel);
                        b.className = 'gp-fbtn fs-' + s;
                        b.disabled = s === 'off' || s === 'empty';
                        if (s === 'empty') { state.on[b.dataset.fuelBtn] = false; }
                    });
                    // barra: fuelLevel y fuelBurning de BattleView.GroupPanel (verde 66-100, amarilla 33-65, roja 0-32)
                    const burning = fuel > 0 && Array.from(c.querySelectorAll('[data-fuel-btn]')).some(function (b) {
                        return b.dataset.available === 'true' && state.on[b.dataset.fuelBtn];
                    });
                    const row = c.querySelector('.gp-fuelrow');
                    row.className = 'gp-fuelrow fuel-' + (fuel <= 0 ? 'empty' : fuel < 33 ? 'low' : fuel < 66 ? 'mid' : 'ok')
                            + (burning ? ' burning' : '');
                    row.title = 'Combustible ' + fuel + ' %' + (burning ? ' · gastándose' : '');
                    row.querySelector('.gp-fb-track > span').style.width = fuel + '%';
                    row.querySelector('.gp-fb-pct').textContent = fuel + ' %';
                    const active = c.querySelector('[data-throttle].active');
                    const ab = fuel > 0 && state.on.afterburner && c.querySelector('[data-fuel-btn="afterburner"]').dataset.available === 'true';
                    const speed = Math.max(1, Math.floor(state.base * (ab ? 1.5 : parseInt(active.dataset.throttle, 10) / 100)));
                    const sp = c.querySelector('.gp-speed');
                    const spNum = sp.querySelector('span');
                    spNum.textContent = speed;
                    sp.title = 'Velocidad actual: ' + speed + ' unidades por UT';
                    feGroupPanel.bind(lab);
                }
                lab.addEventListener('click', function (e) {
                    const t = e.target.closest('[data-throttle]');
                    if (t) {
                        t.parentElement.querySelectorAll('[data-throttle]').forEach(function (b) {
                            b.classList.toggle('active', b === t);
                        });
                        render();
                    }
                    const f = e.target.closest('[data-fuel-btn]');
                    if (f && !f.disabled) {
                        state.on[f.dataset.fuelBtn] = !state.on[f.dataset.fuelBtn];
                        render();
                    }
                });
                // Impacto: quita el 18 % del máximo, primero al escudo y lo que sobra al casco; reparar los llena.
                const HIT = 18;
                function vital(kind) {
                    const row = card().querySelector('.gp-' + kind);
                    const nums = row.querySelectorAll('.gp-num b, .gp-num > span');
                    const max = parseInt(nums[1].textContent.replace(/\D/g, ''), 10) || 0;
                    const pct = parseFloat(row.querySelector('.gp-bar > span').style.width) || 0;
                    return {
                        pct: pct,
                        set: function (p) {
                            p = Math.max(0, Math.min(100, p));
                            row.querySelector('.gp-bar > span').style.width = p + '%';
                            row.querySelector('.gp-bar-ghost').style.width = p + '%';
                            nums[0].textContent = String(Math.round(max * p / 100)).replace(/\B(?=(\d{3})+(?!\d))/g, '.');
                            if (kind === 'hull') {
                                row.classList.remove('hull-ok', 'hull-mid', 'hull-low');
                                row.classList.add(p < 30 ? 'hull-low' : p < 60 ? 'hull-mid' : 'hull-ok');
                            }
                        }
                    };
                }
                lab.querySelector('[data-lab="hit"]').addEventListener('click', function () {
                    const shield = vital('shield'), hull = vital('hull');
                    const rest = Math.max(0, HIT - shield.pct);
                    shield.set(shield.pct - HIT);
                    if (rest > 0) { hull.set(hull.pct - rest); }
                    feGroupPanel.bind(lab);
                });
                lab.querySelector('[data-lab="repair"]').addEventListener('click', function () {
                    vital('shield').set(100);
                    vital('hull').set(100);
                    feGroupPanel.bind(lab);
                });
                lab.querySelector('[data-lab="reopen"]').addEventListener('click', function () {
                    document.querySelectorAll('.gp[hidden]').forEach(function (g) { g.hidden = false; });
                });
                ui.status.addEventListener('change', render);
                ui.combat.addEventListener('change', render);
                ui.fuel.addEventListener('input', render);
                // Como el sondeo de la batalla: la tarjeta se rehace entera con el mismo HTML.
                setInterval(function () {
                    if (!ui.auto.checked) { return; }
                    const c = card();
                    const box = document.createElement('div');
                    box.innerHTML = c.outerHTML;
                    c.replaceWith(box.firstElementChild);
                    feGroupPanel.bind(lab);
                }, 2000);
                render();
            })();
