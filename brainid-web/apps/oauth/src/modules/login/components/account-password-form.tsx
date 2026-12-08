import { Button, Input, toast } from "@brainid/share-ui";
import { isBlank } from "@brainid/share-utils";
import { useId, useState } from "react";
import type { FormEvent } from "react";

import { PasswordInput } from "../../../components/password-input";
import { i18n } from "../../../i18n";
import { authClient } from "../../../lib/auth";
import { startOAuthAuthorization } from "../../../lib/pkce";
import { AgreementField } from "./agreement-field";

export function AccountPasswordForm() {
  const accountId = useId();
  const passwordId = useId();
  const agreementId = useId();
  const [account, setAccount] = useState("");
  const [password, setPassword] = useState("");
  const [agreed, setAgreed] = useState(false);
  const [busy, setBusy] = useState(false);

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (isBlank(account) || isBlank(password)) {
      toast.error(i18n.t("login.missingFields"));
      return;
    }
    if (!agreed) {
      toast.error(i18n.t("login.agreementRequired"));
      return;
    }
    setBusy(true);
    try {
      await authClient.signIn({ loginName: account.trim(), password });
      startOAuthAuthorization();
    } catch (failure) {
      toast.error(failure instanceof Error ? failure.message : i18n.t("login.missingFields"));
    } finally {
      setBusy(false);
    }
  }

  return (
    <form noValidate onSubmit={onSubmit}>
      <div className="flex flex-col gap-4">
        <Input
          aria-label={i18n.t("login.accountLabel")}
          autoComplete="username"
          className="h-11 rounded-lg bg-transparent px-3.5 text-base md:text-base"
          id={accountId}
          placeholder={i18n.t("login.accountPlaceholder")}
          value={account}
          onChange={(event) => setAccount(event.target.value)}
        />
        <PasswordInput
          ariaLabel={i18n.t("login.passwordLabel")}
          autoComplete="current-password"
          hideLabel={i18n.t("login.hidePassword")}
          id={passwordId}
          placeholder={i18n.t("login.passwordPlaceholder")}
          showLabel={i18n.t("login.showPassword")}
          value={password}
          onChange={setPassword}
        />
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
