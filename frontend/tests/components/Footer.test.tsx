import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { Footer } from "@/components/layout/Footer";

describe("Footer (TC-007)", () => {
  it("renders TMDB attribution notice without endorsement claim", () => {
    render(<Footer />);
    expect(
      screen.getByText(/This product uses the TMDB API but is not endorsed or certified by TMDB\./i)
    ).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "TMDB (The Movie Database) logo" })).toBeInTheDocument();
  });
});
