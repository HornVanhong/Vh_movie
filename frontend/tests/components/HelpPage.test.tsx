import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import HelpPage from "@/app/help/page";
import { TMDB_ATTRIBUTION_NOTICE } from "@/lib/attribution";

describe("/help (TC-099, FR-029)", () => {
  it("has the five required sections and no form controls", () => {
    const { container } = render(<HelpPage />);
    expect(screen.getByRole("heading", { level: 1, name: "Help" })).toBeInTheDocument();
    expect(screen.getAllByRole("heading", { level: 2 }).map((h) => h.textContent)).toEqual([
      "Accounts and sign-in",
      "Your watchlist",
      "Reviews",
      "Where movie data comes from",
      "VH Movie does not stream or host movies",
    ]);
    expect(screen.getByRole("region", { name: "Reviews" })).toHaveTextContent("Hidden by moderator");
    expect(screen.getByRole("region", { name: "Where movie data comes from" })).toHaveTextContent(TMDB_ATTRIBUTION_NOTICE);
    expect(container.querySelectorAll("form, input, textarea, select, button")).toHaveLength(0);
  });
});
