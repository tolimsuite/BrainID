import { Link } from "@tanstack/react-router";
import { Button, Input, toast } from "@brainid/share-ui";
import { useId, useState } from "react";
import type { FormEvent } from "react";

import { useLocale } from "../../hooks/use-locale";
import { i18n } from "../../i18n";

const CODE_PATTERN = /^\d{6}$/;

export function MfaPage() {
  useLocale();
  const codeId = useId();
  const [code, setCode] = useState("");
  const [busy, setBusy] = useState(false);

  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!CODE_PATTERN.test(code.trim())) {
      toast.error(i18n.t("mfa.invalid"));
      return;
    }
    setBusy(true);
    toast.info(i18n.t("mfa.unavailable"));
    setBusy(false);
  }

  return (
    <main className="auth-bg grid min-h-svh place-items-center p-4 sm:p-8">
      <section className="w-full max-w-md rounded-2xl bg-card p-8 text-card-foreground shadow-sm sm:p-10">
        <h1 className="text-center text-xl font-semibold">{i18n.t("mfa.title")}</h1>
        <p className="mt-2 text-center text-sm leading-6 text-muted-foreground">
          {i18n.t("mfa.subtitle")}
        </p>
        <form className="mt-7" noValidate onSubmit={onSubmit}>
          <Input
            aria-label={i18n.t("mfa.codeLabel")}
            autoComplete="one-time-code"
            className="h-12 rounded-lg bg-transparent text-center text-lg tracking-[0.6em] md:text-lg"
            id={codeId}
            inputMode="numeric"
            maxLength={6}
            placeholder={i18n.t("mfa.placeholder")}
            value={code}
            onChange={(event) => setCode(event.target.value.replace(/\D/g, ""))}
          />
          <Button
            className="mt-5 h-11 w-full rounded-lg text-base font-semibold"
            disabled={busy}
            type="submit"
          >
            {busy ? i18n.t("mfa.submitting") : i18n.t("mfa.submit")}
          </Button>
        </form>
        <div className="mt-6 text-center text-sm">
          <Link className="text-muted-foreground hover:text-foreground" to="/login">
            {i18n.t("mfa.backToLogin")}
          </Link>
        </div>
      </section>
    </main>
  );
}