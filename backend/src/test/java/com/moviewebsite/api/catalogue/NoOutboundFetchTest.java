package com.moviewebsite.api.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * NFR-007 / SPEC-007 §7: the catalogue code never fetches a URL. Scans the main sources for outbound
 * HTTP or URL-loading APIs (TC-127).
 */
class NoOutboundFetchTest {

    private static final List<String> FORBIDDEN = List.of(
            "RestClient", "WebClient", "RestTemplate", "HttpClient", "HttpURLConnection",
            "openStream(", "openConnection(", "new URL(", "URL.of(", "ImageIO.read(new URL", "toURL()");

    @Test
    void catalogueSourcesContainNoOutboundFetch_TC127() throws IOException {
        Path root = Path.of("src/main/java/com/moviewebsite/api/catalogue");
        assertThat(root).isDirectory();
        List<String> hits = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file);
                for (String token : FORBIDDEN) {
                    if (source.contains(token)) {
                        hits.add(root.relativize(file) + ": " + token);
                    }
                }
            }
        }
        assertThat(hits).isEmpty();
    }
}
