package com.microgames.fallenempire.admin;

import java.util.List;

/** Datos de las fichas de la herramienta de administración (solo lectura). */
public final class AdminView {

    private AdminView() {
    }

    /** Arma con todos sus valores guardados, los derivados (distancia ideal) y quién la usa. */
    public record WeaponRow(String code, String name, String value, String damage, String penetration,
                            String resolution, String projectileSpeed, String tracking, String minSignature,
                            String idealDistance, int rangeUnits, String missileSpeed, String resupplyBudget, String lockThreshold, int cooldownTurns,
                            boolean interceptable, int interceptCapacity, String minIntel, String preferredSize,
                            String emission, String emissionType, String repairHull, String repairShield,
                            int ammoCapacity, int magazineSize, String cadence, String ammoCost, boolean service,
                            List<String> usedBy) {
    }

    /** Pieza de equipamiento, con su tabla de tope de información si es un sensor. */
    public record EquipmentRow(String code, String name, String typeCode, String type, String description,
                               List<Stat> stats,               // sus valores según el tipo (potencia, empuje, canales...)
                               List<String> mountedOn, List<SensorCapRow> sensorCaps) {
    }

    /** Un valor de una pieza con su nombre: "Potencia", "85". */
    public record Stat(String label, String value) {
    }

    /** Pestaña de un tipo de equipamiento: código del tipo, nombre y número de piezas. */
    public record TypeTab(String code, String label, int count, boolean selected) {
    }

    /** Tope de información de un sensor contra una firma, de 0 a 4 zonas. */
    /**
     * Fila de las tablas de un sensor: un grupo de la clase (ships naves, las de referencia de su tamaño) y el objetivo
     * de inteligencia a cada distancia por el radar (Amplio), por el pasivo térmico (a crucero) y por el pasivo
     * electrónico (con su radar en Activo, Media).
     */
    public record SensorCapRow(String target, int ships, int signature, List<Integer> radar, List<Integer> thermal,
                               List<Integer> electronic) {
    }

    /** Constante o regla de una mecánica: nombre, valor y explicación. */
    public record Rule(String name, String value, String note) {
    }

    /** Sección de la ficha de mecánicas: id para el índice, icono, título, texto, reglas y pasos (opcionales). */
    public record Section(String id, String icon, String title, String text, List<Rule> rules, List<String> steps) {
    }

    /** Probabilidad de impacto de un arma contra una clase, por distancia (-1 fuera de alcance). */
    public record HitRow(String target, int signature, String agility, String signatureFactor, List<Integer> byDistance) {
    }

    /** Daño de un impacto del arma contra una nave de la clase con el escudo lleno, e impactos para destruirla. */
    public record DamageRow(String target, int shield, int hull, int hardness, int armor, String bleed,
                            String toShield, String toHull, int hitsToKill) {
    }

    /**
     * Valor de una clase (proporcional a su firma) repartido según su rol en ataque, resistencia y utilidad, y lo que
     * tiene frente a lo que le correspondería. Los porcentajes son actual / objetivo. signatureAxis es la posición de
     * su firma (0-100 %) en el eje logarítmico de la escala de firmas.
     */
    public record ValueRow(String code, String name, String role, String size, int signature, int signatureAxis,
                           int speed, String agility, String value, String valuePerSignature, int offenseShare,
                           int defenseShare, int utilityShare, String avgHit, String groupShips, String hullPerSignature,
                           String killTicks, String killTarget, int killPercent,
                           String surviveTicks, String surviveTarget, int survivePercent, boolean reference) {
    }

    /** Fila de una matriz (arma o clase contra cada clase): nombre, detalle y una celda por clase. */
    public record MatrixRow(String name, String detail, List<MatrixCell> cells) {
    }

    /**
     * Celda de una matriz: valor (-1 = nada), su explicación, si es la pareja natural (tamaño preferido o la misma
     * clase) e intensidad del mapa de calor (0-100).
     */
    public record MatrixCell(int value, String note, boolean highlight, int heat) {
    }

    /** Opción de un selector. */
    public record Option(String value, String label, boolean selected) {
    }

    /** Campo editable de un formulario: kind es int, decimal, text, bool o choice. */
    public record EditField(String key, String label, String hint, String kind, String value, String min, String max,
                            String step, List<Option> choices) {
    }

    public record EditGroup(String name, List<EditField> fields) {
    }

    /** Ranura de armas de una clase en el formulario. */
    public record SlotEdit(int slot, String role, int mounts, List<Option> weapons) {
    }

    /** Formulario de una clase de nave: sus campos por grupo, sus armas, su equipamiento y datos derivados. */
    /** Equipamiento elegible en la ficha de la nave: la pieza y, en la propulsión, cuántas lleva. */
    public record ComponentEdit(String type, String label, String mountLabel, boolean hasQuantity, int quantity,
                                List<Option> options) {
    }

    public record ShipEdit(String code, String name, List<EditGroup> groups, List<SlotEdit> slots,
                           List<ComponentEdit> components, List<String> otherEquipment, List<String> derived) {
    }

    public record WeaponEdit(String code, String name, List<EditGroup> groups) {
    }

    /** Blanco del simulador de un arma: la clase, su firma y las naves de referencia de su tamaño. */
    public record SimTarget(String code, String name, int signature, int referenceShips) {
    }

    /** Formulario de una pieza de equipamiento y las clases que la llevan. */
    public record EquipmentEdit(String code, String name, String type, List<EditGroup> groups, List<String> mountedOn) {
    }
}
