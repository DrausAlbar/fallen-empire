// Lista de partidas (games.html): diálogo de borrado del personal.
        (function () {
            const dlg = document.getElementById('fe-del-dlg');
            const form = document.getElementById('fe-del-form');
            const input = document.getElementById('fe-del-confirm');
            const ok = document.getElementById('fe-del-ok');
            document.querySelectorAll('.fe-del-btn').forEach(function (b) {
                b.addEventListener('click', function () {
                    form.action = b.dataset.action;
                    document.getElementById('fe-del-name').textContent = b.dataset.name;   // texto, nunca HTML
                    input.value = '';
                    ok.disabled = true;
                    dlg.showModal();
                    input.focus();
                });
            });
            input.addEventListener('input', function () { ok.disabled = input.value.trim().toUpperCase() !== 'BORRAR'; });
            form.addEventListener('submit', function (e) { if (ok.disabled) { e.preventDefault(); } });
            document.getElementById('fe-del-cancel').addEventListener('click', function () { dlg.close(); });
        })();
