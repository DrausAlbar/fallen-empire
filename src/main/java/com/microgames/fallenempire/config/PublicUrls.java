package com.microgames.fallenempire.config;

import java.net.URI;
import java.net.URISyntaxException;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Direcciones que se dan al navegador. Si la configurada apunta a localhost (el valor por defecto en local) y el
 * jugador entra desde otra máquina, localhost sería SU equipo: se sustituye por el host con el que llegó la petición,
 * conservando esquema y ruta. El puerto es el público (el que reenvía el router, WEB_PUBLIC_PORT) si se configura;
 * si no, el de la dirección configurada. En producción basta con configurar la dirección pública (WEB_URL).
 */
public final class PublicUrls {

    private PublicUrls() {
    }

    public static String forRequest(String configured, HttpServletRequest request) {
        return forRequest(configured, request, 0);
    }

    /** publicPort: puerto con el que se llega desde fuera (0 = el de la dirección configurada). */
    public static String forRequest(String configured, HttpServletRequest request, int publicPort) {
        if (configured == null || request == null) {
            return configured;
        }
        try {
            URI uri = new URI(configured);
            String host = uri.getHost();
            String requestHost = request.getServerName();
            if (!isLocal(host) || requestHost == null || isLocal(requestHost)) {
                return configured;
            }
            int port = publicPort > 0 ? publicPort : uri.getPort();
            return new URI(uri.getScheme(), uri.getUserInfo(), requestHost, port, uri.getPath(),
                    uri.getQuery(), uri.getFragment()).toString();
        } catch (URISyntaxException e) {
            return configured;
        }
    }

    static boolean isLocal(String host) {
        return host != null && (host.equalsIgnoreCase("localhost") || host.equals("127.0.0.1") || host.equals("[::1]")
                || host.equals("::1"));
    }
}
