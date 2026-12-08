import type { Metadata } from "next";
import { AdminMovieEditorClient } from "@/components/admin/AdminMovieEditorClient";
import { APP_NAME } from "@/lib/brand";

export const metadata: Metadata = {
  title: `Edit movie — Admin — ${APP_NAME}`,
  robots: { index: false, follow: false },
};

export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  return <AdminMovieEditorClient movieId={id} />;
}
