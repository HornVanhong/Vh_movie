import { describe, expect, it } from "vitest";
import { getSafeRedirectPath } from "@/lib/safe-redirect";

describe("getSafeRedirectPath (SPEC-003)", () => {
  it("allows safe local relative paths", () => {
    expect(getSafeRedirectPath("/account")).toBe("/account");
    expect(getSafeRedirectPath("/movies/550")).toBe("/movies/550");
    expect(getSafeRedirectPath("/watchlist?page=2")).toBe("/watchlist?page=2");
  });

  it("rejects external URLs and protocol-relative redirects", () => {
    expect(getSafeRedirectPath("https://evil.example.com")).toBe("/account");
    expect(getSafeRedirectPath("//evil.example.com")).toBe("/account");
    expect(getSafeRedirectPath("/\\evil")).toBe("/account");
    expect(getSafeRedirectPath("")).toBe("/account");
    expect(getSafeRedirectPath(null)).toBe("/account");
  });
});
