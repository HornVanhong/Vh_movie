import Link from "next/link";
import { Film } from "lucide-react";

/** Shared "Movie not found" state for TMDB and VH Movie catalogue detail pages. */
export function MovieNotFound() {
  return (
    <div className="mx-auto flex max-w-xl flex-col items-center justify-center px-4 py-24 text-center">
      <Film className="h-12 w-12 text-zinc-600" aria-hidden="true" />
      <p className="mt-4 text-xs font-semibold uppercase tracking-widest text-red-500">
        404 · Not Found
      </p>
      <h1 className="mt-2 text-3xl font-bold text-white">Movie not found</h1>
      <p className="mt-2 text-sm text-zinc-400">
        We could not find a movie matching this identifier.
      </p>
      <div className="mt-6 flex flex-wrap justify-center gap-3">
        <Link
          href="/discover"
          className="inline-flex h-10 items-center rounded-lg bg-red-600 px-5 text-sm font-semibold text-white hover:bg-red-700"
        >
          Browse Catalogue
        </Link>
        <Link
          href="/"
          className="inline-flex h-10 items-center rounded-lg border border-zinc-700 px-5 text-sm font-semibold text-zinc-200 hover:bg-zinc-900"
        >
          Return Home
        </Link>
      </div>
    </div>
  );
}
