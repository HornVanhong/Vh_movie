import { readFileSync } from "node:fs";
import path from "node:path";
import { describe, expect, it } from "vitest";
import { CATALOGUE_GENRES, CATALOGUE_GENRE_LABELS, genreLabel } from "@/lib/catalogue-genres";

/** Reads the `CatalogueGenre` enum from the API contract, so the label map cannot drift from it. */
function contractGenres(): string[] {
  const yaml = readFileSync(path.resolve(__dirname, "../../../docs/architecture/openapi.yaml"), "utf8");
  const block = /\n {4}CatalogueGenre:\n[\s\S]*?enum: \[([\s\S]*?)\]/.exec(yaml);
  if (!block) throw new Error("CatalogueGenre enum not found in openapi.yaml");
  return block[1].split(",").map((s) => s.trim()).filter(Boolean);
}

describe("catalogue genre labels (TC-134, FR-030)", () => {
  it("has exactly the 19 codes listed in openapi.yaml", () => {
    const codes = contractGenres();
    expect(codes).toHaveLength(19);
    expect([...CATALOGUE_GENRES].sort()).toEqual([...codes].sort());
    for (const code of codes) expect(CATALOGUE_GENRE_LABELS[code as keyof typeof CATALOGUE_GENRE_LABELS]).toBeTruthy();
  });

  it("uses display names, falling back to the raw code", () => {
    expect(genreLabel("SCIENCE_FICTION")).toBe("Science Fiction");
    expect(genreLabel("TV_MOVIE")).toBe("TV Movie");
    expect(genreLabel("UNKNOWN_CODE")).toBe("UNKNOWN_CODE");
  });
});
