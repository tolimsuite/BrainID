import { Link } from "@tanstack/react-router";
import { buttonVariants } from "@brainid/share-ui";
import { useEffect, useRef, useState } from "react";

import { useLocale } from "../../hooks/use-locale";
import { i18n } from "../../i18n";
import { authClient } from "../../lib/auth";
import { clearPkce, readPkce } from "../../lib/pkce";

export interface CallbackPageProps {
  code?: string;
  state?: string;
}

export function CallbackPage({ code, state }: Readonly<CallbackPageProps>) {
  useLocale();
  const [failed, setFailed] = useState(false);
  const [message, setMessage] = useState(i18n.t("callback.exchanging"));
  const validatedRef = useRef<string | null>(null);

  useEffect(() => {
    const key = `${code ?? ""}|${state ?? ""}`;
    if (validatedRef.current === key) {
      return;
    }
    validatedRef.current = key;
    const stored = readPkce();
    if (!code) {
      setFailed(true);
      setMessage(i18n.t("callback.missingCode"));
      return;
    }
    const verifier = stored.verifier;
    if (!verifier || !stored.state || stored.state !== state) {
      setFailed(true);
      setMessage(i18n.t("callback.stateMismatch"));
      return;
    }
    clearPkce();
    setFailed(false);
    setMessage(i18n.t("callback.exchanging"));
    authClient
      .exchangeAuthorizationCode({
        clientId: String(import.meta.env.VITE_OAUTH_CLIENT_ID ?? "sso-web"),
        code,
        codeVerifier: verifier,
        redirectUri: `${window.location.origin}/callback`
      })
      .then(() => {
        setFailed(false);
        setMessage(i18n.t("callback.exchanged"));
      })
      .catch(() => {
        setFailed(true);
        setMessage(i18n.t("callback.exchangeFailed"));
      });
  }, [code, state]);

  return (
    <main className="auth-bg grid min-h-svh place-items-center p-4 sm:p-8">
      <section className="w-full max-w-md rounded-2xl bg-card p-8 text-center text-card-foreground shadow-sm sm:p-10">
        <div
          className={
            failed
              ? "mx-auto flex size-12 items-center justify-center rounded-full bg-destructive/10 text-destructive"
              : "mx-auto flex size-12 items-center justify-center rounded-full bg-primary/10 text-primary"
          }
        >
          {failed ? <AlertIcon className="size-6" /> : <CheckIcon className="size-6" />}
        </div>
        <h1 className="mt-5 text-xl font-semibold">{i18n.t("callback.title")}</h1>
        <p className="mt-2 text-sm leading-6 text-muted-foreground">{message}</p>
        <Link className={buttonVariants({ className: "mt-7 w-full" })} to="/login">
          {i18n.t("callback.backToLogin")}
        </Link>
      </section>
    </main>
  );
}

function CheckIcon({ className }: Readonly<{ className?: string }>) {
  return (
    <svg
      aria-hidden="true"
      className={className}
      fill="none"
      stroke="currentColor"
      strokeLinecap="round"
      strokeLinejoin="round"
      strokeWidth="2"
      viewBox="0 0 24 24"
    >
      <path d="M5 12.5 10 17.5 19 7" />
    </svg>
  );
}

function AlertIcon({ className }: Readonly<{ className?: string }>) {
  return (
    <svg
      aria-hidden="true"
      className={className}
      fill="none"
      stroke="currentColor"
      strokeLinecap="round"
      strokeLinejoin="round"
      strokeWidth="1.8"
      viewBox="0 0 24 24"
    >
      <path d="M12 9v5" />
      <path d="M12 17.5h.01" />
      <path d="M10.3 4.1 2.8 17.2A2 2 0 0 0 4.5 20.2h15a2 2 0 0 0 1.7-3L13.8 4.1a2 2 0 0 0-3.5 0Z" />
    </svg>
  );
}