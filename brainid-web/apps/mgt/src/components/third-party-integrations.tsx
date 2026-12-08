import type { TenantIntegrationView } from "@brainid/api-client";
import { Copy01Icon, ViewIcon, ViewOffSlashIcon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button, Input, cn, toast } from "@brainid/share-ui";
import { useEffect, useState } from "react";
import type { ReactNode } from "react";

import { useTenantIntegrations } from "../hooks/use-tenant-integrations";
import { i18n } from "../i18n";
import { dingtalkLogo, feishuLogo } from "../lib/assets";
import { tenantsApi } from "../lib/tenants";

type ProviderKey = "feishu" | "dingtalk";
type Purpose = "login" | "sync";

const PROVIDERS: readonly { authEndpoint: string; key: ProviderKey; logo: string }[] = [
  {
    key: "feishu",
    logo: feishuLogo,
    authEndpoint: "https://accounts.feishu.cn/open-apis/authen/v1/authorize"
  },
  {
    key: "dingtalk",
    logo: dingtalkLogo,
    authEndpoint: "https://login.dingtalk.com/oauth2/auth"
  }
];

const PURPOSES: readonly Purpose[] = ["login", "sync"];

function useOrigin(): string {
  const [origin, setOrigin] = useState("");
  useEffect(() => {
    setOrigin(window.location.origin);
  }, []);
  return origin;
}

function configOf(view: TenantIntegrationView | undefined): Record<string, unknown> {
  return (view?.config ?? {}) as Record<string, unknown>;
}

function findView(
  items: TenantIntegrationView[],
  provider: ProviderKey,
  purpose: Purpose
): TenantIntegrationView | undefined {
  return items.find((item) => item.provider === provider && item.purpose === purpose);
}

function TabButton({
  active,
  children,
  onClick
}: Readonly<{ active: boolean; children: ReactNode; onClick: () => void }>) {
  return (
    <button
      className={cn(
        "flex items-center gap-2 border-b-2 px-1 pb-3 text-sm font-medium transition-colors outline-none focus-visible:ring-3 focus-visible:ring-ring/50",
        active
          ? "border-primary text-primary"
          : "border-transparent text-muted-foreground hover:text-foreground"
      )}
      type="button"
      onClick={onClick}
    >
      {children}
    </button>
  );
}

function ToggleButtons({
  onChange,
  options,
  value
}: Readonly<{
  onChange: (value: string) => void;
  options: readonly { key: string; label: string }[];
  value: string;
}>) {
  return (
    <div className="flex items-center gap-1">
      {options.map((option) => (
        <button
          className={cn(
            "rounded-md px-3 py-1.5 text-sm font-medium transition-colors outline-none focus-visible:ring-3 focus-visible:ring-ring/50",
            option.key === value
              ? "bg-primary text-primary-foreground shadow-sm"
              : "border border-border bg-background text-foreground hover:bg-muted"
          )}
          key={option.key}
          type="button"
          onClick={() => onChange(option.key)}
        >
          {option.label}
        </button>
      ))}
    </div>
  );
}

function ProviderHeader({
  description,
  logo,
  title
}: Readonly<{ description: string; logo: string; title: string }>) {
  return (
    <div className="m-4 flex items-start gap-4 rounded-lg border border-border bg-muted/30 p-4">
      <img alt="" className="size-11 shrink-0" src={logo} />
      <div className="min-w-0">
        <h3 className="text-base font-semibold">{title}</h3>
        <p className="mt-1 text-sm leading-6 text-muted-foreground">{description}</p>
      </div>
    </div>
  );
}

function FormRow({ children, label, required }: Readonly<{
  children: ReactNode;
  label: string;
  required?: boolean;
}>) {
  return (
    <div className="grid grid-cols-1 gap-x-4 gap-y-2 md:grid-cols-[150px_1fr]">
      <div className="pt-2 text-sm text-muted-foreground md:text-right">
        {required ? <span className="mr-0.5 text-destructive">*</span> : null}
        {label}
      </div>
      <div className="min-w-0">{children}</div>
    </div>
  );
}

