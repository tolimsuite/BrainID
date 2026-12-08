import { createFileRoute } from "@tanstack/react-router";
import { useEffect, useState } from "react";

import { i18n } from "../lib/i18n";
import { clearPkce, readPkce } from "../lib/pkce";

export const Route = createFileRoute("/login_/callback")({
  validateSearch: (search: Record<string, unknown>) => ({
    code: typeof search.code === "string" ? search.code : undefined,
    state: typeof search.state === "string" ? search.state : undefined
  }),
  component: CallbackPage
});

function CallbackPage() {
  const { code, state } = Route.useSearch();
  const [message, setMessage] = useState(i18n.t("callback.received"));

  useEffect(() => {
    const stored = readPkce();
    if (!code) {
      setMessage(i18n.t("callback.missingCode"));
      return;
    }
    if (!stored.verifier || !stored.state || stored.state !== state) {
      setMessage(i18n.t("callback.stateMismatch"));
      return;
    }
    clearPkce();
    setMessage(i18n.t("callback.received"));
  }, [code, state]);

  return (
    <main className="grid min-h-svh place-items-center bg-muted p-6">
      <section className="w-full max-w-md rounded-xl border bg-card p-8 text-card-foreground shadow-sm">
        <h1 className="text-2xl font-semibold tracking-tight">{i18n.t("callback.title")}</h1>
        <p className="mt-1 text-sm text-muted-foreground">{message}</p>
      </section>
    </main>
  );
}