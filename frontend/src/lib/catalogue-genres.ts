import type { CatalogueGenre } from "@/types/catalogue";

/** Display names for the 19 catalogue genre codes (SPEC-007 §2.12, openapi `CatalogueGenre`). */
export const CATALOGUE_GENRE_LABELS: Record<CatalogueGenre, string> = {
  ACTION: "Action",
  ADVENTURE: "Adventure",
  ANIMATION: "Animation",
  COMEDY: "Comedy",
  CRIME: "Crime",
  DOCUMENTARY: "Documentary",
  DRAMA: "Drama",
  FAMILY: "Family",
  FANTASY: "Fantasy",
  HISTORY: "History",
  HORROR: "Horror",
  MUSIC: "Music",
  MYSTERY: "Mystery",
  ROMANCE: "Romance",
  SCIENCE_FICTION: "Science Fiction",
  TV_MOVIE: "TV Movie",
  THRILLER: "Thriller",
  WAR: "War",
  WESTERN: "Western",
};

export const CATALOGUE_GENRES = Object.keys(CATALOGUE_GENRE_LABELS) as CatalogueGenre[];

export const MAX_GENRES = 5;

/** Unknown codes fall back to the raw value rather than disappearing. */
export function genreLabel(code: string): string {
  return CATALOGUE_GENRE_LABELS[code as CatalogueGenre] ?? code;
}
