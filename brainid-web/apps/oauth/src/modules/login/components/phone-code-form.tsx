import { Button, Input, toast } from "@brainid/share-ui";
import { isBlank } from "@brainid/share-utils";
import { useEffect, useId, useState } from "react";
import type { FormEvent } from "react";

import { i18n } from "../../../i18n";
import { authClient } from "../../../lib/auth";
import { startOAuthAuthorization } from "../../../lib/pkce";
import { AgreementField } from "./agreement-field";

const PHONE_PATTERN = /^\+?\d{6,20}$/;
const RESEND_SECONDS = 60;

export function PhoneCodeForm() {
  const phoneId = useId();
  const codeId = useId();
  const agreementId = useId();
  const [phone, setPhone] = useState("");
  const [code, setCode] = useState("");
  const [agreed, setAgreed] = useState(false);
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

  async function requestCode() {
    if (!PHONE_PATTERN.test(phone.trim())) {
      toast.error(i18n.t("login.phone.invalidPhone"));
      return;
    }
    setSending(true);
    try {
      await authClient.requestSmsCode(phone.trim());
      setCountdown(RESEND_SECONDS);
      toast.success(i18n.t("login.phone.codeSent"));
    } catch (failure) {
      toast.error(failure instanceof Error ? failure.message : i18n.t("login.phone.requestFailed"));
    } finally {
      setSending(false);
    }
  }

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (isBlank(phone) || isBlank(code)) {
      toast.error(i18n.t("login.phone.missingFields"));
      return;
    }
    if (!agreed) {
      toast.error(i18n.t("login.agreementRequired"));
      return;
    }
    setBusy(true);
    try {
      await authClient.signInWithSmsCode({ phone: phone.trim(), code: code.trim() });
      startOAuthAuthorization();
    } catch (failure) {
      toast.error(failure instanceof Error ? failure.message : i18n.t("login.phone.missingFields"));
    } finally {
      setBusy(false);
    }
  }

  return (
    <form noValidate onSubmit={onSubmit}>
      <div className="flex flex-col gap-4">
        <Input
          aria-label={i18n.t("login.phone.label")}
          autoComplete="tel"
          className="h-11 rounded-lg bg-transparent px-3.5 text-base md:text-base"
          id={phoneId}
          inputMode="tel"
          placeholder={i18n.t("login.phone.placeholder")}
          value={phone}
          onChange={(event) => setPhone(event.target.value)}
        />
        <div className="relative">
          <Input
            aria-label={i18n.t("login.phone.codeLabel")}
            autoComplete="one-time-code"
            className="h-11 rounded-lg bg-transparent px-3.5 pr-28 text-base md:text-base"
            id={codeId}
            inputMode="numeric"
            placeholder={i18n.t("login.phone.codePlaceholder")}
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
              ? i18n.t("login.phone.resendIn", { seconds: countdown })
              : i18n.t("login.phone.requestCode")}
          </Button>
        </div>
      </div>

      <AgreementField agreed={agreed} id={agreementId} onChange={setAgreed} />

      <Button
        className="mt-6 h-11 w-full rounded-lg text-base font-semibold"
        disabled={busy}
        type="submit"
      >
        {busy ? i18n.t("login.submitting") : i18n.t("login.submit")}
      </Button>
    </form>
  );
}