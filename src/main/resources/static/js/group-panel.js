// Tarjeta grande del grupo (fragments/battle_cards.html :: groupPanel): parpadeo, botones y arrastre. Se carga en la batalla y en la herramienta; window.feGroupPanel evita cargarlo dos veces.
(function () {
    if (window.feGroupPanel) { return; }
    // Parpadeo: una sola clase en <html> que alterna cada BLINK_MS; los botones nuevos entran ya en fase.
    const BLINK_MS = 500;
    setInterval(function () { document.documentElement.classList.toggle('gp-blink-off'); }, BLINK_MS);

    // Arrastre: la tarjeta grande desde cualquier punto que no sea un control ni la tarjeta de un contacto, y la tarjeta
    // de un contacto desde cualquier punto que no sea un control; empieza al moverse DRAG_START_PX, así un clic suelto
    // no la mueve. Si la tarjeta está colocada (absolute/fixed, en la herramienta) mueve left/top; si no, la desplaza.
    // Doble clic en la cabecera: vuelve a su sitio. Lo desplazado se guarda (CARD_POS_STORE): la tarjeta grande de cada
    // grupo y la de los contactos (una para todos) vuelven donde se dejaron, también tras la actualización de cada UT.
    const DRAG_START_PX = 4;
    const DRAG_IGNORE = 'button, a, input, select, textarea, label, summary, .gp-pop';
    const POP_DRAG_IGNORE = 'button, a, input, select, textarea, label, summary';
    const CARD_POS_STORE = 'fe-card-pos';   // localStorage: { clave: [dx, dy] }
    const POP_KEY = 'pop';
    function loadPositions() {
        try { return JSON.parse(localStorage.getItem(CARD_POS_STORE) || '{}') || {}; } catch (e) { return {}; }
    }
    function savePosition(key, dx, dy) {
        const all = loadPositions();
        if (dx === null) { delete all[key]; } else { all[key] = [dx, dy]; }
        try { localStorage.setItem(CARD_POS_STORE, JSON.stringify(all)); } catch (e) { /* sin almacenamiento */ }
    }
    function shift(el, dx, dy) {
        if (dx === null) {
            delete el.dataset.dx; delete el.dataset.dy;
            el.style.transform = '';
            return;
        }
        el.dataset.dx = dx;
        el.dataset.dy = dy;
        el.style.transform = 'translate(' + dx + 'px,' + dy + 'px)';
    }
    /** Clave guardada de una tarjeta grande: la de su grupo (data-stack de su panel); null en las muestras. */
    function cardKey(card) {
        const owner = card.closest('[data-stack]');
        return owner ? 'gp-' + owner.dataset.stack : null;
    }
    /** Pone la tarjeta donde se guardó (o en su sitio, si no hay nada guardado). */
    function restorePosition(el, key) {
        if (!key) { return; }
        const p = loadPositions()[key];
        shift(el, p ? p[0] : null, p ? p[1] : null);
    }
    function makeDraggable(el, head, ignore, key) {
        if (!head || el.__gpDrag) { return; }
        el.__gpDrag = true;
        let start = null;
        el.addEventListener('pointerdown', function (e) {
            if (e.button !== 0 || e.target.closest(ignore)) { return; }
            if (ignore === DRAG_IGNORE && e.target.closest('.gp-pop')) { return; }
            const placed = el.classList.contains('gp')
                    && ['absolute', 'fixed'].indexOf(getComputedStyle(el).position) >= 0;
            start = { x: e.clientX, y: e.clientY, placed: placed, moving: false, pointer: e.pointerId,
                      left: el.offsetLeft, top: el.offsetTop,
                      dx: parseFloat(el.dataset.dx || 0), dy: parseFloat(el.dataset.dy || 0) };
            e.preventDefault();   // sin seleccionar texto al arrastrar
        });
        el.addEventListener('pointermove', function (e) {
            if (!start || e.pointerId !== start.pointer) { return; }
            const mx = e.clientX - start.x, my = e.clientY - start.y;
            if (!start.moving) {
                if (Math.abs(mx) < DRAG_START_PX && Math.abs(my) < DRAG_START_PX) { return; }
                start.moving = true;
                el.setPointerCapture(e.pointerId);
                el.classList.add('dragging');
            }
            if (start.placed) {
                el.style.left = (start.left + mx) + 'px';
                el.style.top = (start.top + my) + 'px';
            } else {
                shift(el, start.dx + mx, start.dy + my);
            }
        });
        function end() {
            if (start && start.moving && !start.placed && key(el)) {
                savePosition(key(el), parseFloat(el.dataset.dx), parseFloat(el.dataset.dy));
            }
            start = null;
            el.classList.remove('dragging');
        }
        el.addEventListener('pointerup', end);
        el.addEventListener('pointercancel', end);
        head.addEventListener('dblclick', function () {
            shift(el, null, null);
            if (key(el)) { savePosition(key(el), null, null); }
        });
    }
    function bindDrag(card) {
        makeDraggable(card, card.querySelector('.gp-head'), DRAG_IGNORE, cardKey);
        restorePosition(card, cardKey(card));
        card.querySelectorAll('.gp-pop').forEach(function (pop) {
            makeDraggable(pop, pop.querySelector('.gp-pop-head'), POP_DRAG_IGNORE, function () { return POP_KEY; });
            restorePosition(pop, POP_KEY);
        });
    }
    /** Opción "Reiniciar posición de las tarjetas": borra lo guardado y las devuelve a su sitio. */
    function resetPositions() {
        try { localStorage.removeItem(CARD_POS_STORE); } catch (e) { /* sin almacenamiento */ }
        document.querySelectorAll('.gp, .gp-pop').forEach(function (el) { shift(el, null, null); });
    }
    // Animaciones de la tarjeta (rayas del combustible, reflejo del escudo, latido del casco): todas empiezan en el
    // origen de la página, así una tarjeta rehecha por la actualización sigue en la misma fase (no salta). Solo las
    // animaciones, no las transiciones (el ancho de las barras). Se puede repetir: a las alineadas no les cambia nada.
    function syncAnimations(root) {
        if (!document.timeline || typeof CSSAnimation === 'undefined') { return; }
        const cards = root.classList && root.classList.contains('gp') ? [root] : root.querySelectorAll('.gp');
        cards.forEach(function (card) {
            if (!card.getAnimations) { return; }
            card.getAnimations({ subtree: true }).forEach(function (a) {
                if (a instanceof CSSAnimation && a.startTime !== 0) { a.startTime = 0; }
            });
        });
    }
    // Botoneras (potencia de los propulsores; modo, potencia y barrido de los sensores): el botón pulsado se marca al
    // momento y, si es de los sensores, la emisión, la firma, el escaneo y el cono pasan a los suyos. Avisa con el evento gp-change
    // (detalle: kind y value) para que quien use la tarjeta envíe la orden.
    function showSensorMode(card, btn) {
        const sig = card.querySelector('.gp-sensor .gp-signature');
        if (sig && btn.dataset.signature) {
            sig.querySelector('span').textContent = btn.dataset.signature;
            sig.title = 'Firma: ' + btn.dataset.signature
                    + '. La ve el radar enemigo; crece con el tamaño y el número de naves';
        }
        const em = card.querySelector('.gp-sensor .gp-emission');
        if (em) {
            const value = parseInt(btn.dataset.emission, 10) || 0;
            em.classList.toggle('off', value === 0);
            em.querySelector('span').textContent = value;
            em.title = 'Emisión electrónica: ' + value + '. La de tu radar: el sensor pasivo enemigo la oye (0 en Pasivo)';
        }
    }
    // Lectura de la potencia: siempre la elegida (la que lleva el botón Activo); en Pasivo, apagada (no actúa).
    function showSensorPower(card) {
        const pw = card.querySelector('.gp-sensor [data-readout="power"]');
        const active = card.querySelector('.gp-sensor [data-sensor-mode="ACTIVE"]');
        if (!pw || !active || !active.dataset.power) { return; }
        const on = active.classList.contains('active');
        pw.classList.toggle('gp-dim', !on);
        pw.querySelector('b').textContent = active.dataset.power;
        pw.title = (on ? '' : 'En Pasivo no actúa: es la que tendrá al activar. ') + 'Potencia: '
                + active.dataset.power + ' (la del sensor, ' + pw.dataset.base
                + ', × el ajuste; 100 = referencia). Más potencia, el radar ve blancos más pequeños o lejanos, pero emite más';
    }
    // Barrido del radar: la velocidad de escaneo y el cono pasan a los del barrido elegido.
    function showSensorSweep(card, btn) {
        const speed = card.querySelector('.gp-sensor [data-readout="speed"]');
        if (speed) {
            speed.querySelector('b').textContent = btn.dataset.speedPct;
            speed.title = 'Frecuencia: con el barrido elegido gana hasta un ' + btn.dataset.speedPct
                    + ' % del camino al objetivo por UT (más si el blanco se deja ver bien)';
        }
        const cone = card.querySelector('.gp-sensor [data-readout="cone"]');
        if (cone) {
            cone.querySelector('b').textContent = btn.dataset.cone;
            cone.title = 'Amplitud: con el barrido elegido, el radar necesita una firma de grupo de ' + btn.dataset.cone
                    + ' para ver bien a distancia 0 (el doble cada pocos cientos de unidades)';
        }
    }
    // Potencia y barrido de los sensores: se eligen siempre, pero solo actúan en Activo; en Pasivo salen apagados.
    function enableSensorPower(card, on) {
        card.querySelectorAll('.gp-sensor .gp-sensor-power, .gp-sensor .gp-sensor-sweep').forEach(function (seg) {
            seg.classList.toggle('gp-off', !on);
        });
    }
    function sensorsActive(card) {
        const active = card.querySelector('.gp-sensor [data-sensor-mode="ACTIVE"]');
        return !!active && active.classList.contains('active');
    }
    // Al cambiar la potencia, el botón Activo pasa a llevar sus lecturas (las de Activo con esa potencia).
    function copySensorReadings(from, to) {
        if (!to) { return; }
        ['emission', 'signature', 'power'].forEach(function (k) { to.dataset[k] = from.dataset[k]; });
    }
    document.addEventListener('click', function (e) {
        const btn = e.target.closest('.gp .gp-seg button');
        if (!btn || btn.disabled) { return; }
        const card = btn.closest('.gp');
        btn.parentElement.querySelectorAll('button').forEach(function (b) { b.classList.toggle('active', b === btn); });
        let detail = null;
        if (btn.dataset.sensorMode) {
            showSensorMode(card, btn);
            enableSensorPower(card, btn.dataset.sensorMode === 'ACTIVE');
            showSensorPower(card);
            detail = { kind: 'sensor', value: btn.dataset.sensorMode };
        } else if (btn.dataset.sensorPower) {
            if (sensorsActive(card)) { showSensorMode(card, btn); }   // en Pasivo no actúa hasta activar
            copySensorReadings(btn, card.querySelector('.gp-sensor [data-sensor-mode="ACTIVE"]'));
            showSensorPower(card);
            detail = { kind: 'sensorPower', value: btn.dataset.sensorPower };
        } else if (btn.dataset.sensorSweep) {
            showSensorSweep(card, btn);
            detail = { kind: 'sensorSweep', value: btn.dataset.sensorSweep };
        } else if (btn.dataset.throttle) {
            detail = { kind: 'throttle', value: btn.dataset.throttle };
        }
        if (detail) { card.dispatchEvent(new CustomEvent('gp-change', { bubbles: true, detail: detail })); }
    });
    // Órdenes. Pulsar una orden solo la elige: se marca y se ve su ficha. Se da con «Dar orden», que avisa con el
    // evento gp-order (detalle: order, percent y speed; se puede cancelar para enviarla al servidor); si nadie lo
    // cancela, el botón queda como enviado. Las tácticas se eligen directamente: avisan con gp-change (kind tactic)
    // y quedan activándose; la que estaba activa se cancela.
    function chooseOrder(card, id) {
        card.querySelectorAll('.gp-ord').forEach(function (b) { b.classList.toggle('active', b.dataset.order === id); });
        card.querySelectorAll('.gp-ord-info').forEach(function (i) { i.classList.toggle('shown', i.dataset.order === id); });
    }
    function chooseTactic(card, btn) {
        card.querySelectorAll('.gp-tac').forEach(function (t) {
            const chosen = t === btn;
            t.classList.remove('active', 'pending');
            if (chosen) { t.classList.add('pending'); }
            const label = t.querySelector('span');
            if (label) { label.textContent = chosen ? 'faltan ' + t.dataset.activation + ' UT' : t.dataset.activation + ' UT'; }
        });
    }
    // Lo que lleva la orden al darla: dividir, las naves del grupo nuevo; reforzar, el grupo al que se une; el resto,
    // la orden y, si deja elegir destino, la zona marcada (van con el grupo entero).
    function orderDetail(info, order) {
        if (order === 'split') {
            return { order: order, ships: parseInt(info.querySelector('.gp-split-n').textContent, 10) };
        }
        if (order === 'reinforce') {
            const t = info.querySelector('.gp-rtarget.active');
            return { order: order, orderType: info.querySelector('.gp-give').dataset.orderType, target: t ? t.dataset.target : null };
        }
        const z = info.querySelector('.gp-zone.active');   // destino elegido, si la orden lo deja elegir
        const s = info.querySelector('.gp-strike.active');   // objetivo del bombardeo
        const m = info.querySelector('.gp-recon-mode.active');   // sensores del reconocimiento en destino
        return { order: order, zone: z ? z.dataset.zone : null, reconMode: m ? m.dataset.reconMode : null, target: s ? s.dataset.target : null };
    }
    // Dividir: − y + cambian las naves del grupo nuevo entre el mínimo y todas menos una.
    function stepSplit(btn) {
        const step = btn.closest('.gp-step');
        const info = btn.closest('.gp-split');
        const min = parseInt(step.dataset.min, 10), max = parseInt(step.dataset.max, 10);
        const ships = parseInt(info.dataset.ships, 10);
        const n = Math.max(min, Math.min(max, parseInt(step.querySelector('.gp-split-n').textContent, 10)
                + parseInt(btn.dataset.step, 10)));
        step.querySelector('.gp-split-n').textContent = n;
        info.querySelector('.gp-split-new').textContent = n;
        info.querySelector('.gp-split-keep').textContent = ships - n;
        step.querySelector('[data-step="-1"]').disabled = n <= min;
        step.querySelector('[data-step="1"]').disabled = n >= max;
    }
    document.addEventListener('click', function (e) {
        const stepBtn = e.target.closest('.gp .gp-step button');
        if (stepBtn) { if (!stepBtn.disabled) { stepSplit(stepBtn); } return; }
        const recon = e.target.closest('.gp .gp-recon-mode');
        if (recon) {
            if (!recon.disabled) {
                recon.closest('.gp-recon-modes').querySelectorAll('.gp-recon-mode').forEach(function (m) { m.classList.toggle('active', m === recon); });
            }
            return;
        }
        const strike = e.target.closest('.gp .gp-strike');
        if (strike) {
            if (!strike.disabled) {
                strike.closest('.gp-strikes').querySelectorAll('.gp-strike').forEach(function (t) { t.classList.toggle('active', t === strike); });
            }
            return;
        }
        const zone = e.target.closest('.gp .gp-zone');
        if (zone) {
            if (!zone.disabled) {
                zone.closest('.gp-zones').querySelectorAll('.gp-zone').forEach(function (z) { z.classList.toggle('active', z === zone); });
            }
            return;
        }
        const target = e.target.closest('.gp .gp-rtarget');
        if (target) {
            const info = target.closest('.gp-reinforce');
            info.querySelectorAll('.gp-rtarget').forEach(function (t) { t.classList.toggle('active', t === target); });
            const give = info.querySelector('.gp-give');
            if (!give.classList.contains('sent')) { give.disabled = false; }
            return;
        }
        const ord = e.target.closest('.gp .gp-ord');
        if (ord) { chooseOrder(ord.closest('.gp'), ord.dataset.order); return; }
        const tac = e.target.closest('.gp .gp-tac');
        if (tac && !tac.disabled && !tac.classList.contains('active') && !tac.classList.contains('pending')) {
            const card = tac.closest('.gp');
            chooseTactic(card, tac);
            card.dispatchEvent(new CustomEvent('gp-change', { bubbles: true, detail: { kind: 'tactic', value: tac.dataset.tactic } }));
            return;
        }
        const give = e.target.closest('.gp .gp-give');
        if (!give || give.disabled) { return; }
        const detail = orderDetail(give.closest('.gp-ord-info'), give.dataset.order);
        const ev = new CustomEvent('gp-order', { bubbles: true, cancelable: true, detail: detail });
        const card = give.closest('.gp');
        if (card.dispatchEvent(ev)) {
            // solo una orden dada por UT: la anterior vuelve a su botón normal
            card.querySelectorAll('.gp-give.sent').forEach(function (g) {
                g.classList.remove('sent');
                g.innerHTML = g.dataset.label;
            });
            give.dataset.label = give.dataset.label || give.innerHTML;
            give.classList.add('sent');
            give.innerHTML = '<i class="fa-solid fa-check"></i> Orden dada para la próxima UT';
        }
    });
    // Contactos: uno abierto a la vez por tarjeta; se cierran con su X, pulsando fuera o con Esc.
    document.addEventListener('toggle', function (e) {
        const d = e.target;
        if (!d.classList || !d.classList.contains('gp-contact') || !d.open) { return; }
        d.parentElement.querySelectorAll('.gp-contact[open]').forEach(function (o) { if (o !== d) { o.open = false; } });
    }, true);
    function closeContacts(except) {
        let closed = false;
        document.querySelectorAll('.gp-contact[open]').forEach(function (d) {
            if (d !== except) { d.open = false; closed = true; }
        });
        return closed;
    }
    document.addEventListener('click', function (e) {
        const popClose = e.target.closest('.gp-pop-close');
        if (popClose) { popClose.closest('.gp-contact').open = false; return; }
        closeContacts(e.target.closest('.gp-contact'));
    });
    // Esc: primero cierra la tarjeta del contacto; si no había ninguna abierta, sigue (la batalla cierra la grande).
    document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape' && closeContacts(null)) { e.stopImmediatePropagation(); }
    }, true);
    // X de la tarjeta grande: avisa con gp-close (se puede cancelar); si nadie lo cancela, la oculta.
    document.addEventListener('click', function (e) {
        const x = e.target.closest('.gp .gp-close');
        if (!x) { return; }
        const card = x.closest('.gp');
        const ev = new CustomEvent('gp-close', { bubbles: true, cancelable: true });
        if (card.dispatchEvent(ev)) { card.hidden = true; }
    });
    // ---------- Tendencias: sube, baja o igual respecto a la UT anterior ----------
    // Cada indicador (.gp-trend) trae una clave estable (data-trend-key) y su valor (data-trend-value). Se recuerda,
    // por clave, el valor visto y la UT en que se vio (sessionStorage, por batalla: aguanta una recarga). Solo se
    // compara al cambiar de UT: las actualizaciones dentro de la misma UT (al dar una orden) conservan la flecha.
    // Sin la UT de la batalla (#battle-state; p. ej. las muestras de la herramienta) no se muestra nada.
    /** UT que se conservan las claves que dejan de verse (contactos perdidos, pistas que cambian de blanco). */
    const TREND_KEEP_TICKS = 6;
    const TREND_ICONS = { up: 'fa-caret-up', down: 'fa-caret-down', eq: 'fa-equals' };
    function currentTick() {
        const s = document.getElementById('battle-state');
        const t = s ? parseInt(s.dataset.ticks, 10) : NaN;
        return isNaN(t) ? null : { battle: s.dataset.battle, tick: t };
    }
    function loadTrends(storeKey) {
        try { return JSON.parse(sessionStorage.getItem(storeKey) || '{}'); } catch (e) { return {}; }
    }
    function saveTrends(storeKey, memo) {
        try { sessionStorage.setItem(storeKey, JSON.stringify(memo)); } catch (e) { /* sin almacenamiento */ }
    }
    /** La tendencia de un valor en la UT tick, actualizando lo recordado de su clave. */
    function trendOf(rec, value, tick) {
        if (!rec) { return { tick: tick, v: value, trend: null }; }
        if (rec.tick >= tick) { return rec; }
        return { tick: tick, v: value, trend: value > rec.v ? 'up' : (value < rec.v ? 'down' : 'eq'), diff: value - rec.v };
    }
    function paintTrend(el, rec) {
        el.classList.remove('tr-up', 'tr-down', 'tr-eq');
        if (!rec || !rec.trend) { el.innerHTML = ''; el.removeAttribute('title'); return; }
        el.classList.add('tr-' + rec.trend);
        el.innerHTML = '<i class="fa-solid ' + TREND_ICONS[rec.trend] + '" aria-hidden="true"></i>';
        el.title = rec.trend === 'eq' ? 'Igual que la UT anterior'
                : (rec.diff > 0 ? '+' : '') + rec.diff + ' respecto a la UT anterior';
    }
    function trends(root) {
        const now = currentTick();
        if (!now) { return; }
        const storeKey = 'fe-trend-' + now.battle;
        const memo = loadTrends(storeKey);
        root.querySelectorAll('.gp-trend[data-trend-key]').forEach(function (el) {
            const value = parseFloat(el.dataset.trendValue);
            if (isNaN(value)) { return; }
            const rec = trendOf(memo[el.dataset.trendKey], value, now.tick);
            memo[el.dataset.trendKey] = rec;
            paintTrend(el, rec);
        });
        Object.keys(memo).forEach(function (k) {
            if (memo[k].tick < now.tick - TREND_KEEP_TICKS) { delete memo[k]; }
        });
        saveTrends(storeKey, memo);
    }

    window.feGroupPanel = {
        bind: function (root) {
            root = root || document;
            root.querySelectorAll('.gp').forEach(bindDrag);
            syncAnimations(root);
            trends(root);
        },
        resetPositions: resetPositions
    };
})();
