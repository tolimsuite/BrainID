import type { TenantDirectoryResponse } from "@brainid/api-client";
import { Button, Input, toast } from "@brainid/share-ui";
import { isBlank } from "@brainid/share-utils";
import { useId, useState } from "react";
import type { CSSProperties, FormEvent } from "react";

import { PasswordInput } from "../../../components/password-input";
import { i18n } from "../../../i18n";
import { authClient } from "../../../lib/auth";
import { AgreementField } from "./agreement-field";

export function AccountPasswordForm({ onAuthenticated }: Readonly<{ onAuthenticated: () => void }>) {
  const tenantId = useId();
  const accountId = useId();
  const passwordId = useId();
  const agreementId = useId();
  const [tenantCode, setTenantCode] = useState("");
  const [tenant, setTenant] = useState<TenantDirectoryResponse | null>(null);
  const [tenantError, setTenantError] = useState<string | null>(null);
  const [tenantLoading, setTenantLoading] = useState(false);
  const [account, setAccount] = useState("");
  const [password, setPassword] = useState("");
  const [agreed, setAgreed] = useState(false);
  const [busy, setBusy] = useState(false);

  async function identifyTenant() {
    const code = tenantCode.trim().toLowerCase();
    if (code === "") {
      setTenant(null);
      setTenantError(null);
      return;
    }
    setTenantLoading(true);
    try {
      setTenant(await authClient.getTenant(code));
      setTenantError(null);
    } catch {
      setTenant(null);
      setTenantError(i18n.t("login.tenantInvalid"));
    } finally {
      setTenantLoading(false);
    }
  }

  const branding = tenant?.branding ?? {};
  const primaryColor =
    typeof branding.primaryColor === "string" ? branding.primaryColor : undefined;
  const tenantTitle =
    typeof branding.title === "string" && branding.title.trim() !== ""
      ? branding.title
      : tenant?.name;
  const logoUrl = typeof branding.logoUrl === "string" ? branding.logoUrl : undefined;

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
      await authClient.signIn({
        loginName: account.trim(),
        password,
        tenantCode: tenantCode.trim() === "" ? undefined : tenantCode.trim().toLowerCase()
      });
      onAuthenticated();
    } catch (failure) {
      toast.error(failure instanceof Error ? failure.message : i18n.t("login.missingFields"));
    } finally {
      setBusy(false);
    }
  }

  return (
    <form
      noValidate
      style={primaryColor ? ({ "--primary": primaryColor } as CSSProperties) : undefined}
      onSubmit={onSubmit}
    >
      <div className="flex flex-col gap-4">
        <div className="flex flex-col gap-1.5">
          <Input
            aria-label={i18n.t("login.tenantLabel")}
            autoComplete="off"
            className="h-11 rounded-lg bg-transparent px-3.5 text-base md:text-base"
            id={tenantId}
            placeholder={i18n.t("login.tenantPlaceholder")}
            value={tenantCode}
            onBlur={() => void identifyTenant()}
            onChange={(event) => {
              setTenantCode(event.target.value);
              setTenant(null);
              setTenantError(null);
            }}
          />
          {tenantLoading ? (
            <p className="text-xs text-muted-foreground">{i18n.t("login.tenantLoading")}</p>
          ) : tenant ? (
            <p className="flex items-center gap-2 text-xs text-muted-foreground">
              {logoUrl ? (
                <img alt="" className="size-5 rounded" src={logoUrl} />
              ) : null}
              {i18n.t("login.tenantTarget", { name: tenantTitle ?? tenant.code })}
            </p>
          ) : tenantError ? (
            <p className="text-xs text-destructive">{tenantError}</p>
          ) : null}
        </div>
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
