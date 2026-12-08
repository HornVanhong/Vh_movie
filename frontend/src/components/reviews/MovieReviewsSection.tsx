"use client";

import Link from "next/link";
import { useCallback, useEffect, useMemo, useState, type FormEvent } from "react";
import {
  AlertCircle,
  EyeOff,
  MessageSquare,
  Pencil,
  RefreshCw,
  Star,
  Trash2,
} from "lucide-react";
import { PaginationControls } from "@/components/movies/PaginationControls";
import { StarRatingInput } from "@/components/reviews/StarRatingInput";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { useAuth } from "@/context/auth-context";
import { ApiClientError } from "@/lib/api-client";
import {
  createReview,
  deleteReview,
  fetchMovieReviews,
  updateReview,
} from "@/lib/reviews-api";
import type { MovieReviewsResponseDto, ReviewDto } from "@/types/review";
import { APP_NAME } from "@/lib/brand";
import { moviePagePath } from "@/lib/catalogue-api";
import type { MovieRef } from "@/types/catalogue";

interface MovieReviewsSectionProps {
  /** TMDB movie or VH Movie catalogue entry (SPEC-007 FR-041). */
  movie: MovieRef;
  movieTitle: string;
}

const MAX_CONTENT_LENGTH = 2000;

function formatReviewDate(isoDate: string): string {
  const date = new Date(isoDate);
  if (Number.isNaN(date.getTime())) return isoDate;
  return date.toLocaleDateString("en-US", {
    year: "numeric",
    month: "short",
    day: "numeric",
  });
}

function renderStaticStars(rating: number) {
  return (
    <div className="inline-flex items-center gap-0.5" aria-label={`${rating} out of 5 stars`}>
      {[1, 2, 3, 4, 5].map((star) => (
        <Star
          key={star}
          className={
            star <= rating
              ? "h-4 w-4 fill-amber-400 text-amber-400"
              : "h-4 w-4 text-zinc-700"
          }
          aria-hidden="true"
        />
      ))}
    </div>
  );
}

