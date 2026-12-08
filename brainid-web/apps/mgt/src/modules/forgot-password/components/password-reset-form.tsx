import { Link } from "@tanstack/react-router";
import { Button, Input } from "@brainid/share-ui";
import { useId } from "react";

import { PasswordInput } from "../../../components/password-input";
import { TextTabButton } from "../../../components/text-tab-button";
import { i18n } from "../../../i18n";
import type { PasswordResetControls } from "../hooks/use-password-reset";

export function PasswordResetForm(controls: Readonly<PasswordResetControls>) {
  const { busy, channel, code, confirmation, countdown, password, sending, subject } = controls;
  const subjectId = useId();
  const codeId = useId();

  return (
    <main className="auth-bg grid min-h-svh place-items-center p-4 sm:p-8">
      <section className="w-full max-w-xl rounded-2xl bg-card p-6 text-card-foreground shadow-sm sm:p-9">
        <h1 className="sr-only">{i18n.t("forgot.title")}</h1>
        <div
          aria-label={i18n.t("forgot.tabs.label")}
          className="flex items-center gap-6"
          role="group"
        >
          <TextTabButton active={channel === "SMS"} onSelect={() => controls.selectChannel("SMS")}>
            {i18n.t("forgot.tabs.phone")}
          </TextTabButton>
          <TextTabButton
            active={channel === "EMAIL"}
            onSelect={() => controls.selectChannel("EMAIL")}
          >
            {i18n.t("forgot.tabs.email")}
          </TextTabButton>
        </div>
        <form className="mt-7" noValidate onSubmit={controls.submit}>
          <div className="flex flex-col gap-4">
            <Input
              aria-label={
                channel === "SMS" ? i18n.t("forgot.phoneLabel") : i18n.t("forgot.emailLabel")
              }
              autoComplete={channel === "SMS" ? "tel" : "email"}
              className="h-11 rounded-lg bg-transparent px-3.5 text-base md:text-base"
              id={subjectId}
              inputMode={channel === "SMS" ? "tel" : "email"}
              placeholder={
                channel === "SMS"
                  ? i18n.t("forgot.phonePlaceholder")
                  : i18n.t("forgot.emailPlaceholder")
              }
              type={channel === "SMS" ? "tel" : "email"}
              value={subject}
              onChange={(event) => controls.setSubject(event.target.value)}
            />
            <div className="relative">
              <Input
                aria-label={i18n.t("forgot.codeLabel")}
                autoComplete="one-time-code"
                className="h-11 rounded-lg bg-transparent px-3.5 pr-28 text-base md:text-base"
                id={codeId}
                inputMode="numeric"
                placeholder={i18n.t("forgot.codePlaceholder")}
                value={code}
                onChange={(event) => controls.setCode(event.target.value)}
              />
              <Button
                className="absolute top-1/2 right-1.5 -translate-y-1/2 text-primary"
                disabled={sending || countdown > 0}
                size="sm"
                type="button"
                variant="ghost"
                onClick={controls.requestCode}
              >
                {countdown > 0
                  ? i18n.t("forgot.resendIn", { seconds: countdown })
                  : i18n.t("forgot.requestCode")}
              </Button>
            </div>
            <PasswordInput
              ariaLabel={i18n.t("forgot.passwordLabel")}
              hideLabel={i18n.t("login.hidePassword")}
              placeholder={i18n.t("forgot.passwordPlaceholder")}
              showLabel={i18n.t("login.showPassword")}
              value={password}
              onChange={controls.setPassword}
            />
            <PasswordInput
              ariaLabel={i18n.t("forgot.confirmLabel")}
              hideLabel={i18n.t("login.hidePassword")}
              placeholder={i18n.t("forgot.confirmPlaceholder")}
              showLabel={i18n.t("login.showPassword")}
              value={confirmation}
              onChange={controls.setConfirmation}
            />
          </div>
          <Button
            className="mt-7 h-11 w-full rounded-lg text-base font-semibold"
            disabled={busy}
            type="submit"
          >
            {busy ? i18n.t("forgot.submitting") : i18n.t("forgot.submit")}
          </Button>
        </form>
        <div className="mt-6 text-center text-sm">
          <Link className="text-muted-foreground hover:text-foreground" to="/login">
            {i18n.t("forgot.backToLogin")}
          </Link>
        </div>
      </section>
    </main>
  );
}