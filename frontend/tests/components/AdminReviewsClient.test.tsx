import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AdminReviewsClient } from "@/components/admin/AdminReviewsClient";
import {
  ADMIN_ME, apiError, installFetch, json, paged, renderWithAuth, setCsrfCookie, type RecordedCall,
} from "../support/admin-fixtures";

const review = (id: string, author: string, visibility: "VISIBLE" | "HIDDEN", content: string) => ({
  id, tmdbMovieId: 550, authorId: `a-${id}`, authorDisplayName: author, rating: 2, content, visibility,
  hiddenAt: visibility === "HIDDEN" ? "2026-12-08T10:05:00Z" : null,
  createdAt: "2026-12-02T12:00:00Z", updatedAt: "2026-12-02T12:00:00Z",
});
const VISIBLE = review("r1", "Ann", "VISIBLE", "<b>bold</b> claim");
const HIDDEN = review("r2", "Bob", "HIDDEN", "Rude words");

function handler(c: RecordedCall) {
  if (c.path === "/admin/reviews" && c.method === "GET") {
    return json(c.params.get("visibility") === "HIDDEN" ? paged([HIDDEN]) : paged([VISIBLE, HIDDEN]));
  }
  if (c.method === "PATCH") {
    const base = c.path.includes("/r1/") ? VISIBLE : HIDDEN;
    const visibility = (c.body as { visibility: "VISIBLE" | "HIDDEN" }).visibility;
    return json({ ...base, visibility, hiddenAt: visibility === "HIDDEN" ? "2026-12-08T11:00:00Z" : null });
  }
  return undefined;
}

async function act(name: string, reason: string) {
  fireEvent.click(screen.getByRole("button", { name }));
  const dialog = screen.getByRole("dialog");
  fireEvent.change(within(dialog).getByLabelText("Reason (required)"), { target: { value: reason } });
  fireEvent.click(within(dialog).getAllByRole("button").at(-1)!);
  await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
}

describe("AdminReviewsClient (TC-096, FR-022–FR-024)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    setCsrfCookie();
  });

  it("links movies, renders content as text, filters, hides and restores", async () => {
    const calls = installFetch(ADMIN_ME, handler);
    renderWithAuth(<AdminReviewsClient />);

    const ann = await screen.findByRole("article", { name: "Review by Ann for movie 550" });
    expect(within(ann).getByRole("link", { name: "Movie 550" })).toHaveAttribute("href", "/movies/550");
    expect(within(ann).getByText("<b>bold</b> claim")).toBeInTheDocument();
    expect(ann.querySelector("b")).toBeNull();
    expect(within(ann).getByText("Visible")).toBeInTheDocument();

    await act("Hide review by Ann for movie 550", "Abusive language");
    expect(within(screen.getByRole("article", { name: /Ann/ })).getByText("Hidden")).toBeInTheDocument();
    await act("Restore review by Bob for movie 550", "Context checked");
    expect(within(screen.getByRole("article", { name: /Bob/ })).getByText("Visible")).toBeInTheDocument();
    expect(calls.filter((c) => c.method === "PATCH").map((c) => c.body)).toEqual([
      { visibility: "HIDDEN", reason: "Abusive language" },
      { visibility: "VISIBLE", reason: "Context checked" },
    ]);

    fireEvent.change(screen.getByLabelText("Visibility"), { target: { value: "HIDDEN" } });
    fireEvent.change(screen.getByLabelText("TMDB movie ID (optional)"), { target: { value: "550" } });
    fireEvent.click(screen.getByRole("button", { name: "Apply filters" }));
    await waitFor(() => expect(screen.queryByRole("article", { name: /Ann/ })).not.toBeInTheDocument());
    const last = calls.filter((c) => c.path === "/admin/reviews").at(-1)!;
    expect(last.params.get("visibility")).toBe("HIDDEN");
    expect(last.params.get("tmdbMovieId")).toBe("550");
  });

  it("validates the movie ID filter without calling the API", async () => {
    const calls = installFetch(ADMIN_ME, handler);
    renderWithAuth(<AdminReviewsClient />);
    await screen.findByRole("article", { name: /Ann/ });
    const before = calls.length;
    const input = screen.getByLabelText("TMDB movie ID (optional)");
    fireEvent.change(input, { target: { value: "-3" } });
    fireEvent.click(screen.getByRole("button", { name: "Apply filters" }));
    expect(input).toHaveAccessibleDescription("Enter a positive whole number.");
    expect(input).toHaveFocus();
    expect(calls.length).toBe(before);
  });

  it("shows empty and error-with-Retry states", async () => {
    installFetch(ADMIN_ME, () => json(paged([])));
    const { unmount } = renderWithAuth(<AdminReviewsClient />);
    expect(await screen.findByText("No reviews match these filters.")).toBeInTheDocument();
    unmount();

    let attempts = 0;
    installFetch(ADMIN_ME, (c) => {
      if (c.path !== "/admin/reviews") return undefined;
      attempts += 1;
      return attempts === 1 ? apiError(503, "SERVICE_UNAVAILABLE", "Try again later") : json(paged([VISIBLE]));
    });
    renderWithAuth(<AdminReviewsClient />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Try again later");
    fireEvent.click(screen.getByRole("button", { name: "Retry" }));
    expect(await screen.findByRole("article", { name: /Ann/ })).toBeInTheDocument();
  });
});

