import { useNavigate } from "@tanstack/react-router";
import { toast } from "@brainid/share-ui";
import { isBlank } from "@brainid/share-utils";
import { useEffect, useState } from "react";
import type { FormEvent } from "react";

import { i18n } from "../../../i18n";
import { authClient } from "../../../lib/auth";
import type { ResetChannel } from "../model";

const RESEND_SECONDS = 60;
const PHONE_PATTERN = /^\+?\d{6,20}$/;
const EMAIL_PATTERN = /^[^@\s]+@[^@\s]+\.[^@\s]+$/;

export interface PasswordResetControls {
  busy: boolean;
  channel: ResetChannel;
  code: string;
  confirmation: string;
  countdown: number;
  password: string;
  sending: boolean;
  subject: string;
  requestCode: () => Promise<void>;
  selectChannel: (channel: ResetChannel) => void;
  setCode: (value: string) => void;
  setConfirmation: (value: string) => void;
  setPassword: (value: string) => void;
  setSubject: (value: string) => void;
  submit: (event: FormEvent<HTMLFormElement>) => Promise<void>;
}

export function usePasswordReset(): PasswordResetControls {
  const navigate = useNavigate();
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

  async function submit(event: FormEvent<HTMLFormElement>) {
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

  return {
    busy,
    channel,
    code,
    confirmation,
    countdown,
    password,
    requestCode,
    selectChannel,
    sending,
    setCode,
    setConfirmation,
    setPassword,
    setSubject,
    subject,
    submit
  };
}