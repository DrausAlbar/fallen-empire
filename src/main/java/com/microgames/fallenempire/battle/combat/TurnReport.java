package com.microgames.fallenempire.battle.combat;

import java.util.List;

import com.microgames.fallenempire.battle.entities.BattleEndReason;
import com.microgames.fallenempire.battle.entities.SideRole;

/**
 * Resultado de resolver el combate de un turno. El servicio lo convertirá en el JSON de BattleTurnLog.
 *
 * @param endReason null si la batalla continúa
 * @param winner    null si continúa o si terminó en empate
 */
public record TurnReport(
        int turn,
        List<VolleyReport> volleys,
        List<StackLoss> losses,
        List<Long> destroyedStackIds,
        List<Long> failedMissionStackIds,   // misiones encubiertas detectadas: se repliegan tras el combate
        List<SideStatus> sides,
        BattleEndReason endReason,
        SideRole winner) {

    /**
     * Andanada de un arma: damage = daño bruto de los impactos; shieldDamage y hullDamage = lo que quitó de verdad al
     * escudo y al casco (tras penetración y blindaje, sin el sobrante); penetrated = la parte del casco que pasó a
     * través del escudo con la nave aún con escudo.
     */
    public record VolleyReport(Long shooterStackId, Long targetStackId, String weaponCode,
                               long shots, long intercepted, double hits, double damage,
                               double shieldDamage, double hullDamage, double penetrated) {
    }

    public record StackLoss(Long stackId, int shipsLost, double hullLost, double shieldLost) {
    }

    public record SideStatus(SideRole role, double morale, double supplies, int commandPoints, int ships) {
    }

    public boolean finished() {
        return endReason != null;
    }
}
