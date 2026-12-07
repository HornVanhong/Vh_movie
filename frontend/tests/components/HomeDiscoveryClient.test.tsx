import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { HomeDiscoveryClient } from "@/components/movies/HomeDiscoveryClient";
import type { PagedResponse } from "@/types/api";
import type { MovieSummaryDto } from "@/types/movie";

function makePage(title: string, id: number): PagedResponse<MovieSummaryDto> {
  return {
    items: [
      {
        tmdbMovieId: id,
        title,
        overview: `${title} overview`,
        posterPath: `/poster-${id}.jpg`,
        backdropPath: `/backdrop-${id}.jpg`,
        releaseDate: "2025-05-01",
        voteAverage: 8.1,
        genreIds: [28],
      },
    ],
    page: 1,
    size: 1,
    totalItems: 1,
    totalPages: 1,
  };
}

describe("HomeDiscoveryClient (TC-011)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it("shows loading skeletons and then renders Hero + 4 collections", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn((input: string | URL) => {
        const url = String(input);
        if (url.includes("/trending")) {
          return Promise.resolve(
            new Response(JSON.stringify(makePage("Trending Hit", 1)), { status: 200 })
          );
        }
        if (url.includes("/popular")) {
          return Promise.resolve(
            new Response(JSON.stringify(makePage("Popular Hit", 2)), { status: 200 })
          );
        }
        if (url.includes("/top-rated")) {
          return Promise.resolve(
            new Response(JSON.stringify(makePage("Top Rated Classic", 3)), { status: 200 })
          );
        }
        return Promise.resolve(
          new Response(JSON.stringify(makePage("Upcoming Preview", 4)), { status: 200 })
        );
      })
    );

    render(<HomeDiscoveryClient />);

    expect(screen.getByLabelText("Featured movie loading")).toBeInTheDocument();
    expect(screen.getByLabelText("Loading Trending This Week")).toBeInTheDocument();

    expect(
      await screen.findByRole("heading", { name: "Trending Hit", level: 1 })
    ).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Trending This Week" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Popular Movies" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Top Rated" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Upcoming Releases" })).toBeInTheDocument();
    expect(screen.getByText("Popular Hit")).toBeInTheDocument();
    expect(screen.getByText("Top Rated Classic")).toBeInTheDocument();
    expect(screen.getByText("Upcoming Preview")).toBeInTheDocument();
  });

  it("renders empty state when a collection returns zero items", async () => {
    const emptyPage: PagedResponse<MovieSummaryDto> = {
      items: [],
      page: 1,
      size: 0,
      totalItems: 0,
      totalPages: 0,
    };

    vi.stubGlobal(
      "fetch",
      vi.fn(() =>
        Promise.resolve(new Response(JSON.stringify(emptyPage), { status: 200 }))
      )
    );

    render(<HomeDiscoveryClient />);

    expect(
      await screen.findByText("No movies available in Trending This Week right now.")
    ).toBeInTheDocument();
  });

  it("renders recoverable error state and retries successfully", async () => {
    let popularCalls = 0;

    vi.stubGlobal(
      "fetch",
      vi.fn((input: string | URL) => {
        const url = String(input);
        if (url.includes("/popular")) {
          popularCalls += 1;
          if (popularCalls === 1) {
            return Promise.resolve(
              new Response(
                JSON.stringify({ message: "Movie catalogue temporarily unavailable" }),
                { status: 502 }
              )
            );
          }
          return Promise.resolve(
            new Response(JSON.stringify(makePage("Recovered Popular", 20)), {
              status: 200,
            })
          );
        }
        return Promise.resolve(
          new Response(JSON.stringify(makePage("Standard Film", 10)), { status: 200 })
        );
      })
    );

    render(<HomeDiscoveryClient />);

    expect(await screen.findByText("Could not load Popular Movies")).toBeInTheDocument();
    const retryButton = screen.getByRole("button", { name: /Retry/i });
    fireEvent.click(retryButton);

    await waitFor(() => {
      expect(screen.getByText("Recovered Popular")).toBeInTheDocument();
    });
  });
});
