package com.microgames.fallenempire.battle.view;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;

/** Agrupa y ordena las tarjetas de una zona del mapa: por tamaño y firma de la clase, y por nombre dentro de cada grupo. */
public final class CardGroups {

    private CardGroups() {
    }

    /** Tipo de tarjetas en una zona del mapa: rank da el orden (por tamaño y, dentro de él, por firma). */
    public record GroupKey(long rank, String label) {
    }

    public static final GroupKey GHOST_KEY = new GroupKey(Long.MAX_VALUE, "Últimos contactos");
    /** Contactos de los que aún no se sabe el tamaño: después de los grupos conocidos. */
    public static final GroupKey CONTACT_KEY = new GroupKey(Long.MAX_VALUE - 1, "Contactos");

    private static long sizeRank(ShipSize size) {
        return (size == null ? ShipSize.MEDIUM.ordinal() : size.ordinal()) * 1_000_000L;
    }

    public static GroupKey classKey(ShipClass c) {
        return new GroupKey(sizeRank(c.getSize()) + c.getSignature() * 100L + c.getId() % 100, c.getName());
    }

    /** Grupos enemigos de clase desconocida: después de las clases sabidas de su tamaño. */
    public static GroupKey sizeKey(ShipSize size) {
        return new GroupKey(sizeRank(size) + 999_999L, "Grupo " + (size == null ? "?" : size.getLabel()));
    }

    /** Agrupa y ordena las tarjetas de una zona; own: los propios suman sus naves. */
    public static List<BattleView.CardGroup> cardGroups(Map<GroupKey, List<BattleView.UnitCard>> groups, boolean own) {
        return groups.entrySet().stream()
                .sorted(Comparator.comparingLong((Map.Entry<GroupKey, List<BattleView.UnitCard>> en) -> en.getKey().rank())
                        .thenComparing(en -> en.getKey().label()))
                .map(en -> {
                    List<BattleView.UnitCard> cards = en.getValue().stream()
                            .sorted(Comparator.comparing(BattleView.UnitCard::name, GROUP_NAME_ORDER)).toList();
                    int ships = own ? cards.stream().mapToInt(BattleView.UnitCard::ships).sum() : 0;
                    return new BattleView.CardGroup(en.getKey().label(), ships, cards);
                })
                .toList();
    }

    /** Orden natural de los nombres de grupo: "CR-2" antes que "CR-10". */
    private static final Comparator<String> GROUP_NAME_ORDER = (a, b) -> {
        String pa = a.replaceAll("\\d+$", ""), pb = b.replaceAll("\\d+$", "");
        int c = pa.compareTo(pb);
        if (c != 0) {
            return c;
        }
        String na = a.substring(pa.length()), nb = b.substring(pb.length());
        if (na.isEmpty() || nb.isEmpty()) {
            return a.compareTo(b);
        }
        return Long.compare(Long.parseLong(na), Long.parseLong(nb));
    };
}
