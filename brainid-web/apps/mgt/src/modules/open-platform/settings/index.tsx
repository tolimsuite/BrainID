import type { OpenAppSettingsUpdateRequest, OpenAppSettingsView } from "@brainid/api-client";
import { Button, Input, Textarea, ToggleGroup, ToggleGroupItem, toast } from "@brainid/share-ui";
import type { ReactNode } from "react";
import { useEffect, useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { openPlatformApi } from "../../../lib/open-platform";

type ReviewPolicy = "auto_approve" | "manual" | "auto_reject";
type RefreshStrategy = "rotate" | "reuse";

interface SettingsForm {
  showInPlatformCenter: boolean;
  applicationQuota: string;
  qualificationRequired: boolean;
  qualificationPrompt: string;
  reviewPolicy: ReviewPolicy;
  rejectionMessage: string;
  refreshTokenStrategy: RefreshStrategy;
  accessTokenTtlSeconds: string;
  refreshTokenTtlSeconds: string;
  clientTokenTtlSeconds: string;
  lowerClientTokenTtlSeconds: string;
}

function toForm(view: OpenAppSettingsView): SettingsForm {
  return {
    showInPlatformCenter: view.showInPlatformCenter,
    applicationQuota: String(view.applicationQuota),
    qualificationRequired: view.qualificationRequired,
    qualificationPrompt: view.qualificationPrompt,
    reviewPolicy: view.reviewPolicy,
    rejectionMessage: view.rejectionMessage,
    refreshTokenStrategy: view.refreshTokenStrategy,
    accessTokenTtlSeconds: String(view.accessTokenTtlSeconds),
    refreshTokenTtlSeconds: String(view.refreshTokenTtlSeconds),
    clientTokenTtlSeconds: String(view.clientTokenTtlSeconds),
    lowerClientTokenTtlSeconds: String(view.lowerClientTokenTtlSeconds)
  };
}

function FieldRow({
  children,
  hint,
  label,
  required = true
}: Readonly<{
  children: ReactNode;
  hint?: string;
  label: string;
  required?: boolean;
}>) {
  return (
    <div className="grid grid-cols-[190px_minmax(0,1fr)] items-start gap-x-4">
      <div className="pt-2 text-right text-sm text-foreground">
        {required ? <span className="mr-0.5 align-middle text-destructive">*</span> : null}
        {label}:
      </div>
      <div className="flex min-w-0 flex-col gap-1.5">
        <div className="flex flex-wrap items-center gap-2">{children}</div>
        {hint ? <p className="text-xs leading-5 text-muted-foreground">{hint}</p> : null}
      </div>
    </div>
  );
}

const REVIEW_OPTIONS: { labelKey: string; value: ReviewPolicy }[] = [
  { labelKey: "console.openPlatform.settings.fields.autoApprove", value: "auto_approve" },
  { labelKey: "console.openPlatform.settings.fields.manualReview", value: "manual" },
  { labelKey: "console.openPlatform.settings.fields.autoReject", value: "auto_reject" }
];

const STRATEGY_OPTIONS: { labelKey: string; value: RefreshStrategy }[] = [
  { labelKey: "console.openPlatform.settings.fields.rotate", value: "rotate" },
  { labelKey: "console.openPlatform.settings.fields.reuse", value: "reuse" }
];

function withinRange(value: string): boolean {
  const number = Number(value);
  return Number.isInteger(number) && number >= 60 && number <= 31_536_000;
}

export function OpenAppSettingsPage() {
  useLocale();
  const [form, setForm] = useState<SettingsForm | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(false);
  const [saving, setSaving] = useState(false);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    openPlatformApi
      .getOpenAppSettings()
      .then((response) => {
        if (active) {
          setForm(toForm(response.data));
          setError(false);
        }
      })
      .catch(() => {
        if (active) {
          setError(true);
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [nonce]);

  function update(patch: Partial<SettingsForm>) {
    setForm((previous) => (previous === null ? previous : { ...previous, ...patch }));
  }

  async function save() {
    if (form === null) {
      return;
    }
    const quota = Number(form.applicationQuota);
    if (!Number.isInteger(quota) || quota < 1 || quota > 1000) {
      toast.error(i18n.t("console.openPlatform.settings.messages.invalidQuota"));
      return;
    }
    if (![form.accessTokenTtlSeconds, form.refreshTokenTtlSeconds,
      form.clientTokenTtlSeconds, form.lowerClientTokenTtlSeconds].every(withinRange)) {
      toast.error(i18n.t("console.openPlatform.settings.messages.invalidTtl"));
      return;
    }
    const request: OpenAppSettingsUpdateRequest = {
      showInPlatformCenter: form.showInPlatformCenter,
      applicationQuota: quota,
      qualificationRequired: form.qualificationRequired,
      qualificationPrompt: form.qualificationPrompt,
      reviewPolicy: form.reviewPolicy,
      rejectionMessage: form.rejectionMessage,
      refreshTokenStrategy: form.refreshTokenStrategy,
      accessTokenTtlSeconds: Number(form.accessTokenTtlSeconds),
      refreshTokenTtlSeconds: Number(form.refreshTokenTtlSeconds),
      clientTokenTtlSeconds: Number(form.clientTokenTtlSeconds),
      lowerClientTokenTtlSeconds: Number(form.lowerClientTokenTtlSeconds)
    };
    setSaving(true);
    try {
      const response = await openPlatformApi.updateOpenAppSettings({
        openAppSettingsUpdateRequest: request
      });
      setForm(toForm(response.data));
      toast.success(i18n.t("console.openPlatform.settings.messages.saved"));
    } catch {
      toast.error(i18n.t("console.openPlatform.settings.messages.saveFailed"));
    } finally {
      setSaving(false);
    }
  }

  return (
    <MgtPage
      title={i18n.t("console.openPlatform.settings.title")}
      actions={
        <Button disabled={form === null || saving} type="button" onClick={() => void save()}>
          {i18n.t("console.openPlatform.settings.save")}
        </Button>
      }
    >
      {error ? (
        <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
          <p className="text-sm text-muted-foreground">
            {i18n.t("console.openPlatform.settings.messages.loadFailed")}
          </p>
          <Button size="sm" type="button" variant="outline" onClick={() => setNonce((value) => value + 1)}>
            {i18n.t("console.logs.common.retry")}
          </Button>
        </div>
      ) : loading || form === null ? (
        <p className="py-12 text-center text-sm text-muted-foreground">
          {i18n.t("console.applications.table.loading")}
        </p>
      ) : (
        <div className="flex max-w-5xl flex-col gap-5">
          <FieldRow hint={i18n.t("console.openPlatform.settings.fields.showHint")}
            label={i18n.t("console.openPlatform.settings.fields.showInPlatformCenter")}>
            <ToggleGroup
              aria-label={i18n.t("console.openPlatform.settings.fields.showInPlatformCenter")}
              deselectable={false}
              value={[form.showInPlatformCenter ? "true" : "false"]}
              onValueChange={(values) =>
                update({ showInPlatformCenter: values[0] === "true" })}
            >
              <ToggleGroupItem size="sm" value="true">
                {i18n.t("console.openPlatform.settings.fields.show")}
              </ToggleGroupItem>
              <ToggleGroupItem size="sm" value="false">
                {i18n.t("console.openPlatform.settings.fields.hide")}
              </ToggleGroupItem>
            </ToggleGroup>
          </FieldRow>

          <FieldRow label={i18n.t("console.openPlatform.settings.fields.applicationQuota")}>
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.openPlatform.settings.fields.quotaPrefix")}
            </span>
            <Input
              className="h-9 w-28"
              min={1}
              max={1000}
              type="number"
              value={form.applicationQuota}
              onChange={(event) => update({ applicationQuota: event.target.value })}
            />
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.openPlatform.settings.fields.quotaSuffix")}
            </span>
          </FieldRow>

          <FieldRow hint={i18n.t("console.openPlatform.settings.fields.qualificationHint")}
            label={i18n.t("console.openPlatform.settings.fields.qualification")}>
            <ToggleGroup
              aria-label={i18n.t("console.openPlatform.settings.fields.qualification")}
              deselectable={false}
              value={[form.qualificationRequired ? "required" : "optional"]}
              onValueChange={(values) =>
                update({ qualificationRequired: values[0] === "required" })}
            >
              <ToggleGroupItem size="sm" value="required">
                {i18n.t("console.openPlatform.settings.fields.qualificationRequired")}
              </ToggleGroupItem>
              <ToggleGroupItem size="sm" value="optional">
                {i18n.t("console.openPlatform.settings.fields.qualificationOptional")}
              </ToggleGroupItem>
            </ToggleGroup>
          </FieldRow>

          <FieldRow
            hint={i18n.t("console.openPlatform.settings.fields.qualificationPromptHint")}
            label={i18n.t("console.openPlatform.settings.fields.qualificationPrompt")}
            required={false}
          >
            <Textarea
              className="min-h-24 max-w-xl"
              placeholder={i18n.t("console.openPlatform.settings.fields.qualificationPromptPlaceholder")}
              value={form.qualificationPrompt}
              onChange={(event) => update({ qualificationPrompt: event.target.value })}
            />
          </FieldRow>

          <FieldRow label={i18n.t("console.openPlatform.settings.fields.reviewPolicy")}>
            <ToggleGroup
              aria-label={i18n.t("console.openPlatform.settings.fields.reviewPolicy")}
              deselectable={false}
              value={[form.reviewPolicy]}
              onValueChange={(values) =>
                update({ reviewPolicy: (values[0] as ReviewPolicy | undefined) ?? "manual" })}
            >
              {REVIEW_OPTIONS.map((option) => (
                <ToggleGroupItem key={option.value} size="sm" value={option.value}>
                  {i18n.t(option.labelKey)}
                </ToggleGroupItem>
              ))}
            </ToggleGroup>
          </FieldRow>

          <FieldRow
            hint={i18n.t("console.openPlatform.settings.fields.rejectionMessageHint")}
            label={i18n.t("console.openPlatform.settings.fields.rejectionMessage")}
            required={false}
          >
            <Textarea
              className="min-h-24 max-w-xl"
              placeholder={i18n.t("console.openPlatform.settings.fields.rejectionMessagePlaceholder")}
              value={form.rejectionMessage}
              onChange={(event) => update({ rejectionMessage: event.target.value })}
            />
          </FieldRow>

          <FieldRow hint={i18n.t("console.openPlatform.settings.fields.refreshTokenHint")}
            label={i18n.t("console.openPlatform.settings.fields.refreshTokenStrategy")}>
            <ToggleGroup
              aria-label={i18n.t("console.openPlatform.settings.fields.refreshTokenStrategy")}
              deselectable={false}
              value={[form.refreshTokenStrategy]}
              onValueChange={(values) =>
                update({
                  refreshTokenStrategy: (values[0] as RefreshStrategy | undefined) ?? "reuse"
                })}
            >
              {STRATEGY_OPTIONS.map((option) => (
                <ToggleGroupItem key={option.value} size="sm" value={option.value}>
                  {i18n.t(option.labelKey)}
                </ToggleGroupItem>
              ))}
            </ToggleGroup>
          </FieldRow>

          {([
            ["accessTokenTtlSeconds", "Access-Token"],
            ["refreshTokenTtlSeconds", "Refresh-Token"],
            ["clientTokenTtlSeconds", "Client-Token"],
            ["lowerClientTokenTtlSeconds", "Lower-Client-Token"]
          ] as const).map(([field, tokenName]) => (
            <FieldRow
              key={field}
              label={i18n.t(`console.openPlatform.settings.fields.${field}`)}
            >
              <span className="text-sm text-muted-foreground">
                {i18n.t("console.openPlatform.settings.fields.ttlHint", { name: tokenName })}
              </span>
              <Input
                className="h-9 w-32"
                max={31_536_000}
                min={60}
                type="number"
                value={form[field]}
                onChange={(event) =>
                  update({ [field]: event.target.value } as Partial<SettingsForm>)}
              />
              <span className="text-sm text-muted-foreground">
                {i18n.t("console.openPlatform.settings.fields.seconds")}
              </span>
            </FieldRow>
          ))}
        </div>
      )}
    </MgtPage>
  );
}