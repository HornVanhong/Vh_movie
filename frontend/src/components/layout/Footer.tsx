import Image from "next/image";
import Link from "next/link";
import { Film } from "lucide-react";
import { TMDB_ATTRIBUTION_NOTICE } from "@/lib/attribution";
import { APP_NAME } from "@/lib/brand";

export function Footer() {
  return (
    <footer className="border-t border-zinc-800/80 bg-zinc-950 py-10 text-sm text-zinc-400">
      <div className="mx-auto flex max-w-7xl flex-col gap-6 px-4 sm:px-6 md:flex-row md:items-center md:justify-between lg:px-8">
        <div className="space-y-2">
          <div className="flex items-center gap-2 font-semibold text-white">
            <Film className="h-4 w-4 text-red-500" aria-hidden="true" />
            <span>{APP_NAME}</span>
          </div>
          <p className="max-w-md text-xs text-zinc-400 md:max-w-xs lg:max-w-md">
            {TMDB_ATTRIBUTION_NOTICE}
          </p>
        </div>

        <div className="flex flex-col items-start gap-3 sm:flex-row sm:items-center sm:gap-6">
          <div className="flex flex-wrap items-center gap-x-4 gap-y-2 text-xs">
            <Link href="/" className="hover:text-white">
              Home
            </Link>
            <Link href="/discover" className="hover:text-white">
              Discover
            </Link>
            <Link href="/search" className="hover:text-white">
              Search
            </Link>
            <Link href="/help" className="hover:text-white">
              Help
            </Link>
          </div>
          {/* Official TMDB "Alt short (blue)" logo, unmodified, from
              themoviedb.org/about/logos-attribution. Kept smaller than the
              site's own brand mark, as TMDB's logo guidelines require. */}
          <Image
            src="/attribution/tmdb-logo-alt-short-blue.svg"
            alt="TMDB (The Movie Database) logo"
            width={92}
            height={12}
            className="h-3 w-auto"
          />
        </div>
      </div>
    </footer>
  );
}
