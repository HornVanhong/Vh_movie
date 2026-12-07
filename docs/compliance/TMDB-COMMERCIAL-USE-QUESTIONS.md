# TMDB Commercial-Use Restriction and Confirmation Questions (D-4)

> **Task:** CHORE-015 · **Owner decision:** D-4 (2026-12-07) · **Open question:** OQ-FRD-012
> **Status:** **No commercial authorization is assumed.** CineVault must not add any of the revenue features listed in §2a until this is resolved.
> **Current classification (CHORE-016):** **Non-commercial portfolio project — pending TMDB confirmation** (clarification letter Q7). This is CineVault's own working classification, not TMDB's determination. TMDB decides "at the time that you apply".

## 1. What TMDB's rules say

Source: TMDB API Terms of Use §2 (last updated 2023-10-20) and the developer FAQ, read on 2026-12-07. The quotes are short extracts; read the full §2 before deciding.

- **Definition (§2.A):** "Selling, leasing, or sublicensing the TMDB APIs, access to the TMDB APIs, or TMDB Content, or deriving revenues from the use or provision of TMDB … for commercial or monetary gain, directly or indirectly" is commercial use.
- **§2.A examples:**
  - "Charging users a fee" for an application integrated with TMDB.
  - Selling an application that uses TMDB.
  - Use with a "'destination' website, search engine, or interactive query-response system (including large language model … Chatbots)" and use "for driving traffic or generating revenue … (including from advertising displayed …)".
  - "Operating a website that generates revenue through charging users for access to content, or through recommend content …".
  - "Training or validating a machine learning or artificial intelligence system … using TMDB content".
- **Requirement:** commercial use needs "a written agreement with TMDB that expressly permits Your commercial use". Commercial use without one is "a material breach".
- **Who decides:** TMDB decides whether use is commercial "at the time that you apply", and may monitor use afterwards.
- **FAQ test:** a project is commercial "if the primary purpose is to create revenue for the benefit of the owner".
- **FAQ contact:** `sales@themoviedb.org` (subject "Commercial API Use"; include your country), and `https://www.themoviedb.org/api-for-business`.

## 2. CineVault today (facts)

| Item | Finding |
|------|---------|
| Stated purpose | BRD: "a full-stack portfolio application". OQ-BR-005 approved TMDB "for portfolio/discovery usage". |
| Revenue features in code | None found. No payments, subscriptions, ads, affiliate links, sponsorship or paid tiers (search of `frontend/src`, `backend/src/main`, `package.json`, `pom.xml` on 2026-12-07). |
| AI / LLM use of TMDB data | None. No LLM, chatbot, or model training code. |
| Users | Public visitors and registered users (free) |

These facts suggest non-commercial use, but **TMDB decides**, and the intended *future* use matters more than today's code.

## 2a. Current functionality vs possible future features

This is documentation only. None of the "future" items are approved, planned for implementation, or to be built. The rule is to stop and ask before any of them is proposed.

### Current (implemented, verified)

| Feature | TMDB data used | Revenue or AI? | Assessment |
|---------|----------------|----------------|------------|
| Browse collections, search, discover, movie details, cast, trailers (YouTube embeds) | Yes (live API through the backend; short in-memory cache) | No | Non-commercial use, pending confirmation |
| Free registration, sign-in, account page | No | No | — |
| Personal watchlist | IDs plus a snapshot (see D-3) | No | Non-commercial; retention handled under D-3 |
| User ratings and reviews | Movie ID only | No | Non-commercial |
| Footer attribution plus logo | — | No | Required by Terms §3 |

### Possible future features (none approved)

