// Páginas Sectores y Sistemas de la web de colonias (templates/domain.html y systems.html): arranca la tarjeta de la estrella
// (js/dominio-estrella.js) sobre los sistemas de los sectores.
document.addEventListener('DOMContentLoaded', () => {
    const tarjeta = document.getElementById('dr-estrella');
    const cuerpo = document.querySelector('.dr-cuerpo');
    if (tarjeta && cuerpo && window.DominioEstrella) DominioEstrella.crear(tarjeta, cuerpo);
});
