import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AdminAuditLogClient } from "@/components/admin/AdminAuditLogClient";
import { ADMIN_ME, apiError, installFetch, json, paged, renderWithAuth } from "../support/admin-fixtures";

const ACTOR = "e41c0000-0000-4000-8000-000000000001";
const TARGET = "5f1e0000-0000-4000-8000-000000000002";
const ENTRIES = [
  { id: "a1", actorId: ACTOR, action: "REVIEW_HIDDEN", targetType: "REVIEW", targetId: TARGET, reason: "Abusive language",
    beforeState: "VISIBLE", afterState: "HIDDEN", createdAt: "2026-12-08T10:05:00Z" },
  { id: "a2", actorId: null, action: "ADMIN_BOOTSTRAPPED", targetType: "USER", targetId: ACTOR, reason: null,
    beforeState: "USER", afterState: "ADMIN", createdAt: "2026-12-08T09:00:00Z" },
];

describe("AdminAuditLogClient (TC-097, FR-028)", () => {
  beforeEach(() => vi.restoreAllMocks());

  it("lists entries read-only, with System for bootstrap entries", async () => {
    installFetch(ADMIN_ME, (c) => (c.path === "/admin/audit-log" ? json(paged(ENTRIES)) : undefined));
    renderWithAuth(<AdminAuditLogClient />);
    const table = await screen.findByRole("table", { name: "Audit log entries, newest first" });
    const [, first, second] = within(table).getAllByRole("row");
    expect(first).toHaveTextContent("Review hidden");
    expect(first).toHaveTextContent(ACTOR);
    expect(first).toHaveTextContent(TARGET);
    expect(first).toHaveTextContent(/VISIBLE\s*→\s*to\s*HIDDEN/);
    expect(first).toHaveTextContent("Abusive language");
    expect(second).toHaveTextContent("Admin bootstrapped");
    expect(within(second).getByText("System")).toBeInTheDocument();
    expect(within(table).queryAllByRole("button")).toHaveLength(0);
    expect(screen.queryByRole("button", { name: /edit|delete|remove/i })).toBeNull();
  });

  it("sends filters and validates IDs locally", async () => {
    const calls = installFetch(ADMIN_ME, () => json(paged(ENTRIES)));
    renderWithAuth(<AdminAuditLogClient />);
    await screen.findByRole("table");

    fireEvent.change(screen.getByLabelText("Target ID"), { target: { value: TARGET } });
    fireEvent.click(screen.getByRole("button", { name: "Apply filters" }));
    expect(screen.getByLabelText("Target ID")).toHaveAccessibleDescription("Choose a target type to filter by target ID.");

    fireEvent.change(screen.getByLabelText("Action"), { target: { value: "REVIEW_HIDDEN" } });
    fireEvent.change(screen.getByLabelText("Target type"), { target: { value: "REVIEW" } });
    fireEvent.change(screen.getByLabelText("Actor ID"), { target: { value: ACTOR } });
    fireEvent.click(screen.getByRole("button", { name: "Apply filters" }));
    await waitFor(() => expect(calls.filter((c) => c.path === "/admin/audit-log")).toHaveLength(2));
    const last = calls.filter((c) => c.path === "/admin/audit-log").at(-1)!;
    expect(Object.fromEntries(last.params)).toMatchObject({
      action: "REVIEW_HIDDEN", targetType: "REVIEW", targetId: TARGET, actorId: ACTOR, page: "1",
    });
  });

  it("shows empty and error-with-Retry states", async () => {
    installFetch(ADMIN_ME, () => json(paged([])));
    const { unmount } = renderWithAuth(<AdminAuditLogClient />);
    expect(await screen.findByText("No audit entries match these filters.")).toBeInTheDocument();
    unmount();

    let attempts = 0;
    installFetch(ADMIN_ME, (c) => {
      if (c.path !== "/admin/audit-log") return undefined;
      attempts += 1;
      return attempts === 1 ? apiError(500, "INTERNAL_ERROR", "An unexpected error occurred") : json(paged(ENTRIES));
    });
    renderWithAuth(<AdminAuditLogClient />);
    expect(await screen.findByRole("alert")).toHaveTextContent("An unexpected error occurred");
    fireEvent.click(screen.getByRole("button", { name: "Retry" }));
    expect(await screen.findByRole("table")).toBeInTheDocument();
  });
});

describe("AdminAuditLogClient catalogue entries (TC-135, FR-028)", () => {
  beforeEach(() => vi.restoreAllMocks());

  const MOVIE = "11111111-2222-4333-8444-555555555555";
  const MOVIE_ENTRIES = [
    { id: "m1", actorId: ACTOR, action: "MOVIE_UPDATED", targetType: "MOVIE", targetId: MOVIE, reason: null,
      beforeState: null, afterState: null, changedFields: ["title", "poster"], createdAt: "2026-12-08T10:05:00Z" },
    { id: "m2", actorId: ACTOR, action: "MOVIE_PUBLISHED", targetType: "MOVIE", targetId: MOVIE, reason: "Launch",
      beforeState: "DRAFT", afterState: "PUBLISHED", changedFields: [], createdAt: "2026-12-08T10:00:00Z" },
  ];

  it("shows changed field names and links catalogue targets to the admin editor", async () => {
    installFetch(ADMIN_ME, (c) => (c.path === "/admin/audit-log" ? json(paged(MOVIE_ENTRIES)) : undefined));
    renderWithAuth(<AdminAuditLogClient />);
    const table = await screen.findByRole("table");
    const [, updated, published] = within(table).getAllByRole("row");
    expect(updated).toHaveTextContent("Movie updated");
    expect(updated).toHaveTextContent("Changed: title, poster");
    expect(within(updated).getByRole("link", { name: MOVIE })).toHaveAttribute("href", `/admin/movies/${MOVIE}`);
    expect(published).toHaveTextContent("Movie published");
    expect(published).toHaveTextContent(/DRAFT\s*→\s*to\s*PUBLISHED/);
    expect(published).not.toHaveTextContent("Changed:");
  });

  it("offers the new actions and the Movie target type, and sends them", async () => {
    const calls = installFetch(ADMIN_ME, (c) => (c.path === "/admin/audit-log" ? json(paged([])) : undefined));
    renderWithAuth(<AdminAuditLogClient />);
    await screen.findByText("No audit entries match these filters.");
    const actionOptions = within(screen.getByLabelText("Action")).getAllByRole("option").map((o) => o.textContent);
    for (const label of ["Movie created", "Movie updated", "Movie published", "Movie archived", "Movie restored", "Movie deleted"]) {
      expect(actionOptions).toContain(label);
    }
    fireEvent.change(screen.getByLabelText("Action"), { target: { value: "MOVIE_ARCHIVED" } });
    fireEvent.change(screen.getByLabelText("Target type"), { target: { value: "MOVIE" } });
    fireEvent.change(screen.getByLabelText("Target ID"), { target: { value: MOVIE } });
    fireEvent.click(screen.getByRole("button", { name: "Apply filters" }));
    await waitFor(() => {
      const last = calls.filter((c) => c.path === "/admin/audit-log").at(-1)!;
      expect(last.params.get("action")).toBe("MOVIE_ARCHIVED");
      expect(last.params.get("targetType")).toBe("MOVIE");
      expect(last.params.get("targetId")).toBe(MOVIE);
    });
  });
});
