// Orden logística nueva: dice lo que cabe de la mercancía elegida en el almacén de destino y avisa si no tiene sitio.
// Lo que cabe viene en cada colonia de destino (data-sitio="RES000:300 RES027:300"; las que faltan, no tienen).
(() => {
    const nota = document.querySelector('.lg-sitio');
    const form = nota?.closest('form');
    if (!form) return;
    const { resource, destination, assign } = form.elements;

    const miles = n => n >= 10000 ? n.toLocaleString('es-ES').replace(/\./g, '\u202f') : String(n); // como DomainText

    function limite() {
        const sitio = destination.selectedOptions[0]?.dataset.sitio || '';
        const suyo = sitio.split(' ').find(s => s.startsWith(resource.value + ':'));
        return suyo ? Number(suyo.split(':')[1]) : 0;
    }

    function contar() {
        const total = limite() + Number(assign.value);
        const que = resource.selectedOptions[0]?.text;
        const donde = destination.selectedOptions[0]?.text;
        nota.hidden = !que || !donde;
        nota.classList.toggle('aviso', total === 0);
        nota.textContent = total === 0
            ? `${que} no tiene sitio en el almacén de ${donde}: elige cuánto espacio asignarle en «Espacio en destino».`
            : `En ${donde} cabrán hasta ${miles(total)} de ${que}.`;
    }

    [resource, destination, assign].forEach(s => s.addEventListener('change', contar));
    contar();
})();