export function MovieReviewsSection({
  movie,
  movieTitle,
}: MovieReviewsSectionProps) {
  // Depend on the primitives, not the object, so a new ref with the same movie does not refetch.
  const { source, id } = movie;
  const ref = useMemo(() => ({ source, id }) as MovieRef, [source, id]);
  const { user, loading: authLoading } = useAuth();
  const [page, setPage] = useState(1);
  const [data, setData] = useState<MovieReviewsResponseDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadNonce, setReloadNonce] = useState(0);

  // Create form state
  const [newRating, setNewRating] = useState(0);
  const [newContent, setNewContent] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  // Edit / Delete state
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editRating, setEditRating] = useState(5);
  const [editContent, setEditContent] = useState("");
  const [savingEdit, setSavingEdit] = useState(false);
  const [editError, setEditError] = useState<string | null>(null);
  const [confirmDeleteId, setConfirmDeleteId] = useState<string | null>(null);
  const [deletingId, setDeletingId] = useState<string | null>(null);

  const loadReviews = useCallback(
    async (targetPage: number, signal?: AbortSignal) => {
      setLoading(true);
      setError(null);
      try {
        const res = await fetchMovieReviews(ref, targetPage, 10, signal);
        setData(res);
      } catch (err) {
        if ((err as Error).name === "AbortError") return;
        setError(err instanceof Error ? err.message : "Failed to load reviews.");
      } finally {
        if (!signal?.aborted) {
          setLoading(false);
        }
      }
    },
    [ref]
  );

  useEffect(() => {
    const controller = new AbortController();
    void loadReviews(page, controller.signal);
    return () => controller.abort();
  }, [page, reloadNonce, user?.id, loadReviews]);

  const userHasReview = Boolean(
    user && data?.reviews.items.some((review) => review.isOwner)
  );

  const handleCreate = async (event: FormEvent) => {
    event.preventDefault();
    setFormError(null);

    if (newRating < 1 || newRating > 5) {
      setFormError("Please select a rating between 1 and 5 stars.");
      return;
    }

    const trimmed = newContent.trim();
    if (trimmed.length > MAX_CONTENT_LENGTH) {
      setFormError("Review text must not exceed 2000 characters.");
      return;
    }

    setSubmitting(true);
    try {
      await createReview(ref, {
        rating: newRating,
        content: trimmed || null,
      });
      setNewRating(0);
      setNewContent("");
      setPage(1);
      setReloadNonce((n) => n + 1);
    } catch (err) {
      setFormError(err instanceof Error ? err.message : "Failed to submit review.");
    } finally {
      setSubmitting(false);
    }
  };

  const startEdit = (review: ReviewDto) => {
    setEditingId(review.id);
    setEditRating(review.rating);
    setEditContent(review.content ?? "");
    setEditError(null);
    setConfirmDeleteId(null);
  };

  const handleSaveEdit = async (event: FormEvent, reviewId: string) => {
    event.preventDefault();
    setEditError(null);

    if (editRating < 1 || editRating > 5) {
      setEditError("Please select a rating between 1 and 5 stars.");
      return;
    }

    const trimmed = editContent.trim();
    if (trimmed.length > MAX_CONTENT_LENGTH) {
      setEditError("Review text must not exceed 2000 characters.");
      return;
    }

    setSavingEdit(true);
    try {
      await updateReview(reviewId, {
        rating: editRating,
        content: trimmed || null,
      });
      setEditingId(null);
      setReloadNonce((n) => n + 1);
    } catch (err) {
      if (err instanceof ApiClientError && err.code === "REVIEW_HIDDEN") {
        // Hidden by a moderator while the form was open (FR-011 amendment): leave edit mode and reload.
        setEditingId(null);
        setError("This review was hidden by a moderator and can no longer be edited. You can still delete it.");
        setReloadNonce((n) => n + 1);
        return;
      }
      setEditError(err instanceof Error ? err.message : "Failed to update review.");
    } finally {
      setSavingEdit(false);
    }
  };

  const handleConfirmDelete = async (reviewId: string) => {
    setDeletingId(reviewId);
    setError(null);
    try {
      await deleteReview(reviewId);
      setConfirmDeleteId(null);
      setReloadNonce((n) => n + 1);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to delete review.");
    } finally {
      setDeletingId(null);
    }
  };

  return (
    <section
      aria-labelledby="heading-reviews"
      className="mx-auto mt-12 max-w-7xl space-y-6 px-4 sm:px-6 lg:px-8"
    >
      <div className="flex flex-col gap-3 border-b border-zinc-800 pb-4 sm:flex-row sm:items-center sm:justify-between">
        <div className="space-y-1">
          <h2 id="heading-reviews" className="text-xl font-bold text-white sm:text-2xl">
            Community Reviews
          </h2>
          <p className="text-sm text-zinc-400">
            Ratings and reviews from {APP_NAME} members for {movieTitle}.
          </p>
        </div>

        {data && (
          <div className="inline-flex w-fit items-center gap-2 rounded-xl border border-zinc-800 bg-zinc-900/80 px-4 py-2 text-sm">
            {data.reviewCount > 0 && data.averageRating !== null ? (
              <>
                <Star className="h-4 w-4 fill-amber-400 text-amber-400" aria-hidden="true" />
                <span className="font-bold text-white">
                  {data.averageRating.toFixed(1)} / 5
                </span>
                <span className="text-zinc-400">
                  · {data.reviewCount} {data.reviewCount === 1 ? "review" : "reviews"}
                </span>
              </>
            ) : (
              <span className="text-zinc-400">No reviews yet</span>
            )}
          </div>
        )}
      </div>

      {/* Create Review Form / Auth CTA */}
      {!authLoading && !user && (
        <div className="flex flex-col items-start justify-between gap-4 rounded-xl border border-zinc-800 bg-zinc-900/60 p-5 sm:flex-row sm:items-center">
          <div className="flex items-center gap-3 text-sm text-zinc-300">
            <MessageSquare className="h-5 w-5 text-red-400" aria-hidden="true" />
            <span>Have you watched {movieTitle}? Sign in to leave a 1–5 star rating.</span>
          </div>
          <Link
            href={`/login?next=${encodeURIComponent(moviePagePath(ref))}`}
            className="inline-flex h-9 shrink-0 items-center rounded-lg bg-red-600 px-4 text-sm font-semibold text-white transition-colors hover:bg-red-500 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
          >
            Sign in to write a review
          </Link>
        </div>
      )}

      {!authLoading && user && !userHasReview && (
        <form
          onSubmit={handleCreate}
          className="space-y-4 rounded-xl border border-zinc-800 bg-zinc-900/70 p-5"
        >
          <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
            <h3 className="text-base font-semibold text-white">Write a review</h3>
            <StarRatingInput
              value={newRating}
              onChange={setNewRating}
              disabled={submitting}
              label="Your star rating"
            />
          </div>

          <div className="space-y-1.5">
            <label
              htmlFor="new-review-content"
              className="block text-xs font-medium text-zinc-300"
            >
              Review notes (optional)
            </label>
            <textarea
              id="new-review-content"
              rows={3}
              maxLength={MAX_CONTENT_LENGTH}
              value={newContent}
              onChange={(e) => setNewContent(e.target.value)}
              disabled={submitting}
              placeholder="Share what stood out without spoiling the ending..."
              className="w-full rounded-lg border border-zinc-800 bg-zinc-950 px-3.5 py-2.5 text-sm text-zinc-100 placeholder:text-zinc-500 focus:border-red-500 focus:outline-none focus:ring-1 focus:ring-red-500"
            />
            <div className="flex items-center justify-between text-xs text-zinc-500">
              <span>{newContent.trim().length} / {MAX_CONTENT_LENGTH} characters</span>
            </div>
          </div>

          {formError && (
            <p role="alert" className="text-sm text-red-400">
              {formError}
            </p>
          )}

          <div className="flex justify-end">
            <Button type="submit" disabled={submitting}>
              {submitting ? "Submitting..." : "Submit Review"}
            </Button>
          </div>
        </form>
      )}

      {error && (
        <div
          role="alert"
          className="flex flex-col items-start justify-between gap-3 rounded-xl border border-red-500/30 bg-red-950/30 p-4 text-sm text-red-200 sm:flex-row sm:items-center"
        >
          <div className="flex items-center gap-2">
            <AlertCircle className="h-4 w-4 text-red-400" aria-hidden="true" />
            <span>{error}</span>
          </div>
          <Button
            type="button"
            variant="secondary"
            size="sm"
            onClick={() => setReloadNonce((n) => n + 1)}
          >
            <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
            Try Again
          </Button>
        </div>
      )}

      {loading && !data ? (
        <div aria-busy="true" className="space-y-3">
          {Array.from({ length: 2 }).map((_, i) => (
            <Skeleton key={i} className="h-28 w-full rounded-xl" />
          ))}
        </div>
      ) : data && data.reviews.items.length === 0 ? (
        <div className="rounded-xl border border-zinc-800 bg-zinc-900/50 p-6 text-sm text-zinc-400">
          No reviews yet. Be the first to rate this movie.
        </div>
      ) : data ? (
        <div className="space-y-4">
          {data.reviews.items.map((review) => {
            const isEdited =
              new Date(review.updatedAt).getTime() -
                new Date(review.createdAt).getTime() >
              1000;
            const isEditing = editingId === review.id;
            const confirmingDelete = confirmDeleteId === review.id;

            return (
              <article
                key={review.id}
                className="rounded-xl border border-zinc-800 bg-zinc-900/60 p-5"
              >
                {isEditing ? (
                  <form
                    onSubmit={(e) => handleSaveEdit(e, review.id)}
                    className="space-y-4"
                  >
                    <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
                      <span className="text-sm font-semibold text-white">
                        Edit your review
                      </span>
                      <StarRatingInput
                        value={editRating}
                        onChange={setEditRating}
                        disabled={savingEdit}
                        label="Edit star rating"
                      />
                    </div>

                    <textarea
                      aria-label="Edit review notes"
                      rows={3}
                      maxLength={MAX_CONTENT_LENGTH}
                      value={editContent}
                      onChange={(e) => setEditContent(e.target.value)}
                      disabled={savingEdit}
                      className="w-full rounded-lg border border-zinc-800 bg-zinc-950 px-3.5 py-2.5 text-sm text-zinc-100 focus:border-red-500 focus:outline-none focus:ring-1 focus:ring-red-500"
                    />
                    <p className="text-xs text-zinc-500">
                      {editContent.trim().length} / {MAX_CONTENT_LENGTH} characters
                    </p>

                    {editError && (
                      <p role="alert" className="text-sm text-red-400">
                        {editError}
                      </p>
                    )}

                    <div className="flex items-center justify-end gap-2">
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        disabled={savingEdit}
                        onClick={() => setEditingId(null)}
                      >
                        Cancel
                      </Button>
                      <Button type="submit" size="sm" disabled={savingEdit}>
                        {savingEdit ? "Saving..." : "Save Changes"}
                      </Button>
                    </div>
                  </form>
                ) : (
                  <div className="space-y-3">
                    <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
                      <div className="flex flex-wrap items-center gap-2.5">
                        <span className="font-semibold text-white">
                          {review.authorDisplayName}
                        </span>
                        {review.isOwner && (
                          <span className="rounded-full border border-red-500/30 bg-red-500/10 px-2 py-0.5 text-[11px] font-semibold text-red-300">
                            Your review
                          </span>
                        )}
                        {review.hiddenByModerator && (
                          <span className="inline-flex items-center gap-1 rounded-full border border-amber-500/40 bg-amber-500/10 px-2 py-0.5 text-[11px] font-semibold text-amber-200">
                            <EyeOff className="h-3 w-3" aria-hidden="true" />
                            Hidden by moderator
                          </span>
                        )}
                        <span className="text-xs text-zinc-400">
                          {formatReviewDate(review.createdAt)}
                        </span>
                        {isEdited && (
                          <span className="text-xs text-zinc-500">(Edited)</span>
                        )}
                      </div>

                      {renderStaticStars(review.rating)}
                    </div>

                    {review.content && (
                      <p className="whitespace-pre-wrap text-sm leading-relaxed text-zinc-200">
                        {review.content}
                      </p>
                    )}

                    {review.hiddenByModerator && (
                      <p className="text-xs text-amber-200/90">
                        Only you can see this review. It does not count toward the average rating and cannot be
                        edited; you can delete it and write a new one.{" "}
                        <Link href="/help" className="underline underline-offset-2 hover:text-amber-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500 rounded">
                          Learn more
                        </Link>
                      </p>
                    )}

                    {review.isOwner && (
                      <div className="flex flex-wrap items-center gap-2 pt-1">
                        {confirmingDelete ? (
                          <div className="flex items-center gap-2 rounded-lg border border-red-500/30 bg-red-950/30 px-3 py-1.5 text-xs">
                            <span className="text-red-200">Delete your review?</span>
                            <Button
                              type="button"
                              variant="default"
                              size="sm"
                              disabled={deletingId === review.id}
                              onClick={() => handleConfirmDelete(review.id)}
                            >
                              {deletingId === review.id
                                ? "Deleting..."
                                : "Confirm Delete"}
                            </Button>
                            <Button
                              type="button"
                              variant="ghost"
                              size="sm"
                              disabled={deletingId === review.id}
                              onClick={() => setConfirmDeleteId(null)}
                            >
                              Cancel
                            </Button>
                          </div>
                        ) : (
                          <>
                            {!review.hiddenByModerator && (
                              <Button
                                type="button"
                                variant="secondary"
                                size="sm"
                                onClick={() => startEdit(review)}
                              >
                                <Pencil className="h-3.5 w-3.5" aria-hidden="true" />
                                Edit
                              </Button>
                            )}
                            <Button
                              type="button"
                              variant="outline"
                              size="sm"
                              onClick={() => setConfirmDeleteId(review.id)}
                            >
                              <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                              Delete
                            </Button>
                          </>
                        )}
                      </div>
                    )}
                  </div>
                )}
              </article>
            );
          })}

          <PaginationControls
            page={data.reviews.page}
            totalPages={data.reviews.totalPages}
            onPageChange={setPage}
            disabled={loading}
          />
        </div>
      ) : null}
    </section>
  );
}
