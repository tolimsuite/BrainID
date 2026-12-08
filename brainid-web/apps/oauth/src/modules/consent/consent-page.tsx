import { Button } from "@brainid/share-ui";
import type { ConsentContextResponse } from "@brainid/share-authentication";
import { useEffect, useState } from "react";

import { useLocale } from "../../hooks/use-locale";
import { useRestoredSession } from "../../hooks/use-restored-session";
import { i18n } from "../../i18n";
import { apiUrl } from "../../lib/api";
import { authClient } from "../../lib/auth";

export interface ConsentPageProps {
  clientId?: string;
  scope?: string;
  state?: string;
  userCode?: string;
}

export function ConsentPage({ clientId, scope, state, userCode }: Readonly<ConsentPageProps>) {
  useLocale();
  const { session } = useRestoredSession();
  const [context, setContext] = useState<ConsentContextResponse | null>(null);
  const [failed, setFailed] = useState(false);
  const missingRequest = !clientId || !state;

  useEffect(() => {
    if (!clientId || !state) {
      setFailed(true);
      return;
    }
    let active = true;
    authClient
      .getConsentContext({ clientId, scope })
      .then((loaded) => {
        if (active) {
          setContext(loaded);
        }
      })
      .catch(() => {
        if (active) {
          setFailed(true);
        }
      });
    return () => {
      active = false;
    };
  }, [clientId, scope, state]);

  const accountName =
    session?.account?.displayName ?? session?.account?.loginName ?? context?.principalName ?? "";
  const action = apiUrl(userCode ? "oauth2/device_verification" : "oauth2/authorize");

  return (
    <main className="auth-bg grid min-h-svh place-items-center p-4 sm:p-8">
      <section className="w-full max-w-xl rounded-2xl bg-card p-6 text-card-foreground shadow-sm sm:p-9">
        <h1 className="text-center text-xl font-semibold">{i18n.t("consent.title")}</h1>
        {failed ? (
          <p className="mt-6 text-center text-sm text-muted-foreground">
            {missingRequest ? i18n.t("consent.invalidRequest") : i18n.t("consent.loadFailed")}
          </p>
        ) : !context ? (
          <p className="mt-6 text-center text-sm text-muted-foreground">{i18n.t("consent.loading")}</p>
        ) : (
          <>
            <p className="mt-1.5 text-center text-sm text-muted-foreground">
              {i18n.t("consent.subtitle")}
            </p>
            <div className="mt-7 flex items-start justify-center gap-5">
              <div className="flex w-28 flex-col items-center gap-2">
                <div className="flex size-12 items-center justify-center rounded-xl bg-muted text-lg font-semibold uppercase">
                  {firstCharacter(context.clientName)}
                </div>
                <span className="w-full truncate text-center text-sm font-medium">
                  {context.clientName}
                </span>
              </div>
              <ExchangeIcon className="mt-3 size-9 shrink-0 text-muted-foreground/60" />
              <div className="flex w-28 flex-col items-center gap-2">
                <img alt="" className="size-12" src="/ui-assets/BrainID.svg" />
                <span className="w-full truncate text-center text-sm font-medium">
                  {i18n.t("app.title")}
                </span>
              </div>
            </div>
            <p className="mt-6 text-center text-sm text-muted-foreground">
              {i18n.t("consent.currentAccount")}
              <span className="ml-1 font-medium text-foreground">{accountName}</span>
            </p>
            <div className="mt-6 border-t border-border pt-5">
              <p className="text-sm text-muted-foreground">{i18n.t("consent.requestHint")}</p>
              <ul className="mt-3 flex flex-col gap-2">
                {context.openidRequested ? (
                  <ScopeRow
                    description={i18n.t("consent.openidHint")}
                    label={i18n.t("consent.signIn")}
                  />
                ) : null}
                {context.grantedScopes.map((scopeName) => (
                  <ScopeRow
                    key={scopeName}
                    badge={i18n.t("consent.alreadyGranted")}
                    description={scopeDescription(scopeName)}
                    label={scopeName}
                  />
                ))}
                {context.newScopes.map((scopeName) => (
                  <ScopeRow
                    key={scopeName}
                    description={scopeDescription(scopeName)}
                    label={scopeName}
                  />
                ))}
              </ul>
            </div>
            <div className="mt-7 flex flex-col-reverse gap-3 sm:flex-row">
              <form action={action} className="flex-1" method="post">
                <input name="client_id" type="hidden" value={context.clientId} />
                <input name="state" type="hidden" value={state} />
                {userCode ? <input name="user_code" type="hidden" value={userCode} /> : null}
                <Button className="h-11 w-full rounded-lg text-base" type="submit" variant="outline">
                  {i18n.t("consent.deny")}
                </Button>
              </form>
              <form action={action} className="flex-1" method="post">
                <input name="client_id" type="hidden" value={context.clientId} />
                <input name="state" type="hidden" value={state} />
                {userCode ? <input name="user_code" type="hidden" value={userCode} /> : null}
                {context.openidRequested ? (
                  <input name="scope" type="hidden" value="openid" />
                ) : null}
                {context.newScopes.map((scopeName) => (
                  <input key={scopeName} name="scope" type="hidden" value={scopeName} />
                ))}
                <Button className="h-11 w-full rounded-lg text-base font-semibold" type="submit">
                  {i18n.t("consent.approve")}
                </Button>
              </form>
            </div>
            <p className="mt-4 text-center text-xs text-muted-foreground">
              {i18n.t("consent.deniedHint")}
            </p>
          </>
        )}
      </section>
    </main>
  );
}

function scopeDescription(scope: string): string | undefined {
  const key = `consent.scopes.${scope}`;
  return i18n.has(key) ? i18n.t(key) : undefined;
}

function firstCharacter(value: string): string {
  return [...value][0] ?? "?";
}

interface ScopeRowProps {
  badge?: string;
  description?: string;
  label: string;
}

function ScopeRow({ badge, description, label }: Readonly<ScopeRowProps>) {
  return (
    <li className="flex items-start gap-2.5 rounded-lg bg-muted/60 px-3 py-2.5">
      <CheckIcon className="mt-0.5 size-4 shrink-0 text-primary" />
      <div className="min-w-0 flex-1">
        <div className="flex items-center gap-2">
          <span className="truncate text-sm font-medium">{label}</span>
          {badge ? (
            <span className="shrink-0 rounded-full bg-muted px-2 py-0.5 text-xs text-muted-foreground">
              {badge}
            </span>
          ) : null}
        </div>
        {description ? (
          <p className="mt-0.5 text-xs text-muted-foreground">{description}</p>
        ) : null}
      </div>
    </li>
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

function ExchangeIcon({ className }: Readonly<{ className?: string }>) {
  return (
    <svg
      aria-hidden="true"
      className={className}
      fill="none"
      stroke="currentColor"
      strokeLinecap="round"
      strokeLinejoin="round"
      strokeWidth="1.6"
      viewBox="0 0 48 32"
    >
      <path d="M6 11h34" strokeDasharray="4 3" />
      <path d="M36 6l5 5-5 5" />
      <path d="M42 21H8" strokeDasharray="4 3" />
      <path d="M12 16l-5 5 5 5" />
    </svg>
  );
}