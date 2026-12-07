export interface WatchlistItemDto {
  id: string;
  tmdbMovieId: number;
  movieTitle: string;
  posterPath: string | null;
  releaseYear: number | null;
  createdAt: string;
}

export interface WatchlistStatusDto {
  tmdbMovieId: number;
  inWatchlist: boolean;
}
