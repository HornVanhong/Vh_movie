import Link from "next/link";
import { Clapperboard, Compass, HeartHandshake, Sparkles } from "lucide-react";

async function checkBackendHealth(): Promise<"UP" | "UNAVAILABLE"> {
  const backendOrigin =
    process.env.BACKEND_INTERNAL_URL?.replace(/\/$/, "") ?? "http://localhost:8080";
  try {
    const res = await fetch(`${backendOrigin}/api/v1/health`, {
      cache: "no-store",
      signal: AbortSignal.timeout(2000),
    });
    return res.ok ? "UP" : "UNAVAILABLE";
  } catch {
    return "UNAVAILABLE";
  }
}

export default async function HomePage() {
  const health = await checkBackendHealth();

  return (
    <div className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8">
      <section className="relative overflow-hidden rounded-2xl border border-zinc-800 bg-gradient-to-br from-zinc-900 via-[#111114] to-zinc-950 p-8 sm:p-12">
        <div className="max-w-2xl space-y-6">
          <div className="inline-flex items-center gap-2 rounded-full border border-red-500/30 bg-red-500/10 px-3 py-1 text-xs font-medium text-red-400">
            <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Movie Discovery Platform</span>
          </div>
          <h1 className="text-3xl font-bold tracking-tight text-white sm:text-5xl">
            Discover films worth watching.
          </h1>
          <p className="text-base leading-relaxed text-zinc-300 sm:text-lg">
            Browse curated collections, search by title or genre, explore cast and trailers,
            save your personal watchlist, and share 1–5 star reviews.
          </p>
          <div className="flex flex-wrap items-center gap-4">
            <Link
              href="/discover"
              className="inline-flex h-11 items-center rounded-lg bg-red-600 px-6 text-sm font-semibold text-white transition-colors hover:bg-red-700"
            >
              Browse Catalogue
            </Link>
            <span className="inline-flex items-center gap-2 rounded-lg border border-zinc-800 bg-zinc-900/90 px-3.5 py-2 text-xs text-zinc-300">
              <span
                className={`h-2 w-2 rounded-full ${
                  health === "UP" ? "bg-emerald-400" : "bg-amber-400"
                }`}
                aria-hidden="true"
              />
              API Status: {health}
            </span>
          </div>
        </div>
      </section>

      <section className="mt-10 grid gap-6 sm:grid-cols-3">
        <div className="rounded-xl border border-zinc-800 bg-zinc-900/60 p-6">
          <Clapperboard className="h-6 w-6 text-red-500" aria-hidden="true" />
          <h2 className="mt-4 text-base font-semibold text-white">Curated Collections</h2>
          <p className="mt-1 text-sm text-zinc-400">
            Trending, Popular, Top Rated, and Upcoming collections arriving in Phase 4–5.
          </p>
        </div>
        <div className="rounded-xl border border-zinc-800 bg-zinc-900/60 p-6">
          <Compass className="h-6 w-6 text-red-500" aria-hidden="true" />
          <h2 className="mt-4 text-base font-semibold text-white">Genre & Title Search</h2>
          <p className="mt-1 text-sm text-zinc-400">
            Filter by genre, release year, and sorting options arriving in Phase 6.
          </p>
        </div>
        <div className="rounded-xl border border-zinc-800 bg-zinc-900/60 p-6">
          <HeartHandshake className="h-6 w-6 text-red-500" aria-hidden="true" />
          <h2 className="mt-4 text-base font-semibold text-white">Watchlist & Reviews</h2>
          <p className="mt-1 text-sm text-zinc-400">
            Secure cookie sessions, personal watchlists, and 1–5 star reviews in Phase 7–8.
          </p>
        </div>
      </section>
    </div>
  );
}
