import type { Metadata } from "next";
import { AdminMovieEditorClient } from "@/components/admin/AdminMovieEditorClient";
import { APP_NAME } from "@/lib/brand";

export const metadata: Metadata = {
  title: `Add movie — Admin — ${APP_NAME}`,
  robots: { index: false, follow: false },
};

export default function Page() {
  return <AdminMovieEditorClient />;
}
