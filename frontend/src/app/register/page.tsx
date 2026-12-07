import { Suspense } from "react";
import { RegisterClient } from "@/components/auth/RegisterClient";

function AuthCardFallback() {
  return (
    <div className="mx-auto max-w-md px-4 py-14">
      <div className="h-[460px] animate-pulse rounded-2xl border border-zinc-800 bg-zinc-900/60" />
    </div>
  );
}

export default function RegisterPage() {
  return (
    <Suspense fallback={<AuthCardFallback />}>
      <RegisterClient />
    </Suspense>
  );
}
