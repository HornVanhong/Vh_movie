export type CollectionType = "trending" | "popular" | "top-rated" | "upcoming";

export type DiscoverSortBy =
  | "popularity.desc"
  | "vote_average.desc"
  | "primary_release_date.desc"
  | "revenue.desc";

export interface GenreDto {
  id: number;
  name: string;
}

export interface MovieSummaryDto {
  tmdbMovieId: number;
  title: string;
  overview: string | null;
  posterPath: string | null;
  backdropPath: string | null;
  releaseDate: string | null;
  voteAverage: number | null;
  genreIds: number[];
}

export interface CastMemberDto {
  id: number;
  name: string;
  character: string | null;
  profilePath: string | null;
}

export interface VideoDto {
  id: string;
  name: string;
  site: "YouTube";
  key: string;
  type: string;
  official: boolean;
}

export interface MovieDetailDto {
  tmdbMovieId: number;
  title: string;
  tagline: string | null;
  overview: string | null;
  posterPath: string | null;
  backdropPath: string | null;
  releaseDate: string | null;
  runtimeMinutes: number | null;
  voteAverage: number | null;
  voteCount: number | null;
  genres: GenreDto[];
  cast: CastMemberDto[];
  videos: VideoDto[];
}
