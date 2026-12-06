package com.pulsecheck.util;

import com.pulsecheck.exception.InvalidUrlException;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

public final class UrlValidatorUtil {

    private static final String HTTP_SCHEME = "http";
    private static final String HTTPS_SCHEME = "https";
    private static final int DEFAULT_HTTP_PORT = 80;
    private static final int DEFAULT_HTTPS_PORT = 443;

    private UrlValidatorUtil() {
    }

    public static String validateAndNormalize(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new InvalidUrlException("La URL es obligatoria");
        }

        String trimmed = rawUrl.trim();
        URI parsed = parseUri(trimmed);

        String scheme = parsed.getScheme();
        if (scheme == null) {
            throw new InvalidUrlException("La URL debe incluir el protocolo http:// o https://");
        }

        String normalizedScheme = scheme.toLowerCase(Locale.ROOT);
        if (!HTTP_SCHEME.equals(normalizedScheme) && !HTTPS_SCHEME.equals(normalizedScheme)) {
            throw new InvalidUrlException("Solo se permiten URLs con protocolo http:// o https://");
        }

        if (parsed.getRawUserInfo() != null) {
            throw new InvalidUrlException("La URL no puede contener credenciales embebidas");
        }

        String host = parsed.getHost();
        if (host == null || host.isBlank()) {
            throw new InvalidUrlException("La URL debe contener un host válido");
        }

        int port = parsed.getPort();
        if (port == 0 || port > 65535) {
            throw new InvalidUrlException("El puerto de la URL no es válido");
        }

        String normalizedHost = host.toLowerCase(Locale.ROOT);
        String normalizedPath = normalizePath(parsed.getRawPath());
        String rawQuery = parsed.getRawQuery() == null ? "" : "?" + parsed.getRawQuery();
        String portSegment = normalizePortSegment(normalizedScheme, port);

        return normalizedScheme + "://" + normalizedHost + portSegment + normalizedPath + rawQuery;
    }

    private static String normalizePortSegment(String scheme, int port) {
        if (port <= 0) {
            return "";
        }
        if (HTTP_SCHEME.equals(scheme) && port == DEFAULT_HTTP_PORT) {
            return "";
        }
        if (HTTPS_SCHEME.equals(scheme) && port == DEFAULT_HTTPS_PORT) {
            return "";
        }
        return ":" + port;
    }

    private static String normalizePath(String rawPath) {
        if (rawPath == null || "/".equals(rawPath)) {
            return "";
        }
        return rawPath;
    }

    private static URI parseUri(String value) {
        try {
            return new URI(value);
        } catch (URISyntaxException ex) {
            throw new InvalidUrlException("El formato de la URL no es válido");
        }
    }
}
