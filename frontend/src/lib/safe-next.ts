const BASE = "http://encore.invalid";
const AUTH_PAGES = ["/login", "/register"];

export function safeNext(value: string | null): string {
  if (!value || !value.startsWith("/")) {
    return "/";
  }

  let url: URL;
  try {
    url = new URL(value, BASE);
  } catch {
    return "/";
  }

  if (url.origin !== BASE || AUTH_PAGES.includes(url.pathname)) {
    return "/";
  }

  return url.pathname + url.search + url.hash;
}
