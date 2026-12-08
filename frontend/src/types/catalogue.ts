/** VH Movie catalogue entries (SPEC-007). Images are served by the backend at `/api/v1/catalogue/images/{id}`. */

export type CatalogueGenre =
  | "ACTION"
  | "ADVENTURE"
  | "ANIMATION"
  | "COMEDY"
  | "CRIME"
  | "DOCUMENTARY"
  | "DRAMA"
  | "FAMILY"
  | "FANTASY"
  | "HISTORY"
  | "HORROR"
  | "MUSIC"
  | "MYSTERY"
  | "ROMANCE"
  | "SCIENCE_FICTION"
  | "TV_MOVIE"
  | "THRILLER"
  | "WAR"
  | "WESTERN";

export type CatalogueMovieStatus = "DRAFT" | "PUBLISHED" | "ARCHIVED";
export type MovieSource = "TMDB" | "CATALOGUE";
export type ImageKind = "poster" | "backdrop";

/** Identifies a movie for watchlist and review calls: a TMDB ID or a catalogue entry UUID. */
export type MovieRef = { source: "TMDB"; id: number } | { source: "CATALOGUE"; id: string };

export interface CatalogueMovieSummaryDto {
  id: string;
  title: string;
  releaseDate: string | null;
  posterUrl: string | null;
}

export interface CatalogueMovieListResponse {
  results: CatalogueMovieSummaryDto[];
}

export interface CatalogueMovieDto {
  id: string;
  title: string;
  overview: string | null;
  releaseDate: string | null;
  runtimeMinutes: number | null;
  genres: CatalogueGenre[];
  trailerYoutubeKey: string | null;
  posterUrl: string | null;
  posterCredit: string | null;
  backdropUrl: string | null;
  backdropCredit: string | null;
  publishedAt: string | null;
}

export interface AdminMovieImageDto {
  url: string;
  contentType: string;
  width: number;
  height: number;
  byteSize: number;
  credit: string | null;
}

export interface AdminMovieDto {
  id: string;
  title: string;
  overview: string | null;
  releaseDate: string | null;
  runtimeMinutes: number | null;
  genres: CatalogueGenre[];
  trailerYoutubeKey: string | null;
  status: CatalogueMovieStatus;
  version: number;
  firstPublishedAt: string | null;
  publishedAt: string | null;
  poster: AdminMovieImageDto | null;
  backdrop: AdminMovieImageDto | null;
  createdAt: string;
  updatedAt: string;
}

export interface AdminMovieListItemDto {
  id: string;
  title: string;
  status: CatalogueMovieStatus;
  releaseDate: string | null;
  hasPoster: boolean;
  updatedAt: string;
}

export interface AdminMovieFilters {
  q?: string;
  status?: CatalogueMovieStatus;
}

/** Body of create (no version) and update (with version). */
export interface CatalogueMovieInput {
  title: string;
  overview: string | null;
  releaseDate: string | null;
  runtimeMinutes: number | null;
  genres: CatalogueGenre[];
  trailerUrl: string | null;
}
