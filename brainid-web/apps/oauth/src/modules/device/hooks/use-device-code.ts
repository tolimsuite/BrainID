import { toast } from "@brainid/share-ui";
import { isBlank } from "@brainid/share-utils";
import { useState } from "react";
import type { FormEvent } from "react";

import { i18n } from "../../../i18n";
import { apiUrl } from "../../../lib/api";

const USER_CODE_PATTERN = /^[A-Z0-9-]{4,64}$/;

export function useDeviceCode() {
  const [code, setCode] = useState("");

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const normalized = code.trim().toUpperCase();
    if (isBlank(normalized) || !USER_CODE_PATTERN.test(normalized)) {
      toast.error(i18n.t("device.invalid"));
      return;
    }
    window.location.assign(
      `${apiUrl("oauth2/device_verification")}?user_code=${encodeURIComponent(normalized)}`
    );
  }

  return { code, setCode, submit };
}