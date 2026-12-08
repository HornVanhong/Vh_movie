import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { SearchClient } from "@/components/movies/SearchClient";

const replaceMock = vi.fn();
let currentSearchParams = new URLSearchParams();

vi.mock("next/navigation", () => ({
  useRouter: () => ({ replace: replaceMock, push: vi.fn() }),
  useSearchParams: () => currentSearchParams,
}));

describe("SearchClient (SPEC-002 / TC-013)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    replaceMock.mockReset();
    currentSearchParams = new URLSearchParams();
  });

  it("debounces input, fetches results, and handles pagination", async () => {
    const fetchMock = vi.fn((input: string | URL) => {
      const url = String(input);
      if (url.includes("page=2")) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              items: [
                {
                  tmdbMovieId: 2,
                  title: "Dune Page 2",
                  overview: null,
                  posterPath: null,
                  backdropPath: null,
                  releaseDate: "2024-01-01",
                  voteAverage: 8.1,
                  genreIds: [],
                },
              ],
              page: 2,
              size: 1,
              totalItems: 2,
              totalPages: 2,
            }),
            { status: 200 }
          )
        );
      }
      return Promise.resolve(
        new Response(
          JSON.stringify({
            items: [
              {
                tmdbMovieId: 1,
                title: "Dune",
                overview: "Desert planet",
                posterPath: null,
                backdropPath: null,
                releaseDate: "2021-10-22",
                voteAverage: 7.9,
                genreIds: [],
              },
            ],
            page: 1,
            size: 1,
            totalItems: 2,
            totalPages: 2,
          }),
          { status: 200 }
        )
      );
    });
    vi.stubGlobal("fetch", fetchMock);

    render(<SearchClient />);

    const input = screen.getByLabelText("Movie title search");
    fireEvent.change(input, { target: { value: "Dune" } });

    expect(await screen.findByText("Dune")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Next page" }));
    expect(await screen.findByText("Dune Page 2")).toBeInTheDocument();
  });

  it("renders empty state and recoverable error retry", async () => {
    currentSearchParams = new URLSearchParams("query=UnknownFilm");
    let calls = 0;

    vi.stubGlobal(
      "fetch",
      vi.fn((input: string | URL) => {
        // The "From VH Movie" block (SPEC-007) makes its own request; answer it with no matches.
        if (String(input).includes("/catalogue/")) {
          return Promise.resolve(new Response(JSON.stringify({ results: [] }), { status: 200 }));
        }
        calls += 1;
        if (calls === 1) {
          return Promise.resolve(
            new Response(
              JSON.stringify({ message: "Movie catalogue temporarily unavailable" }),
              { status: 502 }
            )
          );
        }
        return Promise.resolve(
          new Response(
            JSON.stringify({
              items: [],
              page: 1,
              size: 0,
              totalItems: 0,
              totalPages: 0,
            }),
            { status: 200 }
          )
        );
      })
    );

    render(<SearchClient />);

    expect(await screen.findByText("Search failed")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: /Retry/i }));

    await waitFor(() => {
      expect(
        screen.getByText(/No movies found for/i)
      ).toBeInTheDocument();
    });
  });
});
