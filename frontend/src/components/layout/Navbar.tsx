"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useRef, useState, type FormEvent } from "react";
import { Film, LogOut, Menu, Search, ShieldCheck, User, X } from "lucide-react";
import { useAuth } from "@/context/auth-context";
import { APP_NAME } from "@/lib/brand";

const navLinks = [
  { href: "/", label: "Home" },
  { href: "/discover", label: "Discover" },
  { href: "/watchlist", label: "Watchlist" },
];

export function Navbar() {
  const router = useRouter();
  const { user, loading, logout } = useAuth();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [quickQuery, setQuickQuery] = useState("");
  const [loggingOut, setLoggingOut] = useState(false);
  const menuToggleRef = useRef<HTMLButtonElement>(null);
  const isAdmin = user?.role === "ADMIN";

  useEffect(() => {
    if (!mobileOpen) return;
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        setMobileOpen(false);
        menuToggleRef.current?.focus();
      }
    };
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [mobileOpen]);

  const handleQuickSearch = (event: FormEvent) => {
    event.preventDefault();
    const trimmed = quickQuery.trim();
    setMobileOpen(false);
    if (!trimmed) {
      router.push("/search");
      return;
    }
    router.push(`/search?query=${encodeURIComponent(trimmed)}`);
  };

  const handleLogout = async () => {
    setLoggingOut(true);
    try {
      setMobileOpen(false);
      router.push("/");
      await logout();
    } finally {
      setLoggingOut(false);
    }
  };

  return (
    <header className="sticky top-0 z-50 border-b border-zinc-800/80 bg-zinc-950/85 backdrop-blur-md">
      <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-4 sm:px-6 lg:px-8">
        <div className="flex min-w-0 items-center gap-5 lg:gap-8">
          <Link
            href="/"
            className="flex items-center gap-2 text-lg font-bold tracking-tight text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500 rounded-md"
          >
            <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-red-600 text-white">
              <Film className="h-4 w-4" aria-hidden="true" />
            </span>
            <span>{APP_NAME}</span>
          </Link>

          <nav aria-label="Primary navigation" className="hidden md:flex items-center gap-4 lg:gap-6">
            {navLinks.map((item) => (
              <Link
                key={item.href}
                href={item.href}
                className="text-sm font-medium text-zinc-300 transition-colors hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500 rounded"
              >
                {item.label}
              </Link>
            ))}
          </nav>
        </div>

        <div className="hidden md:flex shrink-0 items-center gap-2 lg:gap-3">
          <form onSubmit={handleQuickSearch} role="search" className="relative">
            <Search
              className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-zinc-400"
              aria-hidden="true"
            />
            <input
              type="text"
              inputMode="search"
              value={quickQuery}
              onChange={(e) => setQuickQuery(e.target.value)}
              maxLength={100}
              placeholder="Search titles..."
              aria-label="Quick search movies"
              className="h-9 w-36 rounded-lg border border-zinc-800 bg-zinc-900 pl-9 pr-3 text-sm text-zinc-100 placeholder:text-zinc-500 transition-all focus:w-44 lg:w-52 lg:focus:w-64 focus:border-red-500 focus:outline-none focus:ring-1 focus:ring-red-500"
            />
          </form>

          {loading ? (
            <div
              aria-hidden="true"
              className="h-9 w-36 animate-pulse rounded-lg bg-zinc-900"
            />
          ) : user ? (
            <div className="flex items-center gap-2">
              {isAdmin && (
                // Icon-only below lg keeps the signed-in cluster inside 768px (LESSONS_LEARNED F-1).
                <Link
                  href="/admin"
                  title="Admin"
                  className="relative inline-flex h-9 items-center gap-1.5 rounded-lg border border-zinc-800 px-2.5 text-sm font-medium text-zinc-200 transition-colors hover:border-zinc-700 hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
                >
                  <ShieldCheck className="h-4 w-4 text-red-400" aria-hidden="true" />
                  <span className="sr-only lg:not-sr-only">Admin</span>
                </Link>
              )}
              <Link
                href="/account"
                title={isAdmin ? user.displayName : undefined}
                className="relative inline-flex h-9 items-center gap-2 rounded-lg border border-zinc-800 bg-zinc-900 px-3 text-sm font-medium text-zinc-100 transition-colors hover:border-zinc-700 hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
              >
                <User className="h-4 w-4 text-red-400" aria-hidden="true" />
                {/* With the Admin link present, the name collapses to the icon below lg so the
                    header still fits at 768px (owner check, TC-101); it stays the accessible name. */}
                <span
                  className={
                    isAdmin
                      ? "sr-only lg:not-sr-only lg:max-w-[120px] lg:truncate"
                      : "max-w-[80px] truncate lg:max-w-[120px]"
                  }
                >
                  {user.displayName}
                </span>
              </Link>
              <button
                type="button"
                onClick={handleLogout}
                disabled={loggingOut}
                aria-label="Sign out"
                className="inline-flex h-9 shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg border border-zinc-800 px-2.5 text-sm font-medium lg:px-3 text-zinc-300 transition-colors hover:bg-zinc-900 hover:text-white disabled:opacity-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
              >
                <LogOut className="h-4 w-4" aria-hidden="true" />
                <span>Sign Out</span>
              </button>
            </div>
          ) : (
            <>
              <Link
                href="/login"
                className="inline-flex h-9 items-center whitespace-nowrap rounded-lg px-3 text-sm font-medium text-zinc-200 transition-colors hover:bg-zinc-800 hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
              >
                Sign In
              </Link>
              <Link
                href="/register"
                className="inline-flex h-9 items-center whitespace-nowrap rounded-lg bg-red-600 px-3.5 text-sm font-medium text-white transition-colors hover:bg-red-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
              >
                Create Account
              </Link>
            </>
          )}
        </div>

        <button
          ref={menuToggleRef}
          type="button"
          onClick={() => setMobileOpen((prev) => !prev)}
          aria-expanded={mobileOpen}
          aria-label={mobileOpen ? "Close navigation menu" : "Open navigation menu"}
          className="inline-flex h-10 w-10 items-center justify-center rounded-lg border border-zinc-800 text-zinc-300 hover:bg-zinc-900 hover:text-white md:hidden focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
        >
          {mobileOpen ? (
            <X className="h-5 w-5" aria-hidden="true" />
          ) : (
            <Menu className="h-5 w-5" aria-hidden="true" />
          )}
        </button>
      </div>

      {mobileOpen && (
        <div className="border-t border-zinc-800 bg-zinc-950 px-4 py-4 md:hidden">
          <nav aria-label="Mobile navigation" className="flex flex-col gap-3">
            {navLinks.map((item) => (
              <Link
                key={item.href}
                href={item.href}
                onClick={() => setMobileOpen(false)}
                className="rounded-md px-2 py-1.5 text-sm font-medium text-zinc-200 hover:bg-zinc-900 hover:text-white"
              >
                {item.label}
              </Link>
            ))}
            <Link
              href="/search"
              onClick={() => setMobileOpen(false)}
              className="rounded-md px-2 py-1.5 text-sm font-medium text-zinc-200 hover:bg-zinc-900 hover:text-white"
            >
              Search
            </Link>

            {!loading && user ? (
              <div className="mt-2 flex flex-col gap-2 border-t border-zinc-800 pt-3">
                {isAdmin && (
                  <Link
                    href="/admin"
                    onClick={() => setMobileOpen(false)}
                    className="inline-flex items-center justify-center gap-2 rounded-lg border border-zinc-700 py-2 text-sm font-medium text-zinc-100"
                  >
                    <ShieldCheck className="h-4 w-4 text-red-400" aria-hidden="true" />
                    <span>Admin</span>
                  </Link>
                )}
                <Link
                  href="/account"
                  onClick={() => setMobileOpen(false)}
                  className="inline-flex items-center justify-center gap-2 rounded-lg border border-zinc-700 py-2 text-sm font-medium text-zinc-100"
                >
                  <User className="h-4 w-4 text-red-400" aria-hidden="true" />
                  <span>{user.displayName} (Account)</span>
                </Link>
                <button
                  type="button"
                  onClick={handleLogout}
                  disabled={loggingOut}
                  className="inline-flex items-center justify-center gap-2 rounded-lg bg-zinc-800 py-2 text-sm font-medium text-zinc-200 hover:bg-zinc-700 disabled:opacity-50"
                >
                  <LogOut className="h-4 w-4" aria-hidden="true" />
                  <span>Sign Out</span>
                </button>
              </div>
            ) : !loading ? (
              <div className="mt-2 flex gap-2 border-t border-zinc-800 pt-3">
                <Link
                  href="/login"
                  onClick={() => setMobileOpen(false)}
                  className="flex-1 rounded-lg border border-zinc-700 py-2 text-center text-sm font-medium text-zinc-200"
                >
                  Sign In
                </Link>
                <Link
                  href="/register"
                  onClick={() => setMobileOpen(false)}
                  className="flex-1 rounded-lg bg-red-600 py-2 text-center text-sm font-medium text-white"
                >
                  Create Account
                </Link>
              </div>
            ) : null}
          </nav>
        </div>
      )}
    </header>
  );
}
