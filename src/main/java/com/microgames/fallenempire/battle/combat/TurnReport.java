package com.microgames.fallenempire.battle.combat;

import java.util.List;

import com.microgames.fallenempire.battle.entities.BattleEndReason;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.objective.ObjectiveReport;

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
        List<Long> failedMissionStackIds,   // reconocimientos atacados: se repliegan tras el combate
        List<RepairReport> repairs,         // reparaciones de las bahías de servicio, tras el combate
        List<SideStatus> sides,
        BattleEndReason endReason,
        SideRole winner,
        List<AmmoWarning> outOfAmmo,        // armas sin munición (ni cargador ni reserva), para avisar al jugador
        List<Long> afterburnerReturnStackIds, // reconocimientos detectados en la vuelta: encienden los postquemadores
        ObjectiveReport objective,          // control de Tierra de nadie y moral tras el tick (null en informes de prueba)
        List<Long> cancelledMissionStackIds, // misiones canceladas al detectarlas (reconocimiento): vuelven al origen
        List<Long> detectedMissionStackIds,  // bombardeos detectados en la ida: marcha 100 y combaten (salvo el torpedo)
        List<Long> struckMissionStackIds) {  // bombardeos que han lanzado el torpedo a su objetivo: misión cumplida

    public TurnReport(int turn, List<VolleyReport> volleys, List<StackLoss> losses, List<Long> destroyedStackIds,
                      List<Long> failedMissionStackIds, List<RepairReport> repairs, List<SideStatus> sides,
                      BattleEndReason endReason, SideRole winner, List<AmmoWarning> outOfAmmo,
                      List<Long> afterburnerReturnStackIds, ObjectiveReport objective,
                      List<Long> cancelledMissionStackIds) {
        this(turn, volleys, losses, destroyedStackIds, failedMissionStackIds, repairs, sides, endReason, winner,
                outOfAmmo, afterburnerReturnStackIds, objective, cancelledMissionStackIds, List.of(), List.of());
    }

    public TurnReport(int turn, List<VolleyReport> volleys, List<StackLoss> losses, List<Long> destroyedStackIds,
                      List<Long> failedMissionStackIds, List<RepairReport> repairs, List<SideStatus> sides,
                      BattleEndReason endReason, SideRole winner, List<AmmoWarning> outOfAmmo,
                      List<Long> afterburnerReturnStackIds, ObjectiveReport objective) {
        this(turn, volleys, losses, destroyedStackIds, failedMissionStackIds, repairs, sides, endReason, winner,
                outOfAmmo, afterburnerReturnStackIds, objective, List.of());
    }

    public TurnReport(int turn, List<VolleyReport> volleys, List<StackLoss> losses, List<Long> destroyedStackIds,
                      List<Long> failedMissionStackIds, List<RepairReport> repairs, List<SideStatus> sides,
                      BattleEndReason endReason, SideRole winner, List<AmmoWarning> outOfAmmo,
                      List<Long> afterburnerReturnStackIds) {
        this(turn, volleys, losses, destroyedStackIds, failedMissionStackIds, repairs, sides, endReason, winner,
                outOfAmmo, afterburnerReturnStackIds, null);
    }

    public TurnReport {
        afterburnerReturnStackIds = afterburnerReturnStackIds == null ? List.of() : afterburnerReturnStackIds;
        cancelledMissionStackIds = cancelledMissionStackIds == null ? List.of() : cancelledMissionStackIds;
        detectedMissionStackIds = detectedMissionStackIds == null ? List.of() : detectedMissionStackIds;
        struckMissionStackIds = struckMissionStackIds == null ? List.of() : struckMissionStackIds;
        repairs = repairs == null ? List.of() : repairs;   // informes guardados antes de existir las reparaciones
        outOfAmmo = outOfAmmo == null ? List.of() : outOfAmmo;
    }

    public TurnReport(int turn, List<VolleyReport> volleys, List<StackLoss> losses, List<Long> destroyedStackIds,
                      List<Long> failedMissionStackIds, List<RepairReport> repairs, List<SideStatus> sides,
                      BattleEndReason endReason, SideRole winner, List<AmmoWarning> outOfAmmo) {
        this(turn, volleys, losses, destroyedStackIds, failedMissionStackIds, repairs, sides, endReason, winner,
                outOfAmmo, List.of());
    }

    public TurnReport(int turn, List<VolleyReport> volleys, List<StackLoss> losses, List<Long> destroyedStackIds,
                      List<Long> failedMissionStackIds, List<RepairReport> repairs, List<SideStatus> sides,
                      BattleEndReason endReason, SideRole winner) {
        this(turn, volleys, losses, destroyedStackIds, failedMissionStackIds, repairs, sides, endReason, winner,
                List.of());
    }

    /** Un arma de un grupo se ha quedado sin munición. */
    public record AmmoWarning(Long stackId, String weaponCode) {
    }

    /**
     * Andanada de un arma: damage = daño bruto de los impactos; shieldDamage y hullDamage = lo que quitó de verdad al
     * escudo y al casco (tras penetración y blindaje, sin el sobrante); penetrated = la parte del casco que pasó a
     * través del escudo con la nave aún con escudo; armorStopped = lo que paró el blindaje del blanco. De los misiles,
     * intercepted = los que cayeron ante cualquier defensa y flared = la parte de ellos que desviaron las bengalas del
     * blanco (el resto los derribaron los antiaéreos: shotDown).
     */
    public record VolleyReport(Long shooterStackId, Long targetStackId, String weaponCode,
                               long shots, long intercepted, double hits, double damage,
                               double shieldDamage, double hullDamage, double penetrated,
                               double armorStopped, long flared) {
        public VolleyReport(Long shooterStackId, Long targetStackId, String weaponCode, long shots, long intercepted,
                            double hits, double damage, double shieldDamage, double hullDamage, double penetrated) {
            this(shooterStackId, targetStackId, weaponCode, shots, intercepted, hits, damage, shieldDamage, hullDamage,
                    penetrated, 0, 0);
        }

        /** Misiles que derribaron los antiaéreos que cubrían al blanco. */
        public long shotDown() {
            return Math.max(0, intercepted - flared);
        }
    }

    /**
     * Servicio de las bahías: casco y escudo reparados, suministros gastados en munición, y combustible recargado (% por
     * nave) con los suministros que costó.
     */
    public record RepairReport(Long supportStackId, Long targetStackId, double hull, double shield, double supplies,
                               double fuel, double fuelSupplies) {
        public RepairReport(Long supportStackId, Long targetStackId, double hull, double shield, double supplies) {
            this(supportStackId, targetStackId, hull, shield, supplies, 0, 0);
        }
    }

    public record StackLoss(Long stackId, int shipsLost, double hullLost, double shieldLost) {
    }

    public record SideStatus(SideRole role, double supplies, int commandPoints, int ships) {
    }

    public boolean finished() {
        return endReason != null;
    }
}
