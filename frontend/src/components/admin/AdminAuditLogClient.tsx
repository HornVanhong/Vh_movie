"use client";

import Link from "next/link";
import { useCallback, useState, type FormEvent } from "react";
import { FieldError, fieldErrorProps } from "@/components/auth/FieldError";
import { PaginationControls } from "@/components/movies/PaginationControls";
import { Button } from "@/components/ui/button";
import { fetchAuditLog } from "@/lib/admin-api";
import type { AuditAction, AuditLogFilters, AuditTargetType } from "@/types/admin";
import { AdminDataState } from "./AdminDataState";
import { UUID_PATTERN, formatDateTime, inputClass, labelClass } from "./format";
import { useAdminResource } from "./useAdminResource";

export const AUDIT_ACTION_LABELS: Record<AuditAction, string> = {
  ADMIN_BOOTSTRAPPED: "Admin bootstrapped",
  USER_SUSPENDED: "User suspended",
  USER_REACTIVATED: "User reactivated",
  REVIEW_HIDDEN: "Review hidden",
  REVIEW_RESTORED: "Review restored",
  MOVIE_CREATED: "Movie created",
  MOVIE_UPDATED: "Movie updated",
  MOVIE_PUBLISHED: "Movie published",
  MOVIE_ARCHIVED: "Movie archived",
  MOVIE_RESTORED: "Movie restored",
  MOVIE_DELETED: "Movie deleted",
};

const TARGET_TYPE_LABELS: Record<AuditTargetType, string> = {
  USER: "User",
  REVIEW: "Review",
  MOVIE: "Movie",
};

type FieldErrors = Partial<Record<"targetId" | "actorId", string>>;

