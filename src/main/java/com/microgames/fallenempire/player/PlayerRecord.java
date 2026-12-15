package com.microgames.fallenempire.player;

/** Historial de un jugador para mostrar: victorias, derrotas y empates en batallas, y victorias y derrotas en partidas. */
public record PlayerRecord(int battlesWon, int battlesLost, int battlesDrawn, int gamesWon, int gamesLost) {

    public static final PlayerRecord EMPTY = new PlayerRecord(0, 0, 0, 0, 0);

    public static PlayerRecord of(PlayerStats s) {
        return new PlayerRecord(s.getBattlesWon(), s.getBattlesLost(), s.getBattlesDrawn(), s.getGamesWon(), s.getGamesLost());
    }

    /** Texto corto de las batallas, por ejemplo "12 V · 5 D" (con " · 1 E" si hay empates). */
    public String battlesText() {
        return battlesWon + " V · " + battlesLost + " D" + (battlesDrawn > 0 ? " · " + battlesDrawn + " E" : "");
    }

    /** Texto corto de las partidas, por ejemplo "3 V · 1 D". */
    public String gamesText() {
        return gamesWon + " V · " + gamesLost + " D";
    }
}
