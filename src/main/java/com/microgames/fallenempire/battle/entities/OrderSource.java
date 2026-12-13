package com.microgames.fallenempire.battle.entities;

public enum OrderSource {
    PLAYER,
    DEFAULT,    // orden predeterminada del grupo (también la del grupo que se queda al dividir)
    RANDOM,     // elegida al azar entre las válidas (emergencia / futura IA)
    FALLBACK    // la orden pedida no era válida al resolver el turno: se aplicó otra (normalmente HOLD)
}
