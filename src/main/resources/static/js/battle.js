// Página de la batalla (battle.html): sondeo de /battle/state, sustitución de trozos, mapa y órdenes.
(function () {
    let dirty = false;
    const main = document.querySelector('main');
    let state = document.getElementById('battle-state');
    const battleKey = 'fe-stack-' + (state ? state.dataset.battle : '');
    const uiKey = 'fe-ui-' + (state ? state.dataset.battle : '');

    // Cada elemento se engancha una sola vez (al actualizar el turno solo llegan elementos nuevos donde algo cambió).
    function once(el, key) {
        el.__fe = el.__fe || {};
        if (el.__fe[key]) { return false; }
        el.__fe[key] = true;
        return true;
    }

    // ---------- Trozos de la página que se actualizan al pasar el turno ----------
    // Cada hijo de <main> es un trozo; se guarda cómo vino del servidor para saber después cuáles cambian.
    function regions(root) {
        return Array.from(root.children).filter(function (e) { return e.id !== 'order-popup' && e.tagName !== 'SCRIPT'; });
    }
    let popup = document.getElementById('order-popup');
    let snapshot = regions(main).map(function (e) { return e.outerHTML; });
    if (popup) { document.body.appendChild(popup); }   // fuera de los paneles: se coloca sobre la página

    // ---------- Lo abierto en pantalla se conserva al enviar un formulario (informes desplegados y posición) ----------
    function saveUi() {
        try {
            const drawer = document.getElementById('rep-drawer');
            const legend = document.getElementById('legend-drawer');
            sessionStorage.setItem(uiKey, JSON.stringify({ y: window.scrollY, report: reportState(),
                                                           drawer: !!(drawer && drawer.open),
                                                           legend: !!(legend && legend.open) }));
        } catch (e) { /* sin almacenamiento */ }
    }

    // ---------- Informe: ronda que se mira, vista (ronda o UT a UT) y desplegables abiertos ----------
    // Se guardan antes de cada actualización y se vuelven a poner después. Mirando la ronda más reciente, se sigue a
    // la nueva cuando llega; mirando una anterior, se queda en ella.
    function reportState() {
        const wrap = document.getElementById('rr-wrap');
        if (!wrap) { return null; }
        const sections = wrap.querySelectorAll('section.rr');
        const active = wrap.querySelector('section.rr.rr-active');
        const open = [];
        wrap.querySelectorAll('details[data-rr-key]').forEach(function (d) {
            if (d.open) { open.push(d.dataset.rrKey); }
        });
        return { round: active ? active.dataset.round : null, newest: !active || active === sections[0],
                 ut: wrap.classList.contains('rr-mode-ut'), open: open };
    }
    function restoreReport(s) {
        const wrap = document.getElementById('rr-wrap');
        if (!wrap || !s) { return; }
        const sections = Array.from(wrap.querySelectorAll('section.rr'));
        let pick = s.newest ? sections[0] : sections.find(function (x) { return x.dataset.round === s.round; });
        if (!pick) { pick = sections[sections.length - 1]; }   // ya no está entre las que se muestran: la más antigua
        showRound(pick);
        setReportMode(s.ut);
        wrap.querySelectorAll('details[data-rr-key]').forEach(function (d) {
            d.open = (s.open || []).indexOf(d.dataset.rrKey) >= 0;
        });
    }
    function showRound(section) {
        if (!section) { return; }
        section.parentElement.querySelectorAll('section.rr').forEach(function (x) {
            x.classList.toggle('rr-active', x === section);
        });
    }
    function setReportMode(ut) {
        const wrap = document.getElementById('rr-wrap');
        if (!wrap) { return; }
        wrap.classList.toggle('rr-mode-ut', !!ut);
        wrap.querySelectorAll('[data-rr-mode]').forEach(function (b) {
            b.classList.toggle('on', (b.dataset.rrMode === 'ut') === !!ut);
        });
    }
    // Delegado: el informe se rehace en cada actualización.
    document.addEventListener('click', function (e) {
        const go = e.target.closest('[data-rr-go]');
        if (go) {
            const cur = go.closest('section.rr');
            const next = go.dataset.rrGo === 'older' ? cur.nextElementSibling : cur.previousElementSibling;
            if (next && next.matches('section.rr')) { showRound(next); }
            return;
        }
        const mode = e.target.closest('[data-rr-mode]');
        if (mode) { setReportMode(mode.dataset.rrMode === 'ut'); }
    });
    // Opciones: reiniciar la posición guardada de las tarjetas (feGroupPanel; delegado: el cajón se rehace al pasar la UT)
    document.addEventListener('click', function (e) {
        if (e.target.closest('#opt-reset-cards') && window.feGroupPanel) { window.feGroupPanel.resetPositions(); }
    });
    // Informe, opciones y leyenda ocupan el mismo sitio: al abrir uno se cierra el otro (toggle no burbujea: se captura)
    document.addEventListener('toggle', function (e) {
        const d = e.target;
        const ids = ['rep-drawer', 'opt-drawer', 'legend-drawer'];
        if (!d.open || ids.indexOf(d.id) < 0) { return; }
        ids.forEach(function (id) {
            const other = document.getElementById(id);
            if (other && other !== d && other.open) { other.open = false; }
        });
    }, true);
    (function restoreUi() {
        let ui = null;
        try { ui = JSON.parse(sessionStorage.getItem(uiKey) || 'null'); sessionStorage.removeItem(uiKey); } catch (e) { ui = null; }
        if (!ui) { return; }
        restoreReport(ui.report);
        const drawer = document.getElementById('rep-drawer');
        if (drawer && ui.drawer) { drawer.open = true; }
        const legend = document.getElementById('legend-drawer');
        if (legend && ui.legend && !ui.drawer) { legend.open = true; }
        window.scrollTo(0, ui.y || 0);
    })();

    // ---------- Selección de grupo: clic en el rectángulo -> tarjeta grande ----------
    let anchor = null;
    function units() { return document.querySelectorAll('.unit-own'); }
    function panels() { return document.querySelectorAll('.order-panel'); }

    // La tarjeta grande se abre sobre la tarjeta pulsada, sin salirse de la pantalla.
    function place() {
        if (!popup || !anchor || popup.classList.contains('d-none')) { return; }
        if (window.matchMedia('(max-width: 767.98px)').matches) { return; }   // en móvil va abajo, fija
        const r = anchor.getBoundingClientRect();
        const w = popup.offsetWidth, h = popup.offsetHeight;
        const left = Math.max(8, Math.min(r.left, window.innerWidth - w - 8));
        const bar = document.getElementById('fe-topbar');   // la barra fija y la cabecera de la batalla no la tapan
        const head = document.querySelector('.battle-head');
        const headFixed = head && getComputedStyle(head).position === 'fixed';
        const minTop = 8 + Math.max(bar ? bar.getBoundingClientRect().bottom : 0,
                                    headFixed ? head.getBoundingClientRect().bottom : 0);
        const top = Math.max(minTop, Math.min(r.top, window.innerHeight - h - 8));
        popup.style.left = (left + window.scrollX) + 'px';
        popup.style.top = (top + window.scrollY) + 'px';
    }
    // La cabecera de la batalla es fija: la página reserva arriba el alto de la barra y el suyo
    function fitHead() {
        const bar = document.getElementById('fe-topbar');
        const head = document.querySelector('.battle-head');
        const barH = bar ? bar.offsetHeight : 0;
        const fixed = head && getComputedStyle(head).position === 'fixed';   // en el móvil no es fija
        if (head) { head.style.top = fixed ? barH + 'px' : ''; }
        document.body.style.paddingTop = (barH + (fixed ? head.offsetHeight : 0)) + 'px';
    }
    fitHead();
    window.addEventListener('resize', fitHead);
    window.addEventListener('load', fitHead);
    function isOpen() { return popup && !popup.classList.contains('d-none'); }
    function close() {
        if (!popup) { return; }
        popup.classList.add('d-none');
        dirty = false;
        units().forEach(function (u) { u.classList.remove('selected'); });
        anchor = null;
        try { sessionStorage.removeItem(battleKey); } catch (e) { /* sin almacenamiento */ }
    }
    function select(id, keepPlace) {
        let found = false;
        anchor = null;
        units().forEach(function (u) {
            const match = u.dataset.stack === String(id);
            u.classList.toggle('selected', match);
            if (match) { anchor = u; }
        });
        panels().forEach(function (p) {
            const match = p.dataset.stack === String(id);
            p.classList.toggle('d-none', !match);
            if (match) { found = true; }
        });
        if (!found || !popup || !anchor) { close(); return; }
        popup.classList.remove('d-none');
        if (!keepPlace) { place(); }   // al actualizar la UT se queda donde estaba (no salta)
        try { sessionStorage.setItem(battleKey, String(id)); } catch (e) { /* sin almacenamiento */ }
    }

    // Lo que no depende del contenido: una sola vez. Pulsar fuera de la tarjeta la cierra (los clics dentro siguen
    // hasta el documento: la tarjeta los usa para sus botones y sus contactos).
    if (popup) {
        document.addEventListener('click', function (e) { if (isOpen() && !popup.contains(e.target)) { close(); } });
        document.addEventListener('keydown', function (e) { if (e.key === 'Escape') { close(); } });
        window.addEventListener('resize', place);
    }

    // ---------- Tarjeta grande: sus botones envían la orden al servidor ----------
    // La tarjeta avisa con eventos (gp-change, gp-order, gp-close); aquí se convierten en el POST de siempre y la
    // respuesta se aplica por trozos, como los formularios. La dirección y el token salen de un formulario oculto.
    function cardPost(path, stackId, params) {
        const base = document.getElementById('gp-action');
        if (!base) { return; }
        const body = new URLSearchParams(new FormData(base));
        body.append('stackId', stackId);
        Object.keys(params).forEach(function (k) {
            if (params[k] !== null && params[k] !== undefined && params[k] !== '') { body.append(k, params[k]); }
        });
        postInPlace(base.action + '/' + path, body, null);
    }
    function cardStack(el) {
        const panel = el.closest('.order-panel');
        return panel ? panel.dataset.stack : null;
    }
    if (popup) {
        popup.addEventListener('gp-change', function (e) {
            const id = cardStack(e.target);
            const d = e.detail || {};
            if (!id) { return; }
            if (d.kind === 'throttle') { cardPost('throttle', id, { throttle: d.value }); }
            else if (d.kind === 'sensor') { cardPost('sensors', id, { mode: d.value }); }
            else if (d.kind === 'sensorPower') { cardPost('sensor-power', id, { power: d.value }); }
            else if (d.kind === 'sensorSweep') { cardPost('sensor-sweep', id, { sweep: d.value }); }
            else if (d.kind === 'tactic') { cardPost('tactic', id, { tacticId: d.value }); }
        });
        popup.addEventListener('gp-order', function (e) {
            const id = cardStack(e.target);
            const d = e.detail || {};
            if (!id) { return; }
            if (d.order === 'split') { cardPost('split', id, { ships: d.ships }); }
            else if (d.order === 'reinforce') { cardPost('orders', id, { orderTypeId: d.orderType, targetStackId: d.target }); }
            else { cardPost('orders', id, { orderTypeId: d.order, targetZone: d.zone, reconMode: d.reconMode, targetStackId: d.target }); }
        });
        // su X cierra la ventana (no solo oculta la tarjeta)
        popup.addEventListener('gp-close', function (e) { e.preventDefault(); close(); });
        popup.addEventListener('click', function (e) {
            // maniobras de emergencia y postquemadores: encender o apagar a mano
            const me = e.target.closest('.gp-fbtn[data-fuel-btn="emergency"]');
            if (me && !me.disabled) {
                cardPost('emergency-maneuvers', cardStack(me), { on: me.dataset.on !== 'true' });
                return;
            }
            const pq = e.target.closest('.gp-fbtn[data-fuel-btn="afterburner"]');
            if (pq && !pq.disabled) {
                cardPost('afterburners', cardStack(pq), { on: pq.dataset.on !== 'true' });
                return;
            }
            // blanco prioritario desde la tarjeta del contacto
            const prio = e.target.closest('.gp-prio');
            if (prio) {
                cardPost('target', cardStack(prio), { targetStackId: prio.dataset.on === 'true' ? null : prio.dataset.target });
                return;
            }
            // eligiendo una orden, las naves de la división o el grupo al que reforzar: no se actualiza hasta darla
            if (e.target.closest('.gp-ord, .gp-step button, .gp-rtarget')) { dirty = true; }
        });
    }


    // ---------- Envío de formularios sin recargar ----------
    // El servidor responde con una redirección a la página de la batalla (con el mensaje de lo hecho): se descarga y se
    // aplican sus cambios por trozos, así la música y lo abierto siguen. Si responde con otra página, se va a ella.
    function formBody(form, submitter) {
        let data;
        try { data = submitter ? new FormData(form, submitter) : new FormData(form); }
        catch (e) {
            data = new FormData(form);
            if (submitter && submitter.name) { data.append(submitter.name, submitter.value); }
        }
        return new URLSearchParams(data);
    }
    // Envía un POST y aplica la respuesta (la página de la batalla) por trozos. onFail: qué hacer sin conexión (los
    // formularios, el envío de siempre; la tarjeta, recargar la página).
    function postInPlace(url, body, onFail) {
        return fetch(url, { method: 'POST', body: body, credentials: 'same-origin', cache: 'no-store',
                            headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' } })
            .then(function (r) {
                return r.text().then(function (html) { return { url: r.url, ok: r.ok, html: html }; });
            })
            .then(function (res) {
                dirty = false;
                const same = res.ok && new URL(res.url, location.href).pathname === location.pathname;
                const doc = same ? new DOMParser().parseFromString(res.html, 'text/html') : null;
                if (!doc || !applyPage(doc)) {
                    saveUi();
                    // con error del servidor no se va a la dirección del formulario (solo admite POST): se recarga la batalla
                    location.href = res.ok && res.url ? res.url : location.href;
                }
            })
            .catch(function () {
                saveUi();
                if (onFail) { onFail(); } else { location.reload(); }
            });
    }
    function submitInPlace(e) {
        const form = e.currentTarget;
        if ((form.getAttribute('method') || 'get').toLowerCase() !== 'post' || !window.fetch) { saveUi(); return; }
        e.preventDefault();
        if (form.__feBusy) { return; }
        form.__feBusy = true;
        const body = formBody(form, e.submitter);
        const buttons = Array.from(form.querySelectorAll('button')).map(function (b) { return [b, b.disabled]; });
        buttons.forEach(function (x) { x[0].disabled = true; });
        // sin conexión o algo raro: el envío de siempre
        postInPlace(form.action, body, function () { form.__feBusy = false; HTMLFormElement.prototype.submit.call(form); })
            .finally(function () {
                form.__feBusy = false;
                buttons.forEach(function (x) { if (x[0].isConnected) { x[0].disabled = x[1]; } });
            });
    }

    // ---------- Enganches de lo que trae el servidor (al cargar y tras cada actualización) ----------
    function bind() {
        // Los formularios (órdenes, blancos, marcha, estrategia) se envían sin salir de la página.
        document.querySelectorAll('form').forEach(function (f) {
            if (once(f, 'live')) { f.addEventListener('submit', submitInPlace); }
        });
        // Desplegables en acordeón: al abrir uno se cierran sus hermanos.
        ['details.order-grp'].forEach(function (selector) {
            document.querySelectorAll(selector).forEach(function (d) {
                if (!once(d, 'acc')) { return; }
                d.addEventListener('toggle', function () {
                    if (!d.open) { return; }
                    d.parentElement.querySelectorAll(':scope > ' + selector).forEach(function (o) {
                        if (o !== d) { o.open = false; }
                    });
                });
            });
        });
        units().forEach(function (u) {
            if (!once(u, 'unit')) { return; }
            u.addEventListener('click', function (e) {
                e.stopPropagation();
                if (anchor === u && isOpen()) { close(); } else { select(u.dataset.stack); }
            });
            u.addEventListener('keydown', function (e) {
                if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); select(u.dataset.stack); }
            });
        });
        const field = document.querySelector('.battlefield-wrap');
        if (field && once(field, 'scroll')) { field.addEventListener('scroll', place); }
        // Tarjetas grandes: arrastre por la cabecera y animaciones en fase (también las que llegan nuevas).
        if (popup && window.feGroupPanel) { window.feGroupPanel.bind(popup); }
    }
    bind();
    try {
        const saved = sessionStorage.getItem(battleKey);
        if (saved) { select(saved); }
    } catch (e) { /* sin almacenamiento */ }

    // ---------- Turno nuevo: se cambian solo los trozos que cambian, sin recargar la página ----------
    // Cada pocos segundos se pregunta al servidor por la marca de la batalla; mientras no cambie no se toca nada. Si
    // cambia (y no estás eligiendo una orden), se descarga la página nueva y se sustituye solo lo que es distinto: la
    // música, la posición y lo que tengas abierto siguen como estaban.
    // Actualiza un trozo en su sitio: conserva los elementos que siguen igual (y lo que el jugador tiene abierto o
    // desplegado) y solo cambia textos, atributos y los elementos que de verdad son distintos. Así la cabecera no se
    // rehace en cada tick y no parpadea ni se cierra nada.
    const KEEP_ATTRS = { open: true, style: true };
    const KEEP_IDS = { 'orders-timer': true, 'orders-bar': true };
    // Tarjeta grande: se actualiza en su sitio grupo a grupo (por data-stack), así no parpadea ni se cierra lo abierto.
    // Aquí sí cambian los estilos (el ancho de las barras), salvo los de la propia tarjeta (dónde la dejó el arrastre).
    const KEEP_CARD = { open: true, 'data-dx': true, 'data-dy': true };
    let keepAttr = function (el, name) { return KEEP_ATTRS[name]; };
    function cardKeep(el, name) {
        return KEEP_CARD[name] || (name === 'style' && (el.classList.contains('gp') || el.classList.contains('gp-pop')));
    }
    function morphPopup(next) {
        const current = {};
        const key = function (c) { return c.dataset.stack || c.id; };   // cada grupo, y el formulario oculto
        Array.from(popup.children).forEach(function (c) { if (key(c)) { current[key(c)] = c; } });
        const previous = keepAttr;
        keepAttr = cardKeep;
        try {
            Array.from(next.children).forEach(function (n, i) {
                const cur = current[key(n)];
                let el = null;
                if (cur) {
                    morph(cur, n);
                    delete current[key(n)];
                    if (cur.isConnected) { el = cur; }
                }
                if (!el) { el = document.importNode(n, true); }
                // en el orden del servidor; solo se mueve si no está en su sitio (moverla reiniciaría sus animaciones)
                if (popup.children[i] !== el) { popup.insertBefore(el, popup.children[i] || null); }
            });
        } finally {
            keepAttr = previous;
        }
        Object.keys(current).forEach(function (k) { current[k].remove(); });   // grupos que ya no están
    }
    function morph(cur, next) {
        if (cur.nodeType !== next.nodeType || cur.nodeName !== next.nodeName
                || (cur.nodeType === 1 && cur.id !== next.id)) {
            cur.replaceWith(document.importNode(next, true));
            return;
        }
        if (cur.nodeType === 3 || cur.nodeType === 8) {
            if (cur.nodeValue !== next.nodeValue) { cur.nodeValue = next.nodeValue; }
            return;
        }
        if (cur.nodeType !== 1) { return; }
        if (KEEP_IDS[cur.id]) { return; }   // los pinta el reloj de la página
        Array.from(cur.attributes).forEach(function (a) {
            if (!keepAttr(cur, a.name) && !next.hasAttribute(a.name)) { cur.removeAttribute(a.name); }
        });
        Array.from(next.attributes).forEach(function (a) {
            if (!keepAttr(cur, a.name) && cur.getAttribute(a.name) !== a.value) { cur.setAttribute(a.name, a.value); }
        });
        const a = cur.childNodes, b = next.childNodes;
        if (a.length !== b.length) {
            while (cur.firstChild) { cur.removeChild(cur.firstChild); }
            Array.from(b).forEach(function (n) { cur.appendChild(document.importNode(n, true)); });
            return;
        }
        for (let i = b.length - 1; i >= 0; i--) { morph(a[i], b[i]); }
    }

    function applyPage(doc) {
        const newMain = doc.querySelector('main');
        if (!newMain || !newMain.querySelector('#battle-state') || !state) { return false; }
        // la página no se mueve: mientras se cambian los trozos puede encoger un instante y el navegador subiría
        const pageX = window.scrollX, pageY = window.scrollY;
        const newPopup = newMain.querySelector('#order-popup');
        if (newPopup) { newPopup.remove(); }

        // lo que hay abierto ahora
        const report = reportState();
        const field = document.querySelector('.battlefield-wrap');
        const fieldScroll = field ? [field.scrollLeft, field.scrollTop] : null;
        const selected = isOpen() && anchor ? anchor.dataset.stack : null;
        const popupScroll = popup ? popup.scrollTop : 0;
        const pickOpen = !!document.querySelector('details.ps-pick[open]');   // el selector de estrategia abierto
        const oldDrawer = document.getElementById('rep-drawer');
        const drawerOpen = !!(oldDrawer && oldDrawer.open);
        const oldLegend = document.getElementById('legend-drawer');
        const legendOpen = !!(oldLegend && oldLegend.open);
        const repCard = oldDrawer ? oldDrawer.querySelector('.rep-card') : null;
        const repScroll = repCard ? repCard.scrollTop : 0;

        const oldRegions = regions(main);
        const newRegions = regions(newMain);
        const newSnap = newRegions.map(function (e) { return e.outerHTML; });
        if (oldRegions.length !== newRegions.length) {
            oldRegions.forEach(function (e) { e.remove(); });
            newRegions.forEach(function (e) { main.appendChild(document.importNode(e, true)); });
        } else {
            newRegions.forEach(function (e, i) {
                if (newSnap[i] !== snapshot[i]) { morph(oldRegions[i], e); }
            });
        }
        snapshot = newSnap;
        if (popup && newPopup) { morphPopup(newPopup); }

        state = document.getElementById('battle-state');
        restoreReport(report);
        const newDrawer = document.getElementById('rep-drawer');
        if (newDrawer && drawerOpen) {
            newDrawer.open = true;
            const card = newDrawer.querySelector('.rep-card');
            if (card && newDrawer !== oldDrawer) { card.style.animation = 'none'; card.scrollTop = repScroll; }
        }
        const newLegend = document.getElementById('legend-drawer');
        if (newLegend && legendOpen && newLegend !== oldLegend) {
            newLegend.open = true;
            const lc = newLegend.querySelector('.rep-card');
            if (lc) { lc.style.animation = 'none'; }
        }
        fitHead();
        const newField = document.querySelector('.battlefield-wrap');
        if (newField && fieldScroll) { newField.scrollLeft = fieldScroll[0]; newField.scrollTop = fieldScroll[1]; }
        bind();
        if (selected) {
            select(selected, true);
            if (popup) { popup.scrollTop = popupScroll; }
        }
        if (pickOpen) {
            const pick = document.querySelector('details.ps-pick');
            if (pick) { pick.open = true; }
        }
        if (window.scrollX !== pageX || window.scrollY !== pageY) { window.scrollTo(pageX, pageY); }
        readClock();
        tick();   // en el mismo momento: la cuenta atrás y la barra nuevas no llegan a verse sin valor
        return true;
    }

    // Cada 4 s mientras corre la cuenta atrás; cada 2 s cuando llega a 0 (el turno se está resolviendo).
    function pollDelay() {
        if (!clock) { return 4000; }
        // se consulta justo después de cada tick (y, si aún no ha llegado, cada 1,5 s)
        const left = clock.remaining - (Date.now() - clock.t0) / 1000;
        return left > 0 ? Math.round(left * 1000) + 800 : 1500;
    }
    let startPolling = null;
    if (state && state.dataset.stateUrl) {
        let checking = false;
        // se arranca al final, cuando ya está el reloj de la cuenta atrás
        startPolling = function poll() { setTimeout(function () { check(); poll(); }, pollDelay()); };
        function check() {
            if (checking || document.hidden || !state) { return; }
            checking = true;
            fetch(state.dataset.stateUrl, { headers: { 'Accept': 'application/json' }, cache: 'no-store' })
                .then(function (r) { return r.ok ? r.json() : null; })
                .then(function (data) {
                    if (!data || !data.stamp || data.stamp === state.dataset.stamp || dirty) { return null; }
                    return fetch(location.pathname + location.search, { cache: 'no-store' })
                        .then(function (r) { return r.ok ? r.text() : null; })
                        .then(function (html) {
                            const doc = html ? new DOMParser().parseFromString(html, 'text/html') : null;
                            if (!doc || !applyPage(doc)) {
                                saveUi();          // otra página (batalla nueva, pantalla previa...): se carga entera
                                location.reload();
                            }
                        });
                })
                .catch(function () { /* sin conexión: se vuelve a intentar */ })
                .finally(function () { checking = false; });
        }
    }

    // ---------- Cuenta atrás (segundos reales calculados con la velocidad actual) ----------
    let clock = null;
    function readClock() {
        if (!state || state.dataset.finished === 'true') { clock = null; return; }
        // Un tick dura windowSeconds; remaining = lo que falta para el próximo. La barra es lo que queda de la ronda.
        const windowSeconds = Math.max(1, parseInt(state.dataset.window, 10) || 1);
        const remaining = parseInt(state.dataset.seconds, 10) || 0;
        const ticks = parseInt(state.dataset.ticks, 10) || 0;
        const perRound = Math.max(1, parseInt(state.dataset.perRound, 10) || 60);
        const roundIdx = Math.floor(ticks / perRound);
        // Fin de la ronda como hora fija: con cada tick nuevo solo se corrige si se desvía más de 3 s (el servidor da
        // segundos enteros y el tick puede llegar con algo de retraso), así la cuenta atrás no salta.
        let roundEnd = Date.now() + ((perRound - (ticks % perRound) - 1) * windowSeconds + remaining) * 1000;
        if (clock && clock.roundIdx === roundIdx && Math.abs(clock.roundEnd - roundEnd) < 3000) {
            roundEnd = clock.roundEnd;
        }
        clock = {
            windowSeconds: windowSeconds,
            open: state.dataset.open === 'true',
            remaining: remaining,
            ticks: ticks,
            perRound: perRound,
            roundIdx: roundIdx,
            roundEnd: roundEnd,
            t0: Date.now()
        };
    }
    const pad = function (n) { return String(n).padStart(2, '0'); };
    function fmt(total) {
        const h = Math.floor(total / 3600);
        const m = Math.floor((total % 3600) / 60);
        const s = total % 60;
        return (h > 0 ? h + ':' : '') + pad(m) + ':' + pad(s);
    }
    function tick() {
        if (!clock) { return; }
        const timer = document.getElementById('orders-timer');
        const bar = document.getElementById('orders-bar');
        const barWrap = document.getElementById('orders-bar-wrap');
        const roundLeft = Math.max(0, Math.ceil((clock.roundEnd - Date.now()) / 1000));
        const roundTotal = clock.perRound * clock.windowSeconds;
        if (timer) {
            timer.textContent = fmt(roundLeft);
        }
        if (bar && barWrap) {
            const ratio = Math.min(1, roundLeft / roundTotal);
            barWrap.classList.toggle('ts-warn', ratio <= 0.25 && ratio > 0.1);
            barWrap.classList.toggle('ts-danger', ratio <= 0.1);
            bar.style.width = (ratio * 100).toFixed(1) + '%';
        }
    }
    readClock();
    tick();
    setInterval(tick, 250);
    if (startPolling) { startPolling(); }
})();
