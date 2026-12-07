import { Suspense } from "react";
import { SearchClient } from "@/components/movies/SearchClient";
import { MovieCardSkeleton } from "@/components/movies/MovieCard";

function SearchFallback() {
  return (
    <div className="mx-auto max-w-7xl space-y-8 px-4 py-10 sm:px-6 lg:px-8">
      <div className="h-10 w-56 animate-pulse rounded-lg bg-zinc-900" />
      <div className="h-16 animate-pulse rounded-2xl bg-zinc-900" />
      <div className="grid grid-cols-2 gap-5 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5">
        {Array.from({ length: 10 }).map((_, index) => (
          <MovieCardSkeleton key={index} />
        ))}
      </div>
    </div>
  );
}

export default function SearchPage() {
  return (
    <Suspense fallback={<SearchFallback />}>
      <SearchClient />
    </Suspense>
  );
}
