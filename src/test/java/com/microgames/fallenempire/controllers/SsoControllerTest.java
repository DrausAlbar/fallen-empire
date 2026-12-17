package com.microgames.fallenempire.controllers;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SsoControllerTest {

    @Test
    void returnsOnlyToPagesOfTheGame() {
        assertEquals("/games/3/battle?as=DEFENDER", SsoController.safeNext("/games/3/battle?as=DEFENDER"));
        assertEquals("/", SsoController.safeNext("/"));
        assertNull(SsoController.safeNext(null));
        assertNull(SsoController.safeNext("https://otra.web"));
        assertNull(SsoController.safeNext("//otra.web/x"));
        assertNull(SsoController.safeNext("/\\otra.web"));
        assertNull(SsoController.safeNext("/games\r\nSet-Cookie: x"));
        assertNull(SsoController.safeNext("/sso?token=abc"));
    }
}
