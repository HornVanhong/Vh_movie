"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useId, useState, type FormEvent } from "react";
import { AlertTriangle, ArrowLeft, ExternalLink, RefreshCw } from "lucide-react";
import { FieldError, fieldErrorId } from "@/components/auth/FieldError";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/context/auth-context";
import { createAdminMovie, fetchAdminMovie, updateAdminMovie } from "@/lib/admin-api";
import { ApiClientError } from "@/lib/api-client";
import { catalogueMoviePath } from "@/lib/catalogue-api";
import { CATALOGUE_GENRES, CATALOGUE_GENRE_LABELS, MAX_GENRES } from "@/lib/catalogue-genres";
import type { AdminMovieDto, CatalogueGenre, CatalogueMovieInput } from "@/types/catalogue";
import { AdminDataState } from "./AdminDataState";
import { AdminMovieArtworkPanel } from "./AdminMovieArtworkPanel";
import { AdminMovieStatusPanel } from "./AdminMovieStatusPanel";
import { UUID_PATTERN, inputClass, labelClass } from "./format";
import { CONFLICT_MESSAGE, MovieStatusBadge } from "./movieStatus";
import { isAccessLost, useAdminResource } from "./useAdminResource";

export const MAX_TITLE = 300;
export const MAX_OVERVIEW = 2000;
export const TRAILER_HINT =
  "Optional. A YouTube link starting with https://, for example https://www.youtube.com/watch?v=… or https://youtu.be/…. Other sites are not accepted.";

type FieldName = "title" | "overview" | "releaseDate" | "runtimeMinutes" | "genres" | "trailerUrl";
type FieldErrors = Partial<Record<FieldName, string>>;

const FIELD_ORDER: FieldName[] = ["title", "overview", "releaseDate", "runtimeMinutes", "genres", "trailerUrl"];

interface FormState {
  title: string;
  overview: string;
  releaseDate: string;
  runtimeMinutes: string;
  genres: CatalogueGenre[];
  trailerUrl: string;
}

const EMPTY_FORM: FormState = { title: "", overview: "", releaseDate: "", runtimeMinutes: "", genres: [], trailerUrl: "" };

function formFrom(movie: AdminMovieDto): FormState {
  return {
    title: movie.title,
    overview: movie.overview ?? "",
    releaseDate: movie.releaseDate ?? "",
    runtimeMinutes: movie.runtimeMinutes == null ? "" : String(movie.runtimeMinutes),
    genres: movie.genres,
    trailerUrl: movie.trailerYoutubeKey ? `https://www.youtube.com/watch?v=${movie.trailerYoutubeKey}` : "",
  };
}

/** Client checks give fast feedback only; the backend still validates everything. */
function validate(form: FormState): FieldErrors {
  const errors: FieldErrors = {};
  const title = form.title.trim();
  if (!title) errors.title = "Enter a title.";
  else if (title.length > MAX_TITLE) errors.title = `Title must be ${MAX_TITLE} characters or fewer.`;
  if (form.overview.trim().length > MAX_OVERVIEW) errors.overview = `Overview must be ${MAX_OVERVIEW} characters or fewer.`;
  if (form.runtimeMinutes.trim()) {
    const n = Number(form.runtimeMinutes);
    if (!Number.isInteger(n) || n < 1 || n > 999) errors.runtimeMinutes = "Runtime must be a whole number from 1 to 999.";
  }
  if (form.genres.length > MAX_GENRES) errors.genres = `Choose at most ${MAX_GENRES} genres.`;
  return errors;
}

function toInput(form: FormState): CatalogueMovieInput {
  return {
    title: form.title.trim(),
    overview: form.overview.trim() || null,
    releaseDate: form.releaseDate || null,
    runtimeMinutes: form.runtimeMinutes.trim() ? Number(form.runtimeMinutes) : null,
    // Keep the canonical order so an unchanged selection is not reported as a change.
    genres: CATALOGUE_GENRES.filter((g) => form.genres.includes(g)),
    trailerUrl: form.trailerUrl.trim() || null,
  };
}

function describedBy(...ids: Array<string | false | undefined>): string | undefined {
  const list = ids.filter(Boolean).join(" ");
  return list || undefined;
}

