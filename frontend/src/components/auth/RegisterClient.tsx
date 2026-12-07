"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useEffect, useState, type FormEvent } from "react";
import { AlertCircle, Eye, EyeOff, Film, UserPlus } from "lucide-react";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/context/auth-context";
import { ApiClientError } from "@/lib/api-client";
import { FieldError, fieldErrorProps, useFocusFirstInvalid } from "@/components/auth/FieldError";
import { getSafeRedirectPath } from "@/lib/safe-redirect";

export function RegisterClient() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const { user, loading: authLoading, register } = useAuth();

  const nextPath = getSafeRedirectPath(searchParams.get("next"), "/account");

  const [displayName, setDisplayName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);

  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const focusFirstInvalid = useFocusFirstInvalid(fieldErrors, [["displayName", "register-display-name"], ["email", "register-email"], ["password", "register-password"], ["confirmPassword", "register-confirm"]]);

  useEffect(() => {
    if (!authLoading && user) {
      router.replace(nextPath);
    }
  }, [authLoading, user, nextPath, router]);

  const validateClient = (): boolean => {
    const errors: Record<string, string> = {};
    const trimmedName = displayName.trim();
    const trimmedEmail = email.trim();

    if (trimmedName.length < 2 || trimmedName.length > 50) {
      errors.displayName = "Display name must be between 2 and 50 characters.";
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmedEmail)) {
      errors.email = "Enter a valid email address.";
    }
    if (password.length < 8 || password.length > 128) {
      errors.password = "Password must be between 8 and 128 characters.";
    }
    if (password !== confirmPassword) {
      errors.confirmPassword = "Passwords do not match.";
    }

    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  };

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setError(null);

    if (!validateClient()) {
      focusFirstInvalid();
      return;
    }

    setSubmitting(true);
    try {
      await register({
        displayName: displayName.trim(),
        email: email.trim(),
        password,
      });
      const target = new URLSearchParams({ registered: "1" });
      if (nextPath !== "/account") {
        target.set("next", nextPath);
      }
      router.push(`/login?${target.toString()}`);
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.message);
        if (err.fieldErrors.length > 0) {
          const mapped: Record<string, string> = {};
          for (const item of err.fieldErrors) {
            mapped[item.field] = item.message;
          }
          setFieldErrors(mapped);
          focusFirstInvalid();
        }
      } else {
        setError("Unable to create account right now. Please try again.");
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="mx-auto flex max-w-md flex-col justify-center px-4 py-14 sm:px-6">
      <div className="rounded-2xl border border-zinc-800 bg-zinc-900/70 p-6 shadow-2xl sm:p-8">
        <div className="mb-6 space-y-2 text-center">
          <div className="mx-auto flex h-11 w-11 items-center justify-center rounded-xl bg-red-600/20 text-red-500">
            <Film className="h-5 w-5" aria-hidden="true" />
          </div>
          <h1 className="text-2xl font-bold tracking-tight text-white">
            Create your account
          </h1>
          <p className="text-sm text-zinc-400">
            Save your personal watchlist and share 1–5 star movie reviews.
          </p>
        </div>

        {error && (
          <div
            role="alert"
            className="mb-5 flex items-start gap-2.5 rounded-xl border border-red-900/60 bg-red-950/30 p-3.5 text-sm text-red-200"
          >
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-red-400" aria-hidden="true" />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate className="space-y-4">
          <div className="space-y-1.5">
            <label htmlFor="register-display-name" className="block text-sm font-medium text-zinc-200">
              Display name
            </label>
            <input
              id="register-display-name"
              type="text"
              autoComplete="name"
              value={displayName}
              onChange={(e) => setDisplayName(e.target.value)}
              maxLength={50}
              placeholder="e.g. Alex Chen"
              {...fieldErrorProps("register-display-name", fieldErrors.displayName)}
              className="h-11 w-full rounded-lg border border-zinc-700 bg-zinc-950 px-3.5 text-sm text-white placeholder:text-zinc-500 focus:border-red-500 focus:outline-none focus:ring-1 focus:ring-red-500"
            />
            <FieldError inputId="register-display-name" message={fieldErrors.displayName} />
          </div>

          <div className="space-y-1.5">
            <label htmlFor="register-email" className="block text-sm font-medium text-zinc-200">
              Email address
            </label>
            <input
              id="register-email"
              type="email"
              autoComplete="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              maxLength={255}
              placeholder="you@example.com"
              {...fieldErrorProps("register-email", fieldErrors.email)}
              className="h-11 w-full rounded-lg border border-zinc-700 bg-zinc-950 px-3.5 text-sm text-white placeholder:text-zinc-500 focus:border-red-500 focus:outline-none focus:ring-1 focus:ring-red-500"
            />
            <FieldError inputId="register-email" message={fieldErrors.email} />
          </div>

          <div className="space-y-1.5">
            <label htmlFor="register-password" className="block text-sm font-medium text-zinc-200">
              Password
            </label>
            <div className="relative">
              <input
                id="register-password"
                type={showPassword ? "text" : "password"}
                autoComplete="new-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                maxLength={128}
                placeholder="Minimum 8 characters"
                {...fieldErrorProps("register-password", fieldErrors.password)}
                className="h-11 w-full rounded-lg border border-zinc-700 bg-zinc-950 pl-3.5 pr-10 text-sm text-white placeholder:text-zinc-500 focus:border-red-500 focus:outline-none focus:ring-1 focus:ring-red-500"
              />
              <button
                type="button"
                onClick={() => setShowPassword((prev) => !prev)}
                aria-label={showPassword ? "Hide password" : "Show password"}
                className="absolute right-2.5 top-1/2 -translate-y-1/2 rounded p-1 text-zinc-400 hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-500"
              >
                {showPassword ? (
                  <EyeOff className="h-4 w-4" aria-hidden="true" />
                ) : (
                  <Eye className="h-4 w-4" aria-hidden="true" />
                )}
              </button>
            </div>
            <FieldError inputId="register-password" message={fieldErrors.password} />
          </div>

          <div className="space-y-1.5">
            <label htmlFor="register-confirm" className="block text-sm font-medium text-zinc-200">
              Confirm password
            </label>
            <input
              id="register-confirm"
              type={showPassword ? "text" : "password"}
              autoComplete="new-password"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              maxLength={128}
              placeholder="Re-enter password"
              {...fieldErrorProps("register-confirm", fieldErrors.confirmPassword)}
              className="h-11 w-full rounded-lg border border-zinc-700 bg-zinc-950 px-3.5 text-sm text-white placeholder:text-zinc-500 focus:border-red-500 focus:outline-none focus:ring-1 focus:ring-red-500"
            />
            <FieldError inputId="register-confirm" message={fieldErrors.confirmPassword} />
          </div>

          <Button type="submit" disabled={submitting} className="mt-2 h-11 w-full">
            <UserPlus className="h-4 w-4" aria-hidden="true" />
            {submitting ? "Creating account..." : "Create Account"}
          </Button>
        </form>

        <p className="mt-6 text-center text-sm text-zinc-400">
          Already have an account?{" "}
          <Link href="/login" className="font-semibold text-red-400 hover:text-red-300">
            Sign in
          </Link>
        </p>
      </div>
    </div>
  );
}
