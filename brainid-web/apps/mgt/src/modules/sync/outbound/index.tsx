import type { SyncOutboundSettingsView } from "@brainid/api-client";
import { ViewIcon, ViewOffIcon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button, Checkbox, Input, Switch, toast } from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { RowAction } from "../../../components/row-action";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { syncEndpointsApi } from "../../../lib/sync-endpoints";
import { FieldRow } from "../../verification/channels/components/field-row";
import { SectionTitle } from "../../verification/channels/components/section-title";

interface Form {
  enabled: boolean;
  syncUrl: string;
  asyncUrls: string[];
  encryptEnabled: boolean;
  sm4Key: string;
  signKey: string;
}

const ACTIONS = ["create", "delete", "profile", "password"] as const;

function randomKey(length: number): string {
  const chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
  const bytes = crypto.getRandomValues(new Uint8Array(length));
  return Array.from(bytes, (byte) => chars[byte % chars.length]).join("");
}

export function SyncOutboundPage() {
  useLocale();
  const [view, setView] = useState<SyncOutboundSettingsView | null>(null);
  const [form, setForm] = useState<Form | null>(null);
  const [showSm4, setShowSm4] = useState(false);
  const [showSign, setShowSign] = useState(false);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState(false);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    syncEndpointsApi
      .getSyncOutboundSettings()
      .then((response) => {
        if (!active) return;
        setView(response.data);
        setForm({
          enabled: response.data.enabled,
          syncUrl: response.data.syncUrl,
          asyncUrls: response.data.asyncUrls,
          encryptEnabled: response.data.encryptEnabled,
          sm4Key: "",
          signKey: ""
        });
        setError(false);
      })
      .catch(() => active && setError(true))
      .finally(() => active && setLoading(false));
    return () => { active = false; };
  }, [nonce]);

  function update(patch: Partial<Form>) {
    setForm((previous) => (previous === null ? previous : { ...previous, ...patch }));
  }

  function updateUrl(index: number, value: string) {
    if (form === null) return;
    update({ asyncUrls: form.asyncUrls.map((url, i) => (i === index ? value : url)) });
  }

  async function save() {
    if (form === null) return;
    setSaving(true);
    try {
      const response = await syncEndpointsApi.updateSyncOutboundSettings({
        syncOutboundSettingsUpdateRequest: {
          enabled: form.enabled,
          syncUrl: form.syncUrl.trim() === "" ? undefined : form.syncUrl.trim(),
          asyncUrls: form.asyncUrls.map((url) => url.trim()).filter((url) => url !== ""),
          encryptEnabled: form.encryptEnabled,
          sm4Key: form.sm4Key === "" ? undefined : form.sm4Key,
          signKey: form.signKey === "" ? undefined : form.signKey
        }
      });
      setView(response.data);
      update({ sm4Key: "", signKey: "" });
      toast.success(i18n.t("console.syncOutbound.messages.saved"));
    } catch {
      toast.error(i18n.t("console.syncOutbound.messages.saveFailed"));
    } finally {
      setSaving(false);
    }
  }

  return (
    <MgtPage
      title={i18n.t("console.syncOutbound.title")}
      actions={
        <Button disabled={form === null || saving} type="button" onClick={() => void save()}>
          {i18n.t("console.syncOutbound.save")}
        </Button>
      }
    >
      {error ? (
        <div className="flex flex-col items-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
          <p className="text-sm text-muted-foreground">{i18n.t("console.syncOutbound.messages.loadFailed")}</p>
          <Button size="sm" type="button" variant="outline" onClick={() => setNonce((v) => v + 1)}>
            {i18n.t("console.logs.common.retry")}
          </Button>
        </div>
      ) : loading || form === null ? (
        <p className="py-12 text-center text-sm text-muted-foreground">
          {i18n.t("console.applications.table.loading")}
        </p>
      ) : (
        <div className="mx-auto flex w-full max-w-5xl flex-col gap-6">
          <SectionTitle title={i18n.t("console.syncOutbound.sections.basic")} />
          <FieldRow label={i18n.t("console.syncOutbound.fields.enabled")}>
            <Switch
              aria-label={i18n.t("console.syncOutbound.fields.enabled")}
              checked={form.enabled}
              onCheckedChange={(checked) => update({ enabled: checked })}
            />
            <span className={form.enabled ? "text-sm text-success" : "text-sm text-muted-foreground"}>
              {i18n.t(form.enabled
                ? "console.syncOutbound.enabledOn"
                : "console.syncOutbound.enabledOff")}
            </span>
          </FieldRow>
          <FieldRow
            hint={i18n.t("console.syncOutbound.rulesHint")}
            label={i18n.t("console.syncOutbound.fields.rules")}
            required={false}
          >
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.syncOutbound.rulesText")}
            </span>
            <div className="flex flex-wrap gap-2">
              {ACTIONS.map((action) => (
                <span
                  className="rounded border border-primary/40 px-2 py-0.5 text-xs text-primary"
                  key={action}
                >
                  {i18n.t(`console.syncOutbound.actions.${action}`)}
                </span>
              ))}
            </div>
          </FieldRow>
          <FieldRow
            hint={i18n.t("console.syncOutbound.syncUrlHint")}
            label={i18n.t("console.syncOutbound.fields.syncUrl")}
            required={false}
          >
            <Input
              className="h-10 w-full max-w-xl"
              value={form.syncUrl}
              onChange={(event) => update({ syncUrl: event.target.value })}
            />
          </FieldRow>
          <FieldRow
            hint={i18n.t("console.syncOutbound.asyncUrlsHint")}
            label={i18n.t("console.syncOutbound.fields.asyncUrls")}
            required={false}
          >
            <div className="flex w-full max-w-xl flex-col gap-2">
              {form.asyncUrls.map((url, index) => (
                <div className="flex items-center gap-3" key={index}>
                  <Input
                    className="h-10 flex-1"
                    value={url}
                    onChange={(event) => updateUrl(index, event.target.value)}
                  />
                  <RowAction
                    variant="link-destructive"
                    onClick={() =>
                      update({ asyncUrls: form.asyncUrls.filter((_, i) => i !== index) })}
                  >
                    {i18n.t("console.syncOutbound.delete")}
                  </RowAction>
                </div>
              ))}
              <RowAction onClick={() => update({ asyncUrls: [...form.asyncUrls, ""] })}>
                {i18n.t("console.syncOutbound.add")}
              </RowAction>
            </div>
          </FieldRow>

          <SectionTitle title={i18n.t("console.syncOutbound.sections.security")} />
          <FieldRow label={i18n.t("console.syncOutbound.fields.encrypt")}>
            <Checkbox
              aria-label={i18n.t("console.syncOutbound.fields.encrypt")}
              checked={form.encryptEnabled}
              onCheckedChange={(checked) => update({ encryptEnabled: checked === true })}
            />
            <span className="text-sm text-primary">
              {i18n.t(form.encryptEnabled
                ? "console.syncOutbound.encryptOn"
                : "console.syncOutbound.encryptOff")}
            </span>
          </FieldRow>
          <FieldRow
            hint={i18n.t("console.syncOutbound.sm4Hint")}
            label={i18n.t("console.syncOutbound.fields.sm4Key")}
            required={false}
          >
            <div className="flex w-full max-w-xl items-center gap-2">
              <Input
                className="h-10 flex-1"
                placeholder={view?.hasSm4Key
                  ? i18n.t("console.verificationChannels.secretPlaceholder")
                  : undefined}
                type={showSm4 ? "text" : "password"}
                value={form.sm4Key}
                onChange={(event) => update({ sm4Key: event.target.value })}
              />
              <Button size="sm" type="button" variant="ghost" onClick={() => setShowSm4((v) => !v)}>
                <HugeiconsIcon data-icon="inline-start" icon={showSm4 ? ViewOffIcon : ViewIcon} />
              </Button>
              <Button size="sm" type="button" variant="outline" onClick={() => update({ sm4Key: randomKey(16) })}>
                {i18n.t("console.syncOutbound.generate")}
              </Button>
            </div>
          </FieldRow>
          <FieldRow
            hint={i18n.t("console.syncOutbound.signHint")}
            label={i18n.t("console.syncOutbound.fields.signKey")}
            required={false}
          >
            <div className="flex w-full max-w-xl items-center gap-2">
              <Input
                className="h-10 flex-1"
                placeholder={view?.hasSignKey
                  ? i18n.t("console.verificationChannels.secretPlaceholder")
                  : undefined}
                type={showSign ? "text" : "password"}
                value={form.signKey}
                onChange={(event) => update({ signKey: event.target.value })}
              />
              <Button size="sm" type="button" variant="ghost" onClick={() => setShowSign((v) => !v)}>
                <HugeiconsIcon data-icon="inline-start" icon={showSign ? ViewOffIcon : ViewIcon} />
              </Button>
              <Button size="sm" type="button" variant="outline" onClick={() => update({ signKey: randomKey(32) })}>
                {i18n.t("console.syncOutbound.generate")}
              </Button>
            </div>
          </FieldRow>
        </div>
      )}
    </MgtPage>
  );
}