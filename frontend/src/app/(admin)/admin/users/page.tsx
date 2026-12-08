import type { Metadata } from "next";
import { AdminUsersClient } from "@/components/admin/AdminUsersClient";
import { APP_NAME } from "@/lib/brand";

export const metadata: Metadata = {
  title: `Users — Admin — ${APP_NAME}`,
  robots: { index: false, follow: false },
};

export default function Page() {
  return <AdminUsersClient />;
}
