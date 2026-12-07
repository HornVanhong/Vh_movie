import type { Metadata } from "next";
import { WatchlistClient } from "@/components/watchlist/WatchlistClient";

export const metadata: Metadata = {
  title: "Watchlist — CineVault",
  description: "Manage your personal saved movies on CineVault.",
};

export default function WatchlistPage() {
  return <WatchlistClient />;
}
