import type { Metadata } from "next";
import Link from "next/link";
import { TMDB_ATTRIBUTION_NOTICE } from "@/lib/attribution";
import { APP_NAME } from "@/lib/brand";

export const metadata: Metadata = {
  title: `Help — ${APP_NAME}`,
  description: `How accounts, watchlists and reviews work on ${APP_NAME}.`,
};

const sectionClass = "space-y-2";
const headingClass = "text-xl font-semibold text-white";
const linkClass =
  "rounded text-red-300 underline underline-offset-2 hover:text-red-200 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500";

/** Static help page (FR-029). No forms: support tickets are out of scope (PD-015). */
export default function HelpPage() {
  return (
    <div className="mx-auto max-w-3xl space-y-8 px-4 py-10 text-sm leading-relaxed text-zinc-300 sm:px-6 lg:px-8">
      <h1 className="text-3xl font-bold text-white">Help</h1>

      <section aria-labelledby="help-accounts" className={sectionClass}>
        <h2 id="help-accounts" className={headingClass}>Accounts and sign-in</h2>
        <p>
          <Link href="/register" className={linkClass}>Create an account</Link> with your email address, a display name and
          a password, then <Link href="/login" className={linkClass}>sign in</Link>. You stay signed in on this device until
          you sign out. Other members only ever see your display name, never your email address.
        </p>
        <p>
          If your account is suspended by an administrator, you are signed out and cannot sign in until it is reactivated.
          You can still browse movies as a visitor.
        </p>
      </section>

      <section aria-labelledby="help-watchlist" className={sectionClass}>
        <h2 id="help-watchlist" className={headingClass}>Your watchlist</h2>
        <p>
          Signed-in members can add any movie to a private <Link href="/watchlist" className={linkClass}>watchlist</Link>{" "}
          from its details page, and remove it again at any time. Nobody else can see your watchlist.
        </p>
      </section>

      <section aria-labelledby="help-reviews" className={sectionClass}>
        <h2 id="help-reviews" className={headingClass}>Reviews</h2>
        <p>
          You can rate each movie once, from 1 to 5 stars, with optional notes. You can edit or delete your own review.
          Reviews are public and show your display name.
        </p>
        <p>
          <strong className="text-white">&ldquo;Hidden by moderator&rdquo;</strong> means an administrator has hidden your
          review because it broke the site&rsquo;s rules. Only you can still see it; it no longer counts toward the
          movie&rsquo;s average rating, and it cannot be edited. You may delete it and write a new review.
        </p>
      </section>

      <section aria-labelledby="help-data" className={sectionClass}>
        <h2 id="help-data" className={headingClass}>Where movie data comes from</h2>
        <p>
          Movie titles, posters, cast and trailers come from{" "}
          <a href="https://www.themoviedb.org/" className={linkClass} rel="noopener noreferrer" target="_blank">
            The Movie Database (TMDB)<span className="sr-only"> (opens in a new tab)</span>
          </a>
          . {TMDB_ATTRIBUTION_NOTICE}
        </p>
      </section>

      <section aria-labelledby="help-streaming" className={sectionClass}>
        <h2 id="help-streaming" className={headingClass}>{APP_NAME} does not stream or host movies</h2>
        <p>
          {APP_NAME} is a place to discover movies, keep a watchlist and share reviews. It does not stream, host or link to
          copies of movies. Trailers play from YouTube.
        </p>
      </section>
    </div>
  );
}
