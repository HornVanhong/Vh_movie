/** Validates post-auth redirect paths to prevent open-redirect vulnerabilities. */
export function getSafeRedirectPath(
  raw: string | null | undefined,
  fallback = "/account"
): string {
  if (!raw) return fallback;
  const trimmed = raw.trim();
  if (!trimmed.startsWith("/") || trimmed.startsWith("//") || trimmed.includes("\\")) {
    return fallback;
  }
  return trimmed;
}
