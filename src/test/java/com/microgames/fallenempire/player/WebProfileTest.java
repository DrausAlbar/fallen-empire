package com.microgames.fallenempire.player;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class WebProfileTest {

    @Test
    void readsTheAvatarAndThemeChosenOnTheWeb() {
        assertEquals(new WebProfile("fa-dragon", "#A78BFA", "#130F24"), WebProfile.of(5, 5));
    }

    @Test
    void unknownOrMissingIdsUseTheDefaults() {
        assertEquals(WebProfile.DEFAULT, WebProfile.of(99, 0));
        assertEquals(WebProfile.DEFAULT, WebProfile.of(null, null));
        assertEquals(new WebProfile("fa-user-astronaut", "#38BDF8", "#0F172A"), WebProfile.DEFAULT);
    }
}
