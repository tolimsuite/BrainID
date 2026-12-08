import { Link, createFileRoute, useNavigate } from "@tanstack/react-router";
import { Button, buttonVariants } from "@brainid/share-ui";
import type { BrainIdSession } from "@brainid/share-authentication";
import { useEffect, useState } from "react";

import { authClient } from "../lib/auth";
import { i18n } from "../lib/i18n";

export const Route = createFileRoute("/")({
  component: HomePage
});

function HomePage() {
  const navigate = useNavigate();
  const [session, setSession] = useState<BrainIdSession | null>(authClient.session());
  const [loading, setLoading] = useState(session === null);

  useEffect(() => {
    let active = true;
    authClient
      .restore()
      .then((restored) => {
        if (active) {
          setSession(restored);
        }
      })
      .catch(() => {
        if (active) {
          setSession(null);
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  async function logout() {
    await authClient.signOut();
    setSession(null);
    await navigate({ to: "/login" });
  }

  if (loading) {
    return (
      <main className="grid min-h-svh place-items-center bg-muted p-6">
        <section className="w-full max-w-md rounded-xl border bg-card p-8 text-card-foreground shadow-sm">
          <p className="text-sm text-muted-foreground">{i18n.t("home.loading")}</p>
        </section>
      </main>
    );
  }

  return (
    <main className="grid min-h-svh place-items-center bg-muted p-6">
      <section className="w-full max-w-md rounded-xl border bg-card p-8 text-card-foreground shadow-sm">
        <h1 className="text-2xl font-semibold tracking-tight">
          {session ? i18n.t("home.title") : i18n.t("home.anonymous")}
        </h1>
        {session ? (
          <>
            <p className="mt-1 text-sm text-muted-foreground">{i18n.t("home.subtitle")}</p>
            <dl className="mt-6 grid grid-cols-[auto_1fr] gap-x-4 gap-y-2 text-sm">
              <dt className="font-medium">Login</dt>
              <dd className="break-all">{session.account?.loginName ?? session.loginId}</dd>
              <dt className="font-medium">Token</dt>
              <dd className="break-all">{session.tokenName}</dd>
              <dt className="font-medium">Expires</dt>
              <dd>
                {Number.isFinite(session.expiresAt)
                  ? new Date(session.expiresAt).toLocaleString()
                  : "never"}
              </dd>
            </dl>
            <Button className="mt-6 w-full" type="button" onClick={logout}>
              {i18n.t("home.logout")}
            </Button>
          </>
        ) : (
          <Link className={buttonVariants({ className: "mt-6 w-full" })} to="/login">
            {i18n.t("login.submit")}
          </Link>
        )}
      </section>
    </main>
  );
}