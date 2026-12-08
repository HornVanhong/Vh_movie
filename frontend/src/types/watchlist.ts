import type { MovieSource } from "@/types/catalogue";

export interface WatchlistItemDto {
  id: string;
  movieSource: MovieSource;
  /** Set for TMDB items. */
  tmdbMovieId: number | null;
  /** Set for VH Movie catalogue items. */
  catalogueMovieId: string | null;
  movieTitle: string;
  /** TMDB poster path (TMDB items). */
  posterPath: string | null;
  /** Backend-served poster URL (catalogue items). */
  posterUrl: string | null;
  releaseYear: number | null;
  createdAt: string;
}

export interface WatchlistStatusDto {
  movieSource: MovieSource;
  tmdbMovieId: number | null;
  catalogueMovieId: string | null;
  inWatchlist: boolean;
}
