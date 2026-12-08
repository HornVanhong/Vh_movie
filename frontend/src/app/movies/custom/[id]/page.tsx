import { CatalogueMovieDetailClient } from "@/components/movies/CatalogueMovieDetailClient";

/** VH Movie catalogue entry detail page (FR-037). */
export default async function CatalogueMovieDetailPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  return <CatalogueMovieDetailClient rawId={id} />;
}
