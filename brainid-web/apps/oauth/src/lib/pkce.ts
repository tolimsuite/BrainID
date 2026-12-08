import CryptoJS from "crypto-js";
import Cookies from "js-cookie";

const VERIFIER_COOKIE = "brainid.pkce.verifier";
const STATE_COOKIE = "brainid.pkce.state";
const DEFAULT_API_PREFIX = "/apis/brainid.tolim.cn/0.1.0-alpha.1";

function base64Url(bytes: Uint8Array): string {
  let binary = "";
  for (const byte of bytes) {
    binary += String.fromCharCode(byte);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function randomBase64Url(byteLength: number): string {
  const bytes = new Uint8Array(byteLength);
  crypto.getRandomValues(bytes);
  return base64Url(bytes);
}

function sha256Base64Url(value: string): string {
  return CryptoJS.SHA256(value)
    .toString(CryptoJS.enc.Base64)
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/, "");
}

export interface PkcePair {
  verifier: string;
  challenge: string;
}

export function createPkcePair(): PkcePair {
  const verifier = randomBase64Url(32);
  return { verifier, challenge: sha256Base64Url(verifier) };
}

function cookieOptions(): Cookies.CookieAttributes {
  return {
    sameSite: "lax",
    secure: typeof window !== "undefined" && window.location.protocol === "https:",
    expires: 1 / 48,
    path: "/"
  };
}

export function persistPkce(verifier: string, state: string): void {
  Cookies.set(VERIFIER_COOKIE, verifier, cookieOptions());
  Cookies.set(STATE_COOKIE, state, cookieOptions());
}

export function readPkce(): { verifier?: string; state?: string } {
  return {
    verifier: Cookies.get(VERIFIER_COOKIE),
    state: Cookies.get(STATE_COOKIE)
  };
}

export function clearPkce(): void {
  Cookies.remove(VERIFIER_COOKIE, { path: "/" });
  Cookies.remove(STATE_COOKIE, { path: "/" });
}

export function startOAuthAuthorization(): void {
  const clientId = import.meta.env.VITE_OAUTH_CLIENT_ID ?? "sso-web";
  const apiBase = (import.meta.env.VITE_API_BASE_URL ?? "").replace(/\/$/, "");
  const apiPrefix = import.meta.env.VITE_API_PREFIX ?? DEFAULT_API_PREFIX;
  const { verifier, challenge } = createPkcePair();
  const state = randomBase64Url(16);
  const redirectUri = `${window.location.origin}/login/callback`;
  persistPkce(verifier, state);
  const params = new URLSearchParams({
    response_type: "code",
    client_id: clientId,
    redirect_uri: redirectUri,
    scope: "openid profile",
    state,
    code_challenge: challenge,
    code_challenge_method: "S256"
  });
  window.location.assign(`${apiBase}${apiPrefix}/oauth2/authorize?${params.toString()}`);
}