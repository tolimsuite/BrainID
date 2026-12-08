import { Link } from "@tanstack/react-router";
import { buttonVariants, toast } from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { useLocale } from "../../hooks/use-locale";
import { i18n } from "../../i18n";
import { authClient } from "../../lib/auth";

type LogoutState = "signing-out" | "done";

export function LogoutPage() {
  useLocale();
  const [state, setState] = useState<LogoutState>("signing-out");

  useEffect(() => {
    let active = true;
    authClient
      .signOut()
      .catch((failure: unknown) => {
        toast.error(failure instanceof Error ? failure.message : i18n.t("logout.failed"));
      })
      .finally(() => {
        if (active) {
          setState("done");
        }
      });
    return () => {
      active = false;
    };
  }, []);

  return (
    <main className="auth-bg grid min-h-svh place-items-center p-4 sm:p-8">
      <section className="w-full max-w-md rounded-2xl bg-card p-8 text-center text-card-foreground shadow-sm sm:p-10">
        {state === "signing-out" ? (
          <>
            <span className="mx-auto block size-8 animate-spin rounded-full border-2 border-muted border-t-primary motion-reduce:animate-none" />
            <p className="mt-5 text-sm text-muted-foreground">{i18n.t("logout.signingOut")}</p>
          </>
        ) : (
          <>
            <div className="mx-auto flex size-12 items-center justify-center rounded-full bg-primary/10 text-primary">
              <CheckIcon className="size-6" />
            </div>
            <h1 className="mt-5 text-xl font-semibold">{i18n.t("logout.title")}</h1>
            <p className="mt-2 text-sm text-muted-foreground">{i18n.t("logout.subtitle")}</p>
            <Link className={buttonVariants({ className: "mt-7 w-full" })} to="/login">
              {i18n.t("logout.backToLogin")}
            </Link>
          </>
        )}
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