import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AuthProvider } from "@/context/auth-context";
import { Navbar } from "@/components/layout/Navbar";
import { RegisterClient } from "@/components/auth/RegisterClient";
import { LoginClient } from "@/components/auth/LoginClient";
import { AccountClient } from "@/components/auth/AccountClient";

const pushMock = vi.fn();
const replaceMock = vi.fn();
const routerMock = { push: pushMock, replace: replaceMock };
let currentSearchParams = new URLSearchParams();

vi.mock("next/navigation", () => ({
  useRouter: () => routerMock,
  useSearchParams: () => currentSearchParams,
}));

describe("Frontend Auth Flows (SPEC-003)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    pushMock.mockReset();
    replaceMock.mockReset();
    currentSearchParams = new URLSearchParams();
    Object.defineProperty(document, "cookie", {
      writable: true,
      value: "XSRF-TOKEN=test-xsrf-token",
    });
  });

  it("validates registration inputs and handles duplicate email conflict", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn((input: string | URL) => {
        const url = String(input);
        if (url.includes("/users/me") || url.includes("/auth/refresh")) {
          return Promise.resolve(new Response(null, { status: 401 }));
        }
        if (url.includes("/auth/register")) {
          return Promise.resolve(
            new Response(
              JSON.stringify({
                status: 409,
                code: "EMAIL_ALREADY_EXISTS",
                message: "An account with this email already exists",
                path: "/api/v1/auth/register",
              }),
              { status: 409 }
            )
          );
        }
        return Promise.resolve(new Response(null, { status: 204 }));
      })
    );

    render(
      <AuthProvider>
        <RegisterClient />
      </AuthProvider>
    );

    fireEvent.change(screen.getByLabelText("Display name"), {
      target: { value: "A" },
    });
    fireEvent.click(screen.getByRole("button", { name: /Create Account/i }));

    expect(
      await screen.findByText("Display name must be between 2 and 50 characters.")
    ).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Display name"), {
      target: { value: "Alice" },
    });
    fireEvent.change(screen.getByLabelText("Email address"), {
      target: { value: "alice@example.com" },
    });
    fireEvent.change(screen.getByLabelText("Password"), {
      target: { value: "Password123!" },
    });
    fireEvent.change(screen.getByLabelText("Confirm password"), {
      target: { value: "Password123!" },
    });
    fireEvent.click(screen.getByRole("button", { name: /Create Account/i }));

    expect(
      await screen.findByText("An account with this email already exists")
    ).toBeInTheDocument();
  });

  it("submits login, updates auth-aware navbar, and protects /account", async () => {
    let authenticated = false;

    vi.stubGlobal(
      "fetch",
      vi.fn((input: string | URL) => {
        const url = String(input);
        if (url.includes("/users/me")) {
          if (!authenticated) {
            return Promise.resolve(new Response(null, { status: 401 }));
          }
          return Promise.resolve(
            new Response(
              JSON.stringify({
                id: "u1",
                email: "alice@example.com",
                displayName: "Alice",
                role: "USER",
              }),
              { status: 200 }
            )
          );
        }
        if (url.includes("/auth/refresh")) {
          return Promise.resolve(new Response(null, { status: 401 }));
        }
        if (url.includes("/auth/login")) {
          authenticated = true;
          return Promise.resolve(
            new Response(
              JSON.stringify({
                id: "u1",
                email: "alice@example.com",
                displayName: "Alice",
                role: "USER",
              }),
              { status: 200 }
            )
          );
        }
        return Promise.resolve(new Response(null, { status: 204 }));
      })
    );

    const { unmount } = render(
      <AuthProvider>
        <Navbar />
        <LoginClient />
      </AuthProvider>
    );

    expect(await screen.findByRole("link", { name: "Sign In" })).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Email address"), {
      target: { value: "alice@example.com" },
    });
    fireEvent.change(screen.getByLabelText("Password"), {
      target: { value: "Password123!" },
    });
    fireEvent.click(screen.getByRole("button", { name: /^Sign In$/i }));

    await waitFor(() => {
      expect(pushMock).toHaveBeenCalledWith("/account");
    });
    expect(await screen.findByRole("link", { name: "Alice" })).toBeInTheDocument();

    unmount();

    // Unauthenticated /account redirects to /login?next=/account
    authenticated = false;
    replaceMock.mockReset();

    render(
      <AuthProvider>
        <AccountClient />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(replaceMock).toHaveBeenCalledWith("/login?next=/account");
    });
  });
});
