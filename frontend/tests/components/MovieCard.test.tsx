import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { MovieCard } from "@/components/movies/MovieCard";
import type { MovieSummaryDto } from "@/types/movie";

describe("MovieCard (SPEC-002)", () => {
  it("renders title, poster, release year, rating, and detail link", () => {
    const movie: MovieSummaryDto = {
      tmdbMovieId: 693134,
      title: "Dune: Part Two",
      overview: "Follow the mythic journey...",
      posterPath: "/dune2.jpg",
      backdropPath: "/dune2-bg.jpg",
      releaseDate: "2024-02-27",
      voteAverage: 8.34,
      genreIds: [878, 12],
    };

    render(<MovieCard movie={movie} />);

    expect(screen.getByText("Dune: Part Two")).toBeInTheDocument();
    expect(screen.getByText("2024")).toBeInTheDocument();
    expect(screen.getByText("8.3")).toBeInTheDocument();
    expect(screen.getByAltText("Dune: Part Two poster")).toBeInTheDocument();
    expect(screen.getByRole("link")).toHaveAttribute("href", "/movies/693134");
  });

  it("handles missing optional metadata without crashing", () => {
    const movie: MovieSummaryDto = {
      tmdbMovieId: 99,
      title: "Untitled Indie",
      overview: null,
      posterPath: null,
      backdropPath: null,
      releaseDate: null,
      voteAverage: null,
      genreIds: [],
    };

    render(<MovieCard movie={movie} />);

    expect(screen.getByText("Untitled Indie")).toBeInTheDocument();
    expect(screen.getByText("No Poster")).toBeInTheDocument();
    expect(screen.getByText("Release TBA")).toBeInTheDocument();
  });
});