function IntegrationForm({
  onChanged,
  provider,
  purpose,
  tenantId,
  view
}: Readonly<{
  onChanged: () => void;
  provider: ProviderKey;
  purpose: Purpose;
  tenantId: string;
  view: TenantIntegrationView | undefined;
}>) {
  const providerInfo = PROVIDERS.find((item) => item.key === provider)!;
  const origin = useOrigin();
  const [appId, setAppId] = useState(view?.appId ?? "");
  const [secret, setSecret] = useState("");
  const [showSecret, setShowSecret] = useState(false);
  const [corpId, setCorpId] = useState(view?.corpId ?? "");
  const [agentId, setAgentId] = useState(view?.agentId ?? "");
  const initialConfig = configOf(view);
  const [rootDeptId, setRootDeptId] = useState(
    typeof initialConfig.rootDeptId === "string" ? initialConfig.rootDeptId : ""
  );
  const [schedule, setSchedule] = useState(
    typeof initialConfig.schedule === "string" ? initialConfig.schedule : ""
  );
  const [enabled, setEnabled] = useState(view?.enabled ?? false);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    setAppId(view?.appId ?? "");
    setSecret("");
    setCorpId(view?.corpId ?? "");
    setAgentId(view?.agentId ?? "");
    const config = configOf(view);
    setRootDeptId(typeof config.rootDeptId === "string" ? config.rootDeptId : "");
    setSchedule(typeof config.schedule === "string" ? config.schedule : "");
    setEnabled(view?.enabled ?? false);
  }, [view]);

  const redirectUrls =
    origin === ""
      ? []
      : [
          `${origin}/login?provider=${provider}`,
          `${origin}/sso/auth?provider=${provider}`,
          `${origin}/oauth2/authorize?provider=${provider}`,
          `${origin}/user/account/bind-dock?provider=${provider}`
        ];

  async function save() {
    if (appId.trim() === "") {
      toast.error(i18n.t("console.thirdParty.appIdRequired"));
      return;
    }
    setBusy(true);
    try {
      const config: Record<string, unknown> = { ...configOf(view) };
      delete config.autoRegister;
      if (purpose !== "login") {
        if (rootDeptId.trim() === "") {
          delete config.rootDeptId;
        } else {
          config.rootDeptId = rootDeptId.trim();
        }
        if (schedule.trim() === "") {
          delete config.schedule;
        } else {
          config.schedule = schedule.trim();
        }
      }
      await tenantsApi.upsertTenantIntegration({
        id: tenantId,
        provider,
        purpose,
        tenantIntegrationUpsertRequest: {
          appId: appId.trim(),
          secret: secret.trim() === "" ? undefined : secret.trim(),
          corpId: provider === "dingtalk" ? corpId.trim() || undefined : undefined,
          agentId: provider === "dingtalk" ? agentId.trim() || undefined : undefined,
          config,
          enabled
        }
      });
      toast.success(i18n.t("console.thirdParty.saved"));
      setSecret("");
      onChanged();
    } catch {
      toast.error(i18n.t("console.thirdParty.saveFailed"));
    } finally {
      setBusy(false);
    }
  }

  async function test() {
    setBusy(true);
    try {
      const response = await tenantsApi.testTenantIntegration({
        id: tenantId,
        provider,
        purpose
      });
      if (response.data.ok) {
        toast.success(i18n.t("console.thirdParty.testOk"));
      } else {
        toast.error(response.data.message);
      }
      onChanged();
    } catch {
      toast.error(i18n.t("console.thirdParty.testFailed"));
    } finally {
      setBusy(false);
    }
  }

  function copy(value: string) {
    navigator.clipboard
      .writeText(value)
      .then(() => toast.success(i18n.t("console.thirdParty.copied")))
      .catch(() => toast.error(i18n.t("console.thirdParty.copyFailed")));
  }

  const isFeishu = provider === "feishu";
  const openLabel = isFeishu
    ? i18n.t("console.thirdParty.open.feishu")
    : i18n.t("console.thirdParty.open.dingtalk");

  return (
    <div>
      <div className="px-6 py-6">
        <div className="flex flex-col gap-6">
          <FormRow label={openLabel} required>
            <div className="flex flex-wrap items-center gap-2 text-sm">
              <span className="text-muted-foreground">
                {i18n.t("console.thirdParty.open.hint")}
              </span>
              <ToggleButtons
                onChange={(value) => setEnabled(value === "yes")}
                options={[
                  { key: "yes", label: i18n.t("console.thirdParty.open.yes") },
                  { key: "no", label: i18n.t("console.thirdParty.open.no") }
                ]}
                value={enabled ? "yes" : "no"}
              />
              <span className="text-muted-foreground">
                {i18n.t(purpose === "login"
                  ? "console.thirdParty.open.suffixLogin"
                  : "console.thirdParty.open.suffixSync")}
              </span>
            </div>
          </FormRow>

          <FormRow label={i18n.t("console.thirdParty.fields.authEndpoint")}>
            <Input
              className="bg-muted/50 text-muted-foreground"
              disabled
              value={providerInfo.authEndpoint}
            />
            <p className="mt-1.5 text-xs text-muted-foreground">
              {i18n.t("console.thirdParty.fields.authEndpointHint")}
            </p>
          </FormRow>

          <FormRow
            label={isFeishu
              ? i18n.t("console.thirdParty.fields.appId")
              : i18n.t("console.thirdParty.fields.clientId")}
            required
          >
            <Input name="appId" value={appId} onChange={(event) => setAppId(event.target.value)} />
            <p className="mt-1.5 text-xs text-muted-foreground">
              {i18n.t(isFeishu
                ? "console.thirdParty.fields.appIdHint"
                : "console.thirdParty.fields.clientIdHint")}
            </p>
          </FormRow>

          <FormRow
            label={isFeishu
              ? i18n.t("console.thirdParty.fields.secret")
              : i18n.t("console.thirdParty.fields.clientSecret")}
            required
          >
            <div className="relative">
              <Input
                autoComplete="new-password"
                className="pr-10"
                name="secret"
                placeholder={view?.hasSecret ? i18n.t("console.thirdParty.fields.secretSaved") : undefined}
                type={showSecret ? "text" : "password"}
                value={secret}
                onChange={(event) => setSecret(event.target.value)}
              />
              <button
                aria-label={showSecret
                  ? i18n.t("login.hidePassword")
                  : i18n.t("login.showPassword")}
                className="absolute top-1/2 right-2 -translate-y-1/2 text-xs text-muted-foreground outline-none hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50"
                type="button"
                onClick={() => setShowSecret((previous) => !previous)}
              >
                <HugeiconsIcon
                  icon={showSecret ? ViewOffSlashIcon : ViewIcon}
                  size={16}
                  strokeWidth={1.8}
                />
              </button>
            </div>
            <p className="mt-1.5 text-xs text-muted-foreground">
              {i18n.t(isFeishu
                ? "console.thirdParty.fields.secretHint"
                : "console.thirdParty.fields.clientSecretHint")}
            </p>
          </FormRow>

          {provider === "dingtalk" ? (
            <>
              <FormRow label={i18n.t("console.thirdParty.fields.corpId")}>
                <Input name="corpId" value={corpId} onChange={(event) => setCorpId(event.target.value)} />
              </FormRow>
              <FormRow label={i18n.t("console.thirdParty.fields.agentId")}>
                <Input name="agentId" value={agentId} onChange={(event) => setAgentId(event.target.value)} />
              </FormRow>
            </>
          ) : null}

          {purpose === "sync" ? (
            <>
              <FormRow label={i18n.t("console.thirdParty.sync.rootDeptId")}>
                <Input
                  name="rootDeptId"
                  value={rootDeptId}
                  onChange={(event) => setRootDeptId(event.target.value)}
                />
              </FormRow>
              <FormRow label={i18n.t("console.thirdParty.sync.schedule")}>
                <Input
                  name="schedule"
                  placeholder={i18n.t("console.thirdParty.sync.schedulePlaceholder")}
                  value={schedule}
                  onChange={(event) => setSchedule(event.target.value)}
                />
              </FormRow>
            </>
          ) : null}

          {purpose === "login" ? (
            <FormRow label={i18n.t("console.thirdParty.fields.redirects")}>
              <div className="rounded-lg border border-border bg-muted/20">
                {redirectUrls.map((url) => (
                  <div
                    className="flex items-center gap-2 border-b border-border/60 px-3 py-2 last:border-0"
                    key={url}
                  >
                    <span className="min-w-0 flex-1 truncate font-mono text-xs">{url}</span>
                    <button
                      aria-label={i18n.t("console.thirdParty.copy")}
                      className="text-muted-foreground outline-none hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50"
                      type="button"
                      onClick={() => copy(url)}
                    >
                      <HugeiconsIcon icon={Copy01Icon} size={14} strokeWidth={1.8} />
                    </button>
                  </div>
                ))}
                {redirectUrls.length === 0 ? (
                  <p className="px-3 py-2 text-xs text-muted-foreground">—</p>
                ) : null}
              </div>
              <p className="mt-2 text-xs leading-5 text-muted-foreground">
                {i18n.t(isFeishu
                  ? "console.thirdParty.fields.redirectsHintFeishu"
                  : "console.thirdParty.fields.redirectsHintDingtalk")}
              </p>
            </FormRow>
          ) : null}
        </div>

        <div className="mt-6 flex items-center justify-end gap-2">
          <Button disabled={busy} size="sm" type="button" onClick={() => void save()}>
            {i18n.t("console.thirdParty.save")}
          </Button>
          <Button
            disabled={busy || !view?.hasSecret}
            size="sm"
            title={view?.hasSecret ? undefined : i18n.t("console.thirdParty.testNeedsSave")}
            type="button"
            variant="outline"
            onClick={() => void test()}
          >
            {busy
              ? i18n.t("console.thirdParty.testing")
              : i18n.t("console.thirdParty.test")}
          </Button>
        </div>
      </div>
    </div>
  );
}

