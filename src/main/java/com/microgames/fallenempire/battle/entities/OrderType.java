package com.microgames.fallenempire.battle.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;

/**
 * Catálogo de órdenes de nivel 3 (turnos de 15 min). Se dan por grupo.
 */
@Entity
@Table(name = "fe_order_type")
public class OrderType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 80)
    private String name;

    /** Solo las órdenes con lógica propia (HOLD, FALL_BACK, REINFORCE) son distintas de STANDARD. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "VARCHAR(20) NOT NULL DEFAULT 'STANDARD'")
    private OrderBehavior behavior = OrderBehavior.STANDARD;

    /**
     * Cómo se mueve el grupo en la ida (solo importa si la orden mueve al grupo).
     * TRANSIT = lo de siempre (no dispara); ADVANCE = sigue combatiendo mientras avanza.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "VARCHAR(20) NOT NULL DEFAULT 'TRANSIT'")
    private MovementMode movementMode = MovementMode.TRANSIT;

    /**
     * Porcentaje MÁXIMO del grupo que puede ejecutar la orden (el resto se queda en HOLD).
     * El jugador elige 25, 50, 75 o 100, siempre que no supere este máximo.
     */
    @Column(nullable = false)
    private int commitmentPercent = 100;

    /**
     * Turnos que dura la estancia en destino (sin contar ida ni vuelta).
     * 0 (sin regreso automático) = el grupo queda libre en cuanto llega.
     */
    @Column(nullable = false)
    private int durationTurns = 1;

    /** Turnos de espera, para ese grupo, tras terminar la misión antes de poder repetirla. */
    @Column(nullable = false)
    private int cooldownTurns = 0;

    /** Zonas que se desplaza la fracción enviada (positivo = hacia el enemigo). */
    @Column(nullable = false)
    private int zoneOffset = 0;

    /**
     * Si es mayor que zoneOffset, el jugador elige el destino entre zoneOffset y este valor (BattleOrder.targetZone).
     * Reconocimiento: 1 o 2 zonas adelante. 0 = destino fijo.
     */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int maxZoneOffset = 0;

    /**
     * Misión encubierta (reconocimiento, bombardeo): en la ida, en destino (salvo covertStrike) y en la vuelta el grupo
     * no inicia ataques. Si el enemigo lo detecta (le fija la posición), devuelve el fuego ese turno, aunque vaya de
     * viaje, y tras el combate se retira (como con la orden Retirada) a la zona anterior a su origen.
     */
    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean covert = false;

    /**
     * Encubierta solo en el viaje (bombardeo): en destino ataca con normalidad y no fracasa por ser detectada; la ida
     * y la vuelta siguen siendo encubiertas.
     */
    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean covertStrike = false;

    /**
     * Sus modificadores solo valen en destino (fuego de apoyo): durante el viaje el grupo combate sin ellos.
     */
    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean modifiersOnStation = false;


    public boolean isModifiersOnStation() { return modifiersOnStation; }
    public void setModifiersOnStation(boolean modifiersOnStation) { this.modifiersOnStation = modifiersOnStation; }
    public boolean isCovertStrike() { return covertStrike; }
    public void setCovertStrike(boolean covertStrike) { this.covertStrike = covertStrike; }

    /** Multiplica la información que gana el enemigo sobre el grupo mientras dura la misión (menor = más sigiloso). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 1")
    private double detectionFactor = 1.0;

    /** Vuelve sola a la zona de origen al terminar. */
    @Column(nullable = false)
    private boolean autoReturn = true;

    /** Puede elegirse al azar si el jugador no da orden. */
    @Column(nullable = false)
    private boolean inRandomPool = false;

    /** Aparece en el menú de órdenes del jugador. Las órdenes aún sin terminar quedan ocultas. */
    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean playerSelectable = false;

    /**
     * Profundidad mínima de la zona de origen, relativa al propio bando:
     * 0 = tu reserva ... 8 = reserva enemiga (para el defensor se cuenta con el eje invertido).
     */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int minOriginDepth = 0;

    /** Profundidad máxima de la zona de origen (misma escala). 8 = sin restricción. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 8")
    private int maxOriginDepth = 8;

    /** Puntos de mando que cuesta la orden (órdenes de la nave capital). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int commandPointCost = 0;

    /** Los modificadores de la orden se aplican a todos los grupos del bando, no solo al que la recibe. */
    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean sideWide = false;

    /** Información por turno, en destino, sobre cada grupo enemigo de su misma zona (reconocimiento). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double reconZoneInfo = 0.0;

    /** Información por turno, en destino, sobre los grupos de la zona siguiente hacia el enemigo (escalada por su firma). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double reconNextZoneInfo = 0.0;

    /** Clases que pueden recibirla. Vacío = cualquiera. */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "fe_order_type_ship_class",
            joinColumns = @JoinColumn(name = "order_type_id"),
            inverseJoinColumns = @JoinColumn(name = "ship_class_id"))
    private Set<ShipClass> allowedClasses = new HashSet<>();

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public OrderBehavior getBehavior() { return behavior; }
    public void setBehavior(OrderBehavior behavior) { this.behavior = behavior; }
    public MovementMode getMovementMode() { return movementMode; }
    public void setMovementMode(MovementMode movementMode) { this.movementMode = movementMode; }
    public int getCommitmentPercent() { return commitmentPercent; }
    public void setCommitmentPercent(int commitmentPercent) { this.commitmentPercent = commitmentPercent; }
    public double getReconZoneInfo() { return reconZoneInfo; }
    public void setReconZoneInfo(double reconZoneInfo) { this.reconZoneInfo = reconZoneInfo; }
    public double getReconNextZoneInfo() { return reconNextZoneInfo; }
    public void setReconNextZoneInfo(double reconNextZoneInfo) { this.reconNextZoneInfo = reconNextZoneInfo; }
    public int getDurationTurns() { return durationTurns; }
    public void setDurationTurns(int durationTurns) { this.durationTurns = durationTurns; }
    public int getCooldownTurns() { return cooldownTurns; }
    public void setCooldownTurns(int cooldownTurns) { this.cooldownTurns = cooldownTurns; }
    public int getMaxZoneOffset() { return maxZoneOffset; }
    public void setMaxZoneOffset(int maxZoneOffset) { this.maxZoneOffset = maxZoneOffset; }
    public int getZoneOffset() { return zoneOffset; }
    public void setZoneOffset(int zoneOffset) { this.zoneOffset = zoneOffset; }
    public boolean isPlayerSelectable() { return playerSelectable; }
    public void setPlayerSelectable(boolean playerSelectable) { this.playerSelectable = playerSelectable; }
    /** El jugador elige la marcha del viaje al dar la orden: 50, 75 o 100 % o los postquemadores (el avance). */
    @Column(nullable = false, columnDefinition = "BIT(1) NOT NULL DEFAULT 0")
    private boolean speedChoice = false;

    /** Marcha (% de la velocidad) durante la ida y la estancia de la misión; 0 = la del grupo. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int throttle = 0;

    public int getThrottle() { return throttle; }
    public void setThrottle(int throttle) { this.throttle = throttle; }

    public boolean isCovert() { return covert; }
    public void setCovert(boolean covert) { this.covert = covert; }
    public double getDetectionFactor() { return detectionFactor; }
    public void setDetectionFactor(double detectionFactor) { this.detectionFactor = detectionFactor; }
    public boolean isSpeedChoice() { return speedChoice; }
    public void setSpeedChoice(boolean speedChoice) { this.speedChoice = speedChoice; }
    public boolean isAutoReturn() { return autoReturn; }
    public void setAutoReturn(boolean autoReturn) { this.autoReturn = autoReturn; }
    public boolean isInRandomPool() { return inRandomPool; }
    public void setInRandomPool(boolean inRandomPool) { this.inRandomPool = inRandomPool; }
    public int getMinOriginDepth() { return minOriginDepth; }
    public void setMinOriginDepth(int minOriginDepth) { this.minOriginDepth = minOriginDepth; }
    public int getCommandPointCost() { return commandPointCost; }
    public void setCommandPointCost(int commandPointCost) { this.commandPointCost = commandPointCost; }
    public boolean isSideWide() { return sideWide; }
    public void setSideWide(boolean sideWide) { this.sideWide = sideWide; }
    public int getMaxOriginDepth() { return maxOriginDepth; }
    public void setMaxOriginDepth(int maxOriginDepth) { this.maxOriginDepth = maxOriginDepth; }
    public Set<ShipClass> getAllowedClasses() { return allowedClasses; }
    public void setAllowedClasses(Set<ShipClass> allowedClasses) { this.allowedClasses = allowedClasses; }
}
