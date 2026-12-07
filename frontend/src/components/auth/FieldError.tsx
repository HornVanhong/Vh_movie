"use client";

import { useEffect, useState } from "react";

/** Stable id for a field's error message, used by `aria-describedby`. */
export function fieldErrorId(inputId: string): string {
  return `${inputId}-error`;
}

/** Accessibility props that link an input to its error message. */
export function fieldErrorProps(inputId: string, message?: string) {
  return {
    "aria-invalid": Boolean(message),
    "aria-describedby": message ? fieldErrorId(inputId) : undefined,
  };
}

export function FieldError({ inputId, message }: { inputId: string; message?: string }) {
  if (!message) return null;
  return (
    <p id={fieldErrorId(inputId)} className="text-xs text-red-400">
      {message}
    </p>
  );
}

/**
 * Moves focus to the first invalid field after the errors have rendered, so
 * screen readers announce the field label together with its linked error.
 * `fieldOrder` maps error keys to input ids in visual order.
 */
export function useFocusFirstInvalid(
  fieldErrors: Record<string, string>,
  fieldOrder: Array<[key: string, inputId: string]>
) {
  const [request, setRequest] = useState(0);

  useEffect(() => {
    if (request === 0) return;
    const first = fieldOrder.find(([key]) => fieldErrors[key]);
    if (first) document.getElementById(first[1])?.focus();
    // Run only when a new focus request is made after a failed submit.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [request]);

  return () => setRequest((n) => n + 1);
}
