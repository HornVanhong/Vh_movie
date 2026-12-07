import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { AuthProvider } from "@/context/auth-context";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { APP_NAME } from "@/lib/brand";

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
  useSearchParams: () => new URLSearchParams(),
}));

describe("Site brand (CHORE-017)", () => {
  it("uses the VH Movie name in the navbar and footer, never the old name", () => {
    vi.stubGlobal("fetch", vi.fn(() => Promise.resolve(new Response(null, { status: 401 }))));
    const { container } = render(
      <AuthProvider>
        <Navbar />
        <Footer />
      </AuthProvider>
    );
    expect(APP_NAME).toBe("VH Movie");
    expect(screen.getByRole("link", { name: /VH Movie/ })).toHaveAttribute("href", "/");
    expect(screen.getAllByText("VH Movie")).toHaveLength(2);
    expect(container.textContent).not.toMatch(/CineVault/i);
  });
});
