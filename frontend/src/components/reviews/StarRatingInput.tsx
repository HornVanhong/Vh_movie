"use client";

import { useRef, useState, type KeyboardEvent } from "react";
import { Star } from "lucide-react";

interface StarRatingInputProps {
  value: number;
  onChange: (nextRating: number) => void;
  disabled?: boolean;
  label?: string;
}

export function StarRatingInput({
  value,
  onChange,
  disabled = false,
  label = "Star rating",
}: StarRatingInputProps) {
  const [hovered, setHovered] = useState(0);
  const displayValue = hovered > 0 ? hovered : value;
  const starRefs = useRef<Array<HTMLButtonElement | null>>([]);
  // Roving tabindex (WAI-ARIA radio group): one Tab stop on the checked star,
  // or the first star when nothing is selected yet.
  const tabStop = value >= 1 && value <= 5 ? value : 1;

  const selectAndFocus = (star: number) => {
    onChange(star);
    starRefs.current[star - 1]?.focus();
  };

  const handleKeyDown = (event: KeyboardEvent<HTMLButtonElement>, star: number) => {
    let next: number | null = null;
    if (event.key === "ArrowRight" || event.key === "ArrowUp") next = star === 5 ? 1 : star + 1;
    else if (event.key === "ArrowLeft" || event.key === "ArrowDown") next = star === 1 ? 5 : star - 1;
    else if (event.key === "Home") next = 1;
    else if (event.key === "End") next = 5;
    if (next === null) return;
    event.preventDefault();
    selectAndFocus(next);
  };

  return (
    <div
      role="radiogroup"
      aria-label={label}
      className="inline-flex items-center gap-1"
      onMouseLeave={() => setHovered(0)}
    >
      {[1, 2, 3, 4, 5].map((star) => {
        const filled = star <= displayValue;
        const checked = value === star;
        return (
          <button
            key={star}
            ref={(el) => {
              starRefs.current[star - 1] = el;
            }}
            type="button"
            role="radio"
            aria-checked={checked}
            aria-label={`${star} ${star === 1 ? "star" : "stars"}`}
            tabIndex={star === tabStop ? 0 : -1}
            disabled={disabled}
            onKeyDown={(event) => handleKeyDown(event, star)}
            onMouseEnter={() => setHovered(star)}
            onClick={() => onChange(star)}
            className="rounded-md p-1 transition-transform hover:scale-110 disabled:cursor-not-allowed disabled:opacity-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
          >
            <Star
              className={
                filled
                  ? "h-6 w-6 fill-amber-400 text-amber-400"
                  : "h-6 w-6 text-zinc-600"
              }
              aria-hidden="true"
            />
          </button>
        );
      })}
    </div>
  );
}