export function ThirdPartyIntegrations({ tenantId }: Readonly<{ tenantId: string }>) {
  const { items, loading, error, reload } = useTenantIntegrations(tenantId);
  const [active, setActive] = useState<ProviderKey>("feishu");

  if (error) {
    return (
      <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
        <p className="text-sm text-muted-foreground">
          {i18n.t("console.tenantConfig.integrations.loadFailed")}
        </p>
        <Button size="sm" type="button" variant="outline" onClick={reload}>
          {i18n.t("console.tenantConfig.retry")}
        </Button>
      </div>
    );
  }

  return (
    <div className="rounded-xl border border-border bg-card text-card-foreground shadow-sm">
      <div className="flex flex-wrap items-center gap-x-6 gap-y-1 border-b border-border px-4 pt-3">
        {PROVIDERS.map((entry) => (
          <TabButton
            active={active === entry.key}
            key={entry.key}
            onClick={() => setActive(entry.key)}
          >
            <img alt="" className="size-4" src={entry.logo} />
            {i18n.t(`console.thirdParty.tabs.${entry.key}`)}
          </TabButton>
        ))}
      </div>

      <div className={loading ? "opacity-60 transition-opacity" : "transition-opacity"}>
        <ProviderTab
          items={items}
          provider={active}
          providerInfo={PROVIDERS.find((item) => item.key === active)!}
          tenantId={tenantId}
          onChanged={reload}
        />
      </div>
    </div>
  );
}

