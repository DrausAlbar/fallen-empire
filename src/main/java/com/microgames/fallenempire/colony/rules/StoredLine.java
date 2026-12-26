package com.microgames.fallenempire.colony.rules;

/** Un recurso del almacén: lo que hay, su sitio y lo que tiene en la reserva de infraestructura ({@link StorageLedger}). */
public interface StoredLine {

    String getResourceCode();

    double getAmount();

    void setAmount(double amount);

    /** Espacio que le ha asignado el jugador, además de su depósito propio. */
    int getAssigned();

    void setAssigned(int assigned);

    /** Lo que hay en su reserva de infraestructura; no cuenta en {@link #getAmount}. */
    double getReserved();

    void setReserved(double reserved);

    /** Espacio del almacén bloqueado por mercancía ya comprada que está en camino; no cuenta en {@link #getAmount}. */
    double getBlocked();

    void setBlocked(double blocked);
}
