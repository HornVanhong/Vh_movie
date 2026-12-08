"use client";

import { useCallback, useEffect, useState } from "react";
import { FromVhMovieSection } from "@/components/movies/FromVhMovieSection";
import { HeroBanner } from "@/components/movies/HeroBanner";
import { MovieCarousel } from "@/components/movies/MovieCarousel";
import { fetchMovieCollection } from "@/lib/movies-api";
import type { CollectionType, MovieSummaryDto } from "@/types/movie";

interface CollectionState {
  movies: MovieSummaryDto[];
  loading: boolean;
  error: string | null;
}

const INITIAL_STATE: CollectionState = {
  movies: [],
  loading: true,
  error: null,
};

const COLLECTION_CONFIG: ReadonlyArray<{
  key: CollectionType;
  title: string;
  subtitle: string;
}> = [
  {
    key: "trending",
    title: "Trending This Week",
    subtitle: "Most talked-about titles gaining momentum right now",
  },
  {
    key: "popular",
    title: "Popular Movies",
    subtitle: "Audience favorites across the global catalogue",
  },
  {
    key: "top-rated",
    title: "Top Rated",
    subtitle: "Critically acclaimed classics and modern standouts",
  },
  {
    key: "upcoming",
    title: "Upcoming Releases",
    subtitle: "New films scheduled to arrive soon",
  },
];

export function HomeDiscoveryClient() {
  const [collections, setCollections] = useState<
    Record<CollectionType, CollectionState>
  >({
    trending: INITIAL_STATE,
    popular: INITIAL_STATE,
    "top-rated": INITIAL_STATE,
    upcoming: INITIAL_STATE,
  });

  const loadCollection = useCallback(
    async (key: CollectionType, signal?: AbortSignal) => {
      setCollections((prev) => ({
        ...prev,
        [key]: { ...prev[key], loading: true, error: null },
      }));

      try {
        const data = await fetchMovieCollection(key, 1, signal);
        setCollections((prev) => ({
          ...prev,
          [key]: {
            movies: data.items,
            loading: false,
            error: null,
          },
        }));
      } catch (err) {
        if (err instanceof DOMException && err.name === "AbortError") {
          return;
        }
        const message =
          err instanceof Error && err.message
            ? err.message
            : "Movie catalogue temporarily unavailable";
        setCollections((prev) => ({
          ...prev,
          [key]: {
            movies: [],
            loading: false,
            error: message,
          },
        }));
      }
    },
    []
  );

  useEffect(() => {
    const controller = new AbortController();
    for (const item of COLLECTION_CONFIG) {
      void loadCollection(item.key, controller.signal);
    }
    return () => controller.abort();
  }, [loadCollection]);

  const trendingState = collections.trending;

  return (
    <div className="mx-auto max-w-7xl space-y-12 px-4 py-8 sm:px-6 lg:px-8">
      <HeroBanner
        movies={trendingState.movies}
        loading={trendingState.loading}
        error={trendingState.error}
      />

      <div className="space-y-10">
        <FromVhMovieSection variant="carousel" />
        {COLLECTION_CONFIG.map((item) => {
          const state = collections[item.key];
          return (
            <MovieCarousel
              key={item.key}
              title={item.title}
              subtitle={item.subtitle}
              collection={item.key}
              movies={state.movies}
              loading={state.loading}
              error={state.error}
              onRetry={() => void loadCollection(item.key)}
            />
          );
        })}
      </div>
    </div>
  );
}
