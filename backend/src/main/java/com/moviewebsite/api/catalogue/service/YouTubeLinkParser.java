package com.moviewebsite.api.catalogue.service;

import com.moviewebsite.api.catalogue.error.CatalogueFieldException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Extracts the video key from a YouTube link (FR-034, SPEC-007 §2.7). Pure parsing: the URL is never
 * requested. Hosts are matched exactly, never by suffix or substring.
 */
public final class YouTubeLinkParser {

    public static final String FIELD = "trailerUrl";
    private static final int MAX_LENGTH = 2048;
    private static final Pattern KEY = Pattern.compile("^[A-Za-z0-9_-]{11}$");
    private static final Set<String> YOUTUBE_HOSTS = Set.of("youtube.com", "www.youtube.com", "m.youtube.com");
    private static final String SHORT_HOST = "youtu.be";
    private static final String MESSAGE =
            "Trailer must be an https YouTube video link (youtube.com/watch?v=…, youtu.be/… or youtube.com/embed/…)";

    private YouTubeLinkParser() {}

    /** Empty result means "no trailer" (blank input); otherwise the validated 11-character key. */
    public static Optional<String> parse(String input) {
        if (input == null || input.isBlank()) {
            return Optional.empty();
        }
        String trimmed = input.trim();
        if (trimmed.length() > MAX_LENGTH) {
            throw invalid();
        }
        URI uri;
        try {
            uri = new URI(trimmed);
        } catch (URISyntaxException ex) {
            throw invalid();
        }
        if (!"https".equalsIgnoreCase(uri.getScheme())
                || uri.getRawUserInfo() != null
                || uri.getHost() == null
                || (uri.getPort() != -1 && uri.getPort() != 443)) {
            throw invalid();
        }
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        String path = uri.getPath() == null ? "" : uri.getPath();
        String key;
        if (SHORT_HOST.equals(host)) {
            key = singleSegmentAfter(path, "/");
        } else if (YOUTUBE_HOSTS.contains(host)) {
            if ("/watch".equals(path)) {
                key = queryParam(uri.getRawQuery(), "v");
            } else {
                key = singleSegmentAfter(path, "/embed/");
            }
        } else {
            throw invalid();
        }
        if (key == null || !KEY.matcher(key).matches()) {
            throw invalid();
        }
        return Optional.of(key);
    }

    private static String singleSegmentAfter(String path, String prefix) {
        if (!path.startsWith(prefix)) {
            return null;
        }
        String rest = path.substring(prefix.length());
        return rest.isEmpty() || rest.contains("/") ? null : rest;
    }

    private static String queryParam(String rawQuery, String name) {
        if (rawQuery == null) {
            return null;
        }
        for (String pair : rawQuery.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0 && name.equals(pair.substring(0, eq))) {
                return URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private static CatalogueFieldException invalid() {
        return new CatalogueFieldException(FIELD, MESSAGE);
    }
}
