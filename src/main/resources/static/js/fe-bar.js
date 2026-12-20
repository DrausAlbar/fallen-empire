/* Barra fija de arriba: música de fondo (al azar, volumen inicial 20 %) y línea de emisiones que va rotando. */
(function () {
    const bar = document.getElementById('fe-topbar');
    if (!bar) { return; }

    // La página deja sitio a la barra (su altura real).
    function fitBody() { document.documentElement.style.setProperty('--fe-topbar-h', bar.offsetHeight + 'px'); }
    fitBody();
    window.addEventListener('resize', fitBody);

    // ================= Música =================
    const PREFS = 'fe-music';        // localStorage: volumen y si el jugador la ha pausado
    const NOW = 'fe-music-now';      // sessionStorage: pista y segundo, para seguir en la página siguiente
    const box = document.getElementById('fe-mu');
    const playBtn = document.getElementById('fe-mu-play');
    const nextBtn = document.getElementById('fe-mu-next');
    const vol = document.getElementById('fe-mu-vol');
    const title = document.getElementById('fe-mu-title');
    const eq = document.getElementById('fe-mu-eq');
    const audio = new Audio();
    audio.preload = 'auto';
    let tracks = [];
    let current = null;

    let prefs = { volume: 0.2, paused: false };
    try { prefs = Object.assign(prefs, JSON.parse(localStorage.getItem(PREFS) || '{}')); } catch (e) { /* sin almacenamiento */ }
    function savePrefs() { try { localStorage.setItem(PREFS, JSON.stringify(prefs)); } catch (e) { /* nada */ } }
    audio.volume = Math.min(1, Math.max(0, prefs.volume));
    vol.value = Math.round(audio.volume * 100);

    function show() {
        const playing = !audio.paused;
        playBtn.innerHTML = playing ? '<i class="fa-solid fa-pause"></i>' : '<i class="fa-solid fa-play"></i>';
        playBtn.title = playing ? 'Pausar la música' : 'Reproducir la música';
        title.textContent = current ? current.title : '—';
        title.classList.toggle('playing', playing);
        eq.classList.toggle('on', playing);
    }
    // Al azar, sin repetir la que acaba de sonar (si hay más de una).
    function pick() {
        const pool = tracks.length > 1 && current ? tracks.filter(function (t) { return t.url !== current.url; }) : tracks;
        return pool[Math.floor(Math.random() * pool.length)];
    }
    function load(track, at) {
        current = track;
        audio.src = track.url;
        if (at) {
            audio.addEventListener('loadedmetadata', function () {
                if (at < audio.duration) { audio.currentTime = at; }
            }, { once: true });
        }
        show();
    }
    // Los navegadores no dejan sonar una página hasta que el jugador hace algo: si no deja, espera al primer clic.
    function tryPlay() {
        const p = audio.play();
        if (p && p.catch) {
            p.catch(function () {
                const resume = function () {
                    document.removeEventListener('pointerdown', resume, true);
                    document.removeEventListener('keydown', resume, true);
                    if (!prefs.paused) { audio.play().catch(function () { /* nada */ }); }
                };
                document.addEventListener('pointerdown', resume, true);
                document.addEventListener('keydown', resume, true);
            });
        }
    }
    audio.addEventListener('play', show);
    audio.addEventListener('pause', show);
    audio.addEventListener('ended', function () { load(pick()); tryPlay(); });
    playBtn.addEventListener('click', function () {
        if (!current) { return; }
        if (audio.paused) { prefs.paused = false; audio.play().catch(function () { /* nada */ }); }
        else { prefs.paused = true; audio.pause(); }
        savePrefs();
    });
    nextBtn.addEventListener('click', function () {
        if (!tracks.length) { return; }
        load(pick());
        if (!prefs.paused) { tryPlay(); }
    });
    vol.addEventListener('input', function () {
        audio.volume = vol.value / 100;
        prefs.volume = audio.volume;
        savePrefs();
    });
    // Al salir de la página se apunta dónde iba, para seguir en la siguiente.
    window.addEventListener('pagehide', function () {
        if (!current) { return; }
        try {
            sessionStorage.setItem(NOW, JSON.stringify({ url: current.url, time: audio.currentTime }));
        } catch (e) { /* nada */ }
    });

    fetch(bar.dataset.tracks, { headers: { 'Accept': 'application/json' } })
        .then(function (r) { return r.ok ? r.json() : []; })
        .then(function (list) {
            tracks = Array.isArray(list) ? list : [];
            if (!tracks.length) { return; }
            box.classList.remove('d-none');
            fitBody();
            let saved = null;
            try { saved = JSON.parse(sessionStorage.getItem(NOW) || 'null'); } catch (e) { saved = null; }
            const again = saved && tracks.find(function (t) { return t.url === saved.url; });
            if (again) { load(again, saved.time); } else { load(pick()); }
            if (!prefs.paused) { tryPlay(); }
        })
        .catch(function () { /* sin música */ });

    // ================= Línea de emisiones =================
    const cast = document.getElementById('fe-cast');
    const msg = document.getElementById('fe-cast-msg');
    const next = document.getElementById('fe-cast-next');
    const count = document.getElementById('fe-cast-count');
    const ROTATE_MS = 9000;
    const REFRESH_MS = 60000;
    let items = [];
    let index = -1;
    let hovering = false;
    let timer = null;

    function render(item) {
        msg.className = 'fe-cast-msg fe-cast-' + item.kind;
        msg.textContent = '';
        const ico = document.createElement('i');   // el icono de emisión va junto al mensaje
        ico.className = 'fa-solid fa-tower-broadcast fe-cast-ico';
        ico.setAttribute('aria-hidden', 'true');
        msg.appendChild(ico);
        const kind = document.createElement('span');
        kind.className = 'fe-cast-kind';
        const icon = document.createElement('i');
        icon.className = 'fa-solid ' + item.icon;
        kind.appendChild(icon);
        kind.appendChild(document.createTextNode(item.label));
        msg.appendChild(kind);
        msg.appendChild(document.createTextNode(item.text));   // texto, nunca HTML
        msg.title = item.text;
        count.textContent = items.length > 1 ? (index + 1) + '/' + items.length : '';
    }
    // Cambio de mensaje: el actual sube y se desvanece; el nuevo entra desde abajo.
    function showNext() {
        if (!items.length) { return; }
        index = (index + 1) % items.length;
        const item = items[index];
        if (items.length === 1 || !msg.textContent) { render(item); return; }
        msg.classList.add('out');
        setTimeout(function () {
            render(item);
            msg.classList.add('in');
            void msg.offsetWidth;          // aplica la posición de entrada antes de animar
            msg.classList.remove('in');
        }, 450);
    }
    function schedule() {
        clearInterval(timer);
        timer = setInterval(function () { if (!hovering && !document.hidden) { showNext(); } }, ROTATE_MS);
    }
    cast.addEventListener('mouseenter', function () { hovering = true; });
    cast.addEventListener('mouseleave', function () { hovering = false; });
    next.addEventListener('click', function () { showNext(); schedule(); });

    function refresh() {
        fetch(bar.dataset.broadcast, { headers: { 'Accept': 'application/json' }, cache: 'no-store' })
            .then(function (r) { return r.ok ? r.json() : null; })
            .then(function (list) {
                if (!Array.isArray(list)) { return; }
                const changed = JSON.stringify(list) !== JSON.stringify(items);
                items = list;
                cast.classList.toggle('d-none', !items.length);
                next.classList.toggle('d-none', items.length < 2);
                fitBody();
                if (changed) { index = -1; msg.textContent = ''; showNext(); }
            })
            .catch(function () { /* se vuelve a intentar */ });
    }
    refresh();
    schedule();
    setInterval(refresh, REFRESH_MS);
})();
