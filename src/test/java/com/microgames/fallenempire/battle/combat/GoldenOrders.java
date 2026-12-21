package com.microgames.fallenempire.battle.combat;

import java.util.List;

import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.MovementMode;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderCategory;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.mechanics.service.Resupply;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import com.microgames.fallenempire.battle.rules.BattleRules;

/** El catálogo de órdenes de las huellas que pasan por servicios (vista y turno). */
public final class GoldenOrders {

    private GoldenOrders() {
    }

    /** Las órdenes del menú, como en el catálogo (SeederBattleCatalog), con las constantes de cada misión. */
    public static List<OrderType> catalog() {
        return List.of(
                order(1L, "HOLD", "Mantener posición", OrderCategory.MOVEMENT, 1, OrderBehavior.HOLD,
                        MovementMode.TRANSIT, 1, 0, 0, 0, true, true, 0),
                order(2L, "ADVANCE", "Avanzar", OrderCategory.MOVEMENT, 2, OrderBehavior.STANDARD,
                        MovementMode.ADVANCE, 0, 0, 1, BattleRules.LAST_ZONE, false, false, 0),
                order(3L, "FALL_BACK", "Repliegue", OrderCategory.MOVEMENT, 3, OrderBehavior.FALL_BACK,
                        MovementMode.TRANSIT, 1, 0, -1, 0, false, false, 0),
                order(4L, "WITHDRAW", "Retirada", OrderCategory.MOVEMENT, 4, OrderBehavior.WITHDRAW,
                        MovementMode.TRANSIT, 0, 0, 0, 0, false, false, 0),
                order(5L, "PATROL", "Patrulla", OrderCategory.MISSION, 1, OrderBehavior.STANDARD,
                        MovementMode.ADVANCE, 12, 0, 0, 0, false, false, 0),
                order(6L, Resupply.RESUPPLY_ORDER_CODE, "Reabastecimiento", OrderCategory.MISSION, 2,
                        OrderBehavior.STANDARD, MovementMode.ADVANCE, 12, 0, 0, 0, false, false, 0),
                order(7L, Reconnaissance.ORDER_CODE, "Reconocimiento", OrderCategory.MISSION, 3,
                        OrderBehavior.RECONNAISSANCE, MovementMode.TRANSIT, Reconnaissance.STATION_TICKS,
                        Reconnaissance.COOLDOWN_TICKS, 0, BattleRules.LAST_ZONE, true, false,
                        Reconnaissance.MISSION_THROTTLE),
                order(8L, Bombing.ORDER_CODE, "Bombardeo", OrderCategory.MISSION, 4, OrderBehavior.BOMBING,
                        MovementMode.TRANSIT, Bombing.STRIKE_TICKS, Bombing.COOLDOWN_TICKS, 0, 0, true, false,
                        Bombing.MISSION_THROTTLE),
                order(9L, "REINFORCE", "Reforzar", OrderCategory.GROUPS, 1, OrderBehavior.REINFORCE,
                        MovementMode.TRANSIT, 1, 0, 0, 0, false, false, 0));
    }

    private static OrderType order(long id, String code, String name, OrderCategory category, int menuOrder,
                                   OrderBehavior behavior, MovementMode mode, int duration, int cooldown,
                                   int zoneOffset, int maxZoneOffset, boolean autoReturn, boolean randomPool,
                                   int throttle) {
        OrderType o = new OrderType();
        ReflectionTestUtils.setField(o, "id", id);
        o.setCode(code);
        o.setName(name);
        o.setCategory(category);
        o.setMenuOrder(menuOrder);
        o.setBehavior(behavior);
        o.setMovementMode(mode);
        o.setDurationTurns(duration);
        o.setCooldownTurns(cooldown);
        o.setZoneOffset(zoneOffset);
        o.setMaxZoneOffset(maxZoneOffset);
        o.setAutoReturn(autoReturn);
        o.setInRandomPool(randomPool);
        o.setPlayerSelectable(true);
        o.setThrottle(throttle);
        o.setSpeedChoice(mode == MovementMode.ADVANCE && maxZoneOffset > 0);
        return o;
    }

}
