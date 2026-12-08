import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AdminMovieStatusPanel } from "@/components/admin/AdminMovieStatusPanel";
import type { AdminMovieDto } from "@/types/catalogue";
import {
  ADMIN_ME, MOVIE_ID, POSTER, adminMovie, apiError, installFetch, json, renderWithAuth, setCsrfCookie,
} from "../support/admin-fixtures";

const pushMock = vi.fn();
vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: pushMock, replace: vi.fn() }),
}));

const movie = (o: Record<string, unknown> = {}) => adminMovie(o) as unknown as AdminMovieDto;
const actionButtons = () =>
  within(screen.getByRole("heading", { name: "Status" }).closest("section")!)
    .getAllByRole("button")
    .map((b) => b.textContent);

describe("AdminMovieStatusPanel (TC-131, FR-035, FR-036, NFR-006)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    pushMock.mockReset();
    setCsrfCookie();
  });

  it.each([
    ["DRAFT", ["Publish", "Delete permanently"]],
    ["PUBLISHED", ["Archive"]],
    ["ARCHIVED", ["Restore"]],
  ])("shows only the valid actions for %s", (status, expected) => {
    installFetch(ADMIN_ME);
    renderWithAuth(<AdminMovieStatusPanel movie={movie({ status, poster: POSTER })} onChange={vi.fn()} onReload={vi.fn()} />);
    expect(actionButtons()).toEqual(expected);
  });

  it("publish requires a reason, sends status/reason/version and updates the entry; Escape returns focus", async () => {
    const onChange = vi.fn();
    const calls = installFetch(ADMIN_ME, (c) =>
      c.method === "PATCH" ? json(adminMovie({ status: "PUBLISHED", version: 4 })) : undefined
    );
    renderWithAuth(<AdminMovieStatusPanel movie={movie({ poster: POSTER })} onChange={onChange} onReload={vi.fn()} />);

    const publish = screen.getByRole("button", { name: "Publish" });
    publish.focus();
    fireEvent.click(publish);
    let dialog = screen.getByRole("dialog", { name: "Publish movie" });
    fireEvent.keyDown(dialog, { key: "Escape" });
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
    expect(publish).toHaveFocus();

    fireEvent.click(publish);
    dialog = screen.getByRole("dialog", { name: "Publish movie" });
    // The reason is required: Confirm stays disabled until one is entered.
    expect(within(dialog).getByRole("button", { name: "Publish" })).toBeDisabled();
    fireEvent.change(within(dialog).getByRole("textbox"), { target: { value: "   " } });
    expect(within(dialog).getByRole("button", { name: "Publish" })).toBeDisabled();
    expect(calls.some((c) => c.method === "PATCH")).toBe(false);

    fireEvent.change(within(dialog).getByRole("textbox"), { target: { value: "Ready for launch" } });
    fireEvent.click(within(dialog).getByRole("button", { name: "Publish" }));
    await waitFor(() => expect(onChange).toHaveBeenCalled());
    const patch = calls.find((c) => c.method === "PATCH")!;
    expect(patch.path).toBe(`/admin/movies/${MOVIE_ID}/status`);
    expect(patch.body).toEqual({ status: "PUBLISHED", reason: "Ready for launch", version: 3 });
  });

  it("a server 409 stays in the dialog", async () => {
    installFetch(ADMIN_ME, (c) =>
      c.method === "PATCH" ? apiError(409, "MOVIE_POSTER_REQUIRED", "Upload a poster before publishing") : undefined
    );
    renderWithAuth(<AdminMovieStatusPanel movie={movie()} onChange={vi.fn()} onReload={vi.fn()} />);
    expect(screen.getByText("Upload a poster before publishing.")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Publish" }));
    const dialog = screen.getByRole("dialog");
    fireEvent.change(within(dialog).getByRole("textbox"), { target: { value: "Go" } });
    fireEvent.click(within(dialog).getByRole("button", { name: "Publish" }));
    expect(await within(dialog).findByText("Upload a poster before publishing")).toBeInTheDocument();
  });

  it("a version conflict closes the dialog and offers Reload", async () => {
    const onReload = vi.fn();
    installFetch(ADMIN_ME, (c) =>
      c.method === "PATCH" ? apiError(409, "MOVIE_VERSION_CONFLICT", "Someone else changed this movie.") : undefined
    );
    renderWithAuth(<AdminMovieStatusPanel movie={movie({ status: "PUBLISHED", poster: POSTER })} onChange={vi.fn()} onReload={onReload} />);
    fireEvent.click(screen.getByRole("button", { name: "Archive" }));
    const dialog = screen.getByRole("dialog");
    fireEvent.change(within(dialog).getByRole("textbox"), { target: { value: "Rights expired" } });
    fireEvent.click(within(dialog).getByRole("button", { name: "Archive" }));
    const alert = await screen.findByRole("alert");
    expect(alert).toHaveTextContent("Someone else changed this movie. Reload to see the latest version.");
    expect(screen.queryByRole("dialog")).toBeNull();
    fireEvent.click(within(alert).getByRole("button", { name: "Reload" }));
    expect(onReload).toHaveBeenCalled();
  });

  it("delete uses destructive wording and 'Delete permanently', then routes to the list with a status message", async () => {
    const calls = installFetch(ADMIN_ME, (c) => (c.method === "DELETE" ? new Response(null, { status: 204 }) : undefined));
    renderWithAuth(<AdminMovieStatusPanel movie={movie()} onChange={vi.fn()} onReload={vi.fn()} />);
    fireEvent.click(screen.getByRole("button", { name: "Delete permanently" }));
    const dialog = screen.getByRole("dialog", { name: "Delete movie permanently" });
    expect(dialog).toHaveTextContent("This cannot be undone");
    fireEvent.change(within(dialog).getByRole("textbox"), { target: { value: "Duplicate entry" } });
    fireEvent.click(within(dialog).getByRole("button", { name: "Delete permanently" }));
    await waitFor(() => expect(pushMock).toHaveBeenCalledWith("/admin/movies?notice=deleted"));
    const del = calls.find((c) => c.method === "DELETE")!;
    expect(del.path).toBe(`/admin/movies/${MOVIE_ID}`);
    expect(del.body).toEqual({ reason: "Duplicate entry" });
  });
});
