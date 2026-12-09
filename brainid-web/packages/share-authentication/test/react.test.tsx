import { cleanup, render, screen, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";

import type { AuthenticationClient } from "../src/clients/session";
import type { BrainIdSession } from "../src/core/types";
import { AuthenticationProvider, useAuthenticationClient, useRestoredSession } from "../src/react";

const session: BrainIdSession = {
  expiresAt: Date.now() + 60_000,
  loginId: "42",
  loginName: "alice",
  loginType: "login",
  tokenName: "brainid-sso",
  tokenTimeout: "3600",
  tokenValue: "session-token",
  sessionTimeout: "3600",
  tokenActiveTimeout: "1800"
};

function createClient(initial: BrainIdSession | null, restore: () => Promise<BrainIdSession | null>) {
  return {
    session: vi.fn(() => initial),
    restore: vi.fn(restore)
  } as unknown as AuthenticationClient;
}

function SessionProbe() {
  const { session: current, loading } = useRestoredSession();
  return <span data-testid="state">{loading ? "loading" : (current?.loginName ?? "anonymous")}</span>;
}

function ClientProbe() {
  return <span data-testid="client">{typeof useAuthenticationClient()}</span>;
}

afterEach(cleanup);

describe("AuthenticationProvider", () => {
  it("requires a provider for its hooks", () => {
    expect(() => render(<SessionProbe />)).toThrow(
      "useAuthenticationClient requires an AuthenticationProvider"
    );
  });

  it("provides the injected client", () => {
    const client = createClient(session, async () => session);
    render(
      <AuthenticationProvider client={client}>
        <ClientProbe />
      </AuthenticationProvider>
    );

    expect(screen.getByTestId("client").textContent).toBe("object");
  });
});

describe("useRestoredSession", () => {
  it("uses the stored session without waiting for a restore", async () => {
    const client = createClient(session, async () => session);
    render(
      <AuthenticationProvider client={client}>
        <SessionProbe />
      </AuthenticationProvider>
    );

    expect(screen.getByTestId("state").textContent).toBe("alice");
    await waitFor(() => {
      expect(client.restore).toHaveBeenCalledTimes(1);
    });
  });

  it("reports loading until the restored session arrives", async () => {
    const client = createClient(null, async () => session);
    render(
      <AuthenticationProvider client={client}>
        <SessionProbe />
      </AuthenticationProvider>
    );

    expect(screen.getByTestId("state").textContent).toBe("loading");
    await waitFor(() => {
      expect(screen.getByTestId("state").textContent).toBe("alice");
    });
  });

  it("falls back to an anonymous state when restoring fails", async () => {
    const client = createClient(null, async () => {
      throw new Error("expired");
    });
    render(
      <AuthenticationProvider client={client}>
        <SessionProbe />
      </AuthenticationProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId("state").textContent).toBe("anonymous");
    });
  });
});