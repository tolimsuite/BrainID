const DEFAULT_API_PREFIX = "/apis/brainid.tolim.cn/0.1.0-alpha.1";

export const API_PREFIX: string = import.meta.env.VITE_API_PREFIX ?? DEFAULT_API_PREFIX;

export function apiUrl(path: string): string {
  const base = (import.meta.env.VITE_API_BASE_URL ?? "").replace(/\/$/, "");
  return `${base}${API_PREFIX}/${path.replace(/^\/+/, "")}`;
}