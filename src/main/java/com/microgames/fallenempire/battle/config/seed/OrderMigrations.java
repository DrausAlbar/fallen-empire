package com.microgames.fallenempire.battle.config.seed;

import java.util.List;

import com.microgames.fallenempire.battle.entities.MovementMode;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderCategory;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.mechanics.service.Resupply;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import com.microgames.fallenempire.battle.repository.OrderTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.rules.BattleRules;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Pasos ensure* de las órdenes: estructurales, movimientos, misiones, categorías y órdenes retiradas.
 */
final class OrderMigrations {

    private OrderMigrations() {
    }

    /** Órdenes que aparecen en el menú del jugador (el resto, sin terminar, quedan ocultas). */
    static final List<String> PLAYER_ORDER_CODES = List.of("HOLD", "ADVANCE", "FALL_BACK", "REINFORCE");

    /** Misión "Reabastecimiento": el grupo se queda donde está 12 ticks y las bahías le dan munición primero. */
    static void ensureResupplyMission(OrderTypeRepository repo) {
        if (repo.existsByCode(Resupply.RESUPPLY_ORDER_CODE)) {
            return;
        }
        OrderType o = new OrderType();
        o.setCode(Resupply.RESUPPLY_ORDER_CODE);
        o.setName("Reabastecimiento");
        o.setCategory(OrderCategory.MISSION);
        o.setMenuOrder(2);
        o.setBehavior(OrderBehavior.STANDARD);
        o.setMovementMode(MovementMode.ADVANCE);   // se queda en su sitio y combate con normalidad
        o.setCommitmentPercent(100);
        o.setDurationTurns(PATROL_TICKS);
        o.setCooldownTurns(0);
        o.setZoneOffset(0);
        o.setMaxZoneOffset(0);
        o.setAutoReturn(false);
        o.setInRandomPool(false);
        o.setPlayerSelectable(true);
        repo.save(o);   // sin clases permitidas = todas
    }

    /**
     * Misión "Reconocimiento" del caza ligero (Reconnaissance): va a la zona objetivo a marcha 50, sin dejarse ver,
     * pasa allí Reconnaissance.STATION_TICKS y vuelve. Enfriamiento Reconnaissance.COOLDOWN_TICKS desde que termina.
     * La zona objetivo va de la suya (0) a la última (el alcance real lo limita el primer contacto enemigo). Solo la crea.
     */
    static void ensureReconnaissanceMission(OrderTypeRepository repo, ShipClassRepository classes) {
        if (repo.existsByCode(Reconnaissance.ORDER_CODE)) {
            return;
        }
        OrderType o = new OrderType();
        o.setCode(Reconnaissance.ORDER_CODE);
        o.setName("Reconocimiento");
        o.setCategory(OrderCategory.MISSION);
        o.setMenuOrder(3);
        o.setBehavior(OrderBehavior.RECONNAISSANCE);
        o.setMovementMode(MovementMode.TRANSIT);   // viaja sin combatir
        o.setCommitmentPercent(100);
        o.setDurationTurns(Reconnaissance.STATION_TICKS);
        o.setCooldownTurns(Reconnaissance.COOLDOWN_TICKS);
        o.setZoneOffset(0);
        o.setMaxZoneOffset(BattleRules.LAST_ZONE);
        o.setAutoReturn(true);
        o.setThrottle(Reconnaissance.MISSION_THROTTLE);
        o.setInRandomPool(false);
        o.setPlayerSelectable(true);
        classes.findByCode("LIGHT_FIGHTER").ifPresent(c -> o.getAllowedClasses().add(c));
        repo.save(o);
    }

    /**
     * Misión "Bombardeo" del caza pesado (Bombing): espera al torpedo, va a la zona anterior a la del objetivo a marcha
     * Bombing.MISSION_THROTTLE, ataca Bombing.STRIKE_TICKS y vuelve. Enfriamiento Bombing.COOLDOWN_TICKS desde que
     * termina. Al crearla y, si sigue como el sitio provisional de 0.0.3g (sin duración ni enfriamiento), le pone sus
     * reglas.
     */
    static void ensureBombingMission(OrderTypeRepository repo, ShipClassRepository classes) {
        OrderType existing = repo.findWithClassesByCode(Bombing.ORDER_CODE).orElse(null);
        if (existing != null && (existing.getDurationTurns() != 0 || existing.getCooldownTurns() != 0)) {
            return;   // ya tiene sus reglas (aquí o en la herramienta)
        }
        OrderType o = existing != null ? existing : new OrderType();
        if (existing == null) {
            o.setCode(Bombing.ORDER_CODE);
            o.setName("Bombardeo");
            o.setCategory(OrderCategory.MISSION);
            o.setMenuOrder(4);
            o.setBehavior(com.microgames.fallenempire.battle.entities.OrderBehavior.BOMBING);
            o.setInRandomPool(false);
            o.setPlayerSelectable(true);
            classes.findByCode("HEAVY_FIGHTER").ifPresent(c -> o.getAllowedClasses().add(c));
        }
        o.setMovementMode(MovementMode.TRANSIT);   // la ida sin combatir (hasta que la detectan)
        o.setCommitmentPercent(100);
        o.setDurationTurns(Bombing.STRIKE_TICKS);
        o.setCooldownTurns(Bombing.COOLDOWN_TICKS);
        o.setZoneOffset(0);
        o.setMaxZoneOffset(0);   // el destino lo da el objetivo (Bombing.destination)
        o.setAutoReturn(true);
        o.setThrottle(Bombing.MISSION_THROTTLE);
        repo.save(o);
    }

