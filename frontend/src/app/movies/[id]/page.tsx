import { MovieDetailClient } from "@/components/movies/MovieDetailClient";

export default async function MovieDetailPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  return <MovieDetailClient rawId={id} />;
}