interface DetailsFormProps {
  /** Absent in create mode. Always the latest server copy, so saves use its current version. */
  movie?: AdminMovieDto;
  onSaved: (movie: AdminMovieDto) => void;
  onReload?: () => void;
}

/** Details form for create and edit (FR-030, FR-032, FR-034, NFR-006). */
function MovieDetailsForm({ movie, onSaved, onReload }: DetailsFormProps) {
  const { refreshUser } = useAuth();
  const baseId = useId();
  const id = (name: string) => `${baseId}-${name}`;
  const [form, setForm] = useState<FormState>(() => (movie ? formFrom(movie) : EMPTY_FORM));
  const [errors, setErrors] = useState<FieldErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [conflict, setConflict] = useState(false);
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);

  const update = <K extends keyof FormState>(key: K, value: FormState[K]) => {
    setForm((prev) => ({ ...prev, [key]: value }));
    setSaved(false);
  };

  const focusFirst = (found: FieldErrors) => {
    const first = FIELD_ORDER.find((f) => found[f]);
    if (first) document.getElementById(first === "genres" ? id("genre-0") : id(first))?.focus();
  };

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setFormError(null);
    setSaved(false);
    const found = validate(form);
    setErrors(found);
    if (Object.keys(found).length > 0) {
      focusFirst(found);
      return;
    }
    setSaving(true);
    try {
      const input = toInput(form);
      const result = movie ? await updateAdminMovie(movie.id, input, movie.version) : await createAdminMovie(input);
      setConflict(false);
      setSaved(Boolean(movie));
      onSaved(result);
    } catch (err) {
      if (isAccessLost(err)) void refreshUser();
      if (err instanceof ApiClientError && err.code === "MOVIE_VERSION_CONFLICT") {
        setConflict(true); // typed input stays on screen until the admin reloads
      } else if (err instanceof ApiClientError && err.fieldErrors.length > 0) {
        const mapped: FieldErrors = {};
        for (const fe of err.fieldErrors) {
          const field = (FIELD_ORDER as string[]).includes(fe.field) ? (fe.field as FieldName) : null;
          if (field && !mapped[field]) mapped[field] = fe.message;
        }
        setErrors(mapped);
        if (Object.keys(mapped).length === 0) setFormError(err.message);
        else focusFirst(mapped);
      } else {
        setFormError(err instanceof Error && err.message ? err.message : "Could not save the movie.");
      }
    } finally {
      setSaving(false);
    }
  };

  const atGenreLimit = form.genres.length >= MAX_GENRES;
  const overviewLength = form.overview.trim().length;

  return (
    <form onSubmit={handleSubmit} noValidate aria-labelledby={id("heading")} className="space-y-5 rounded-2xl border border-zinc-800 bg-zinc-900/40 p-4 sm:p-6">
      <h2 id={id("heading")} className="text-lg font-semibold text-white">
        Details
      </h2>

      {conflict && (
        <div role="alert" className="flex flex-col items-start gap-3 rounded-xl border border-amber-500/40 bg-amber-950/30 p-4 text-sm text-amber-100 sm:flex-row sm:items-center sm:justify-between">
          <span className="flex items-center gap-2">
            <AlertTriangle className="h-4 w-4 shrink-0 text-amber-300" aria-hidden="true" />
            {CONFLICT_MESSAGE}
          </span>
          {onReload && (
            <Button type="button" variant="secondary" size="sm" onClick={onReload}>
              <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
              Reload
            </Button>
          )}
        </div>
      )}

      <div className="space-y-1">
        <label htmlFor={id("title")} className={labelClass}>
          Title <span aria-hidden="true">*</span>
          <span className="sr-only">(required)</span>
        </label>
        <input
          id={id("title")}
          value={form.title}
          maxLength={MAX_TITLE + 50}
          required
          aria-invalid={Boolean(errors.title)}
          aria-describedby={describedBy(errors.title && fieldErrorId(id("title")))}
          onChange={(e) => update("title", e.target.value)}
          className={inputClass}
        />
        <FieldError inputId={id("title")} message={errors.title} />
      </div>

      <div className="space-y-1">
        <label htmlFor={id("overview")} className={labelClass}>
          Overview
        </label>
        <textarea
          id={id("overview")}
          value={form.overview}
          rows={5}
          aria-invalid={Boolean(errors.overview)}
          aria-describedby={describedBy(id("overview-count"), errors.overview && fieldErrorId(id("overview")))}
          onChange={(e) => update("overview", e.target.value)}
          className={`${inputClass} h-auto py-2`}
        />
        <p id={id("overview-count")} className={overviewLength > MAX_OVERVIEW ? "text-xs text-red-400" : "text-xs text-zinc-500"}>
          {overviewLength} / {MAX_OVERVIEW} characters
        </p>
        <FieldError inputId={id("overview")} message={errors.overview} />
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <div className="space-y-1">
          <label htmlFor={id("releaseDate")} className={labelClass}>
            Release date
          </label>
          <input
            id={id("releaseDate")}
            type="date"
            value={form.releaseDate}
            aria-invalid={Boolean(errors.releaseDate)}
            aria-describedby={describedBy(errors.releaseDate && fieldErrorId(id("releaseDate")))}
            onChange={(e) => update("releaseDate", e.target.value)}
            className={inputClass}
          />
          <FieldError inputId={id("releaseDate")} message={errors.releaseDate} />
        </div>
        <div className="space-y-1">
          <label htmlFor={id("runtimeMinutes")} className={labelClass}>
            Runtime (minutes)
          </label>
          <input
            id={id("runtimeMinutes")}
            type="number"
            inputMode="numeric"
            min={1}
            max={999}
            value={form.runtimeMinutes}
            aria-invalid={Boolean(errors.runtimeMinutes)}
            aria-describedby={describedBy(errors.runtimeMinutes && fieldErrorId(id("runtimeMinutes")))}
            onChange={(e) => update("runtimeMinutes", e.target.value)}
            className={inputClass}
          />
          <FieldError inputId={id("runtimeMinutes")} message={errors.runtimeMinutes} />
        </div>
      </div>

      <fieldset
        aria-describedby={describedBy(id("genres-hint"), errors.genres && fieldErrorId(id("genres")))}
        aria-invalid={Boolean(errors.genres)}
        className="space-y-2"
      >
        <legend className={labelClass}>Genres</legend>
        <p id={id("genres-hint")} className="text-xs text-zinc-500">
          {atGenreLimit
            ? `You have chosen ${MAX_GENRES} genres, the maximum. Clear one to choose another.`
            : `Choose up to ${MAX_GENRES}.`}
        </p>
        <div className="grid grid-cols-2 gap-2 sm:grid-cols-3 lg:grid-cols-4">
          {CATALOGUE_GENRES.map((g, i) => {
            const checked = form.genres.includes(g);
            return (
              <label key={g} className="flex items-center gap-2 text-sm text-zinc-200 has-[:disabled]:text-zinc-500">
                <input
                  id={id(`genre-${i}`)}
                  type="checkbox"
                  checked={checked}
                  disabled={!checked && atGenreLimit}
                  onChange={() => update("genres", checked ? form.genres.filter((x) => x !== g) : [...form.genres, g])}
                  className="h-4 w-4 rounded border-zinc-600 bg-zinc-900 accent-red-600 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
                />
                {CATALOGUE_GENRE_LABELS[g]}
              </label>
            );
          })}
        </div>
        <FieldError inputId={id("genres")} message={errors.genres} />
      </fieldset>

      <div className="space-y-1">
        <label htmlFor={id("trailerUrl")} className={labelClass}>
          YouTube trailer URL
        </label>
        <input
          id={id("trailerUrl")}
          type="url"
          inputMode="url"
          maxLength={2048}
          value={form.trailerUrl}
          aria-invalid={Boolean(errors.trailerUrl)}
          aria-describedby={describedBy(id("trailer-hint"), errors.trailerUrl && fieldErrorId(id("trailerUrl")))}
          onChange={(e) => update("trailerUrl", e.target.value)}
          className={inputClass}
        />
        <p id={id("trailer-hint")} className="text-xs text-zinc-500">
          {TRAILER_HINT}
        </p>
        <FieldError inputId={id("trailerUrl")} message={errors.trailerUrl} />
      </div>

      {formError && (
        <p role="alert" className="rounded-lg border border-red-500/30 bg-red-950/30 p-3 text-sm text-red-200">
          {formError}
        </p>
      )}
      <p role="status" className="text-sm text-emerald-300">
        {saved ? "Changes saved." : ""}
      </p>

      <Button type="submit" disabled={saving}>
        {saving ? "Saving..." : movie ? "Save changes" : "Create draft"}
      </Button>
    </form>
  );
}