    /**
     * Órdenes que ya no se usan: las tres de las primeras pruebas, la Incursión, que nunca llegó al menú, el
     * reconocimiento antiguo (RECON), sustituido por la misión nueva (Reconnaissance.ORDER_CODE), y (0.0.3f) las
     * antiguas sin categoría que nunca se ofrecían: Bombardeo, Artillería móvil, Atraer el fuego, Tácticas de ataque y
     * defensivas, Transferir energía, Superioridad aérea, Fuego de apoyo, Defensa rápida y Escaneo de alta potencia.
     */
    static final List<String> OBSOLETE_ORDERS = List.of("STRIKE", "ARTILLERY_MISSION", "ASSAULT", "COVER",
            "RECON", "BOMBARD", "BARRAGE", "DRAW_FIRE", "ATTACK_ORDER", "EVASION_ORDER", "ENERGY_TRANSFER",
            "AIR_SUPERIORITY", "SUPPORT_FIRE", "QUICK_DEFENSE", "HIGH_POWER_SCAN");

    /**
     * Borra las órdenes obsoletas con sus modificadores y sus clases permitidas. Si alguna batalla aún la usa (una
     * orden, un enfriamiento o una misión), la deja: no se pierden datos de partidas en curso.
     */
    static void removeObsoleteOrders(OrderTypeRepository orders, OrderTypeModifierRepository modifiers) {
        for (String code : OBSOLETE_ORDERS) {
            orders.findWithClassesByCode(code).ifPresent(o -> {
                try {
                    modifiers.deleteAll(modifiers.findByOrderTypeId(o.getId()));
                    o.getAllowedClasses().clear();
                    orders.delete(orders.save(o));
                } catch (DataIntegrityViolationException e) {
                    // aún la usa alguna batalla: se intentará en el próximo arranque
                }
            });
        }
    }

    /**
     * Defensa propia contra misiles (probabilidad máxima, con el misil lanzado desde lejos): los cazas esquivan, los
     * cruceros, acorazados y la capital los derriban. El destructor protege la zona con su antiaéreo. Solo se aplica
     * mientras ninguna clase tenga valor, así no pisa ajustes hechos en la BD.
     */
    /**
     * Órdenes del menú del jugador: por ahora solo las terminadas (Avance, Reconocimiento y Repliegue). Solo se
     * aplica mientras ninguna esté marcada, así se pueden activar otras desde la BD.
     */
    static void ensurePlayerOrders(OrderTypeRepository repo) {
        if (repo.findAll().stream().anyMatch(OrderType::isPlayerSelectable)) {
            return;
        }
        for (String code : PLAYER_ORDER_CODES) {
            repo.findByCode(code).ifPresent(o -> {
                o.setPlayerSelectable(true);
                repo.save(o);
            });
        }
    }

    /**
     * Movimientos (Mantener posición, Avanzar, Repliegue y Retirada): los tienen todas las naves y, por ahora, sin
     * bonificaciones. El Avance pasa a llamarse Avanzar.
     */
    static void ensureMovementOrders(OrderTypeRepository repo, OrderTypeModifierRepository modRepo) {
        for (String code : List.of("HOLD", "ADVANCE", "FALL_BACK", "WITHDRAW")) {
            repo.findByCode(code).ifPresent(o -> {
                modRepo.deleteAll(modRepo.findByOrderTypeId(o.getId()));
                if ("ADVANCE".equals(code) && "Avance".equals(o.getName())) {
                    o.setName("Avanzar");
                    repo.save(o);
                }
            });
        }
    }

    /**
     * Misión de relleno: Patrullar, para todas las naves y sin modificaciones. El grupo se queda donde está, en misión
     * y combatiendo con normalidad, durante PATROL_TICKS; se cancela con la Retirada. Sin enfriamiento.
     */
    static void ensurePatrolMission(OrderTypeRepository repo) {
        if (repo.existsByCode("PATROL")) {
            return;
        }
        OrderType o = new OrderType();
        o.setCode("PATROL");
        o.setName("Patrullar");
        o.setBehavior(OrderBehavior.STANDARD);
        o.setMovementMode(MovementMode.ADVANCE);   // combate con normalidad
        o.setCommitmentPercent(100);
        o.setDurationTurns(PATROL_TICKS);
        o.setCooldownTurns(0);
        o.setZoneOffset(0);
        o.setMaxZoneOffset(0);
        o.setAutoReturn(false);
        o.setInRandomPool(false);
        o.setPlayerSelectable(true);
        repo.save(o);   // sin clases permitidas = todas
    }

