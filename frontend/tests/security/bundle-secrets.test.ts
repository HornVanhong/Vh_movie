import fs from "fs";
import path from "path";
import { describe, expect, it } from "vitest";

function collectFiles(dir: string): string[] {
  if (!fs.existsSync(dir)) return [];
  const entries = fs.readdirSync(dir, { withFileTypes: true });
  return entries.flatMap((entry) => {
    const fullPath = path.join(dir, entry.name);
    return entry.isDirectory() ? collectFiles(fullPath) : [fullPath];
  });
}

describe("Frontend source & built bundle secret scan (TC-005)", () => {
  it("never references TMDB_API_KEY or JWT_SECRET in frontend source", () => {
    const srcDir = path.resolve(__dirname, "../../src");
    const files = collectFiles(srcDir);
    expect(files.length).toBeGreaterThan(0);

    for (const file of files) {
      const content = fs.readFileSync(file, "utf-8");
      expect(content).not.toMatch(/TMDB_API_KEY|TMDB_READ_ACCESS_TOKEN|JWT_SECRET/);
    }
  });

  it("never leaks TMDB_API_KEY or JWT_SECRET in built .next/static assets when present", () => {
    const staticDir = path.resolve(__dirname, "../../.next/static");
    const files = collectFiles(staticDir).filter((f) => f.endsWith(".js"));
    for (const file of files) {
      const content = fs.readFileSync(file, "utf-8");
      expect(content).not.toMatch(/TMDB_API_KEY|TMDB_READ_ACCESS_TOKEN|JWT_SECRET/);
    }
  });
});
