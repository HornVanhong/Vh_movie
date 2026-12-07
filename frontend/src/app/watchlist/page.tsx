import type { Metadata } from "next";
import { WatchlistClient } from "@/components/watchlist/WatchlistClient";
import { APP_NAME } from "@/lib/brand";

export const metadata: Metadata = {
  title: `Watchlist — ${APP_NAME}`,
  description: `Manage your personal saved movies on ${APP_NAME}.`,
};

export default function WatchlistPage() {
  return <WatchlistClient />;
}