function ProviderTab({
  items,
  onChanged,
  provider,
  providerInfo,
  tenantId
}: Readonly<{
  items: TenantIntegrationView[];
  onChanged: () => void;
  provider: ProviderKey;
  providerInfo: { authEndpoint: string; key: ProviderKey; logo: string };
  tenantId: string;
}>) {
  const [purpose, setPurpose] = useState<Purpose>("login");
  const view = findView(items, provider, purpose);
  const providerName = i18n.t(`console.thirdParty.tabs.${provider}`);
  const description = i18n.t(
    purpose === "login"
      ? `console.thirdParty.header.${provider}.description`
      : `console.thirdParty.header.${provider}.syncDescription`
  );

  return (
    <div>
      <ProviderHeader description={description} logo={providerInfo.logo} title={providerName} />
      <div className="flex items-center gap-1 border-b border-border px-6">
        {PURPOSES.map((entry) => (
          <button
            className={cn(
              "border-b-2 px-3 py-2 text-sm font-medium transition-colors outline-none focus-visible:ring-3 focus-visible:ring-ring/50",
              entry === purpose
                ? "border-primary text-primary"
                : "border-transparent text-muted-foreground hover:text-foreground"
            )}
            key={entry}
            type="button"
            onClick={() => setPurpose(entry)}
          >
            {i18n.t(`console.thirdParty.purpose.${entry}`)}
          </button>
        ))}
      </div>
      <IntegrationForm
        key={`${provider}-${purpose}`}
        provider={provider}
        purpose={purpose}
        tenantId={tenantId}
        view={view}
        onChanged={onChanged}
      />
    </div>
  );
}