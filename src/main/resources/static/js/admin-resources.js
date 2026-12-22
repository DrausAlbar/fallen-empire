// Herramienta de administración: pestaña Recursos y recetas (fragments/admin_resources.html).
(function () {
    'use strict';

    // ---- Listado: búsqueda por texto y filtro por nivel ----
    const search = document.getElementById('res-search');
    const tiers = document.getElementById('res-tiers');
    let tier = '';

    function filterList() {
        const q = search ? search.value.trim().toLowerCase() : '';
        document.querySelectorAll('.res-section').forEach(function (sec) {
            const tierOk = !tier || sec.dataset.tier === tier;
            let shown = 0;
            sec.querySelectorAll('.res-row').forEach(function (row) {
                const ok = tierOk && (!q || row.dataset.search.indexOf(q) >= 0);
                row.hidden = !ok;
                if (ok) {
                    shown++;
                }
            });
            sec.hidden = shown === 0;
        });
    }

    if (search) {
        search.addEventListener('input', filterList);
    }
    if (tiers) {
        tiers.addEventListener('click', function (e) {
            const chip = e.target.closest('.res-chip');
            if (!chip) {
                return;
            }
            tier = chip.dataset.tier || '';
            tiers.querySelectorAll('.res-chip').forEach(function (c) {
                c.classList.toggle('active', c === chip);
            });
            filterList();
        });
    }

    // ---- Formulario de un recurso ----
    const form = document.getElementById('res-edit');
    if (!form) {
        return;
    }

    // la receta solo se rellena si el recurso se fabrica
    const hasRecipe = document.getElementById('r-has-recipe');
    const recipe = document.getElementById('r-recipe');
    function syncRecipe() {
        recipe.hidden = !hasRecipe.checked;
    }
    hasRecipe.addEventListener('change', syncRecipe);
    syncRecipe();

    // grupo de mercado y volatilidad solo para las mercancías (el servidor los ignora en los demás ámbitos)
    const scope = document.getElementById('r-scope');
    function syncScope() {
        const good = scope.value === 'GOOD';
        form.querySelectorAll('.r-market').forEach(function (sel) {
            sel.disabled = !good;
        });
    }
    scope.addEventListener('change', syncScope);
    syncScope();

    // filas de ingredientes: las vacías se esconden y se van mostrando una a una
    const add = document.getElementById('r-add-ing');
    function syncAdd() {
        add.hidden = form.querySelector('.res-ing-empty') === null;
    }
    add.addEventListener('click', function () {
        const next = form.querySelector('.res-ing-empty');
        if (next) {
            next.classList.remove('res-ing-empty');
            const sel = next.querySelector('select');
            if (sel) {
                sel.focus();
            }
        }
        syncAdd();
    });
    syncAdd();
})();