| Feature | Where mentioned | TMDB Terms impact | Needs |
|---------|-----------------|-------------------|-------|
| Display advertising (any, including hosting-provider ads) | Not in requirements | §2.A "generating revenue … (including from advertising displayed …)" | **Commercial agreement** |
| Paid subscriptions or premium features | PRD §5 Non-Goals ("Payment/subscription processing") | §2.A "Charging users a fee" | **Commercial agreement** |
| Affiliate or referral links (streaming, retail) | Not in requirements | §2.A "deriving revenues … directly or indirectly" | **Commercial agreement** |
| Donations or sponsorship tied to the site | Not in requirements | Indirect revenue; TMDB decides | **Written confirmation from TMDB first** |
| Personalized recommendations, **ML-based** | BRD "Potential later scope"; PRD Non-Goal for MVP | §2.A "Training or validating a machine learning or artificial intelligence system … using TMDB content" | **Commercial agreement** (and possibly not permitted at all) |
| Recommendations, rule-based (for example same genre via the API) | BRD "Potential later scope" | Not a listed commercial example if the site stays free | **Written confirmation recommended** |
| Chatbot or AI assistant answering with TMDB data | Not in requirements | §2.A "interactive query-response system (including large language model … Chatbots)" | **Commercial agreement** |
| Public user profiles and social sharing | BRD "Potential later scope" | Not commercial by itself; shared pages must keep attribution | Attribution review only, unless combined with revenue |
| OAuth login, localization, admin/moderation dashboard | BRD/PRD post-MVP | No TMDB commercial impact | None for TMDB (normal CR process) |
| Data export or a public CineVault API exposing TMDB data | Not in requirements | §2.A "Selling, leasing, or sublicensing … TMDB Content"; §1.C | **Not permitted without written agreement** |

## 3. Questions for the owner (intended use)

The answers decide whether to contact TMDB before launch.

1. **Operator.** Who will operate the public site: an individual, an educational programme, or a company or organisation? Is it run on behalf of an employer or a training centre whose activities earn revenue?
2. **Purpose.** Is the only purpose to showcase skills (portfolio/demo), or is CineVault intended to become a product with real users?
3. **Advertising.** Will the site show any ads, now or later, including free-tier hosting ads or "sponsored" placements?
4. **Fees.** Will any feature ever be paid (premium accounts, subscriptions, paid API access)?
5. **Affiliate or referral links.** Will links to streaming or retail services earn commission or referral credit?
6. **Donations and sponsorship.** Will there be donation buttons, sponsors, or grants tied to the site?
7. **Traffic generation.** Is the site meant to drive traffic to another revenue-earning site or business (§2.A "driving traffic or generating revenue")?
8. **Data reuse.** Will TMDB data be exported, resold, offered through CineVault's own API to third parties, or used to train or evaluate AI or ML models?
9. **AI features.** Are any chatbot or recommendation-assistant features planned that would answer questions using TMDB data (named in §2.A)?
10. **Scale.** What traffic do you expect, and what country will you operate from (the FAQ asks for country)?

## 4. Decision guide

| If the answers are… | Then |
|---------------------|------|
| All of Q3–Q9 are "no", and the operator is an individual showcasing skills | Probably non-commercial under the FAQ test. **Still recommended:** ask TMDB for confirmation in writing; this can go in the same message as the D-3 clarification. Keep the record under `docs/compliance/`. |
| Any of Q3–Q9 is "yes or maybe", or a company or organisation operates the site for revenue | **Treat as commercial.** Contact `sales@themoviedb.org` ("Commercial API Use", with your country) or apply through `themoviedb.org/api-for-business`, and **do not launch** those features before a written agreement. |
| Unsure | Ask TMDB before launch. Do not assume. |

## 5. Suggested questions to TMDB (if confirmation is sought)

> These are now included as **Q7** in `TMDB-CLARIFICATION-REQUEST-DRAFT.md` (revision 2), so the owner can send a single message.

- "CineVault is a free, ad-free movie discovery website built and run by [individual/organisation] as a [portfolio project]. It has no fees, ads, affiliate links, sponsorship, data resale or AI training. Does this count as non-commercial use under §2, given the 'directly or indirectly' wording?"
- "If we later add [specific feature from Q3–Q9], which would require a commercial agreement, and what is the process?"

## 6. Guard rails until resolved

- No revenue, ad, affiliate, paid or AI feature that uses TMDB data may be proposed or built without the owner confirming the TMDB position in writing. Any such request must reference OQ-FRD-012.
- This is consistent with AGENTS.md "TMDB and Content Rules" and BRD §Regulatory ("Review TMDB API terms … commercial-use conditions before release").

## 7. Owner decision

| Field | Value |
|-------|-------|
| Answers to §3 | |
| Contact TMDB? | ☐ Yes, confirm non-commercial ☐ Yes, request commercial agreement ☐ Not needed (state reason) |
| Decided by / date | |
