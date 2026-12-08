import { useEffect, useRef, useState } from "react";

import { i18n } from "../../../i18n";
import { authClient } from "../../../lib/auth";
import { clearPkce, readPkce } from "../../../lib/pkce";

export function useAuthorizationCode(code?: string, state?: string) {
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

  return { failed, message };
}