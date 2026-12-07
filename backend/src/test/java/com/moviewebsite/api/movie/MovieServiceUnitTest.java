package com.moviewebsite.api.movie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.moviewebsite.api.config.TmdbProperties;
import com.moviewebsite.api.movie.client.TmdbClient;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbCastMember;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbCredits;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbMovieDetailResponse;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbMovieResult;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbPageResponse;
import com.moviewebsite.api.movie.dto.CollectionType;
import com.moviewebsite.api.movie.dto.MovieDetailDto;
import com.moviewebsite.api.movie.service.MovieService;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Unit tests for MovieService partial/null field handling and secret redaction. */
class MovieServiceUnitTest {

    @Test
    void handlesMissingOptionalMovieFieldsSafely() {
        TmdbClient client = mock(TmdbClient.class);
        when(client.fetchCollection(CollectionType.TRENDING, 1))
                .thenReturn(new TmdbPageResponse(
                        1,
                        List.of(new TmdbMovieResult(10L, "Minimal Film", null, null, null, "", null, null)),
                        1,
                        1L));

        MovieService service = new MovieService(client);
        var result = service.getCollection(CollectionType.TRENDING, 1);

        assertThat(result.items()).hasSize(1);
        assertThat(result.items().get(0).title()).isEqualTo("Minimal Film");
        assertThat(result.items().get(0).posterPath()).isNull();
        assertThat(result.items().get(0).releaseDate()).isNull();
        assertThat(result.items().get(0).genreIds()).isEmpty();
    }

    @Test
    void capsTopCastAtTwelveAndHandlesNullVideos() {
        TmdbClient client = mock(TmdbClient.class);
        List<TmdbCastMember> twentyCast = IntStream.range(0, 20)
                .mapToObj(i -> new TmdbCastMember((long) i + 1, "Actor " + i, "Role " + i, null, i))
                .toList();
        when(client.fetchMovieDetail(42L))
                .thenReturn(new TmdbMovieDetailResponse(
                        42L, "Cast Film", null, null, null, null, null, null, null, null,
                        null, new TmdbCredits(twentyCast), null));

        MovieService service = new MovieService(client);
        MovieDetailDto detail = service.getMovieDetail(42L);

        assertThat(detail.cast()).hasSize(12);
        assertThat(detail.cast().get(0).name()).isEqualTo("Actor 0");
        assertThat(detail.videos()).isEmpty();
        assertThat(detail.genres()).isEmpty();
    }

    @Test
    void tmdbPropertiesRedactsApiKeyInToString() {
        TmdbProperties props = new TmdbProperties(
                "https://api.themoviedb.org/3", "very-secret-key-999", 3000, 5000, null);
        assertThat(props.toString()).doesNotContain("very-secret-key-999");
        assertThat(props.toString()).contains("apiKey=***");
    }
}
