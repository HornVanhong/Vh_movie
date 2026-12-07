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
        <MovieReviewsSection movieId={550} movieTitle="Fight Club" />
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
        <MovieReviewsSection movieId={550} movieTitle="Fight Club" />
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
});
