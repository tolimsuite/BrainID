import type { ProviderSettingsView } from "@brainid/api-client";
import { CloudIcon, Mail01Icon, Settings01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import {
  Button,
  Input,
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
  ToggleGroup,
  ToggleGroupItem,
  toast
} from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { verificationChannelsApi } from "../../../lib/verification-channels";
import { FieldRow } from "../channels/components/field-row";
import { InfoBox } from "../channels/components/info-box";
import { ProviderBanner } from "../channels/components/provider-banner";
import { SectionTitle } from "../channels/components/section-title";
import { TestSend } from "../channels/components/test-send";
import { useVerificationChannel } from "../channels/hooks/use-verification-channel";

type EmailProvider = "smtp" | "directmail" | "ses";
type TabKey = "general" | EmailProvider;

const PROVIDERS: EmailProvider[] = ["smtp", "directmail", "ses"];

const REQUIRED: Record<EmailProvider, { config: string[]; secrets: string[] }> = {
  smtp: {
    config: ["host", "port", "encryption", "account", "fromAddress"],
    secrets: ["password"]
  },
  directmail: { config: ["fromAddress"], secrets: ["accessKeyId", "accessKeySecret"] },
  ses: { config: ["region", "fromAddress", "templateId"], secrets: ["secretId", "secretKey"] }
};

function providerIcon(provider: EmailProvider) {
  switch (provider) {
    case "smtp":
      return <HugeiconsIcon className="text-[#2f6fed]" icon={Mail01Icon} />;
    case "directmail":
      return <HugeiconsIcon className="text-[#ff6a00]" icon={CloudIcon} />;
    default:
      return <HugeiconsIcon className="text-[#1a73e8]" icon={CloudIcon} />;
  }
}

export function EmailVerificationPage() {
  useLocale();
  const { configs, data, error, loading, reload, setConfigs, setData } =
    useVerificationChannel("email");
  const [tab, setTab] = useState<TabKey>("general");
  const [selected, setSelected] = useState<EmailProvider>("smtp");
  const [secrets, setSecrets] = useState<Record<string, Record<string, string>>>({});
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (data !== null) {
      setSelected(data.provider as EmailProvider);
    }
  }, [data]);

  function updateConfig(provider: EmailProvider, field: string, value: string) {
    setConfigs((previous) => ({
      ...previous,
      [provider]: { ...(previous[provider] ?? {}), [field]: value }
    }));
  }

  function updateSecret(provider: EmailProvider, field: string, value: string) {
    setSecrets((previous) => ({
      ...previous,
      [provider]: { ...(previous[provider] ?? {}), [field]: value }
    }));
  }

  function providerView(provider: EmailProvider): ProviderSettingsView | undefined {
    return data?.providers.find((entry) => entry.provider === provider);
  }

  async function save() {
    setSaving(true);
    try {
      if (tab === "general") {
        const response = await verificationChannelsApi.selectVerificationChannelProvider({
          channel: "email",
          verificationChannelSelectionRequest: { provider: selected }
        });
        setData(response.data);
        toast.success(i18n.t("console.verificationChannels.messages.saved"));
        return;
      }
      const provider = tab;
      const required = REQUIRED[provider];
      const config = { ...(configs[provider] ?? {}) };
      if (provider === "smtp" && (config.encryption ?? "") === "") {
        config.encryption = "ssl";
      }
      const missing = required.config.filter((field) => (config[field] ?? "").trim() === "");
      const provided = secrets[provider] ?? {};
      const providedSecrets = required.secrets.filter(
        (field) => (provided[field] ?? "").trim() !== ""
      );
      const view = providerView(provider);
      if (missing.length > 0) {
        toast.error(i18n.t("console.verificationChannels.messages.invalid"));
        return;
      }
      if (!view?.hasSecret && providedSecrets.length !== required.secrets.length) {
        toast.error(i18n.t("console.verificationChannels.messages.invalid"));
        return;
      }
      if (providedSecrets.length > 0 && providedSecrets.length !== required.secrets.length) {
        toast.error(i18n.t("console.verificationChannels.messages.invalid"));
        return;
      }
      const response = await verificationChannelsApi.updateVerificationProvider({
        channel: "email",
        provider,
        verificationProviderUpdateRequest: { config, secrets: provided }
      });
      if (data !== null) {
        setData({
          ...data,
          providers: data.providers.map((entry) =>
            entry.provider === provider ? response.data : entry)
        });
      }
      setSecrets((previous) => ({ ...previous, [provider]: {} }));
      toast.success(i18n.t("console.verificationChannels.messages.saved"));
    } catch {
      toast.error(i18n.t("console.verificationChannels.messages.saveFailed"));
    } finally {
      setSaving(false);
    }
  }

  async function test(provider: EmailProvider) {
    try {
      const response = await verificationChannelsApi.testVerificationProvider({
        channel: "email",
        provider
      });
      if (response.data.ok) {
        toast.success(i18n.t("console.verificationChannels.messages.testPassed"));
      } else {
        toast.error(i18n.t("console.verificationChannels.messages.testFailed"));
      }
    } catch {
      toast.error(i18n.t("console.verificationChannels.messages.testFailed"));
    }
  }

  function textField(
    provider: EmailProvider,
    field: string,
    options?: { placeholder?: string; secret?: boolean; hint?: string }
  ) {
    const view = providerView(provider);
    const isSecret = options?.secret === true;
    const placeholder = isSecret && view?.hasSecret
      ? i18n.t("console.verificationChannels.secretPlaceholder")
      : options?.placeholder;
    return (
      <FieldRow hint={options?.hint} label={i18n.t(`console.verificationEmail.fields.${field}`)}>
        <Input
          className="h-10 max-w-3xl"
          placeholder={placeholder}
          type={isSecret ? "password" : "text"}
          value={isSecret ? (secrets[provider]?.[field] ?? "") : (configs[provider]?.[field] ?? "")}
          onChange={(event) => {
            if (isSecret) {
              updateSecret(provider, field, event.target.value);
            } else {
              updateConfig(provider, field, event.target.value);
            }
          }}
        />
      </FieldRow>
    );
  }

  return (
    <MgtPage
      title={i18n.t("console.verificationEmail.title")}
      actions={
        <Button disabled={data === null || saving} type="button" onClick={() => void save()}>
          {i18n.t("console.verificationChannels.save")}
        </Button>
      }
    >
      {error ? (
        <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
          <p className="text-sm text-muted-foreground">
            {i18n.t("console.verificationChannels.messages.loadFailed")}
          </p>
          <Button size="sm" type="button" variant="outline" onClick={reload}>
            {i18n.t("console.logs.common.retry")}
          </Button>
        </div>
      ) : loading || data === null ? (
        <p className="py-12 text-center text-sm text-muted-foreground">
          {i18n.t("console.applications.table.loading")}
        </p>
      ) : (
        <Tabs value={tab} onValueChange={(value) => setTab(value as TabKey)}>
          <TabsList
            aria-label={i18n.t("console.verificationEmail.title")}
            className="flex-wrap"
            variant="line"
          >
            <TabsTrigger value="general">
              <HugeiconsIcon icon={Settings01Icon} />
              {i18n.t("console.verificationEmail.tabs.general")}
            </TabsTrigger>
            {PROVIDERS.map((provider) => (
              <TabsTrigger key={provider} value={provider}>
                {providerIcon(provider)}
                {i18n.t(`console.verificationEmail.tabs.${provider}`)}
              </TabsTrigger>
            ))}
          </TabsList>

          <TabsContent className="mt-6" value="general">
            <div className="flex max-w-5xl flex-col gap-8">
              <ProviderBanner
                description={i18n.t("console.verificationEmail.general.bannerDescription")}
                icon={<HugeiconsIcon className="size-9 text-primary" icon={Settings01Icon} />}
                title={i18n.t("console.verificationEmail.general.bannerTitle")}
              />
              <FieldRow label={i18n.t("console.verificationEmail.general.provider")}>
                <ToggleGroup
                  aria-label={i18n.t("console.verificationEmail.general.provider")}
                  deselectable={false}
                  value={[selected]}
                  onValueChange={(values) =>
                    setSelected((values[0] as EmailProvider | undefined) ?? "smtp")}
                >
                  {PROVIDERS.map((provider) => (
                    <ToggleGroupItem key={provider} size="sm" value={provider}>
                      {providerIcon(provider)}
                      {i18n.t(`console.verificationEmail.tabs.${provider}`)}
                    </ToggleGroupItem>
                  ))}
                </ToggleGroup>
              </FieldRow>
            </div>
          </TabsContent>

          <TabsContent className="mt-6" value="smtp">
            <div className="flex max-w-5xl flex-col gap-6">
              <ProviderBanner
                description={i18n.t("console.verificationEmail.banners.smtp")}
                icon={<HugeiconsIcon className="size-9 text-[#2f6fed]" icon={Mail01Icon} />}
                title={i18n.t("console.verificationEmail.bannerTitles.smtp")}
              />
              {textField("smtp", "host", {
                hint: i18n.t("console.verificationEmail.hints.smtpHost"),
                placeholder: "smtp.example.com"
              })}
              {textField("smtp", "port", {
                hint: i18n.t("console.verificationEmail.hints.smtpPort"),
                placeholder: "465"
              })}
              <FieldRow label={i18n.t("console.verificationEmail.fields.encryption")}>
                <ToggleGroup
                  aria-label={i18n.t("console.verificationEmail.fields.encryption")}
                  deselectable={false}
                  value={[configs.smtp?.encryption ?? "ssl"]}
                  onValueChange={(values) =>
                    updateConfig("smtp", "encryption", values[0] ?? "ssl")}
                >
                  <ToggleGroupItem size="sm" value="ssl">SSL</ToggleGroupItem>
                  <ToggleGroupItem size="sm" value="starttls">STARTTLS</ToggleGroupItem>
                </ToggleGroup>
              </FieldRow>
              {textField("smtp", "account", {
                hint: i18n.t("console.verificationEmail.hints.smtpAccount")
              })}
              {textField("smtp", "password", {
                hint: i18n.t("console.verificationEmail.hints.smtpPassword"),
                secret: true
              })}
              {textField("smtp", "fromAddress", {
                hint: i18n.t("console.verificationEmail.hints.smtpFromAddress")
              })}
              {textField("smtp", "fromName", {
                hint: i18n.t("console.verificationEmail.hints.fromName"),
                placeholder: i18n.t("console.verificationEmail.optionalPlaceholder")
              })}
              <TestSend disabled={saving} onTest={() => void test("smtp")} />
            </div>
          </TabsContent>

          <TabsContent className="mt-6" value="directmail">
            <div className="flex max-w-5xl flex-col gap-6">
              <ProviderBanner
                description={i18n.t("console.verificationEmail.banners.directmail")}
                icon={<HugeiconsIcon className="size-9 text-[#ff6a00]" icon={CloudIcon} />}
                title={i18n.t("console.verificationEmail.bannerTitles.directmail")}
              />
              <SectionTitle title={i18n.t("console.verificationChannels.sections.ram")} />
              <FieldRow
                hint={i18n.t("console.verificationEmail.hints.aliyunAccessKeyId")}
                label={i18n.t("console.verificationEmail.fields.accessKeyId")}
              >
                <Input
                  className="h-10 max-w-3xl"
                  placeholder={providerView("directmail")?.hasSecret
                    ? i18n.t("console.verificationChannels.secretPlaceholder")
                    : undefined}
                  type="password"
                  value={secrets.directmail?.accessKeyId ?? ""}
                  onChange={(event) =>
                    updateSecret("directmail", "accessKeyId", event.target.value)}
                />
              </FieldRow>
              <FieldRow
                hint={i18n.t("console.verificationEmail.hints.aliyunAccessKeySecret")}
                label={i18n.t("console.verificationEmail.fields.accessKeySecret")}
              >
                <Input
                  className="h-10 max-w-3xl"
                  placeholder={providerView("directmail")?.hasSecret
                    ? i18n.t("console.verificationChannels.secretPlaceholder")
                    : undefined}
                  type="password"
                  value={secrets.directmail?.accessKeySecret ?? ""}
                  onChange={(event) =>
                    updateSecret("directmail", "accessKeySecret", event.target.value)}
                />
              </FieldRow>
              <FieldRow
                label={i18n.t("console.verificationChannels.userAuthorization")}
                required={false}
              >
                <InfoBox>{i18n.t("console.verificationEmail.info.directmail")}</InfoBox>
              </FieldRow>
              <SectionTitle title={i18n.t("console.verificationChannels.sections.business")} />
              {textField("directmail", "fromAddress", {
                hint: i18n.t("console.verificationEmail.hints.directmailFromAddress")
              })}
              {textField("directmail", "fromName", {
                hint: i18n.t("console.verificationEmail.hints.fromName"),
                placeholder: i18n.t("console.verificationEmail.optionalPlaceholder")
              })}
              <TestSend disabled={saving} onTest={() => void test("directmail")} />
            </div>
          </TabsContent>

          <TabsContent className="mt-6" value="ses">
            <div className="flex max-w-5xl flex-col gap-6">
              <ProviderBanner
                description={i18n.t("console.verificationEmail.banners.ses")}
                icon={<HugeiconsIcon className="size-9 text-[#1a73e8]" icon={CloudIcon} />}
                title={i18n.t("console.verificationEmail.bannerTitles.ses")}
              />
              <SectionTitle title={i18n.t("console.verificationChannels.sections.accessKeys")} />
              <FieldRow
                hint={i18n.t("console.verificationEmail.hints.tencentSecretId")}
                label={i18n.t("console.verificationEmail.fields.secretId")}
              >
                <Input
                  className="h-10 max-w-3xl"
                  placeholder={providerView("ses")?.hasSecret
                    ? i18n.t("console.verificationChannels.secretPlaceholder")
                    : undefined}
                  type="password"
                  value={secrets.ses?.secretId ?? ""}
                  onChange={(event) => updateSecret("ses", "secretId", event.target.value)}
                />
              </FieldRow>
              <FieldRow
                hint={i18n.t("console.verificationEmail.hints.tencentSecretKey")}
                label={i18n.t("console.verificationEmail.fields.secretKey")}
              >
                <Input
                  className="h-10 max-w-3xl"
                  placeholder={providerView("ses")?.hasSecret
                    ? i18n.t("console.verificationChannels.secretPlaceholder")
                    : undefined}
                  type="password"
                  value={secrets.ses?.secretKey ?? ""}
                  onChange={(event) => updateSecret("ses", "secretKey", event.target.value)}
                />
              </FieldRow>
              <FieldRow
                label={i18n.t("console.verificationChannels.userAuthorization")}
                required={false}
              >
                <InfoBox>{i18n.t("console.verificationEmail.info.ses")}</InfoBox>
              </FieldRow>
              <SectionTitle title={i18n.t("console.verificationChannels.sections.business")} />
              {textField("ses", "region", {
                hint: i18n.t("console.verificationEmail.hints.sesRegion"),
                placeholder: "ap-guangzhou"
              })}
              {textField("ses", "fromAddress", {
                hint: i18n.t("console.verificationEmail.hints.sesFromAddress")
              })}
              {textField("ses", "templateId", {
                hint: i18n.t("console.verificationEmail.hints.sesTemplateId")
              })}
              <TestSend disabled={saving} onTest={() => void test("ses")} />
            </div>
          </TabsContent>
        </Tabs>
      )}
    </MgtPage>
  );
}