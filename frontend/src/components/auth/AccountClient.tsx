"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { LogOut, Mail, ShieldCheck, User as UserIcon } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { useAuth } from "@/context/auth-context";

export function AccountClient() {
  const router = useRouter();
  const { user, loading, logout } = useAuth();
  const [signingOut, setSigningOut] = useState(false);
  const wasAuthenticatedRef = useRef(false);

  if (user) {
    wasAuthenticatedRef.current = true;
  }

  useEffect(() => {
    if (!loading && !user && !signingOut && !wasAuthenticatedRef.current) {
      router.replace("/login?next=/account");
    }
  }, [loading, user, signingOut, router]);

  if (loading || !user) {
    return (
      <div
        aria-busy="true"
        aria-label="Loading account"
        className="mx-auto max-w-2xl px-4 py-12 sm:px-6"
      >
        <div className="space-y-6 rounded-2xl border border-zinc-800 bg-zinc-900/60 p-8">
          <div className="flex items-center gap-4">
            <Skeleton className="h-14 w-14 rounded-full" />
            <div className="space-y-2">
              <Skeleton className="h-6 w-40" />
              <Skeleton className="h-4 w-56" />
            </div>
          </div>
          <Skeleton className="h-24 w-full rounded-xl" />
        </div>
      </div>
    );
  }

  const handleLogout = async () => {
    setSigningOut(true);
    try {
      router.push("/");
      await logout();
    } finally {
      setSigningOut(false);
    }
  };

  return (
    <div className="mx-auto max-w-2xl px-4 py-12 sm:px-6">
      <div className="space-y-6 rounded-2xl border border-zinc-800 bg-zinc-900/70 p-6 shadow-2xl sm:p-8">
        <div className="flex flex-col gap-4 border-b border-zinc-800 pb-6 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-center gap-4">
            <div className="flex h-14 w-14 items-center justify-center rounded-full border border-red-500/30 bg-red-600/20 text-red-400">
              <UserIcon className="h-7 w-7" aria-hidden="true" />
            </div>
            <div>
              <h1 className="text-2xl font-bold text-white">{user.displayName}</h1>
              <p className="mt-0.5 flex items-center gap-1.5 text-sm text-zinc-400">
                <Mail className="h-3.5 w-3.5" aria-hidden="true" />
                <span>{user.email}</span>
              </p>
            </div>
          </div>

          <span className="inline-flex w-fit items-center gap-1.5 rounded-full border border-zinc-700 bg-zinc-950 px-3 py-1 text-xs font-semibold uppercase tracking-wider text-zinc-200">
            <ShieldCheck className="h-3.5 w-3.5 text-emerald-400" aria-hidden="true" />
            Role: {user.role}
          </span>
        </div>

        <div className="rounded-xl border border-zinc-800 bg-zinc-950/70 p-4 text-sm text-zinc-300">
          <p className="font-semibold text-white">Active Cookie Session</p>
          <p className="mt-1 text-xs leading-relaxed text-zinc-400">
            Your session is secured with HttpOnly cookies, rotating refresh tokens, and
            CSRF protection.
          </p>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-3 pt-2">
          <Link
            href="/discover"
            className="text-sm font-medium text-red-400 hover:text-red-300"
          >
            Browse Movies →
          </Link>

          <Button
            type="button"
            variant="secondary"
            disabled={signingOut}
            onClick={handleLogout}
          >
            <LogOut className="h-4 w-4" aria-hidden="true" />
            {signingOut ? "Signing out..." : "Sign Out"}
          </Button>
        </div>
      </div>
    </div>
  );
}
