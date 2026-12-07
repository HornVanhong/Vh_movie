export default function Loading() {
  return (
    <div className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8" aria-busy="true">
      <div className="h-64 animate-pulse rounded-2xl bg-zinc-900" />
      <div className="mt-8 grid gap-6 sm:grid-cols-3">
        <div className="h-36 animate-pulse rounded-xl bg-zinc-900" />
        <div className="h-36 animate-pulse rounded-xl bg-zinc-900" />
        <div className="h-36 animate-pulse rounded-xl bg-zinc-900" />
      </div>
    </div>
  );
}
