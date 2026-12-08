import type { Metadata } from "next";
import { AdminReviewsClient } from "@/components/admin/AdminReviewsClient";
import { APP_NAME } from "@/lib/brand";

export const metadata: Metadata = {
  title: `Reviews — Admin — ${APP_NAME}`,
  robots: { index: false, follow: false },
};

export default function Page() {
  return <AdminReviewsClient />;
}
