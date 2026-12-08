"use client";

import Image from "next/image";
import { useId, useRef, useState, type FormEvent } from "react";
import { Trash2, Upload } from "lucide-react";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/context/auth-context";
import { removeAdminMovieImage, uploadAdminMovieImage } from "@/lib/admin-api";
import type { AdminMovieDto, ImageKind } from "@/types/catalogue";
import { inputClass, labelClass } from "./format";
import { isAccessLost } from "./useAdminResource";

export const IMAGE_RULES = "JPEG, PNG or WebP · up to 5 MB · up to 4096 × 4096 px";
export const ACCEPTED_IMAGE_TYPES = ["image/jpeg", "image/png", "image/webp"];
export const MAX_IMAGE_BYTES = 5 * 1024 * 1024;
export const MAX_CREDIT = 200;
export const RIGHTS_LABEL = "I confirm VH Movie has the right to use this image";

const KIND_LABELS: Record<ImageKind, string> = { poster: "Poster", backdrop: "Backdrop" };

/** Fast client feedback only; the backend checks bytes, dimensions and decodability (NFR-007). */
export function precheckImage(file: File): string | null {
  if (!ACCEPTED_IMAGE_TYPES.includes(file.type)) return "Choose a JPEG, PNG or WebP image.";
  if (file.size > MAX_IMAGE_BYTES) return "This file is larger than 5 MB. Choose a smaller image.";
  return null;
}

interface ImageBlockProps {
  movie: AdminMovieDto;
  kind: ImageKind;
  onChange: (movie: AdminMovieDto) => void;
}

