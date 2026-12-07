import { apiFetch } from "@/lib/api-client";
import type { PagedResponse } from "@/types/api";
import type { CollectionType, MovieSummaryDto } from "@/types/movie";

/** Fetches a paginated movie collection via the same-origin `/api/v1` proxy. */
export function fetchMovieCollection(
  collection: CollectionType,
  page = 1,
  signal?: AbortSignal
): Promise<PagedResponse<MovieSummaryDto>> {
  return apiFetch<PagedResponse<MovieSummaryDto>>(
    `/movies/collections/${collection}?page=${page}`,
    { signal }
  );
}
