import { Film } from "lucide-react";

interface PosterPlaceholderProps {
  title: string;
  /** Set when the placeholder sits inside a link that already names the movie. */
  decorative?: boolean;
  className?: string;
  iconClassName?: string;
}

/** Shown when a movie has no poster or the poster image fails to load. */
export function PosterPlaceholder({
  title,
  decorative = false,
  className = "",
  iconClassName = "h-8 w-8",
}: PosterPlaceholderProps) {
  const a11y = decorative
    ? { "aria-hidden": true as const }
    : { role: "img", "aria-label": `No poster available for ${title}` };

  return (
    <div
      {...a11y}
      className={`flex h-full w-full flex-col items-center justify-center gap-2 ${className}`}
    >
      <Film className={iconClassName} aria-hidden="true" />
      <span className="text-xs font-medium" aria-hidden="true">
        No Poster
      </span>
    </div>
  );
}