function ImageBlock({ movie, kind, onChange }: ImageBlockProps) {
  const { refreshUser } = useAuth();
  const baseId = useId();
  const id = (name: string) => `${baseId}-${name}`;
  const fileRef = useRef<HTMLInputElement>(null);
  const [file, setFile] = useState<File | null>(null);
  const [rights, setRights] = useState(false);
  const [credit, setCredit] = useState("");
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState<{ tone: "error" | "ok"; text: string } | null>(null);

  const image = movie[kind];
  const label = KIND_LABELS[kind];
  const removeBlocked = kind === "poster" && movie.status === "PUBLISHED";
  const creditTooLong = credit.trim().length > MAX_CREDIT;

  const fail = (err: unknown, fallback: string) => {
    if (isAccessLost(err)) void refreshUser();
    setMessage({ tone: "error", text: err instanceof Error && err.message ? err.message : fallback });
  };

  const handleFile = (chosen: File | null) => {
    setFile(null);
    setMessage(null);
    if (!chosen) return;
    const problem = precheckImage(chosen);
    if (problem) {
      setMessage({ tone: "error", text: problem });
      if (fileRef.current) fileRef.current.value = "";
      return;
    }
    setFile(chosen);
  };

  const handleUpload = async (event: FormEvent) => {
    event.preventDefault();
    if (!file || !rights || creditTooLong) return;
    setBusy(true);
    setMessage(null);
    try {
      const updated = await uploadAdminMovieImage(movie.id, kind, file, credit.trim() || null);
      onChange(updated);
      setFile(null);
      setRights(false);
      setCredit("");
      if (fileRef.current) fileRef.current.value = "";
      setMessage({ tone: "ok", text: `${label} uploaded.` });
    } catch (err) {
      fail(err, `Could not upload the ${kind}.`);
    } finally {
      setBusy(false);
    }
  };

  const handleRemove = async () => {
    setBusy(true);
    setMessage(null);
    try {
      onChange(await removeAdminMovieImage(movie.id, kind));
      setMessage({ tone: "ok", text: `${label} removed.` });
    } catch (err) {
      fail(err, `Could not remove the ${kind}.`);
    } finally {
      setBusy(false);
    }
  };

  return (
    <section aria-labelledby={id("heading")} className="space-y-4 rounded-xl border border-zinc-800 bg-zinc-950/40 p-4">
      <h3 id={id("heading")} className="text-base font-semibold text-white">
        {label}
      </h3>

      {image ? (
        <figure className="space-y-2">
          <div className={kind === "poster" ? "relative aspect-[2/3] w-40 overflow-hidden rounded-lg border border-zinc-800" : "relative aspect-video w-full max-w-md overflow-hidden rounded-lg border border-zinc-800"}>
            {/* unoptimized: the backend serves the re-encoded file; /_next/image must not re-fetch it. */}
            <Image src={image.url} alt={`Current ${kind} for ${movie.title}`} fill unoptimized sizes="(max-width: 640px) 100vw, 448px" className="object-cover" />
          </div>
          <figcaption className="text-xs text-zinc-400">
            {image.width} × {image.height} px{image.credit ? ` · Credit: ${image.credit}` : ""}
          </figcaption>
        </figure>
      ) : (
        <p className="text-sm text-zinc-400">No {kind} yet.</p>
      )}

      <form onSubmit={handleUpload} className="space-y-3" aria-label={`Upload ${kind}`}>
        <div className="space-y-1">
          <label htmlFor={id("file")} className={labelClass}>
            {image ? `Replace ${kind}` : `Choose ${kind}`}
          </label>
          <p id={id("rules")} className="text-xs text-zinc-400">
            {IMAGE_RULES}
          </p>
          <input
            ref={fileRef}
            id={id("file")}
            type="file"
            accept={ACCEPTED_IMAGE_TYPES.join(",")}
            aria-describedby={id("rules")}
            onChange={(e) => handleFile(e.target.files?.[0] ?? null)}
            className="block w-full text-sm text-zinc-300 file:mr-3 file:rounded-lg file:border-0 file:bg-zinc-800 file:px-3 file:py-2 file:text-sm file:font-medium file:text-zinc-100 hover:file:bg-zinc-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
          />
        </div>
        <label className="flex items-start gap-2 text-sm text-zinc-200">
          <input
            type="checkbox"
            checked={rights}
            required
            onChange={(e) => setRights(e.target.checked)}
            className="mt-0.5 h-4 w-4 shrink-0 accent-red-600 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
          />
          <span>{RIGHTS_LABEL}</span>
        </label>
        <div className="space-y-1">
          <label htmlFor={id("credit")} className={labelClass}>
            Credit (optional)
          </label>
          <input
            id={id("credit")}
            value={credit}
            onChange={(e) => setCredit(e.target.value)}
            aria-invalid={creditTooLong}
            aria-describedby={id("credit-hint")}
            className={inputClass}
          />
          <p id={id("credit-hint")} className={creditTooLong ? "text-xs text-red-400" : "text-xs text-zinc-500"}>
            Shown under the image, for example the photographer or studio. Up to {MAX_CREDIT} characters.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Button type="submit" size="sm" disabled={busy || !file || !rights || creditTooLong}>
            <Upload className="h-3.5 w-3.5" aria-hidden="true" />
            {busy ? "Working..." : `Upload ${kind}`}
          </Button>
          {image && (
            <Button
              type="button"
              size="sm"
              variant="outline"
              disabled={busy || removeBlocked}
              aria-describedby={removeBlocked ? id("remove-hint") : undefined}
              onClick={handleRemove}
            >
              <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
              Remove {kind}
            </Button>
          )}
        </div>
        {image && removeBlocked && (
          <p id={id("remove-hint")} className="text-xs text-zinc-400">
            A published movie needs a poster. Upload a replacement, or archive the movie first.
          </p>
        )}
      </form>

      <div aria-live="polite" role="status" className="min-h-[1.25rem] text-sm">
        {message && <p className={message.tone === "error" ? "text-red-300" : "text-emerald-300"}>{message.text}</p>}
      </div>
    </section>
  );
}

/** Poster and backdrop upload, replace and remove (FR-033, NFR-007). */
export function AdminMovieArtworkPanel({ movie, onChange }: { movie: AdminMovieDto; onChange: (movie: AdminMovieDto) => void }) {
  return (
    <section aria-labelledby="admin-movie-artwork" className="space-y-4 rounded-2xl border border-zinc-800 bg-zinc-900/40 p-4 sm:p-6">
      <div className="space-y-1">
        <h2 id="admin-movie-artwork" className="text-lg font-semibold text-white">
          Artwork
        </h2>
        <p className="text-sm text-zinc-400">A poster is required before publishing. Uploaded images are re-encoded and their metadata removed.</p>
      </div>
      <div className="grid gap-4 lg:grid-cols-2">
        <ImageBlock movie={movie} kind="poster" onChange={onChange} />
        <ImageBlock movie={movie} kind="backdrop" onChange={onChange} />
      </div>
    </section>
  );
}
