import { Link } from "@tanstack/react-router";
import { cn } from "@brainid/share-ui";
import { useEffect, useState } from "react";
import type { ReactNode } from "react";

import { useLocale } from "../../hooks/use-locale";
import { useRestoredSession } from "../../hooks/use-restored-session";
import { i18n } from "../../i18n";
import { safeAuthorizeRedirect } from "../../lib/authorize-redirect";
import { startOAuthAuthorization } from "../../lib/pkce";
import { AccountPasswordForm } from "./components/account-password-form";
import { EmailCodeForm } from "./components/email-code-form";
import { PhoneCodeForm } from "./components/phone-code-form";
import { FeishuQrPanel } from "./components/feishu-qr-panel";
import { OtherMethods } from "./components/other-methods";

type LoginMethod = "phone" | "account" | "email";

export interface LoginPageProps {
  redirect?: string;
}

export function LoginPage({ redirect }: Readonly<LoginPageProps>) {
  useLocale();
  const { session, loading } = useRestoredSession();
  const [method, setMethod] = useState<LoginMethod>("account");

  function continueSignIn() {
    const target = safeAuthorizeRedirect(redirect, window.location.origin);
    if (target) {
      window.location.assign(target);
      return;
    }
    startOAuthAuthorization();
  }

  useEffect(() => {
    if (!loading && session) {
      continueSignIn();
    }
  }, [loading, session, redirect]);

  return (
    <main className="auth-bg flex min-h-svh flex-col items-center justify-center gap-6 p-4 sm:p-8">
      <section className="grid w-full max-w-2xl gap-8 rounded-2xl bg-card p-6 text-card-foreground shadow-sm sm:p-8 lg:grid-cols-[minmax(0,5fr)_minmax(0,7fr)] lg:gap-0 lg:py-10 lg:pr-10 lg:pl-0">
        <FeishuQrPanel className="hidden lg:flex" />
        <div className="lg:border-l lg:border-border lg:pl-10">
          <h1 className="sr-only">{i18n.t("login.title")}</h1>
          {method === "email" ? (
            <h2 className="text-lg font-semibold text-foreground">{i18n.t("login.emailCode")}</h2>
          ) : (
            <div
              aria-label={i18n.t("login.tabs.label")}
              className="flex items-center gap-6"
              role="group"
            >
              <MethodButton active={method === "phone"} onSelect={() => setMethod("phone")}>
                {i18n.t("login.tabs.phone")}
              </MethodButton>
              <MethodButton active={method === "account"} onSelect={() => setMethod("account")}>
                {i18n.t("login.tabs.account")}
              </MethodButton>
            </div>
          )}
          <div className="mt-7">
            {method === "account" ? (
              <AccountPasswordForm onAuthenticated={continueSignIn} />
            ) : method === "phone" ? (
              <PhoneCodeForm onAuthenticated={continueSignIn} />
            ) : (
              <EmailCodeForm onAuthenticated={continueSignIn} />
            )}
          </div>
          <div className="mt-6 flex items-center justify-between gap-2 text-sm">
            {method === "account" ? (
              <Link className="text-primary hover:underline" to="/forgot-password">
                {i18n.t("login.forgot")}
              </Link>
            ) : null}
            {method === "email" ? (
              <div className="ml-auto flex items-center gap-2 text-muted-foreground">
                <button
                  className="hover:text-foreground"
                  type="button"
                  onClick={() => setMethod("account")}
                >
                  {i18n.t("login.tabs.account")}
                </button>
                <span aria-hidden="true" className="h-3 w-px bg-border" />
                <button
                  className="hover:text-foreground"
                  type="button"
                  onClick={() => setMethod("phone")}
                >
                  {i18n.t("login.tabs.phone")}
                </button>
              </div>
            ) : (
              <button
                className="ml-auto text-muted-foreground hover:text-foreground"
                type="button"
                onClick={() => setMethod("email")}
              >
                {i18n.t("login.emailCode")}
              </button>
            )}
          </div>
        </div>
      </section>
      <OtherMethods className="max-w-xs lg:hidden" />
    </main>
  );
}

interface MethodButtonProps {
  active: boolean;
  children: ReactNode;
  onSelect: () => void;
}

function MethodButton({ active, children, onSelect }: Readonly<MethodButtonProps>) {
  return (
    <button
      aria-pressed={active}
      className={cn(
        "rounded-md text-lg transition-colors outline-none focus-visible:ring-3 focus-visible:ring-ring/50",
        active
          ? "font-semibold text-foreground"
          : "font-medium text-muted-foreground hover:text-foreground"
      )}
      type="button"
      onClick={onSelect}
    >
      {children}
    </button>
  );
}