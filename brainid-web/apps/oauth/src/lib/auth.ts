import { createAuthenticationClient } from "@brainid/share-authentication";

export const authClient = createAuthenticationClient({
  baseUrl: import.meta.env.VITE_API_BASE_URL ?? "",
  withCredentials: true
});