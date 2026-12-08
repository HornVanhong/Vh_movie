import type { Metadata } from "next";
import { AdminAuditLogClient } from "@/components/admin/AdminAuditLogClient";
import { APP_NAME } from "@/lib/brand";

export const metadata: Metadata = {
  title: `Audit log — Admin — ${APP_NAME}`,
  robots: { index: false, follow: false },
};

export default function Page() {
  return <AdminAuditLogClient />;
}