const backLinkClass =
  "inline-flex items-center gap-1.5 rounded text-xs font-medium text-zinc-300 hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500";

/** `/admin/movies/new` and `/admin/movies/[id]` (SPEC-007 §2.12). */
export function AdminMovieEditorClient({ movieId }: { movieId?: string }) {
  const router = useRouter();

  if (!movieId) {
    return (
      <section aria-labelledby="admin-movie-heading" className="space-y-5">
        <Link href="/admin/movies" className={backLinkClass}>
          <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
          All movies
        </Link>
        <div className="space-y-1">
          <h1 id="admin-movie-heading" className="text-2xl font-bold text-white">
            Add movie
          </h1>
          <p className="text-sm text-zinc-400">New entries start as drafts. Add artwork and publish from the next page.</p>
        </div>
        <MovieDetailsForm onSaved={(created) => router.push(`/admin/movies/${encodeURIComponent(created.id)}`)} />
      </section>
    );
  }
  return <EditMovie movieId={movieId} />;
}

function EditMovie({ movieId }: { movieId: string }) {
  const validId = UUID_PATTERN.test(movieId);
  const [formKey, setFormKey] = useState(0);
  // null = not found (unknown, malformed or deleted entry).
  const load = useCallback(
    async (signal: AbortSignal): Promise<AdminMovieDto | null> => {
      if (!validId) return null;
      try {
        return await fetchAdminMovie(movieId, signal);
      } catch (err) {
        if (err instanceof ApiClientError && err.status === 404) return null;
        throw err;
      }
    },
    [movieId, validId]
  );
  const { data: movie, setData, loading, error, retry } = useAdminResource(load);

  // Fetch first, then swap data and remount the form together, so it never resets to stale values.
  const reload = useCallback(async () => {
    try {
      const fresh = validId ? await fetchAdminMovie(movieId) : null;
      setData(fresh);
      setFormKey((k) => k + 1);
    } catch {
      retry();
    }
  }, [movieId, validId, setData, retry]);

  const notFound = !loading && !error && movie === null;

  return (
    <section aria-labelledby="admin-movie-heading" className="space-y-5">
      <Link href="/admin/movies" className={backLinkClass}>
        <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
        All movies
      </Link>

      {notFound ? (
        <div className="space-y-2 rounded-xl border border-zinc-800 bg-zinc-900/50 p-6">
          <h1 id="admin-movie-heading" className="text-2xl font-bold text-white">
            Movie not found
          </h1>
          <p className="text-sm text-zinc-400">This entry does not exist or was deleted.</p>
        </div>
      ) : (
        <>
          <div className="flex flex-wrap items-center gap-3">
            <h1 id="admin-movie-heading" className="break-words text-2xl font-bold text-white">
              {movie ? `Edit: ${movie.title}` : "Edit movie"}
            </h1>
            {movie && <MovieStatusBadge status={movie.status} />}
            {movie?.status === "PUBLISHED" && (
              <Link href={catalogueMoviePath(movie.id)} className={backLinkClass}>
                View public page
                <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
              </Link>
            )}
          </div>
          <AdminDataState loading={loading} error={error} isEmpty={!movie} emptyMessage="Movie not found." onRetry={retry}>
            {movie && (
              <div className="space-y-6">
                <MovieDetailsForm key={formKey} movie={movie} onSaved={setData} onReload={() => void reload()} />
                <AdminMovieArtworkPanel movie={movie} onChange={setData} />
                <AdminMovieStatusPanel movie={movie} onChange={setData} onReload={() => void reload()} />
              </div>
            )}
          </AdminDataState>
        </>
      )}
    </section>
  );
}
