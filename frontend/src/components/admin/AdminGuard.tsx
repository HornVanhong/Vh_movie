"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import type { ReactNode } from "react";
import { LockKeyhole, ShieldAlert } from "lucide-react";
import { Skeleton } from "@/components/ui/skeleton";
import { useAuth } from "@/context/auth-context";
import { getSafeRedirectPath } from "@/lib/safe-redirect";

/**
 * Shows admin pages only to signed-in ADMIN users (FR-016). A UX convenience only: the backend
 * enforces access on every /api/v1/admin request. Children (and their API calls) never mount
 * for anyone else.
 */
export function AdminGuard({ children }: { children: ReactNode }) {
  const { user, loading } = useAuth();
  const pathname = usePathname();

  if (loading) {
    return (
      <div aria-busy="true" aria-label="Checking access" className="mx-auto max-w-7xl space-y-4 px-4 py-10 sm:px-6 lg:px-8">
        <Skeleton className="h-8 w-48" />
        <Skeleton className="h-32 w-full" />
      </div>
    );
  }

  if (!user) {
    const next = getSafeRedirectPath(pathname, "/admin");
    return (
      <GuardMessage icon={<LockKeyhole className="h-6 w-6 text-red-400" aria-hidden="true" />} title="Sign in required">
        <p>Sign in with an administrator account to open the admin portal.</p>
        <Link
          href={`/login?next=${encodeURIComponent(next)}`}
          className="inline-flex h-10 items-center rounded-lg bg-red-600 px-4 text-sm font-semibold text-white hover:bg-red-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500 focus-visible:ring-offset-2 focus-visible:ring-offset-zinc-950"
        >
          Sign in
        </Link>
      </GuardMessage>
    );
  }

  if (user.role !== "ADMIN") {
    return (
      <GuardMessage icon={<ShieldAlert className="h-6 w-6 text-red-400" aria-hidden="true" />} title="Access denied">
        <p>Your account does not have access to the admin portal.</p>
        <Link
          href="/"
          className="inline-flex h-10 items-center rounded-lg border border-zinc-700 px-4 text-sm font-medium text-zinc-100 hover:bg-zinc-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
        >
          Back to home
        </Link>
      </GuardMessage>
    );
  }

  return <>{children}</>;
}

function GuardMessage({ icon, title, children }: { icon: ReactNode; title: string; children: ReactNode }) {
  return (
    <div className="mx-auto flex max-w-lg flex-col items-center gap-4 px-4 py-16 text-center text-sm text-zinc-300">
      {icon}
      <h1 className="text-2xl font-bold text-white">{title}</h1>
      {children}
    </div>
  );
}
