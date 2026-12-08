import { toast } from "@brainid/share-ui";
import { useState } from "react";
import type { FormEvent } from "react";

import { i18n } from "../../../i18n";

const CODE_PATTERN = /^\d{6}$/;

export function useMfaVerification() {
  const [code, setCode] = useState("");
  const [busy, setBusy] = useState(false);

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!CODE_PATTERN.test(code.trim())) {
      toast.error(i18n.t("mfa.invalid"));
      return;
    }
    setBusy(true);
    toast.info(i18n.t("mfa.unavailable"));
    setBusy(false);
  }

  return { busy, code, setCode, submit };
}