package com.microgames.fallenempire.battle.turn;

import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;

/**
 * Ficha de la pestaña Mecánicas: las etapas del tick (BattleTurnService).
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class TurnDoc {

    private TurnDoc() {
    }

    public static DocSection doc() {
        return section("tick", "fa-list-ol", "Qué pasa en cada tick",
                "El orden importa: lo que se decide en un paso lo ven los siguientes.", List.of(),
                List.of("Estrategias: al empezar cada fase se aplica la elegida; se activan las tácticas pendientes.",
                        "Órdenes: se valida la de cada grupo en posición; si no vale, la de por defecto y, si "
                                + "tampoco, una al azar. Los grupos en misión siguen con ella.",
                        "Maniobras: refuerzos (uniones), divisiones, cancelaciones e inicio de misiones; cada viaje "
                                + "avanza según la velocidad del grupo.",
                        "Inteligencia: cada bando calcula el objetivo y la velocidad de su inteligencia sobre cada "
                                + "grupo enemigo (sensores, naves, bulto y enmascaramiento de la zona, misiones) y se acerca a él.",
                        "Fijación: cada computadora de tiro elige blancos para sus canales y sube sus barras.",
                        "Disparo: disparan los grupos que pueden combatir (también de viaje; no los que tienen las armas "
                                + "bloqueadas: reconocimiento, misión cancelada y retirada; el reconocimiento en misión "
                                + "responde si le disparan ese tick). Primero los misiles (intercepción y defensa propia), luego "
                                + "las armas de más daño esperado; cada montura de cada nave tira su dado.",
                        "Daño: fuego focalizado y disperso sobre naves virtuales; escudo, penetración y blindaje. "
                                + "Quien dispara y quien recibe quedan en combate activo.",
                        "Delación: cada disparo acerca la inteligencia del enemigo sobre quien dispara a su tope.",
                        "Después del combate: regeneración de escudos, servicio de las bahías (reparar o reabastecer "
                                + "a los grupos sin combate activo) y recargas.",
                        "Fin: aniquilación o límite de rondas. El tick se suma al informe de su ronda."));
    }
}
