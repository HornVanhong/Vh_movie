import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { DiscoverClient } from "@/components/movies/DiscoverClient";

const replaceMock = vi.fn();
let currentSearchParams = new URLSearchParams();

vi.mock("next/navigation", () => ({
  useRouter: () => ({ replace: replaceMock, push: vi.fn() }),
  useSearchParams: () => currentSearchParams,
}));

describe("DiscoverClient (SPEC-002 / FR-012)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    replaceMock.mockReset();
    currentSearchParams = new URLSearchParams();
  });

  it("loads genres, filters by genre & sortBy, and clears filters", async () => {
    const fetchMock = vi.fn((input: string | URL) => {
      const url = String(input);
      if (url.includes("/movies/genres")) {
        return Promise.resolve(
          new Response(
            JSON.stringify([
              { id: 28, name: "Action" },
              { id: 18, name: "Drama" },
            ]),
            { status: 200 }
          )
        );
      }
      const title = url.includes("genreId=28") ? "Action Blockbuster" : "Default Film";
      return Promise.resolve(
        new Response(
          JSON.stringify({
            items: [
              {
                tmdbMovieId: 10,
                title,
                overview: null,
                posterPath: null,
                backdropPath: null,
                releaseDate: "2024-06-01",
                voteAverage: 8.0,
                genreIds: [28],
              },
            ],
            page: 1,
            size: 1,
            totalItems: 1,
            totalPages: 1,
          }),
          { status: 200 }
        )
      );
    });
    vi.stubGlobal("fetch", fetchMock);

    render(<DiscoverClient />);

    expect(await screen.findByText("Default Film")).toBeInTheDocument();
    const actionChip = await screen.findByRole("button", { name: "Action" });
    fireEvent.click(actionChip);

    expect(await screen.findByText("Action Blockbuster")).toBeInTheDocument();

    const sortSelect = screen.getByLabelText("Sort movies by");
    fireEvent.change(sortSelect, { target: { value: "vote_average.desc" } });

    await waitFor(() => {
      expect(
        fetchMock.mock.calls.some(([u]) => String(u).includes("sortBy=vote_average.desc"))
      ).toBe(true);
    });

    fireEvent.click(screen.getByRole("button", { name: /Clear filters/i }));
    expect(await screen.findByText("Default Film")).toBeInTheDocument();
  });
});
