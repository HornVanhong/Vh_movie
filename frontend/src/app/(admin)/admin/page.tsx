import type { Metadata } from "next";
import { AdminDashboardClient } from "@/components/admin/AdminDashboardClient";
import { APP_NAME } from "@/lib/brand";

export const metadata: Metadata = {
  title: `Overview — Admin — ${APP_NAME}`,
  robots: { index: false, follow: false },
};

export default function Page() {
  return <AdminDashboardClient />;
}
