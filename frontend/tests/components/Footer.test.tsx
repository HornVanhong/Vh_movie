import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { Footer } from "@/components/layout/Footer";

describe("Footer (TC-007)", () => {
  it("renders TMDB attribution notice without endorsement claim", () => {
    render(<Footer />);
    expect(
      screen.getByText(/This website uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB\./i)
    ).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "TMDB (The Movie Database) logo" })).toBeInTheDocument();
  });

  it("links to the help page (TC-099, FR-029)", () => {
    render(<Footer />);
    expect(screen.getByRole("link", { name: "Help" })).toHaveAttribute("href", "/help");
  });
});
