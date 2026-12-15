package com.microgames.fallenempire.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class PublicUrlsTest {

    @Test
    void localhostIsReplacedByTheHostTheRequestCameFrom() {
        assertEquals("http://203.0.113.7:8080",
                PublicUrls.forRequest("http://localhost:8080", request("203.0.113.7")));
        assertEquals("http://juego.example.com:8080/x",
                PublicUrls.forRequest("http://127.0.0.1:8080/x", request("juego.example.com")));
    }

    @Test
    void fromOutsideThePublicPortForwardedByTheRouterIsUsed() {
        assertEquals("http://203.0.113.7:1425",
                PublicUrls.forRequest("http://localhost:8080", request("203.0.113.7"), 1425));
        assertEquals("http://localhost:8080", PublicUrls.forRequest("http://localhost:8080", request("localhost"), 1425));
    }

    @Test
    void aLocalRequestOrAPublicAddressStayAsConfigured() {
        assertEquals("http://localhost:8080", PublicUrls.forRequest("http://localhost:8080", request("localhost")));
        assertEquals("https://microgames.example.com",
                PublicUrls.forRequest("https://microgames.example.com", request("203.0.113.7")));
    }

    private static MockHttpServletRequest request(String host) {
        MockHttpServletRequest r = new MockHttpServletRequest();
        r.setServerName(host);
        return r;
    }
}
