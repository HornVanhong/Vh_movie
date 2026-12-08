"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

const ADMIN_LINKS = [
  { href: "/admin", label: "Overview" },
  { href: "/admin/users", label: "Users" },
  { href: "/admin/movies", label: "Movies" },
  { href: "/admin/reviews", label: "Reviews" },
  { href: "/admin/audit-log", label: "Audit log" },
];

/** Admin section navigation: a wrapping link row below `lg`, a sidebar at `lg` and up. */
export function AdminShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();

  return (
    <div className="mx-auto flex max-w-7xl flex-col gap-6 px-4 py-8 sm:px-6 lg:flex-row lg:gap-10 lg:px-8">
      <nav aria-label="Admin" className="lg:w-48 lg:shrink-0">
        <p className="mb-2 text-xs font-semibold uppercase tracking-wide text-zinc-500">Admin portal</p>
        <ul className="flex flex-wrap gap-2 lg:flex-col">
          {ADMIN_LINKS.map((link) => {
            // Sub-pages (e.g. /admin/movies/new) keep their section highlighted.
            const active = pathname === link.href || (link.href !== "/admin" && pathname.startsWith(`${link.href}/`));
            return (
              <li key={link.href}>
                <Link
                  href={link.href}
                  aria-current={active ? "page" : undefined}
                  className={cn(
                    "block rounded-lg px-3 py-2 text-sm font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500",
                    active ? "bg-red-600/15 text-white ring-1 ring-red-500/40" : "text-zinc-300 hover:bg-zinc-900 hover:text-white"
                  )}
                >
                  {link.label}
                </Link>
              </li>
            );
          })}
        </ul>
      </nav>
      <div className="min-w-0 flex-1">{children}</div>
    </div>
  );
}
