package com.moviewebsite.api.catalogue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.moviewebsite.api.catalogue.error.CatalogueFieldException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-034 trailer link parsing; the URL is never requested (TC-114, unit part). */
class YouTubeLinkParserTest {

    private static final String KEY = "dQw4w9WgXcQ";

    @ParameterizedTest
    @ValueSource(strings = {
        "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
        "https://youtube.com/watch?v=dQw4w9WgXcQ",
        "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
        "https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=10",
        "https://www.youtube.com/watch?feature=share&v=dQw4w9WgXcQ",
        "https://youtu.be/dQw4w9WgXcQ",
        "https://youtu.be/dQw4w9WgXcQ?t=42",
        "https://www.youtube.com/embed/dQw4w9WgXcQ",
        "HTTPS://WWW.YOUTUBE.COM/watch?v=dQw4w9WgXcQ",
        "https://youtu.be:443/dQw4w9WgXcQ",
        "  https://youtu.be/dQw4w9WgXcQ  "
    })
    void acceptsYouTubeVideoLinks_TC114(String url) {
        assertThat(YouTubeLinkParser.parse(url)).contains(KEY);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "https://vimeo.com/76979871",
        "http://youtu.be/dQw4w9WgXcQ",
        "http://www.youtube.com/watch?v=dQw4w9WgXcQ",
        "javascript:alert(1)",
        "data:text/html,<script>alert(1)</script>",
        "https://youtube.com.evil.example/watch?v=dQw4w9WgXcQ",
        "https://evil.example/youtube.com/watch?v=dQw4w9WgXcQ",
        "https://evilyoutube.com/watch?v=dQw4w9WgXcQ",
        "https://user@youtube.com/watch?v=dQw4w9WgXcQ",
        "https://youtube.com:8443/watch?v=dQw4w9WgXcQ",
        "https://www.youtube.com/shorts/dQw4w9WgXcQ",
        "https://www.youtube.com/watch?v=dQw4w9WgXc",
        "https://www.youtube.com/watch?v=dQw4w9WgXcQQ",
        "https://www.youtube.com/watch?v=dQw4w9Wg%3CQ",
        "https://www.youtube.com/watch",
        "https://youtu.be/",
        "https://youtu.be/dQw4w9WgXcQ/extra",
        "https://www.youtube.com/embed/dQw4w9WgXcQ/x",
        "youtu.be/dQw4w9WgXcQ",
        "https://www.youtube.com/watch?v=dQw4w9WgXcQ with space"
    })
    void rejectsEverythingElse_TC114(String url) {
        assertThatThrownBy(() -> YouTubeLinkParser.parse(url))
                .isInstanceOf(CatalogueFieldException.class)
                .extracting(ex -> ((CatalogueFieldException) ex).getField())
                .isEqualTo("trailerUrl");
    }

    @Test
    void blankMeansNoTrailer_TC114() {
        assertThat(YouTubeLinkParser.parse(null)).isEmpty();
        assertThat(YouTubeLinkParser.parse("   ")).isEmpty();
    }

    @Test
    void rejectsOverlongInput_TC114() {
        String longUrl = "https://www.youtube.com/watch?v=" + KEY + "&x=" + "a".repeat(2048);
        assertThatThrownBy(() -> YouTubeLinkParser.parse(longUrl)).isInstanceOf(CatalogueFieldException.class);
    }
}
