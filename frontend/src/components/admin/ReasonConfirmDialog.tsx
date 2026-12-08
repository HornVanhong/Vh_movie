"use client";

import { useEffect, useId, useRef, useState, type FormEvent } from "react";
import { FieldError, fieldErrorId } from "@/components/auth/FieldError";
import { Button } from "@/components/ui/button";

export const MAX_REASON_LENGTH = 500;

interface ReasonConfirmDialogProps {
  title: string;
  /** One or two sentences describing what will happen. */
  summary: string;
  confirmLabel: string;
  onCancel: () => void;
  /** Performs the action. A rejection keeps the dialog open and shows the error message inside it. */
  onConfirm: (reason: string) => Promise<void>;
}

const FOCUSABLE =
  'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';

function focusableIn(container: HTMLElement): HTMLElement[] {
  return Array.from(container.querySelectorAll<HTMLElement>(FOCUSABLE)).filter(
    (el) => !el.hasAttribute("data-focus-guard")
  );
}

/**
 * Modal confirmation that requires a 1–500 character reason (FR-020, FR-023, FR-024, NFR-006).
 * Mount it only while open: it takes focus on mount and returns it to the trigger on unmount.
 */
export function ReasonConfirmDialog({ title, summary, confirmLabel, onCancel, onConfirm }: ReasonConfirmDialogProps) {
  const baseId = useId();
  const titleId = `${baseId}-title`;
  const summaryId = `${baseId}-summary`;
  const reasonId = `${baseId}-reason`;
  const counterId = `${baseId}-count`;
  const dialogRef = useRef<HTMLDivElement>(null);
  const textareaRef = useRef<HTMLTextAreaElement>(null);
  const [reason, setReason] = useState("");
  const [touched, setTouched] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [serverError, setServerError] = useState<string | null>(null);

  const trimmedLength = reason.trim().length;
  const valid = trimmedLength >= 1 && trimmedLength <= MAX_REASON_LENGTH;
  const reasonError =
    trimmedLength > MAX_REASON_LENGTH
      ? `Reason must be ${MAX_REASON_LENGTH} characters or fewer.`
      : touched && trimmedLength === 0
        ? "Enter a reason."
        : undefined;

  useEffect(() => {
    const trigger = document.activeElement as HTMLElement | null;
    textareaRef.current?.focus();
    return () => {
      if (trigger && trigger.isConnected) trigger.focus();
    };
  }, []);

  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      const container = dialogRef.current;
      if (!container) return;
      if (event.key === "Escape") {
        event.preventDefault();
        if (!submitting) onCancel();
        return;
      }
      if (event.key !== "Tab") return;
      const items = focusableIn(container);
      if (items.length === 0) return;
      const first = items[0];
      const last = items[items.length - 1];
      const active = document.activeElement;
      const outside = !container.contains(active);
      if (event.shiftKey && (active === first || outside)) {
        event.preventDefault();
        last.focus();
      } else if (!event.shiftKey && (active === last || outside)) {
        event.preventDefault();
        first.focus();
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [onCancel, submitting]);

  const focusEdge = (edge: "first" | "last") => {
    const items = dialogRef.current ? focusableIn(dialogRef.current) : [];
    (edge === "first" ? items[0] : items[items.length - 1])?.focus();
  };

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setTouched(true);
    if (!valid || submitting) return;
    setSubmitting(true);
    setServerError(null);
    try {
      await onConfirm(reason.trim());
    } catch (err) {
      setServerError(err instanceof Error && err.message ? err.message : "The action could not be completed.");
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-[60] flex items-center justify-center bg-black/80 p-4">
      <div
        ref={dialogRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        aria-describedby={summaryId}
        className="w-full max-w-md rounded-2xl border border-zinc-800 bg-zinc-950 p-5 shadow-2xl"
      >
        <span tabIndex={0} data-focus-guard onFocus={() => focusEdge("last")} />
        <form onSubmit={handleSubmit} className="space-y-4">
          <h2 id={titleId} className="text-lg font-semibold text-white">
            {title}
          </h2>
          <p id={summaryId} className="text-sm text-zinc-300">
            {summary}
          </p>

          <div className="space-y-1.5">
            <label htmlFor={reasonId} className="block text-sm font-medium text-zinc-200">
              Reason (required)
            </label>
            <textarea
              ref={textareaRef}
              id={reasonId}
              rows={4}
              maxLength={MAX_REASON_LENGTH}
              value={reason}
              disabled={submitting}
              onChange={(e) => {
                setReason(e.target.value);
                setTouched(true);
              }}
              aria-invalid={Boolean(reasonError)}
              aria-describedby={reasonError ? `${counterId} ${fieldErrorId(reasonId)}` : counterId}
              className="w-full rounded-lg border border-zinc-700 bg-zinc-900 px-3 py-2 text-sm text-zinc-100 focus:border-red-500 focus:outline-none focus:ring-2 focus:ring-red-500"
            />
            <p id={counterId} className="text-xs text-zinc-400">
              {trimmedLength} / {MAX_REASON_LENGTH} characters
            </p>
            <FieldError inputId={reasonId} message={reasonError} />
          </div>

          {serverError && (
            <p role="alert" className="rounded-lg border border-red-500/30 bg-red-950/30 p-3 text-sm text-red-200">
              {serverError}
            </p>
          )}

          <div className="flex flex-wrap justify-end gap-2">
            <Button type="button" variant="ghost" disabled={submitting} onClick={onCancel}>
              Cancel
            </Button>
            <Button type="submit" disabled={!valid || submitting}>
              {submitting ? "Working..." : confirmLabel}
            </Button>
          </div>
        </form>
        <span tabIndex={0} data-focus-guard onFocus={() => focusEdge("first")} />
      </div>
    </div>
  );
}