describe("AdminReviewsClient catalogue reviews (TC-135, FR-022)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    setCsrfCookie();
  });

  const ENTRY = "11111111-2222-4333-8444-555555555555";
  const catalogueReview = {
    ...review("r9", "Cleo", "VISIBLE", "Lovely"),
    movieSource: "CATALOGUE", tmdbMovieId: null, catalogueMovieId: ENTRY,
    catalogueMovieTitle: "Harbour Lights", catalogueMovieStatus: "ARCHIVED",
  };

  it("links catalogue reviews to /movies/custom/{id} with an Archived badge, and sends the catalogue filter", async () => {
    const calls = installFetch(ADMIN_ME, (c) => (c.path === "/admin/reviews" ? json(paged([catalogueReview, VISIBLE])) : undefined));
    renderWithAuth(<AdminReviewsClient />);

    const article = await screen.findByRole("article", { name: "Review by Cleo for VH Movie entry Harbour Lights" });
    expect(within(article).getByRole("link", { name: "Harbour Lights" })).toHaveAttribute("href", `/movies/custom/${ENTRY}`);
    expect(within(article).getByText("Archived")).toBeInTheDocument();
    const tmdb = screen.getByRole("article", { name: "Review by Ann for movie 550" });
    expect(within(tmdb).queryByText("Archived")).toBeNull();

    fireEvent.change(screen.getByLabelText("VH Movie entry ID (optional)"), { target: { value: ENTRY } });
    fireEvent.click(screen.getByRole("button", { name: "Apply filters" }));
    await waitFor(() =>
      expect(calls.filter((c) => c.path === "/admin/reviews").at(-1)!.params.get("catalogueMovieId")).toBe(ENTRY)
    );
  });

  it("rejects both movie filters at once on the client", async () => {
    const calls = installFetch(ADMIN_ME, (c) => (c.path === "/admin/reviews" ? json(paged([])) : undefined));
    renderWithAuth(<AdminReviewsClient />);
    await screen.findByText("No reviews match these filters.");
    const before = calls.length;
    fireEvent.change(screen.getByLabelText("TMDB movie ID (optional)"), { target: { value: "550" } });
    fireEvent.change(screen.getByLabelText("VH Movie entry ID (optional)"), { target: { value: ENTRY } });
    fireEvent.click(screen.getByRole("button", { name: "Apply filters" }));
    expect(await screen.findByText("Filter by a TMDB movie or a VH Movie entry, not both.")).toBeInTheDocument();
    expect(screen.getByLabelText("VH Movie entry ID (optional)")).toHaveFocus();
    expect(calls.length).toBe(before);
  });
});
