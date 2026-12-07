"use client";

import { useState } from "react";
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
            type="button"
            role="radio"
            aria-checked={checked}
            aria-label={`${star} ${star === 1 ? "star" : "stars"}`}
            disabled={disabled}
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
