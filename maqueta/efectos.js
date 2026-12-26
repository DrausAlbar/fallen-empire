// Muestra de efectos (efectos.html): la opción 7 se enciende al pulsar su franja (y se apaga al pulsar otra vez).
document.querySelectorAll('.ef-encendido').forEach(f => f.addEventListener('click', () => {
    f.classList.remove('elegido');
    void f.offsetWidth;   // reinicia la animación
    f.classList.toggle('elegido', !f.dataset.encendida);
    f.dataset.encendida = f.dataset.encendida ? '' : '1';
}));
