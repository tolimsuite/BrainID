import { createFileRoute, useNavigate } from "@tanstack/react-router";
import {
  Button,
  Field,
  FieldError,
  FieldGroup,
  FieldLabel,
  Input
} from "@brainid/share-ui";
import { isBlank } from "@brainid/share-utils";
import { useEffect, useState } from "react";
import type { FormEvent } from "react";

import { authClient } from "../lib/auth";
import { i18n } from "../lib/i18n";
import { startOAuthAuthorization } from "../lib/pkce";

export const Route = createFileRoute("/login")({
  component: LoginPage
});

function LoginPage() {
  const navigate = useNavigate();
  const [loginName, setLoginName] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    let active = true;
    authClient
      .restore()
      .then((session) => {
        if (active && session) {
          void navigate({ to: "/" });
        }
      })
      .catch(() => undefined);
    return () => {
      active = false;
    };
  }, [navigate]);

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (isBlank(loginName) || isBlank(password)) {
      setError(i18n.t("login.missingFields"));
      return;
    }
    setError(null);
    setBusy(true);
    try {
      await authClient.signIn({ loginName: loginName.trim(), password });
      await navigate({ to: "/" });
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : i18n.t("login.missingFields"));
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="grid min-h-svh place-items-center bg-muted p-6">
      <section className="w-full max-w-md rounded-xl border bg-card p-8 text-card-foreground shadow-sm">
        <h1 className="text-2xl font-semibold tracking-tight">{i18n.t("login.title")}</h1>
        <p className="mt-1 text-sm text-muted-foreground">{i18n.t("login.subtitle")}</p>
        <form className="mt-6" onSubmit={onSubmit}>
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="login-name">{i18n.t("login.loginName")}</FieldLabel>
              <Input
                autoComplete="username"
                id="login-name"
                value={loginName}
                onChange={(event) => setLoginName(event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="password">{i18n.t("login.password")}</FieldLabel>
              <Input
                autoComplete="current-password"
                id="password"
                type="password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
              />
            </Field>
            {error ? <FieldError>{error}</FieldError> : null}
            <Button className="w-full" disabled={busy} type="submit">
              {busy ? i18n.t("login.submitting") : i18n.t("login.submit")}
            </Button>
          </FieldGroup>
        </form>
        <Button
          className="mt-3 w-full"
          type="button"
          variant="secondary"
          onClick={startOAuthAuthorization}
        >
          {i18n.t("login.oauth")}
        </Button>
      </section>
    </main>
  );
}