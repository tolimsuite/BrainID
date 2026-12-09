import { createContext, useContext } from "react";
import type { ReactNode } from "react";

import type { AuthenticationClient } from "../clients/session";

const AuthenticationContext = createContext<AuthenticationClient | null>(null);

export function AuthenticationProvider({
  children,
  client
}: Readonly<{ children: ReactNode; client: AuthenticationClient }>) {
  return <AuthenticationContext.Provider value={client}>{children}</AuthenticationContext.Provider>;
}

export function useAuthenticationClient(): AuthenticationClient {
  const client = useContext(AuthenticationContext);
  if (client === null) {
    throw new Error("useAuthenticationClient requires an AuthenticationProvider");
  }
  return client;
}