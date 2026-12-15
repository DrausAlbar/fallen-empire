package com.microgames.fallenempire.player;

import java.util.Map;

/**
 * Avatar y tema que el jugador eligió en su perfil de la web (user_profile.avatar_img y user_profile.theme).
 * Las listas son copia de ProfileOptions de MicroGames: si la web añade avatares o temas, hay que añadirlos aquí.
 * Un id desconocido usa el valor por defecto (astronauta, tema "Cielo"), igual que la web.
 */
public record WebProfile(String avatarIcon, String themeAccent, String themeBase) {

    private record Theme(String accent, String base) {
    }

    private static final Map<Integer, String> AVATARS = Map.of(
            1, "fa-user-astronaut",
            2, "fa-rocket",
            3, "fa-robot",
            4, "fa-ghost",
            5, "fa-dragon",
            6, "fa-cat",
            7, "fa-chess-knight",
            8, "fa-dice-d20");

    private static final Map<Integer, Theme> THEMES = Map.ofEntries(
            Map.entry(1, new Theme("#38BDF8", "#0F172A")),    // Cielo
            Map.entry(2, new Theme("#34D399", "#0A1A15")),    // Esmeralda
            Map.entry(3, new Theme("#FBBF24", "#19130A")),    // Ámbar
            Map.entry(4, new Theme("#F472B6", "#1B0F17")),    // Rosa
            Map.entry(5, new Theme("#A78BFA", "#130F24")),    // Violeta
            Map.entry(6, new Theme("#FB7185", "#1C0D11")),    // Coral
            Map.entry(7, new Theme("#22D3EE", "#04161C")),    // Océano
            Map.entry(8, new Theme("#FB923C", "#180A05")),    // Volcán
            Map.entry(9, new Theme("#A3E635", "#0D1407")),    // Lima
            Map.entry(10, new Theme("#818CF8", "#07080F")),   // Medianoche
            Map.entry(11, new Theme("#E2E8F0", "#121315")));  // Grafito

    private static final int DEFAULT_ID = 1;

    public static final WebProfile DEFAULT = of(DEFAULT_ID, DEFAULT_ID);

    /** Perfil a partir de los ids guardados por la web; los ids desconocidos (o null) usan el valor por defecto. */
    public static WebProfile of(Integer avatarId, Integer themeId) {
        String icon = AVATARS.getOrDefault(avatarId == null ? DEFAULT_ID : avatarId, AVATARS.get(DEFAULT_ID));
        Theme theme = THEMES.getOrDefault(themeId == null ? DEFAULT_ID : themeId, THEMES.get(DEFAULT_ID));
        return new WebProfile(icon, theme.accent(), theme.base());
    }
}
