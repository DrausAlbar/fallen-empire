package com.microgames.fallenempire.player;

/** Historial de un jugador para mostrar: victorias, derrotas y empates en batallas, y victorias y derrotas en partidas. */
public record PlayerRecord(int battlesWon, int battlesLost, int battlesDrawn, int gamesWon, int gamesLost,
                           int gamesDrawn) {

    public static final PlayerRecord EMPTY = new PlayerRecord(0, 0, 0, 0, 0, 0);

    /** Sin partidas empatadas. */
    public PlayerRecord(int battlesWon, int battlesLost, int battlesDrawn, int gamesWon, int gamesLost) {
        this(battlesWon, battlesLost, battlesDrawn, gamesWon, gamesLost, 0);
    }

    public static PlayerRecord of(PlayerStats s) {
        return new PlayerRecord(s.getBattlesWon(), s.getBattlesLost(), s.getBattlesDrawn(), s.getGamesWon(),
                s.getGamesLost(), s.getGamesDrawn());
    }

    /** Texto corto de las batallas, por ejemplo "12 V · 5 D" (con " · 1 E" si hay empates). */
    public String battlesText() {
        return battlesWon + " V · " + battlesLost + " D" + (battlesDrawn > 0 ? " · " + battlesDrawn + " E" : "");
    }

    /** Texto corto de las partidas, por ejemplo "3 V · 1 D" (con " · 1 E" si hay empates). */
    public String gamesText() {
        return gamesWon + " V · " + gamesLost + " D" + (gamesDrawn > 0 ? " · " + gamesDrawn + " E" : "");
    }
}
