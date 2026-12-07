package com.moviewebsite.api.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Configures short-TTL bounded Caffeine caches for TMDB metadata responses. */
@Configuration
public class CacheConfig {

    public static final String CACHE_COLLECTIONS = "tmdb-collections";
    public static final String CACHE_GENRES = "tmdb-genres";
    public static final String CACHE_DISCOVER = "tmdb-discover";
    public static final String CACHE_DETAILS = "tmdb-movie-details";
    public static final String CACHE_SEARCH = "tmdb-search";

    @Bean
    public CacheManager cacheManager(TmdbProperties tmdbProperties) {
        TmdbProperties.CacheProperties cfg = tmdbProperties.cache();
        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(java.util.List.of(
                buildCache(CACHE_COLLECTIONS, Duration.ofMinutes(cfg.collectionsTtlMinutes()), 100),
                buildCache(CACHE_GENRES, Duration.ofHours(cfg.genresTtlHours()), 5),
                buildCache(CACHE_DISCOVER, Duration.ofMinutes(cfg.discoverTtlMinutes()), 200),
                buildCache(CACHE_DETAILS, Duration.ofMinutes(cfg.detailsTtlMinutes()), 500),
                buildCache(CACHE_SEARCH, Duration.ofMinutes(cfg.searchTtlMinutes()), 200)));
        return manager;
    }

    private CaffeineCache buildCache(String name, Duration ttl, long maxSize) {
        return new CaffeineCache(
                name,
                Caffeine.newBuilder()
                        .expireAfterWrite(ttl)
                        .maximumSize(maxSize)
                        .build());
    }
}
