import { screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AdminGuard } from "@/components/admin/AdminGuard";
import { ADMIN_ME, USER_ME, adminCalls, installFetch, renderWithAuth } from "../support/admin-fixtures";

vi.mock("next/navigation", () => ({ usePathname: () => "/admin" }));

const Child = () => <p>Secret admin content</p>;

describe("AdminGuard (TC-092, FR-016)", () => {
  beforeEach(() => vi.restoreAllMocks());

  it("shows a skeleton while the session is loading", () => {
    installFetch(new Promise<never>(() => {}));
    renderWithAuth(<AdminGuard><Child /></AdminGuard>);
    expect(screen.getByLabelText("Checking access")).toHaveAttribute("aria-busy", "true");
    expect(screen.queryByText("Secret admin content")).not.toBeInTheDocument();
  });

  it("asks anonymous visitors to sign in and returns them to /admin", async () => {
    installFetch(null);
    renderWithAuth(<AdminGuard><Child /></AdminGuard>);
    expect(await screen.findByRole("heading", { name: "Sign in required" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Sign in" })).toHaveAttribute("href", "/login?next=%2Fadmin");
    expect(screen.queryByText("Secret admin content")).not.toBeInTheDocument();
  });

  it("denies USER accounts without mounting children or calling admin APIs", async () => {
    const calls = installFetch(USER_ME);
    renderWithAuth(<AdminGuard><Child /></AdminGuard>);
    expect(await screen.findByRole("heading", { name: "Access denied" })).toBeInTheDocument();
    expect(screen.queryByText("Secret admin content")).not.toBeInTheDocument();
    expect(adminCalls(calls)).toHaveLength(0);
  });

  it("renders children for ADMIN accounts", async () => {
    installFetch(ADMIN_ME);
    renderWithAuth(<AdminGuard><Child /></AdminGuard>);
    expect(await screen.findByText("Secret admin content")).toBeInTheDocument();
  });
});
