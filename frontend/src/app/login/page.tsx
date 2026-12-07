import { Suspense } from "react";
import { LoginClient } from "@/components/auth/LoginClient";

function AuthCardFallback() {
  return (
    <div className="mx-auto max-w-md px-4 py-14">
      <div className="h-[380px] animate-pulse rounded-2xl border border-zinc-800 bg-zinc-900/60" />
    </div>
  );
}

export default function LoginPage() {
  return (
    <Suspense fallback={<AuthCardFallback />}>
      <LoginClient />
    </Suspense>
  );
}
