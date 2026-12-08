import { fireEvent, render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MovieReviewsSection } from "@/components/reviews/MovieReviewsSection";
import { AuthProvider } from "@/context/auth-context";

describe("MovieReviewsSection (SPEC-005)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    Object.defineProperty(document, "cookie", {
      writable: true,
      value: "XSRF-TOKEN=vitest-csrf-token",
    });
  });

  it("renders public reviews and sign-in CTA cleanly for guest visitors", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn((input: string | URL) => {
        const url = String(input);
        if (url.includes("/users/me") || url.includes("/auth/refresh")) {
          return Promise.resolve(new Response(null, { status: 401 }));
        }
        if (url.includes("/movies/550/reviews")) {
          return Promise.resolve(
            new Response(
              JSON.stringify({
                averageRating: 4.5,
                reviewCount: 2,
                reviews: {
                  items: [
                    {
                      id: "r1",
                      tmdbMovieId: 550,
                      authorDisplayName: "CineFan",
                      rating: 5,
                      content: "Unforgettable twist.",
                      createdAt: "2026-12-07T00:00:00Z",
                      updatedAt: "2026-12-07T00:00:00Z",
                      isOwner: false,
                    },
                  ],
                  page: 1,
                  size: 10,
                  totalItems: 2,
                  totalPages: 1,
                },
              }),
              { status: 200 }
            )
          );
        }
        return Promise.resolve(new Response(null, { status: 204 }));
      })
    );

    render(
      <AuthProvider>
        <MovieReviewsSection movie={{ source: "TMDB", id: 550 }} movieTitle="Fight Club" />
      </AuthProvider>
    );

    expect(await screen.findByText("4.5 / 5")).toBeInTheDocument();
    expect(screen.getByText("CineFan")).toBeInTheDocument();
    expect(screen.getByText("Unforgettable twist.")).toBeInTheDocument();
    expect(
      screen.getByRole("link", { name: /Sign in to write a review/i })
    ).toHaveAttribute("href", "/login?next=%2Fmovies%2F550");
    expect(screen.queryByRole("button", { name: /^Edit$/i })).not.toBeInTheDocument();
  });

  it("validates rating and supports create, edit, and delete for authenticated user", async () => {
    let reviews: Array<{
      id: string;
      tmdbMovieId: number;
      authorDisplayName: string;
      rating: number;
      content: string | null;
      createdAt: string;
      updatedAt: string;
      isOwner: boolean;
    }> = [];

    vi.stubGlobal(
      "fetch",
      vi.fn((input: string | URL, init?: RequestInit) => {
        const url = String(input);
        const method = (init?.method ?? "GET").toUpperCase();

        if (url.endsWith("/users/me")) {
          return Promise.resolve(
            new Response(
              JSON.stringify({
                id: "u1",
                email: "alice@example.com",
                displayName: "Alice",
                role: "USER",
              }),
              { status: 200 }
            )
          );
        }
        if (url.includes("/movies/550/reviews") && method === "GET") {
          const avg =
            reviews.length > 0
              ? reviews.reduce((s, r) => s + r.rating, 0) / reviews.length
              : null;
          return Promise.resolve(
            new Response(
              JSON.stringify({
                averageRating: avg,
                reviewCount: reviews.length,
                reviews: {
                  items: reviews,
                  page: 1,
                  size: 10,
                  totalItems: reviews.length,
                  totalPages: reviews.length > 0 ? 1 : 0,
                },
              }),
              { status: 200 }
            )
          );
        }
        if (url.endsWith("/movies/550/reviews") && method === "POST") {
          const parsed = JSON.parse(String(init?.body ?? "{}"));
          const created = {
            id: "rev-1",
            tmdbMovieId: 550,
            authorDisplayName: "Alice",
            rating: parsed.rating,
            content: parsed.content,
            createdAt: "2026-12-07T00:00:00Z",
            updatedAt: "2026-12-07T00:00:00Z",
            isOwner: true,
          };
          reviews = [created];
          return Promise.resolve(new Response(JSON.stringify(created), { status: 201 }));
        }
        if (url.endsWith("/reviews/rev-1") && method === "PATCH") {
          const parsed = JSON.parse(String(init?.body ?? "{}"));
          reviews = reviews.map((r) => ({
            ...r,
            rating: parsed.rating ?? r.rating,
            content: parsed.content !== undefined ? parsed.content : r.content,
            updatedAt: "2026-12-07T01:00:00Z",
          }));
          return Promise.resolve(new Response(JSON.stringify(reviews[0]), { status: 200 }));
        }
        if (url.endsWith("/reviews/rev-1") && method === "DELETE") {
          reviews = [];
          return Promise.resolve(new Response(null, { status: 204 }));
        }
        return Promise.resolve(new Response(null, { status: 204 }));
      })
    );

    render(
      <AuthProvider>
        <MovieReviewsSection movie={{ source: "TMDB", id: 550 }} movieTitle="Fight Club" />
      </AuthProvider>
    );

    const submitBtn = await screen.findByRole("button", { name: /Submit Review/i });
    fireEvent.click(submitBtn);
    expect(
      await screen.findByText("Please select a rating between 1 and 5 stars.")
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole("radio", { name: "5 stars" }));
    fireEvent.change(screen.getByLabelText(/Review notes/i), {
      target: { value: "Brilliant pacing." },
    });
    fireEvent.click(submitBtn);

    expect(await screen.findByText("Your review")).toBeInTheDocument();
    expect(screen.getByText("5.0 / 5")).toBeInTheDocument();
    expect(screen.getByText("Brilliant pacing.")).toBeInTheDocument();

    // Edit flow
    fireEvent.click(screen.getByRole("button", { name: /^Edit$/i }));
    fireEvent.click(screen.getByRole("radio", { name: "4 stars" }));
    fireEvent.change(screen.getByLabelText("Edit review notes"), {
      target: { value: "Revised thoughts." },
    });
    fireEvent.click(screen.getByRole("button", { name: /Save Changes/i }));

    expect(await screen.findByText("(Edited)")).toBeInTheDocument();
    expect(screen.getByText("4.0 / 5")).toBeInTheDocument();
    expect(screen.getByText("Revised thoughts.")).toBeInTheDocument();

    // Delete flow with confirmation
    fireEvent.click(screen.getByRole("button", { name: /^Delete$/i }));
    fireEvent.click(screen.getByRole("button", { name: /Confirm Delete/i }));

    expect(await screen.findByText(/No reviews yet\./i)).toBeInTheDocument();
  });

  describe("hidden by moderator (TC-098, FR-026, FR-011)", () => {
    const me = { id: "u1", email: "alice@example.com", displayName: "Alice", role: "USER" };
    const base = {
      tmdbMovieId: 550,
      rating: 2,
      createdAt: "2026-12-07T00:00:00Z",
      updatedAt: "2026-12-07T00:00:00Z",
    };
    const reviewsResponse = (ownHidden: boolean) => ({
      averageRating: 4,
      reviewCount: 1,
      reviews: {
        items: [
          { ...base, id: "own", authorDisplayName: "Alice", content: "My take", isOwner: true, hiddenByModerator: ownHidden },
          { ...base, id: "other", authorDisplayName: "Bob", rating: 4, content: "Good", isOwner: false, hiddenByModerator: false },
        ],
        page: 1,
        size: 10,
        totalItems: 2,
        totalPages: 1,
      },
    });

    function stub(ownHidden: () => boolean, onPatch?: () => Response) {
      vi.stubGlobal(
        "fetch",
        vi.fn((input: string | URL, init?: RequestInit) => {
          const url = String(input);
          const method = (init?.method ?? "GET").toUpperCase();
          if (url.endsWith("/users/me")) return Promise.resolve(new Response(JSON.stringify(me), { status: 200 }));
          if (url.includes("/movies/550/reviews")) {
            return Promise.resolve(new Response(JSON.stringify(reviewsResponse(ownHidden())), { status: 200 }));
          }
          if (url.endsWith("/reviews/own") && method === "PATCH" && onPatch) return Promise.resolve(onPatch());
          return Promise.resolve(new Response(null, { status: 204 }));
        })
      );
    }

    it("shows the badge and help text, hides Edit, keeps Delete, and uses reviewCount", async () => {
      stub(() => true);
      render(
        <AuthProvider>
          <MovieReviewsSection movie={{ source: "TMDB", id: 550 }} movieTitle="Fight Club" />
        </AuthProvider>
      );
      const own = (await screen.findByText("My take")).closest("article")!;
      expect(own).toHaveTextContent("Hidden by moderator");
      expect(own).toHaveTextContent("Only you can see this review.");
      expect(own.querySelector("button")?.textContent).toMatch(/Delete/);
      expect(screen.queryByRole("button", { name: /^Edit$/ })).not.toBeInTheDocument();
      expect(screen.getByRole("button", { name: /^Delete$/ })).toBeInTheDocument();
      expect(screen.getByText("· 1 review")).toBeInTheDocument();
      expect(screen.getByText("Bob").closest("article")).not.toHaveTextContent("Hidden by moderator");
      expect(screen.queryByRole("button", { name: /Submit Review/ })).not.toBeInTheDocument();
    });

    it("leaves edit mode with a clear message when the save returns 409 REVIEW_HIDDEN", async () => {
      let hidden = false;
      stub(
        () => hidden,
        () => {
          hidden = true;
          return new Response(
            JSON.stringify({ status: 409, code: "REVIEW_HIDDEN", message: "This review was hidden by a moderator and cannot be edited" }),
            { status: 409 }
          );
        }
      );
      render(
        <AuthProvider>
          <MovieReviewsSection movie={{ source: "TMDB", id: 550 }} movieTitle="Fight Club" />
        </AuthProvider>
      );
      fireEvent.click(await screen.findByRole("button", { name: /^Edit$/ }));
      fireEvent.click(screen.getByRole("button", { name: /Save Changes/ }));
      expect(await screen.findByRole("alert")).toHaveTextContent(
        "This review was hidden by a moderator and can no longer be edited. You can still delete it."
      );
      expect(screen.queryByRole("button", { name: /Save Changes/ })).not.toBeInTheDocument();
      expect(await screen.findByText("Hidden by moderator")).toBeInTheDocument();
    });
  });
});
