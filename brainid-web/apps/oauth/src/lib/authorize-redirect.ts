import { API_PREFIX } from "./api";

const AUTHORIZE_PATH = `${API_PREFIX}/oauth2/authorize`;

export function safeAuthorizeRedirect(
  candidate: string | undefined,
  baseUrl: string
): string | null {
  if (!candidate) {
    return null;
  }
  try {
    const base = new URL(baseUrl);
    const url = new URL(candidate, base);
    if (url.protocol !== "http:" && url.protocol !== "https:") {
      return null;
    }
    if (url.pathname !== AUTHORIZE_PATH) {
      return null;
    }
    if (url.searchParams.get("response_type") !== "code") {
      return null;
    }
    const apiBase = import.meta.env.VITE_API_BASE_URL;
    const apiHost = apiBase ? new URL(apiBase, base).hostname : base.hostname;
    if (url.hostname !== base.hostname && url.hostname !== apiHost) {
      return null;
    }
    return url.href;
  } catch {
    return null;
  }
}