package com.microgames.fallenempire.broadcast;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Mensaje de la línea de emisiones (la barra fija de arriba): consejos, noticias y avisos que van rotando. Se editan
 * en la herramienta de administración; solo salen los activos y dentro de sus fechas (si las tienen).
 */
@Entity
@Table(name = "fe_broadcast")
public class Broadcast {

    public static final int MAX_TEXT = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = MAX_TEXT)
    private String text;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "VARCHAR(20) NOT NULL DEFAULT 'TIP'")
    private BroadcastKind kind = BroadcastKind.TIP;

    @Column(nullable = false, columnDefinition = "BIT(1) NOT NULL DEFAULT 1")
    private boolean active = true;

    /** Orden en la rotación (menor primero); los avisos van siempre delante. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int sortOrder;

    /** Desde y hasta cuándo sale (hora del servidor); null = sin límite. */
    private LocalDateTime startsAt;
    private LocalDateTime endsAt;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public boolean isShownAt(LocalDateTime now) {
        return active && (startsAt == null || !now.isBefore(startsAt)) && (endsAt == null || now.isBefore(endsAt));
    }

    public Long getId() { return id; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public BroadcastKind getKind() { return kind; }
    public void setKind(BroadcastKind kind) { this.kind = kind; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
    public LocalDateTime getStartsAt() { return startsAt; }
    public void setStartsAt(LocalDateTime startsAt) { this.startsAt = startsAt; }
    public LocalDateTime getEndsAt() { return endsAt; }
    public void setEndsAt(LocalDateTime endsAt) { this.endsAt = endsAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
