import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AdminUsersClient } from "@/components/admin/AdminUsersClient";
import {
  ADMIN_ME, apiError, installFetch, json, paged, renderWithAuth, setCsrfCookie, type RecordedCall,
} from "../support/admin-fixtures";

const user = (id: string, email: string, role: "USER" | "ADMIN", status: "ACTIVE" | "SUSPENDED") => ({
  id, email, displayName: email.split("@")[0], role, status, createdAt: "2026-12-01T09:00:00Z",
});
const ROWS = [
  user("admin-1", "admin@example.com", "ADMIN", "ACTIVE"),
  user("admin-2", "other.admin@example.com", "ADMIN", "ACTIVE"),
  user("u-ann", "ann@example.com", "USER", "ACTIVE"),
  user("u-bob", "bob@example.com", "USER", "SUSPENDED"),
];

function handler(c: RecordedCall) {
  if (c.path === "/admin/users" && c.method === "GET") {
    return json(c.params.get("q") ? paged([]) : paged(ROWS));
  }
  if (c.path === "/admin/users/u-ann/status") {
    return json({ ...ROWS[2], status: "SUSPENDED" });
  }
  if (c.path === "/admin/users/u-bob/status") {
    return apiError(409, "STATUS_UNCHANGED", "The account already has this status");
  }
  return undefined;
}

describe("AdminUsersClient (TC-094, FR-019, FR-020)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    setCsrfCookie();
  });

  it("sends search filters and shows the empty state", async () => {
    const calls = installFetch(ADMIN_ME, handler);
    renderWithAuth(<AdminUsersClient />);
    await screen.findByText("ann@example.com");

    fireEvent.change(screen.getByLabelText("Email or display name"), { target: { value: "  ann " } });
    fireEvent.change(screen.getByLabelText("Status"), { target: { value: "ACTIVE" } });
    fireEvent.change(screen.getByLabelText("Role"), { target: { value: "USER" } });
    fireEvent.click(screen.getByRole("button", { name: "Search" }));

    expect(await screen.findByText("No users match these filters.")).toBeInTheDocument();
    const last = calls.filter((c) => c.path === "/admin/users").at(-1)!;
    expect(last.params.get("q")).toBe("ann");
    expect(last.params.get("status")).toBe("ACTIVE");
    expect(last.params.get("role")).toBe("USER");
    expect(last.params.get("page")).toBe("1");
  });

  it("offers actions only on other non-admin rows, updates the row, and shows 409s in the dialog", async () => {
    const calls = installFetch(ADMIN_ME, handler);
    renderWithAuth(<AdminUsersClient />);
    await screen.findByText("ann@example.com");

    const rowFor = (email: string) => screen.getByText(email).closest("tr")!;
    expect(within(rowFor("admin@example.com")).queryByRole("button")).toBeNull();
    expect(within(rowFor("other.admin@example.com")).queryByRole("button")).toBeNull();
    expect(screen.getAllByRole("button", { name: /^(Suspend|Reactivate) / })).toHaveLength(2);

    fireEvent.click(screen.getByRole("button", { name: "Suspend ann@example.com" }));
    const dialog = screen.getByRole("dialog", { name: "Suspend user" });
    fireEvent.change(within(dialog).getByLabelText("Reason (required)"), { target: { value: "Spam reviews" } });
    fireEvent.click(within(dialog).getByRole("button", { name: "Suspend" }));

    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    expect(within(rowFor("ann@example.com")).getByText("Suspended")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Reactivate ann@example.com" })).toBeInTheDocument();
    const patch = calls.find((c) => c.method === "PATCH")!;
    expect(patch.body).toEqual({ status: "SUSPENDED", reason: "Spam reviews" });

    fireEvent.click(screen.getByRole("button", { name: "Reactivate bob@example.com" }));
    const second = screen.getByRole("dialog", { name: "Reactivate user" });
    fireEvent.change(within(second).getByLabelText("Reason (required)"), { target: { value: "Appeal" } });
    fireEvent.click(within(second).getByRole("button", { name: "Reactivate" }));
    expect(await within(second).findByRole("alert")).toHaveTextContent("The account already has this status");
    expect(screen.getByRole("dialog")).toBeInTheDocument();
  });
});
