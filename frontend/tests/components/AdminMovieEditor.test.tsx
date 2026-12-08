import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AdminMovieEditorClient } from "@/components/admin/AdminMovieEditorClient";
import {
  ADMIN_ME, MOVIE_ID, adminMovie, apiError, installFetch, json, renderWithAuth, setCsrfCookie,
} from "../support/admin-fixtures";

const pushMock = vi.fn();
vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: pushMock, replace: vi.fn() }),
}));

const describedText = (el: HTMLElement) =>
  (el.getAttribute("aria-describedby") ?? "")
    .split(" ")
    .filter(Boolean)
    .map((id) => document.getElementById(id)?.textContent ?? "")
    .join(" | ");

describe("AdminMovieEditorClient (TC-129, FR-030, FR-032, FR-034, NFR-006)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    pushMock.mockReset();
    setCsrfCookie();
  });

  it("create mode: labels and hints are associated; an empty title is flagged; success routes to the edit page", async () => {
    const calls = installFetch(ADMIN_ME, (c) =>
      c.path === "/admin/movies" && c.method === "POST" ? json(adminMovie(), 201) : undefined
    );
    renderWithAuth(<AdminMovieEditorClient />);

    expect(screen.getByRole("heading", { name: "Add movie" })).toBeInTheDocument();
    const trailer = screen.getByLabelText("YouTube trailer URL");
    expect(describedText(trailer)).toMatch(/YouTube link starting with https:\/\//);
    expect(describedText(screen.getByLabelText("Overview"))).toContain("0 / 2000 characters");
    expect(screen.getByLabelText("Release date")).toHaveAttribute("type", "date");

    fireEvent.click(screen.getByRole("button", { name: "Create draft" }));
    const title = screen.getByLabelText(/^Title/);
    await waitFor(() => expect(title).toHaveAttribute("aria-invalid", "true"));
    expect(describedText(title)).toBe("Enter a title.");
    expect(title).toHaveFocus();
    expect(calls.some((c) => c.method === "POST")).toBe(false);

    fireEvent.change(title, { target: { value: "  The Quiet Harbour " } });
    fireEvent.change(trailer, { target: { value: "https://youtu.be/dQw4w9WgXcQ" } });
    fireEvent.click(screen.getByLabelText("Mystery"));
    fireEvent.click(screen.getByLabelText("Drama"));
    fireEvent.click(screen.getByRole("button", { name: "Create draft" }));

    await waitFor(() => expect(pushMock).toHaveBeenCalledWith(`/admin/movies/${MOVIE_ID}`));
    const post = calls.find((c) => c.method === "POST" && c.path === "/admin/movies")!;
    expect(post.body).toEqual({
      title: "The Quiet Harbour", overview: null, releaseDate: null, runtimeMinutes: null,
      genres: ["DRAMA", "MYSTERY"], trailerUrl: "https://youtu.be/dQw4w9WgXcQ",
    });
  });

  it("disables a sixth genre with an explanation", () => {
    installFetch(ADMIN_ME);
    renderWithAuth(<AdminMovieEditorClient />);
    for (const g of ["Action", "Comedy", "Drama", "Horror", "War"]) fireEvent.click(screen.getByLabelText(g));
    const sixth = screen.getByLabelText("Western");
    expect(sixth).toBeDisabled();
    expect(screen.getByLabelText("Drama")).toBeEnabled();
    const group = screen.getByRole("group", { name: "Genres" });
    expect(describedText(group)).toMatch(/maximum\. Clear one to choose another/);
  });

  it("edit mode: maps server field errors onto fields", async () => {
    installFetch(ADMIN_ME, (c) => {
      if (c.path === `/admin/movies/${MOVIE_ID}` && c.method === "GET") return json(adminMovie());
      if (c.method === "PUT")
        return json({
          timestamp: "x", status: 400, code: "VALIDATION_ERROR", message: "Validation failed", path: "/x",
          fieldErrors: [{ field: "trailerUrl", message: "trailerUrl must be a YouTube link" }],
        }, 400);
      return undefined;
    });
    renderWithAuth(<AdminMovieEditorClient movieId={MOVIE_ID} />);
    const trailer = await screen.findByLabelText("YouTube trailer URL");
    expect(trailer).toHaveValue("https://www.youtube.com/watch?v=dQw4w9WgXcQ");
    fireEvent.change(trailer, { target: { value: "https://vimeo.com/1" } });
    fireEvent.click(screen.getByRole("button", { name: "Save changes" }));
    await waitFor(() => expect(trailer).toHaveAttribute("aria-invalid", "true"));
    expect(describedText(trailer)).toContain("trailerUrl must be a YouTube link");
  });

  it("edit mode: 409 MOVIE_VERSION_CONFLICT shows an alert with Reload and keeps typed input until reload", async () => {
    let gets = 0;
    const calls = installFetch(ADMIN_ME, (c) => {
      if (c.path === `/admin/movies/${MOVIE_ID}` && c.method === "GET") {
        gets += 1;
        return json(adminMovie(gets === 1 ? {} : { title: "Renamed elsewhere", version: 4 }));
      }
      if (c.method === "PUT")
        return apiError(409, "MOVIE_VERSION_CONFLICT", "Someone else changed this movie. Reload to see the latest version.");
      return undefined;
    });
    renderWithAuth(<AdminMovieEditorClient movieId={MOVIE_ID} />);
    const title = await screen.findByLabelText(/^Title/);
    fireEvent.change(title, { target: { value: "My unsaved title" } });
    fireEvent.click(screen.getByRole("button", { name: "Save changes" }));

    const alert = await screen.findByText(/Someone else changed this movie/);
    expect(alert.closest('[role="alert"]')).not.toBeNull();
    expect(screen.getByLabelText(/^Title/)).toHaveValue("My unsaved title");
    expect((calls.find((c) => c.method === "PUT")!.body as { version: number }).version).toBe(3);

    fireEvent.click(within(alert.closest('[role="alert"]') as HTMLElement).getByRole("button", { name: "Reload" }));
    await waitFor(() => expect(screen.getByLabelText(/^Title/)).toHaveValue("Renamed elsewhere"));
    expect(screen.queryByText(/Someone else changed this movie/)).toBeNull();
  });

  it("edit mode: an unknown entry shows the not-found state", async () => {
    installFetch(ADMIN_ME, () => apiError(404, "MOVIE_NOT_FOUND", "Movie not found"));
    renderWithAuth(<AdminMovieEditorClient movieId={MOVIE_ID} />);
    expect(await screen.findByRole("heading", { name: "Movie not found" })).toBeInTheDocument();
  });
});
