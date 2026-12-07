import { NextRequest, NextResponse } from "next/server";

export const dynamic = "force-dynamic";
export const runtime = "nodejs";

const FORWARDED_REQUEST_HEADERS = [
  "accept",
  "content-type",
  "cookie",
  "x-csrf-token",
  "x-xsrf-token",
  "x-forwarded-for",
  "x-forwarded-host",
  "x-forwarded-proto",
] as const;

function getBackendOrigin(): string {
  return (process.env.BACKEND_INTERNAL_URL || "http://localhost:8080").replace(
    /\/+$/,
    ""
  );
}

function isSafePath(segments: string[]): boolean {
  return segments.every(
    (segment) =>
      segment.length > 0 &&
      segment !== "." &&
      segment !== ".." &&
      !segment.includes("\\")
  );
}

async function handleProxy(
  request: NextRequest,
  context: { params: Promise<{ path: string[] }> }
): Promise<NextResponse> {
  const { path: segments } = await context.params;
  if (!segments || segments.length === 0 || !isSafePath(segments)) {
    return NextResponse.json(
      {
        status: 400,
        code: "INVALID_PATH",
        message: "Invalid API proxy path",
        path: request.nextUrl.pathname,
      },
      { status: 400 }
    );
  }

  const backendOrigin = getBackendOrigin();
  const baseUrl = new URL(backendOrigin);
  const targetUrl = new URL(
    `/api/v1/${segments.map(encodeURIComponent).join("/")}${request.nextUrl.search}`,
    baseUrl
  );

  if (targetUrl.origin !== baseUrl.origin) {
    return NextResponse.json(
      {
        status: 400,
        code: "INVALID_UPSTREAM_TARGET",
        message: "Invalid upstream destination",
        path: request.nextUrl.pathname,
      },
      { status: 400 }
    );
  }

  const headers = new Headers();
  for (const name of FORWARDED_REQUEST_HEADERS) {
    const value = request.headers.get(name);
    if (value) {
      headers.set(name, value);
    }
  }
  if (!headers.has("x-forwarded-host") && request.headers.get("host")) {
    headers.set("x-forwarded-host", request.headers.get("host")!);
  }
  if (!headers.has("x-forwarded-proto")) {
    headers.set("x-forwarded-proto", request.nextUrl.protocol.replace(":", ""));
  }

  const method = request.method.toUpperCase();
  const body =
    method === "GET" || method === "HEAD" ? undefined : await request.arrayBuffer();

  try {
    const upstreamResponse = await fetch(targetUrl, {
      method,
      headers,
      body: body && body.byteLength > 0 ? body : undefined,
      cache: "no-store",
      redirect: "manual",
    });

    const responseHeaders = new Headers();
    upstreamResponse.headers.forEach((value, key) => {
      const lower = key.toLowerCase();
      if (lower !== "set-cookie" && lower !== "transfer-encoding" && lower !== "connection") {
        responseHeaders.append(key, value);
      }
    });

    const setCookies =
      typeof upstreamResponse.headers.getSetCookie === "function"
        ? upstreamResponse.headers.getSetCookie()
        : [];
    if (setCookies.length > 0) {
      for (const cookie of setCookies) {
        responseHeaders.append("set-cookie", cookie);
      }
    } else {
      const singleCookie = upstreamResponse.headers.get("set-cookie");
      if (singleCookie) {
        responseHeaders.append("set-cookie", singleCookie);
      }
    }

    if (upstreamResponse.status === 204 || upstreamResponse.status === 304) {
      return new NextResponse(null, {
        status: upstreamResponse.status,
        headers: responseHeaders,
      });
    }

    const payload = await upstreamResponse.arrayBuffer();
    return new NextResponse(payload, {
      status: upstreamResponse.status,
      headers: responseHeaders,
    });
  } catch {
    return NextResponse.json(
      {
        status: 502,
        code: "UPSTREAM_UNAVAILABLE",
        message: "Backend API service is unavailable",
        path: request.nextUrl.pathname,
      },
      { status: 502 }
    );
  }
}

export const GET = handleProxy;
export const POST = handleProxy;
export const PUT = handleProxy;
export const PATCH = handleProxy;
export const DELETE = handleProxy;
export const OPTIONS = handleProxy;
