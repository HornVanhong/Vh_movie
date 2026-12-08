import type { Metadata } from "next";
import { Suspense } from "react";
import { AdminMoviesClient } from "@/components/admin/AdminMoviesClient";
import { APP_NAME } from "@/lib/brand";

export const metadata: Metadata = {
  title: `Movies — Admin — ${APP_NAME}`,
  robots: { index: false, follow: false },
};

export default function Page() {
  return (
    <Suspense fallback={null}>
      <AdminMoviesClient />
    </Suspense>
  );
}
