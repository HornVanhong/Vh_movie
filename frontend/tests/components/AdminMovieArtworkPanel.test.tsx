import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi, type Mock } from "vitest";
import { AdminMovieArtworkPanel, IMAGE_RULES } from "@/components/admin/AdminMovieArtworkPanel";
import type { AdminMovieDto } from "@/types/catalogue";
import {
  ADMIN_ME, MOVIE_ID, POSTER, adminMovie, apiError, installFetch, json, renderWithAuth, setCsrfCookie,
} from "../support/admin-fixtures";

const movie = (o: Record<string, unknown> = {}) => adminMovie(o) as unknown as AdminMovieDto;
const file = (name: string, type: string, bytes: number) => new File([new Uint8Array(bytes)], name, { type });

function posterBlock() {
  return screen.getByRole("heading", { name: "Poster" }).closest("section") as HTMLElement;
}

describe("AdminMovieArtworkPanel (TC-130, FR-033, NFR-006, NFR-007)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    setCsrfCookie();
  });

  it("states the rules before upload and restricts accepted types", () => {
    installFetch(ADMIN_ME);
    renderWithAuth(<AdminMovieArtworkPanel movie={movie()} onChange={vi.fn()} />);
    const block = posterBlock();
    expect(within(block).getByText(IMAGE_RULES)).toBeInTheDocument();
    expect(IMAGE_RULES).toBe("JPEG, PNG or WebP · up to 5 MB · up to 4096 × 4096 px");
    const input = within(block).getByLabelText("Choose poster");
    expect(input).toHaveAttribute("accept", "image/jpeg,image/png,image/webp");
    expect(input.getAttribute("aria-describedby")).toBeTruthy();
    expect(document.getElementById(input.getAttribute("aria-describedby")!)).toHaveTextContent(IMAGE_RULES);
  });

  it("pre-checks size and type in an aria-live region and needs the rights checkbox", async () => {
    installFetch(ADMIN_ME);
    renderWithAuth(<AdminMovieArtworkPanel movie={movie()} onChange={vi.fn()} />);
    const block = posterBlock();
    const input = within(block).getByLabelText("Choose poster");
    const live = within(block).getByRole("status");
    expect(live).toHaveAttribute("aria-live", "polite");

    fireEvent.change(input, { target: { files: [file("big.jpg", "image/jpeg", 6 * 1024 * 1024)] } });
    expect(live).toHaveTextContent("larger than 5 MB");
    fireEvent.change(input, { target: { files: [file("anim.gif", "image/gif", 100)] } });
    expect(live).toHaveTextContent("Choose a JPEG, PNG or WebP image.");

    fireEvent.change(input, { target: { files: [file("ok.png", "image/png", 100)] } });
    expect(live).toHaveTextContent("");
    const upload = within(block).getByRole("button", { name: "Upload poster" });
    expect(upload).toBeDisabled();
    fireEvent.click(within(block).getByLabelText(/I confirm VH Movie has the right to use this image/));
    expect(upload).toBeEnabled();
  });

  it.each([
    [413, "IMAGE_TOO_LARGE", "Image must be 5 MB or smaller"],
    [415, "UNSUPPORTED_IMAGE_TYPE", "Only JPEG, PNG or WebP images are accepted"],
    [400, "IMAGE_DIMENSIONS_INVALID", "Image must be at most 4096 × 4096 px"],
  ])("shows a server %s in the live region", async (status, code, message) => {
    installFetch(ADMIN_ME, (c) => (c.method === "PUT" ? apiError(status, code, message) : undefined));
    renderWithAuth(<AdminMovieArtworkPanel movie={movie()} onChange={vi.fn()} />);
    const block = posterBlock();
    fireEvent.change(within(block).getByLabelText("Choose poster"), { target: { files: [file("p.jpg", "image/jpeg", 100)] } });
    fireEvent.click(within(block).getByLabelText(/I confirm VH Movie/));
    fireEvent.click(within(block).getByRole("button", { name: "Upload poster" }));
    await waitFor(() => expect(within(block).getByRole("status")).toHaveTextContent(message));
  });

  it("uploads multipart with rightsConfirmed, credit and CSRF but no explicit Content-Type", async () => {
    const onChange = vi.fn();
    const calls = installFetch(ADMIN_ME, (c) => (c.method === "PUT" ? json(adminMovie({ poster: POSTER })) : undefined));
    renderWithAuth(<AdminMovieArtworkPanel movie={movie()} onChange={onChange} />);
    const block = posterBlock();
    fireEvent.change(within(block).getByLabelText("Choose poster"), { target: { files: [file("p.jpg", "image/jpeg", 100)] } });
    fireEvent.click(within(block).getByLabelText(/I confirm VH Movie/));
    fireEvent.change(within(block).getByLabelText("Credit (optional)"), { target: { value: " Studio North " } });
    fireEvent.click(within(block).getByRole("button", { name: "Upload poster" }));

    await waitFor(() => expect(onChange).toHaveBeenCalled());
    const put = calls.find((c) => c.method === "PUT")!;
    expect(put.path).toBe(`/admin/movies/${MOVIE_ID}/images/poster`);
    const form = put.body as FormData;
    expect(form.get("rightsConfirmed")).toBe("true");
    expect(form.get("credit")).toBe("Studio North");
    expect((form.get("file") as File).name).toBe("p.jpg");
    const init = (fetch as Mock).mock.calls.find(([, i]) => (i as RequestInit)?.method === "PUT")![1] as RequestInit;
    const headers = new Headers(init.headers);
    expect(headers.has("Content-Type")).toBe(false);
    expect(headers.get("X-CSRF-TOKEN")).toBe("vitest-csrf");
    expect(within(block).getByRole("status")).toHaveTextContent("Poster uploaded.");
  });

  it("disables poster Remove with an explanation while published; backdrop Remove stays available", () => {
    installFetch(ADMIN_ME);
    renderWithAuth(
      <AdminMovieArtworkPanel movie={movie({ status: "PUBLISHED", poster: POSTER, backdrop: { ...POSTER, credit: null } })} onChange={vi.fn()} />
    );
    const remove = within(posterBlock()).getByRole("button", { name: "Remove poster" });
    expect(remove).toBeDisabled();
    expect(document.getElementById(remove.getAttribute("aria-describedby")!)).toHaveTextContent("A published movie needs a poster");
    expect(screen.getByRole("button", { name: "Remove backdrop" })).toBeEnabled();
    expect(within(posterBlock()).getByRole("img", { name: /Current poster/ })).toHaveAttribute("src", POSTER.url);
    expect(within(posterBlock()).getByText(/Credit: Studio North/)).toBeInTheDocument();
  });
});
