# Draft — Written Clarification Request to TMDB (D-3)

> **Task:** CHORE-014 · **Status:** **Draft for the owner to review and send.** The agent has not contacted TMDB.
> **Send from:** the TMDB account that owns CineVault's API key.
> **Channel:** TMDB's developer FAQ gives no general licensing or terms contact. Options:
> - the "Get in Touch" page linked from `themoviedb.org/about/logos-attribution` (not reviewed by the agent);
> - the TMDB support forums (community, not official);
> - `sales@themoviedb.org`, listed in the FAQ for commercial API questions. If D-4 is answered at the same time, this request and the commercial-use questions can go in one email.
>
> Fill in the `[bracketed]` fields. Do not include secrets or API keys.

---

**Subject:** API Terms §1.C caching question — user watchlist metadata and image delivery ([App name], API key account: [TMDB username])

Hello TMDB team,

I run **[App name]** ([public URL, or "not yet public"]), a [non-commercial portfolio] movie discovery website that uses the TMDB API under the API Terms of Use (last updated 20 October 2023). The site shows the required attribution notice and an approved TMDB logo. We want to confirm that our data storage follows §1.C ("Cache, for longer than 6 months, any information obtained through or from TMDB or the TMDB APIs") before we launch.

How we currently store data:

1. **User watchlists.** When a signed-in user saves a movie, we store the TMDB movie ID and a small display snapshot (title, poster path, release year) in that user's private watchlist, so the list can be shown without calling the API for every item.
2. **User reviews.** Users write their own ratings and reviews. We store each one with the TMDB movie ID it refers to. No TMDB text or images are stored with reviews.
3. **API responses.** These are cached in server memory for between 2 minutes and 24 hours.
4. **Images.** These are currently resized by our web framework and served from our own domain. We plan to change this so browsers load images directly from `image.tmdb.org`.

Our questions:

- **Q1.** Do TMDB movie IDs stored in user-owned records (a watchlist entry or a user's review) count as "information obtained through or from TMDB" under the 6-month limit?
- **Q2.** May we keep the small watchlist display snapshot (title, poster path, release year) for longer than 6 months if we refresh it from the API regularly (for example every 30 days)? Does a refresh restart the 6-month period? If not, what retention would you accept for this data?
- **Q3.** Is server-side image resizing or format conversion with short-term caching on our domain acceptable, or should images always load directly from `image.tmdb.org`? We plan to switch to direct loading unless you advise otherwise.
- **Q4.** If our API access ends, does the purge required by §1.D also apply to TMDB movie IDs stored in user-written reviews?

Thank you for your help. We will change our implementation to match your guidance.

Kind regards,
[Owner name]
[Role / organisation, if applicable]
[Contact email]

---

## After sending

- Record the date sent and the channel in `TMDB-COMPLIANCE.md` §4.
- File TMDB's written reply under `docs/compliance/` (redact personal details), and link it from OQ-FRD-011.