/** Read-only audit log viewer (FR-028). There are deliberately no write controls. */
export function AdminAuditLogClient() {
  const [action, setAction] = useState<"" | AuditAction>("");
  const [targetType, setTargetType] = useState<"" | AuditTargetType>("");
  const [targetId, setTargetId] = useState("");
  const [actorId, setActorId] = useState("");
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [filters, setFilters] = useState<AuditLogFilters>({});
  const [page, setPage] = useState(1);

  const load = useCallback((signal: AbortSignal) => fetchAuditLog(filters, page, signal), [filters, page]);
  const { data, loading, error, retry } = useAdminResource(load);

  const handleFilter = (event: FormEvent) => {
    event.preventDefault();
    const target = targetId.trim();
    const actor = actorId.trim();
    const errors: FieldErrors = {};
    if (target && !UUID_PATTERN.test(target)) errors.targetId = "Enter a full ID (UUID).";
    else if (target && !targetType) errors.targetId = "Choose a target type to filter by target ID.";
    if (actor && !UUID_PATTERN.test(actor)) errors.actorId = "Enter a full ID (UUID).";
    setFieldErrors(errors);
    const firstInvalid = errors.targetId ? "audit-target-id" : errors.actorId ? "audit-actor-id" : null;
    if (firstInvalid) {
      document.getElementById(firstInvalid)?.focus();
      return;
    }
    setPage(1);
    setFilters({
      action: action || undefined,
      targetType: targetType || undefined,
      targetId: target || undefined,
      actorId: actor || undefined,
    });
  };

  const items = data?.items ?? [];

  return (
    <section aria-labelledby="admin-audit-heading" className="space-y-5">
      <div className="space-y-1">
        <h1 id="admin-audit-heading" className="text-2xl font-bold text-white">
          Audit log
        </h1>
        <p className="text-sm text-zinc-400">Every admin action, newest first. Entries cannot be edited or deleted.</p>
      </div>

      <form onSubmit={handleFilter} aria-label="Filter audit log" className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-[1fr_1fr_1.5fr_1.5fr_auto] lg:items-start">
        <div className="space-y-1">
          <label htmlFor="audit-action" className={labelClass}>Action</label>
          <select id="audit-action" value={action} onChange={(e) => setAction(e.target.value as "" | AuditAction)} className={inputClass}>
            <option value="">All actions</option>
            {Object.entries(AUDIT_ACTION_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
        </div>
        <div className="space-y-1">
          <label htmlFor="audit-target-type" className={labelClass}>Target type</label>
          <select id="audit-target-type" value={targetType} onChange={(e) => setTargetType(e.target.value as "" | AuditTargetType)} className={inputClass}>
            <option value="">All targets</option>
            {Object.entries(TARGET_TYPE_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
        </div>
        <div className="space-y-1">
          <label htmlFor="audit-target-id" className={labelClass}>Target ID</label>
          <input id="audit-target-id" value={targetId} onChange={(e) => setTargetId(e.target.value)} className={inputClass} {...fieldErrorProps("audit-target-id", fieldErrors.targetId)} />
          <FieldError inputId="audit-target-id" message={fieldErrors.targetId} />
        </div>
        <div className="space-y-1">
          <label htmlFor="audit-actor-id" className={labelClass}>Actor ID</label>
          <input id="audit-actor-id" value={actorId} onChange={(e) => setActorId(e.target.value)} className={inputClass} {...fieldErrorProps("audit-actor-id", fieldErrors.actorId)} />
          <FieldError inputId="audit-actor-id" message={fieldErrors.actorId} />
        </div>
        <Button type="submit" className="sm:col-span-2 lg:col-span-1 lg:mt-5">Apply filters</Button>
      </form>

      <AdminDataState loading={loading} error={error} isEmpty={items.length === 0} emptyMessage="No audit entries match these filters." onRetry={retry}>
        <div role="region" aria-labelledby="audit-caption" tabIndex={0} className="relative overflow-x-auto rounded-xl border border-zinc-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500">
          <table className="w-full min-w-[760px] text-left text-sm">
            <caption id="audit-caption" className="sr-only">Audit log entries, newest first</caption>
            <thead className="bg-zinc-900 text-xs uppercase tracking-wide text-zinc-400">
              <tr>
                <th scope="col" className="px-3 py-2">Time</th>
                <th scope="col" className="px-3 py-2">Action</th>
                <th scope="col" className="px-3 py-2">Actor</th>
                <th scope="col" className="px-3 py-2">Target</th>
                <th scope="col" className="px-3 py-2">Change</th>
                <th scope="col" className="px-3 py-2">Reason</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-zinc-800 text-zinc-200">
              {items.map((e) => (
                <tr key={e.id}>
                  <td className="whitespace-nowrap px-3 py-2 text-zinc-400">
                    <time dateTime={e.createdAt}>{formatDateTime(e.createdAt)}</time>
                  </td>
                  <td className="whitespace-nowrap px-3 py-2">{AUDIT_ACTION_LABELS[e.action] ?? e.action}</td>
                  <td className="px-3 py-2 font-mono text-xs">{e.actorId ?? <span className="font-sans text-sm text-zinc-400">System</span>}</td>
                  <td className="px-3 py-2">
                    <span className="text-xs text-zinc-400">{TARGET_TYPE_LABELS[e.targetType] ?? e.targetType}</span>
                    {e.targetType === "MOVIE" ? (
                      // A deleted entry's page shows its own not-found state.
                      <Link
                        href={`/admin/movies/${encodeURIComponent(e.targetId)}`}
                        className="block rounded font-mono text-xs text-red-300 underline-offset-2 hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
                      >
                        {e.targetId}
                      </Link>
                    ) : (
                      <span className="block font-mono text-xs">{e.targetId}</span>
                    )}
                  </td>
                  <td className="px-3 py-2">
                    {(e.beforeState || e.afterState) && (
                      <span className="block whitespace-nowrap">
                        {e.beforeState ?? "—"} <span aria-hidden="true">→</span>
                        <span className="sr-only"> to </span> {e.afterState ?? "—"}
                      </span>
                    )}
                    {e.changedFields?.length > 0 && (
                      <span className="block text-xs text-zinc-300">Changed: {e.changedFields.join(", ")}</span>
                    )}
                    {!e.beforeState && !e.afterState && !e.changedFields?.length && <span className="text-zinc-500">—</span>}
                  </td>
                  <td className="max-w-xs whitespace-pre-wrap break-words px-3 py-2">{e.reason ?? <span className="text-zinc-500">—</span>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {data && <PaginationControls page={data.page} totalPages={data.totalPages} onPageChange={setPage} disabled={loading} />}
      </AdminDataState>
    </section>
  );
}
