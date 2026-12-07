"use client";

import { useEffect, useRef, useState } from "react";
import { Play, X } from "lucide-react";
import { isSafeYoutubeKey } from "@/lib/tmdb-images";
import type { VideoDto } from "@/types/movie";

interface TrailerModalProps {
  movieTitle: string;
  videos: VideoDto[];
  open: boolean;
  onClose: () => void;
  returnFocusTo?: HTMLElement | null;
}

export function getSafeTrailers(videos: VideoDto[]): VideoDto[] {
  return videos.filter(
    (v) => v.site === "YouTube" && isSafeYoutubeKey(v.key)
  );
}

export function TrailerModal({
  movieTitle,
  videos,
  open,
  onClose,
  returnFocusTo,
}: TrailerModalProps) {
  const safeVideos = getSafeTrailers(videos);
  const [selectedIndex, setSelectedIndex] = useState(0);
  const closeButtonRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    setSelectedIndex(0);
  }, [movieTitle, open]);

  useEffect(() => {
    if (!open) return;

    closeButtonRef.current?.focus();

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        event.preventDefault();
        onClose();
      }
    };

    window.addEventListener("keydown", handleKeyDown);
    return () => {
      window.removeEventListener("keydown", handleKeyDown);
      returnFocusTo?.focus();
    };
  }, [open, onClose, returnFocusTo]);

  if (!open || safeVideos.length === 0) return null;

  const activeVideo = safeVideos[selectedIndex] ?? safeVideos[0];
  const embedUrl = `https://www.youtube-nocookie.com/embed/${encodeURIComponent(
    activeVideo.key.trim()
  )}?autoplay=1&rel=0`;

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="trailer-modal-title"
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/85 p-4 backdrop-blur-sm"
      onClick={(e) => {
        if (e.target === e.currentTarget) {
          onClose();
        }
      }}
    >
      <div className="w-full max-w-4xl overflow-hidden rounded-2xl border border-zinc-800 bg-zinc-950 shadow-2xl">
        <div className="flex items-center justify-between border-b border-zinc-800 px-5 py-3.5">
          <div className="flex items-center gap-2.5 min-w-0">
            <Play className="h-4 w-4 shrink-0 text-red-500" aria-hidden="true" />
            <h2
              id="trailer-modal-title"
              className="truncate text-sm font-semibold text-white sm:text-base"
            >
              {movieTitle} — {activeVideo.name}
            </h2>
          </div>

          <button
            ref={closeButtonRef}
            type="button"
            onClick={onClose}
            aria-label="Close trailer modal"
            className="inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-lg text-zinc-400 transition-colors hover:bg-zinc-800 hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
          >
            <X className="h-5 w-5" aria-hidden="true" />
          </button>
        </div>

        <div className="relative aspect-video w-full bg-black">
          <iframe
            src={embedUrl}
            title={`${movieTitle} — ${activeVideo.name}`}
            allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
            allowFullScreen
            className="h-full w-full border-0"
          />
        </div>

        {safeVideos.length > 1 && (
          <div className="flex flex-wrap items-center gap-2 border-t border-zinc-800 bg-zinc-900/50 px-5 py-3">
            {safeVideos.map((vid, index) => {
              const active = index === selectedIndex;
              return (
                <button
                  key={vid.id}
                  type="button"
                  onClick={() => setSelectedIndex(index)}
                  aria-pressed={active}
                  className={`rounded-lg px-3 py-1.5 text-xs font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500 ${
                    active
                      ? "bg-red-600 text-white"
                      : "border border-zinc-700 bg-zinc-900 text-zinc-300 hover:text-white"
                  }`}
                >
                  {vid.name}
                </button>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
}