    static final int PATROL_TICKS = 12;

    /** Categoría de una orden y su posición en el menú. */
    record OrderPlacement(String code, OrderCategory category, int menuOrder) {
    }

    /**
     * Categoría y posición en el menú de las órdenes que se ofrecen. Las que no salen aquí se quedan sin categoría:
     * son las antiguas, en rediseño, y no se ofrecen ni se admiten (BattleRules.orderEnabled).
     */
    static final List<OrderPlacement> ORDER_CATEGORIES = List.of(
            new OrderPlacement("HOLD", OrderCategory.MOVEMENT, 1),
            new OrderPlacement("ADVANCE", OrderCategory.MOVEMENT, 2),
            new OrderPlacement("FALL_BACK", OrderCategory.MOVEMENT, 3),
            new OrderPlacement("WITHDRAW", OrderCategory.MOVEMENT, 4),
            new OrderPlacement("PATROL", OrderCategory.MISSION, 1),
            new OrderPlacement(Resupply.RESUPPLY_ORDER_CODE, OrderCategory.MISSION, 2),
            new OrderPlacement("REINFORCE", OrderCategory.GROUPS, 1));

    static void ensureOrderCategories(OrderTypeRepository repo) {
        for (OrderPlacement row : ORDER_CATEGORIES) {
            OrderCategory category = row.category();
            int menuOrder = row.menuOrder();
            repo.findByCode(row.code())
                    .filter(o -> o.getCategory() != category || o.getMenuOrder() != menuOrder)
                    .ifPresent(o -> {
                        o.setCategory(category);
                        o.setMenuOrder(menuOrder);
                        repo.save(o);
                    });
        }
    }

    static void ensureStructuralOrders(OrderTypeRepository repo) {
        repo.findByCode("HOLD").ifPresent(o -> { o.setBehavior(OrderBehavior.HOLD); o.setPlayerSelectable(true); repo.save(o); });
        repo.findByCode("FALL_BACK").ifPresent(o -> { o.setBehavior(OrderBehavior.FALL_BACK); repo.save(o); });

        if (!repo.existsByCode("REINFORCE")) {
            OrderType r = new OrderType();
            r.setCode("REINFORCE");
            r.setName("Reforzar");
            r.setBehavior(OrderBehavior.REINFORCE);
            r.setCommitmentPercent(100);
            r.setDurationTurns(1);
            r.setCooldownTurns(0);
            r.setAutoReturn(false);
            r.setInRandomPool(false);   // necesita un grupo destino, nunca sale al azar
            repo.save(r);
        }
        // Retirada: cancela una misión en curso y vuelve, sin disparar, a la zona anterior a su origen. Es la única
        // orden que admite un grupo en misión; sin enfriamiento.
        if (!repo.existsByCode("WITHDRAW")) {
            OrderType w = new OrderType();
            w.setCode("WITHDRAW");
            w.setName("Retirada");
            w.setBehavior(OrderBehavior.WITHDRAW);
            w.setCommitmentPercent(100);
            w.setDurationTurns(0);
            w.setCooldownTurns(0);
            w.setZoneOffset(-1);
            w.setAutoReturn(false);
            w.setInRandomPool(false);
            w.setPlayerSelectable(true);
            repo.save(w);
        }
        // Mantener posición y Reforzar están siempre en el menú del jugador.
        repo.findByCode("REINFORCE").filter(o -> !o.isPlayerSelectable()).ifPresent(o -> {
            o.setPlayerSelectable(true);
            repo.save(o);
        });
    }

    /**
     * Avance: cambia la posición del grupo una zona hacia el enemigo (hasta la reserva enemiga). Cualquier clase,
     * sin cooldown, sin estancia (queda libre al llegar). Viaja con la marcha que elige el jugador al dar la orden (60,
     * 80 o 100 % o los postquemadores: speedChoice) y combate con normalidad (antes, precisión ×0,9 y EXPOSURE ×1,15).
     */
    static void ensureAdvanceOrder(OrderTypeRepository repo, OrderTypeModifierRepository modRepo) {
        if (repo.existsByCode("ADVANCE")) {
            repo.findByCode("ADVANCE").filter(a -> !a.isSpeedChoice()).ifPresent(a -> {
                a.setSpeedChoice(true);
                repo.save(a);
                modRepo.deleteAll(modRepo.findByOrderTypeId(a.getId()));
            });
            return;
        }
        OrderType o = new OrderType();
        o.setCode("ADVANCE");
        o.setName("Avance");
        o.setBehavior(OrderBehavior.STANDARD);
        o.setMovementMode(MovementMode.ADVANCE);
        o.setCommitmentPercent(100);
        o.setDurationTurns(0);
        o.setCooldownTurns(0);
        o.setZoneOffset(1);
        o.setAutoReturn(false);
        o.setInRandomPool(false);   // el bot no lo usa hasta que se diseñe su IA
        o.setSpeedChoice(true);
        repo.save(o);
    }
}
