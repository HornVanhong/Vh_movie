import { useState } from "react";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AuthProvider } from "@/context/auth-context";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { LoginClient } from "@/components/auth/LoginClient";
import { RegisterClient } from "@/components/auth/RegisterClient";
import { TrailerModal } from "@/components/movies/TrailerModal";
import { MovieCard } from "@/components/movies/MovieCard";
import { PosterPlaceholder } from "@/components/movies/PosterPlaceholder";
import { StarRatingInput } from "@/components/reviews/StarRatingInput";
import type { VideoDto } from "@/types/movie";

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
  useSearchParams: () => new URLSearchParams(),
}));

function stubAnonymousFetch() {
  vi.stubGlobal(
    "fetch",
    vi.fn(() => Promise.resolve(new Response(null, { status: 401 })))
  );
}

describe("NFR-004 accessibility regressions (BUG-002..BUG-007)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    stubAnonymousFetch();
  });

  // BUG-005
  it("closes the mobile menu on Escape and returns focus to the toggle", async () => {
    render(
      <AuthProvider>
        <Navbar />
      </AuthProvider>
    );
    const toggle = screen.getByRole("button", { name: "Open navigation menu" });
    fireEvent.click(toggle);
    expect(screen.getByRole("navigation", { name: "Mobile navigation" })).toBeInTheDocument();

    fireEvent.keyDown(window, { key: "Escape" });

    await waitFor(() =>
      expect(screen.queryByRole("navigation", { name: "Mobile navigation" })).toBeNull()
    );
    expect(toggle).toHaveAttribute("aria-expanded", "false");
    expect(toggle).toHaveFocus();
  });

  // BUG-002
  it("keeps Tab and Shift+Tab focus inside the trailer dialog", () => {
    const videos: VideoDto[] = [
      { id: "v1", name: "Trailer 1", site: "YouTube", key: "SUXWAEX2jlg", type: "Trailer", official: true },
      { id: "v2", name: "Trailer 2", site: "YouTube", key: "qtRKdVHc-cE", type: "Trailer", official: true },
    ];
    render(<TrailerModal movieTitle="Fight Club" videos={videos} open onClose={() => {}} />);

    const close = screen.getByRole("button", { name: "Close trailer modal" });
    const lastChip = screen.getByRole("button", { name: "Trailer 2" });
    expect(close).toHaveFocus();

    lastChip.focus();
    fireEvent.keyDown(window, { key: "Tab" });
    expect(close).toHaveFocus();

    fireEvent.keyDown(window, { key: "Tab", shiftKey: true });
    expect(lastChip).toHaveFocus();
  });

  it("returns focus into the dialog when Tab leaves the trailer iframe (focus guards)", () => {
    const videos: VideoDto[] = [
      { id: "v1", name: "Trailer 1", site: "YouTube", key: "SUXWAEX2jlg", type: "Trailer", official: true },
    ];
    const { container } = render(
      <TrailerModal movieTitle="Fight Club" videos={videos} open onClose={() => {}} />
    );
    const guards = container.querySelectorAll<HTMLElement>("[data-focus-guard]");
    expect(guards).toHaveLength(2);

    fireEvent.focus(guards[1]);
    expect(screen.getByRole("button", { name: "Close trailer modal" })).toHaveFocus();

    fireEvent.focus(guards[0]);
    expect(document.activeElement?.tagName).toBe("IFRAME");
  });

  // BUG-003
  it("links login field errors with aria-describedby and focuses the first invalid field", async () => {
    render(
      <AuthProvider>
        <LoginClient />
      </AuthProvider>
    );
    fireEvent.click(screen.getByRole("button", { name: /^Sign In$/ }));

    const email = screen.getByLabelText("Email address");
    await waitFor(() => expect(email).toHaveFocus());
    expect(email).toHaveAttribute("aria-invalid", "true");
    expect(email).toHaveAccessibleDescription("Enter a valid email address.");
    expect(screen.getByLabelText("Password")).toHaveAccessibleDescription("Password is required.");
  });

  it("links register field errors and focuses the first invalid field in visual order", async () => {
    render(
      <AuthProvider>
        <RegisterClient />
      </AuthProvider>
    );
    fireEvent.change(screen.getByLabelText("Display name"), { target: { value: "Alex" } });
    fireEvent.click(screen.getByRole("button", { name: /Create Account/i }));

    const email = screen.getByLabelText("Email address");
    await waitFor(() => expect(email).toHaveFocus());
    expect(email).toHaveAccessibleDescription("Enter a valid email address.");
    expect(screen.getByLabelText("Display name")).not.toHaveAttribute("aria-describedby");
  });

  // BUG-004
  it("star rating uses a single Tab stop and arrow/Home/End keys select and move focus", () => {
    function Harness() {
      const [value, setValue] = useState(0);
      return <StarRatingInput value={value} onChange={setValue} />;
    }
    render(<Harness />);
    const stars = screen.getAllByRole("radio");
    expect(stars.map((s) => s.tabIndex)).toEqual([0, -1, -1, -1, -1]);

    stars[0].focus();
    fireEvent.keyDown(stars[0], { key: "ArrowRight" });
    expect(stars[1]).toHaveFocus();
    expect(stars[1]).toHaveAttribute("aria-checked", "true");
    expect(stars.map((s) => s.tabIndex)).toEqual([-1, 0, -1, -1, -1]);

    fireEvent.keyDown(stars[1], { key: "End" });
    expect(stars[4]).toHaveAttribute("aria-checked", "true");
    fireEvent.keyDown(stars[4], { key: "ArrowRight" });
    expect(stars[0]).toHaveAttribute("aria-checked", "true");
    fireEvent.keyDown(stars[0], { key: "ArrowLeft" });
    expect(stars[4]).toHaveFocus();
    fireEvent.keyDown(stars[4], { key: "Home" });
    expect(stars[0]).toHaveAttribute("aria-checked", "true");
  });

  // BUG-006
  it("renders the official TMDB logo asset next to the non-endorsement notice", () => {
    render(<Footer />);
    const logo = screen.getByRole("img", { name: "TMDB (The Movie Database) logo" });
    expect(logo.getAttribute("src")).toContain("/attribution/tmdb-logo-alt-short-blue.svg");
    expect(
      screen.getByText(/This website uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB\./i)
    ).toBeInTheDocument();
  });

  // BUG-007
  it("names a poster-less movie card by title, year and rating without placeholder text", () => {
    render(
      <MovieCard
        movie={{
          tmdbMovieId: 550,
          title: "Fight Club",
          overview: null,
          posterPath: null,
          backdropPath: null,
          releaseDate: "1999-10-15",
          voteAverage: 8.43,
          genreIds: [],
        }}
      />
    );
    expect(
      screen.getByRole("link", { name: "Fight Club, 1999, TMDB rating 8.4 out of 10" })
    ).toBeInTheDocument();
  });

  it("describes a standalone missing poster as an image", () => {
    render(<PosterPlaceholder title="Fight Club" />);
    expect(
      screen.getByRole("img", { name: "No poster available for Fight Club" })
    ).toBeInTheDocument();
  });
});
