import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { WatchlistButton } from "@/components/watchlist/WatchlistButton";
import { WatchlistClient } from "@/components/watchlist/WatchlistClient";
import { AuthProvider } from "@/context/auth-context";

const pushMock = vi.fn();
const replaceMock = vi.fn();

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: pushMock, replace: replaceMock }),
}));

describe("Watchlist Components (SPEC-004)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    pushMock.mockReset();
    replaceMock.mockReset();
    Object.defineProperty(document, "cookie", {
      writable: true,
      value: "XSRF-TOKEN=vitest-csrf-token",
    });
  });

  it("redirects anonymous user when clicking WatchlistButton and toggles for signed-in user", async () => {
    let authenticated = false;
    let inWatchlist = false;

    vi.stubGlobal(
      "fetch",
      vi.fn((input: string | URL, init?: RequestInit) => {
        const url = String(input);
        const method = (init?.method ?? "GET").toUpperCase();

        if (url.includes("/users/me") && !url.includes("/watchlist")) {
          if (!authenticated) {
            return Promise.resolve(new Response(null, { status: 401 }));
          }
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
        if (url.includes("/auth/refresh")) {
          return Promise.resolve(new Response(null, { status: 401 }));
        }
        if (url.includes("/users/me/watchlist/550/status")) {
          return Promise.resolve(
            new Response(JSON.stringify({ tmdbMovieId: 550, inWatchlist }), { status: 200 })
          );
        }
        if (url.endsWith("/users/me/watchlist") && method === "POST") {
          inWatchlist = true;
          return Promise.resolve(
            new Response(
              JSON.stringify({
                id: "w1",
                tmdbMovieId: 550,
                movieTitle: "Fight Club",
                posterPath: "/poster.jpg",
                releaseYear: 1999,
                createdAt: "2026-12-07T00:00:00Z",
              }),
              { status: 201 }
            )
          );
        }
        if (url.endsWith("/users/me/watchlist/550") && method === "DELETE") {
          inWatchlist = false;
          return Promise.resolve(new Response(null, { status: 204 }));
        }
        return Promise.resolve(new Response(null, { status: 204 }));
      })
    );

    const { unmount } = render(
      <AuthProvider>
        <WatchlistButton movie={{ source: "TMDB", id: 550 }} movieTitle="Fight Club" />
      </AuthProvider>
    );

    const addButton = await screen.findByRole("button", {
      name: /Add Fight Club to watchlist/i,
    });
    await waitFor(() => expect(addButton).not.toBeDisabled());
    fireEvent.click(addButton);
    expect(pushMock).toHaveBeenCalledWith("/login?next=%2Fmovies%2F550");

    unmount();
    authenticated = true;

    render(
      <AuthProvider>
        <WatchlistButton movie={{ source: "TMDB", id: 550 }} movieTitle="Fight Club" />
      </AuthProvider>
    );

    const authAdd = await screen.findByRole("button", {
      name: /Add Fight Club to watchlist/i,
    });
    await waitFor(() => expect(authAdd).not.toBeDisabled());
    fireEvent.click(authAdd);

    const removeBtn = await screen.findByRole("button", {
      name: /Remove Fight Club from watchlist/i,
    });
    expect(removeBtn).toHaveAttribute("aria-pressed", "true");

    fireEvent.click(removeBtn);
    await screen.findByRole("button", { name: /Add Fight Club to watchlist/i });
  });

  it("renders watchlist items, removes item, and shows empty state on /watchlist", async () => {
    let items = [
      {
        id: "w1",
        tmdbMovieId: 550,
        movieTitle: "Fight Club",
        posterPath: null,
        releaseYear: 1999,
        createdAt: "2026-12-07T00:00:00Z",
      },
    ];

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
        if (url.includes("/users/me/watchlist?")) {
          return Promise.resolve(
            new Response(
              JSON.stringify({
                items,
                page: 1,
                size: 20,
                totalItems: items.length,
                totalPages: items.length ? 1 : 0,
              }),
              { status: 200 }
            )
          );
        }
        if (url.endsWith("/users/me/watchlist/550") && method === "DELETE") {
          items = [];
          return Promise.resolve(new Response(null, { status: 204 }));
        }
        return Promise.resolve(new Response(null, { status: 204 }));
      })
    );

    render(
      <AuthProvider>
        <WatchlistClient />
      </AuthProvider>
    );

    expect(await screen.findByText("Fight Club")).toBeInTheDocument();
    expect(screen.getByText("1 movie saved")).toBeInTheDocument();

    fireEvent.click(
      screen.getByRole("button", { name: /Remove Fight Club from watchlist/i })
    );

    expect(
      await screen.findByRole("heading", { name: "Your watchlist is empty" })
    ).toBeInTheDocument();
  });
});
