import { Link, useNavigate } from "@tanstack/react-router";
import { Button, Input, toast } from "@brainid/share-ui";
import { isBlank } from "@brainid/share-utils";
import { useEffect, useId, useState } from "react";
import type { FormEvent } from "react";

import { PasswordInput } from "../../components/password-input";
import { useLocale } from "../../hooks/use-locale";
import { i18n } from "../../i18n";
import { authClient } from "../../lib/auth";

type ResetChannel = "SMS" | "EMAIL";

const RESEND_SECONDS = 60;
const PHONE_PATTERN = /^\+?\d{6,20}$/;
const EMAIL_PATTERN = /^[^@\s]+@[^@\s]+\.[^@\s]+$/;

export function ForgotPasswordPage() {
  useLocale();
  const navigate = useNavigate();
  const subjectId = useId();
  const codeId = useId();
  const [channel, setChannel] = useState<ResetChannel>("SMS");
  const [subject, setSubject] = useState("");
  const [code, setCode] = useState("");
  const [password, setPassword] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [countdown, setCountdown] = useState(0);
  const [sending, setSending] = useState(false);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (countdown === 0) {
      return;
    }
    const timer = window.setTimeout(() => setCountdown((value) => value - 1), 1000);
    return () => {
      window.clearTimeout(timer);
    };
  }, [countdown]);

  function selectChannel(next: ResetChannel) {
    setChannel(next);
    setCode("");
    setCountdown(0);
  }

  function validSubject(): boolean {
    const value = subject.trim();
    return channel === "SMS" ? PHONE_PATTERN.test(value) : EMAIL_PATTERN.test(value);
  }

  async function requestCode() {
    if (!validSubject()) {
      toast.error(i18n.t("forgot.invalidSubject"));
      return;
    }
    setSending(true);
    try {
      await authClient.requestPasswordResetCode({ channel, subject: subject.trim() });
      setCountdown(RESEND_SECONDS);
      toast.success(i18n.t("forgot.codeSent"));
    } catch (failure) {
      toast.error(failure instanceof Error ? failure.message : i18n.t("forgot.requestFailed"));
    } finally {
      setSending(false);
    }
  }

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (isBlank(subject) || isBlank(code) || isBlank(password) || isBlank(confirmation)) {
      toast.error(i18n.t("forgot.missingFields"));
      return;
    }
    if (!validSubject()) {
      toast.error(i18n.t("forgot.invalidSubject"));
      return;
    }
    if (password !== confirmation) {
      toast.error(i18n.t("forgot.mismatch"));
      return;
    }
    setBusy(true);
    try {
      await authClient.resetPassword({
        channel,
        subject: subject.trim(),
        code: code.trim(),
        newPassword: password
      });
      toast.success(i18n.t("forgot.success"));
      await navigate({ to: "/login" });
    } catch (failure) {
      toast.error(failure instanceof Error ? failure.message : i18n.t("forgot.missingFields"));
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="auth-bg grid min-h-svh place-items-center p-4 sm:p-8">
      <section className="w-full max-w-xl rounded-2xl bg-card p-6 text-card-foreground shadow-sm sm:p-9">
        <h1 className="sr-only">{i18n.t("forgot.title")}</h1>
        <div
          aria-label={i18n.t("forgot.tabs.label")}
          className="flex items-center gap-6"
          role="group"
        >
          <MethodButton active={channel === "SMS"} onSelect={() => selectChannel("SMS")}>
            {i18n.t("forgot.tabs.phone")}
          </MethodButton>
          <MethodButton active={channel === "EMAIL"} onSelect={() => selectChannel("EMAIL")}>
            {i18n.t("forgot.tabs.email")}
          </MethodButton>
        </div>
        <form className="mt-7" noValidate onSubmit={onSubmit}>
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
                channel === "SMS" ? i18n.t("forgot.phonePlaceholder") : i18n.t("forgot.emailPlaceholder")
              }
              type={channel === "SMS" ? "tel" : "email"}
              value={subject}
              onChange={(event) => setSubject(event.target.value)}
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
                onChange={(event) => setCode(event.target.value)}
              />
              <Button
                className="absolute top-1/2 right-1.5 -translate-y-1/2 text-primary"
                disabled={sending || countdown > 0}
                size="sm"
                type="button"
                variant="ghost"
                onClick={requestCode}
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
              onChange={setPassword}
            />
            <PasswordInput
              ariaLabel={i18n.t("forgot.confirmLabel")}
              hideLabel={i18n.t("login.hidePassword")}
              placeholder={i18n.t("forgot.confirmPlaceholder")}
              showLabel={i18n.t("login.showPassword")}
              value={confirmation}
              onChange={setConfirmation}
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

interface MethodButtonProps {
  active: boolean;
  children: string;
  onSelect: () => void;
}

function MethodButton({ active, children, onSelect }: Readonly<MethodButtonProps>) {
  return (
    <button
      aria-pressed={active}
      className={
        active
          ? "rounded-md text-lg font-semibold text-foreground transition-colors outline-none focus-visible:ring-3 focus-visible:ring-ring/50"
          : "rounded-md text-lg font-medium text-muted-foreground transition-colors outline-none hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50"
      }
      type="button"
      onClick={onSelect}
    >
      {children}
    </button>
  );
}