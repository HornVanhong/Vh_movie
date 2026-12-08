"use client";

import { useCallback, useState, type FormEvent } from "react";
import { Search } from "lucide-react";
import { PaginationControls } from "@/components/movies/PaginationControls";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/context/auth-context";
import { fetchAdminUsers, updateUserStatus } from "@/lib/admin-api";
import type { UserRole } from "@/types/auth";
import type { AdminUserDto, AdminUserFilters, UserStatus } from "@/types/admin";
import { AdminDataState } from "./AdminDataState";
import { formatDateTime, inputClass, labelClass } from "./format";
import { ReasonConfirmDialog } from "./ReasonConfirmDialog";
import { isAccessLost, useAdminResource } from "./useAdminResource";

/** Admin user search and suspend / reactivate (FR-019, FR-020). */
export function AdminUsersClient() {
  const { user: viewer, refreshUser } = useAuth();
  const [q, setQ] = useState("");
  const [status, setStatus] = useState<"" | UserStatus>("");
  const [role, setRole] = useState<"" | UserRole>("");
  const [filters, setFilters] = useState<AdminUserFilters>({});
  const [page, setPage] = useState(1);
  const [target, setTarget] = useState<AdminUserDto | null>(null);

  const load = useCallback((signal: AbortSignal) => fetchAdminUsers(filters, page, signal), [filters, page]);
  const { data, setData, loading, error, retry } = useAdminResource(load);

  const handleSearch = (event: FormEvent) => {
    event.preventDefault();
    setPage(1);
    setFilters({ q: q.trim() || undefined, status: status || undefined, role: role || undefined });
  };

  const confirmStatusChange = async (reason: string) => {
    if (!target) return;
    const next: UserStatus = target.status === "ACTIVE" ? "SUSPENDED" : "ACTIVE";
    try {
      const updated = await updateUserStatus(target.id, next, reason);
      setData((prev) =>
        prev ? { ...prev, items: prev.items.map((u) => (u.id === updated.id ? updated : u)) } : prev
      );
      setTarget(null);
    } catch (err) {
      if (isAccessLost(err)) void refreshUser();
      throw err;
    }
  };

  const items = data?.items ?? [];

  return (
    <section aria-labelledby="admin-users-heading" className="space-y-5">
      <h1 id="admin-users-heading" className="text-2xl font-bold text-white">
        Users
      </h1>

      <form onSubmit={handleSearch} role="search" aria-label="Search users" className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-[2fr_1fr_1fr_auto] lg:items-end">
        <div className="space-y-1 sm:col-span-2 lg:col-span-1">
          <label htmlFor="admin-users-q" className={labelClass}>
            Email or display name
          </label>
          <input id="admin-users-q" type="search" maxLength={100} value={q} onChange={(e) => setQ(e.target.value)} className={inputClass} />
        </div>
        <div className="space-y-1">
          <label htmlFor="admin-users-status" className={labelClass}>
            Status
          </label>
          <select id="admin-users-status" value={status} onChange={(e) => setStatus(e.target.value as "" | UserStatus)} className={inputClass}>
            <option value="">All statuses</option>
            <option value="ACTIVE">Active</option>
            <option value="SUSPENDED">Suspended</option>
          </select>
        </div>
        <div className="space-y-1">
          <label htmlFor="admin-users-role" className={labelClass}>
            Role
          </label>
          <select id="admin-users-role" value={role} onChange={(e) => setRole(e.target.value as "" | UserRole)} className={inputClass}>
            <option value="">All roles</option>
            <option value="USER">User</option>
            <option value="ADMIN">Admin</option>
          </select>
        </div>
        <Button type="submit" className="sm:col-span-2 lg:col-span-1">
          <Search className="h-4 w-4" aria-hidden="true" />
          Search
        </Button>
      </form>

      <AdminDataState loading={loading} error={error} isEmpty={items.length === 0} emptyMessage="No users match these filters." onRetry={retry}>
        <div role="region" aria-labelledby="admin-users-caption" tabIndex={0} className="relative overflow-x-auto rounded-xl border border-zinc-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500">
          <table className="w-full min-w-[640px] text-left text-sm">
            <caption id="admin-users-caption" className="sr-only">
              Users, newest first
            </caption>
            <thead className="bg-zinc-900 text-xs uppercase tracking-wide text-zinc-400">
              <tr>
                <th scope="col" className="px-3 py-2">Email</th>
                <th scope="col" className="px-3 py-2">Display name</th>
                <th scope="col" className="px-3 py-2">Role</th>
                <th scope="col" className="px-3 py-2">Status</th>
                <th scope="col" className="px-3 py-2">Joined</th>
                <th scope="col" className="px-3 py-2"><span className="sr-only">Actions</span></th>
              </tr>
            </thead>
            <tbody className="divide-y divide-zinc-800">
              {items.map((u) => {
                const canAct = u.role !== "ADMIN" && u.id !== viewer?.id;
                return (
                  <tr key={u.id} className="text-zinc-200">
                    <td className="break-all px-3 py-2">{u.email}</td>
                    <td className="px-3 py-2">{u.displayName}</td>
                    <td className="px-3 py-2">{u.role === "ADMIN" ? "Admin" : "User"}</td>
                    <td className="px-3 py-2">
                      <span className={u.status === "ACTIVE" ? "text-emerald-300" : "font-semibold text-amber-300"}>
                        {u.status === "ACTIVE" ? "Active" : "Suspended"}
                      </span>
                    </td>
                    <td className="whitespace-nowrap px-3 py-2 text-zinc-400">{formatDateTime(u.createdAt)}</td>
                    <td className="px-3 py-2 text-right">
                      {canAct && (
                        <Button
                          type="button"
                          size="sm"
                          variant={u.status === "ACTIVE" ? "outline" : "secondary"}
                          aria-label={`${u.status === "ACTIVE" ? "Suspend" : "Reactivate"} ${u.email}`}
                          onClick={() => setTarget(u)}
                        >
                          {u.status === "ACTIVE" ? "Suspend" : "Reactivate"}
                        </Button>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
        {data && <PaginationControls page={data.page} totalPages={data.totalPages} onPageChange={setPage} disabled={loading} />}
      </AdminDataState>

      {target && (
        <ReasonConfirmDialog
          title={target.status === "ACTIVE" ? "Suspend user" : "Reactivate user"}
          summary={
            target.status === "ACTIVE"
              ? `Suspend ${target.email}? They are signed out everywhere and cannot sign in until reactivated.`
              : `Reactivate ${target.email}? They can sign in again.`
          }
          confirmLabel={target.status === "ACTIVE" ? "Suspend" : "Reactivate"}
          onCancel={() => setTarget(null)}
          onConfirm={confirmStatusChange}
        />
      )}
    </section>
  );
}
