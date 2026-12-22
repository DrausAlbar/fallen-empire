// Pantalla del mapa (galaxy.html): acercar y mover la galaxia, entrar en un sector y ver el detalle de un sistema.
(function () {
    const svg = document.getElementById('gx-map');
    if (!svg) return;

    const full = { x: 0, y: 0, w: +svg.dataset.width, h: +svg.dataset.height };
    const detailUrl = svg.dataset.detail;
    const layout = document.querySelector('.gx-layout');
    const panel = document.getElementById('gx-panel');
    const panelTitle = document.getElementById('gx-panel-title');
    const panelSub = document.getElementById('gx-panel-sub');
    const panelBody = document.getElementById('gx-panel-body');
    const crumbSector = document.getElementById('gx-crumb-sector');
    const crumbSectorBtn = document.getElementById('gx-to-sector');
    const crumbSystem = document.getElementById('gx-crumb-system');
    const crumbSystemName = document.getElementById('gx-crumb-system-name');
    const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    const SECTOR_PAD = 1.25;   // el sector ocupa algo menos que la vista
    const SYSTEM_VIEW = 2600;  // ancho de la vista al elegir un sistema
    const ZOOMED_BELOW = 0.45; // con la vista por debajo de esta parte del mapa se ven los nombres de los sistemas
    const MIN_VIEW = 900;
    const ANIMATION_MS = 280;

    let view = { ...full };
    let currentSector = null;
    let selected = null;

    // ---------- Vista ----------

    function apply(v) {
        view = v;
        svg.setAttribute('viewBox', `${v.x} ${v.y} ${v.w} ${v.h}`);
        svg.classList.toggle('gx-zoomed', v.w < full.w * ZOOMED_BELOW);
    }

    /** Ajusta la vista a la proporción del dibujo para que nada se deforme ni salte. */
    function fit(v) {
        const ratio = svg.clientWidth && svg.clientHeight ? svg.clientWidth / svg.clientHeight : full.w / full.h;
        let w = Math.max(MIN_VIEW, Math.min(v.w, full.w * 1.5));
        let h = w / ratio;
        if (h < v.h) { h = v.h; w = h * ratio; }
        const cx = v.x + v.w / 2;
        const cy = v.y + v.h / 2;
        return { x: cx - w / 2, y: cy - h / 2, w, h };
    }

    function animateTo(target) {
        target = fit(target);
        if (reduceMotion) { apply(target); return; }
        const from = { ...view };
        const t0 = performance.now();
        function step(now) {
            const k = Math.min(1, (now - t0) / ANIMATION_MS);
            const e = 1 - Math.pow(1 - k, 3);
            apply({
                x: from.x + (target.x - from.x) * e, y: from.y + (target.y - from.y) * e,
                w: from.w + (target.w - from.w) * e, h: from.h + (target.h - from.h) * e
            });
            if (k < 1) requestAnimationFrame(step);
        }
        requestAnimationFrame(step);
    }

    function toSvgPoint(clientX, clientY) {
        const r = svg.getBoundingClientRect();
        return { x: view.x + (clientX - r.left) / r.width * view.w, y: view.y + (clientY - r.top) / r.height * view.h };
    }

    // ---------- Acercar y mover ----------

    svg.addEventListener('wheel', e => {
        e.preventDefault();
        const p = toSvgPoint(e.clientX, e.clientY);
        const k = e.deltaY > 0 ? 1.15 : 1 / 1.15;
        const w = Math.max(MIN_VIEW, Math.min(full.w * 1.5, view.w * k));
        const h = w * view.h / view.w;
        apply({ x: p.x - (p.x - view.x) * w / view.w, y: p.y - (p.y - view.y) * h / view.h, w, h });
    }, { passive: false });

    let drag = null;
    svg.addEventListener('pointerdown', e => {
        drag = { x: e.clientX, y: e.clientY, view: { ...view }, moved: false };
    });
    svg.addEventListener('pointermove', e => {
        if (!drag) return;
        const dx = e.clientX - drag.x;
        const dy = e.clientY - drag.y;
        if (!drag.moved && Math.hypot(dx, dy) < 4) return;
        if (!drag.moved) { drag.moved = true; svg.setPointerCapture(e.pointerId); svg.classList.add('gx-dragging'); }
        const r = svg.getBoundingClientRect();
        apply({ ...drag.view, x: drag.view.x - dx / r.width * view.w, y: drag.view.y - dy / r.height * view.h });
    });
    function endDrag(e) {
        if (drag && drag.moved) {
            svg.classList.remove('gx-dragging');
            if (svg.hasPointerCapture(e.pointerId)) svg.releasePointerCapture(e.pointerId);
            svg.dataset.justDragged = '1';
            setTimeout(() => { delete svg.dataset.justDragged; }, 0);
        }
        drag = null;
    }
    svg.addEventListener('pointerup', endDrag);
    svg.addEventListener('pointercancel', endDrag);

    // ---------- Sectores ----------

    function sectorCircle(id) {
        return svg.querySelector(`circle.gx-sector[data-sector="${id}"]`);
    }

    function goToSector(id) {
        const c = sectorCircle(id);
        if (!c) return;
        const r = +c.getAttribute('r') * SECTOR_PAD;
        currentSector = id;
        crumbSectorBtn.textContent = 'Sector ' + c.dataset.name;
        crumbSector.classList.remove('d-none');
        crumbSystem.classList.add('d-none');
        animateTo({ x: +c.getAttribute('cx') - r, y: +c.getAttribute('cy') - r, w: 2 * r, h: 2 * r });
    }

    function goToGalaxy() {
        currentSector = null;
        crumbSector.classList.add('d-none');
        crumbSystem.classList.add('d-none');
        closePanel();
        animateTo(full);
    }

    svg.addEventListener('click', e => {
        if (svg.dataset.justDragged) return;
        const system = e.target.closest('.gx-system');
        if (system) { openSystem(system); return; }
        const sector = e.target.closest('[data-sector]');
        if (sector) goToSector(sector.dataset.sector);
    });
    document.getElementById('gx-to-galaxy').addEventListener('click', goToGalaxy);
    crumbSectorBtn.addEventListener('click', () => { closePanel(); goToSector(currentSector); });

    // ---------- Sistemas ----------

    svg.querySelectorAll('.gx-system').forEach(g => g.addEventListener('keydown', e => {
        if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); openSystem(g); }
    }));
    document.addEventListener('keydown', e => {
        if (e.key === 'Escape' && !panel.hidden) {
            const back = selected;
            closePanel();
            if (back) back.focus();
        }
    });
    document.getElementById('gx-panel-close').addEventListener('click', () => {
        const back = selected;
        closePanel();
        if (back) back.focus();
    });

    function openSystem(g) {
        if (selected) selected.classList.remove('gx-selected');
        selected = g;
        g.classList.add('gx-selected');
        if (currentSector !== g.dataset.sector) {
            const c = sectorCircle(g.dataset.sector);
            currentSector = g.dataset.sector;
            crumbSectorBtn.textContent = 'Sector ' + (c ? c.dataset.name : '');
            crumbSector.classList.remove('d-none');
        }
        crumbSystemName.textContent = g.dataset.name;
        crumbSystem.classList.remove('d-none');
        const x = +g.dataset.x;
        const y = +g.dataset.y;
        layout.classList.add('gx-with-panel');
        panel.hidden = false;
        animateTo({ x: x - SYSTEM_VIEW / 2, y: y - SYSTEM_VIEW / 2, w: SYSTEM_VIEW, h: SYSTEM_VIEW });
        panelTitle.textContent = g.dataset.name;
        panelSub.textContent = 'Cargando…';
        panelBody.replaceChildren();
        fetch(detailUrl + g.dataset.system, { headers: { 'Accept': 'application/json' } })
            .then(r => { if (!r.ok) throw new Error(r.status); return r.json(); })
            .then(renderSystem)
            .catch(() => { panelSub.textContent = 'No se pudo cargar el sistema.'; });
    }

    function closePanel() {
        if (selected) selected.classList.remove('gx-selected');
        selected = null;
        panel.hidden = true;
        layout.classList.remove('gx-with-panel');
        crumbSystem.classList.add('d-none');
    }

    // ---------- Panel del sistema ----------

    function el(tag, cls, text) {
        const n = document.createElement(tag);
        if (cls) n.className = cls;
        if (text !== undefined) n.textContent = text;
        return n;
    }

    function renderSystem(s) {
        panelTitle.textContent = s.name;
        panelSub.replaceChildren();
        const dot = el('span', 'gx-dot');
        dot.style.background = s.color;
        panelSub.append(dot, `${s.starName} · energía solar ${s.solarEnergyPercent} % · Sector ${s.sectorName}`);
        panelBody.replaceChildren();
        if (!s.visible) {
            panelBody.append(el('p', 'gx-hidden-note',
                'No tienes visión de este sistema: solo conoces su estrella. Sus planetas se verán cuando tengas aquí '
                + 'una colonia, una base o una flota.'));
            return;
        }
        if (s.bodies.length === 0) {
            panelBody.append(el('p', 'gx-hidden-note', 'Este sistema no tiene planetas.'));
            return;
        }
        s.bodies.forEach(b => panelBody.append(body(b, false)));
    }

    function body(b, moon) {
        const d = el('details', 'gx-body');
        const sum = el('summary');
        sum.append(el('b', null, b.name), ' ', el('span', 'gx-body-facts',
            `${b.typeName} · ${b.sizeName.toLowerCase()} · ${b.habitabilityPercent} % habitable · `
            + `${b.districts.length} distritos` + (b.moons.length ? ` · ${b.moons.length} luna` + (b.moons.length > 1 ? 's' : '') : '')));
        if (b.home) sum.append(el('span', 'gx-home-tag', '★ planeta natal'));
        d.append(sum);
        const inner = el('div', 'gx-body-inner');
        if (b.traits.length) inner.append(el('div', 'gx-traits', 'Rasgos: ' + b.traits.join(', ')));
        const list = el('ul', 'gx-districts');
        b.districts.forEach(dist => {
            const li = el('li');
            li.append(el('span', 'gx-kinds', `${dist.position}. ${dist.kinds.join(' · ')}`));
            dist.sources.forEach(src => {
                const s = el('span', 'gx-source');
                s.title = `${src.richness} (fuente del distrito ${src.kind.toLowerCase()})`;
                s.append(src.resource + ' ', el('span', 'gx-stars', '★'.repeat(src.stars)));
                li.append(s);
            });
            list.append(li);
        });
        inner.append(list);
        if (b.moons.length) {
            const moons = el('div', 'gx-moons');
            moons.append(el('div', 'gx-body-facts', moon ? '' : 'Lunas'));
            b.moons.forEach(m => moons.append(body(m, true)));
            inner.append(moons);
        }
        d.append(inner);
        if (b.home) d.open = true;
        return d;
    }

    apply(fit(full));
    window.addEventListener('resize', () => apply(fit(view)));
})();
