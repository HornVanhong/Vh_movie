# Draft — Written Clarification Request to TMDB (D-3, D-4)

> **Tasks:** CHORE-014, revised in CHORE-016 · **Status:** **Draft for the owner to review and send. The agent has not contacted TMDB and will not.**
> **Send from:** the TMDB account that owns CineVault's API key.
> **Suggested channel:** `sales@themoviedb.org` (listed in TMDB's developer FAQ for commercial-use questions; subject should include "Commercial API Use" and your country). This letter includes a commercial-use classification question (Q7), so it fits there. Other options: the "Get in Touch" page linked from `themoviedb.org/about/logos-attribution` (the agent has not reviewed it), or the TMDB support forums (community, not an official answer).
> **Before sending:** fill in every `[bracketed]` field. Do not include API keys, passwords or user data. Keep a copy of the sent message and file TMDB's reply under `docs/compliance/` (with personal details redacted).

**Revision 2 changes:**
- Questions renumbered Q1–Q8.
- Added backups (Q5), termination scope (Q6), non-commercial and future commercial classification (Q7), and a request for written confirmation (Q8).
- Image question split into download, conversion, caching and serving.

---

**Subject:** Commercial API Use / Terms clarification — [Country] — storage of watchlist data, image delivery, and non-commercial classification ([App name])

Hello TMDB team,

I am the developer of **[App name]**, a movie discovery website that uses the TMDB API. The API key belongs to the TMDB account **[TMDB username]**.
- Public URL: [URL, or "not yet launched"]
- Operator: [individual / organisation name]
- Country: [Country]

The site shows the attribution notice required by §3 of your API Terms of Use (last updated 20 October 2023), together with an approved TMDB logo. Before we launch, we would like your written guidance on the questions below so that we comply with §1.C, §1.D and §2.

**About the project**
- [App name] is currently a **non-commercial portfolio project**.
- It has no fees, subscriptions, advertising, affiliate links, sponsorship or donations.
- It does not resell or redistribute data and does not use TMDB data for AI or machine-learning training.
- Registered users (free) can keep a personal watchlist and write their own ratings and reviews.

**How we store and use TMDB data today**
1. **Watchlists.** When a user saves a movie, we store the TMDB movie ID plus a small display snapshot (title, poster path, release year) in that user's private watchlist. This lets us show the list without one API call per item.
2. **Reviews.** Users write their own ratings and reviews. We store each one with the TMDB movie ID it refers to. No TMDB text or images are stored with reviews.
3. **API responses.** These are cached in server memory for between 2 minutes and 24 hours, and are discarded on restart.
4. **Images.** Our web framework currently downloads poster and backdrop images from `image.tmdb.org`, resizes them and converts them to WebP, stores the converted copies on our server, and serves them from our own domain. **We plan to stop this** and have browsers load your pre-sized images directly from `image.tmdb.org`.
5. **Backups and logs.** Database backups would contain the watchlist data described in (1). Our logs record only TMDB request types and HTTP status codes. Hosting access logs, once deployed, would contain page URLs with movie IDs.

**Questions**

- **Q1 — Movie IDs as references.** Do TMDB movie IDs stored long-term in user-owned records (watchlist entries and user reviews) count as "information obtained through or from TMDB" under the 6-month limit in §1.C? Or may they be kept for as long as the user keeps the record?
- **Q2 — Watchlist snapshots.** May we keep the small display snapshot (title, poster path, release year) in a user's watchlist if we refresh it from the API at least every 30 days? Does a refresh restart the 6-month period?
- **Q3 — Retention limit.** If snapshots are allowed, what is the maximum retention you accept for this data without a refresh? We plan to delete snapshot fields that have not been refreshed within 150 days. If snapshots are not allowed, please confirm that we should store only IDs and fetch display data from the API when needed.
- **Q4 — Images.** Please confirm which of the following are permitted:
  - (a) downloading TMDB images to our server;
  - (b) resizing or converting them to another format;
  - (c) caching the converted copies on our server or hosting platform, and for how long;
  - (d) serving them from our own domain.
  
  If none are permitted, we will load images only directly from `image.tmdb.org`, as planned. Is direct loading of your pre-sized images (for example `/t/p/w342/...`) the method you prefer?
- **Q5 — Backups.** Do database backups that contain watchlist snapshots count as caching under §1.C? Is a maximum backup retention of 150 days acceptable?
- **Q6 — Termination.** If our API access ends, does the purge required by §1.D apply to TMDB movie IDs stored in user-written reviews and watchlists, or only to TMDB content such as titles, images and descriptions?
- **Q7 — Commercial classification.** Given the description above, do you agree that [App name] is **non-commercial** use under §2? If we later consider any of the following, which would require a written commercial agreement:
  - (a) display advertising;
  - (b) paid subscriptions or premium features;
  - (c) affiliate or referral links to streaming or retail services;
  - (d) donations or sponsorship;
  - (e) a recommendation or chatbot feature that uses TMDB data?
  
  We will not introduce any of these without your written confirmation.
- **Q8 — Written record.** May we keep your reply as our written confirmation of these points?

Thank you for your time. We will change our implementation to follow your guidance.

Kind regards,
[Owner name]
[Role / organisation, if applicable]
[Contact email]

---

## How the answers map to CineVault work

| Answer | Decides |
|--------|---------|
| Q1 | R3 in `TMDB-RETENTION-REMEDIATION-PLAN.md` (IDs as durable references) |
| Q2, Q3 | R4 thresholds, or switch to option W-B (IDs only) |
| Q4 | Confirms R1 (direct image loading) |
| Q5 | R5 backup retention |
| Q6 | R6 termination runbook, step 3 |
| Q7 | OQ-FRD-012 / `TMDB-COMMERCIAL-USE-QUESTIONS.md` |
| Q8 | Correspondence log in `TMDB-COMPLIANCE.md` §4 |
