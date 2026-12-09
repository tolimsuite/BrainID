import type { SyncInboundSettingsView } from "@brainid/api-client";
import { ViewIcon, ViewOffIcon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import {
  Button,
  Checkbox,
  Input,
  Switch,
  toast
} from "@brainid/share-ui";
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
  allowedIps: string[];
  decryptEnabled: boolean;
  sm4Key: string;
  signKey: string;
  timeSkewSeconds: string;
}

const ACTIONS = ["create", "delete", "profile", "password", "query"] as const;

function randomKey(length: number): string {
  const chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
  const bytes = crypto.getRandomValues(new Uint8Array(length));
  return Array.from(bytes, (byte) => chars[byte % chars.length]).join("");
}

export function SyncInboundPage() {
  useLocale();
  const [view, setView] = useState<SyncInboundSettingsView | null>(null);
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
      .getSyncInboundSettings()
      .then((response) => {
        if (!active) return;
        setView(response.data);
        setForm({
          enabled: response.data.enabled,
          allowedIps: response.data.allowedIps,
          decryptEnabled: response.data.decryptEnabled,
          sm4Key: "",
          signKey: "",
          timeSkewSeconds: String(response.data.timeSkewSeconds)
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

  function updateIp(index: number, value: string) {
    if (form === null) return;
    update({ allowedIps: form.allowedIps.map((ip, i) => (i === index ? value : ip)) });
  }

  async function save() {
    if (form === null) return;
    const skew = Number(form.timeSkewSeconds);
    if (!Number.isInteger(skew) || skew < 1 || skew > 86_400) {
      toast.error(i18n.t("console.syncInbound.messages.invalid"));
      return;
    }
    setSaving(true);
    try {
      const response = await syncEndpointsApi.updateSyncInboundSettings({
        syncInboundSettingsUpdateRequest: {
          enabled: form.enabled,
          allowedIps: form.allowedIps.map((ip) => ip.trim()).filter((ip) => ip !== ""),
          decryptEnabled: form.decryptEnabled,
          sm4Key: form.sm4Key === "" ? undefined : form.sm4Key,
          signKey: form.signKey === "" ? undefined : form.signKey,
          timeSkewSeconds: skew
        }
      });
      setView(response.data);
      update({ sm4Key: "", signKey: "" });
      toast.success(i18n.t("console.syncInbound.messages.saved"));
    } catch {
      toast.error(i18n.t("console.syncInbound.messages.saveFailed"));
    } finally {
      setSaving(false);
    }
  }

  return (
    <MgtPage
      title={i18n.t("console.syncInbound.title")}
      actions={
        <Button disabled={form === null || saving} type="button" onClick={() => void save()}>
          {i18n.t("console.syncInbound.save")}
        </Button>
      }
    >
      {error ? (
        <div className="flex flex-col items-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
          <p className="text-sm text-muted-foreground">{i18n.t("console.syncInbound.messages.loadFailed")}</p>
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
          <SectionTitle title={i18n.t("console.syncInbound.sections.basic")} />
          <FieldRow label={i18n.t("console.syncInbound.fields.enabled")}>
            <Switch
              aria-label={i18n.t("console.syncInbound.fields.enabled")}
              checked={form.enabled}
              onCheckedChange={(checked) => update({ enabled: checked })}
            />
            <span className={form.enabled ? "text-sm text-success" : "text-sm text-muted-foreground"}>
              {i18n.t(form.enabled
                ? "console.syncInbound.enabledOn"
                : "console.syncInbound.enabledOff")}
            </span>
          </FieldRow>
          <FieldRow
            hint={i18n.t("console.syncInbound.rulesHint")}
            label={i18n.t("console.syncInbound.fields.rules")}
            required={false}
          >
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.syncInbound.rulesText")}
            </span>
            <div className="flex flex-wrap gap-2">
              {ACTIONS.map((action) => (
                <span
                  className="rounded border border-primary/40 px-2 py-0.5 text-xs text-primary"
                  key={action}
                >
                  {i18n.t(`console.syncInbound.actions.${action}`)}
                </span>
              ))}
            </div>
          </FieldRow>
          <FieldRow hint={i18n.t("console.syncInbound.ipsHint")} label={i18n.t("console.syncInbound.fields.allowedIps")} required={false}>
            <div className="flex w-full max-w-xl flex-col gap-2">
              {form.allowedIps.map((ip, index) => (
                <div className="flex items-center gap-3" key={index}>
                  <Input
                    className="h-10 flex-1"
                    value={ip}
                    onChange={(event) => updateIp(index, event.target.value)}
                  />
                  <RowAction
                    variant="link-destructive"
                    onClick={() =>
                      update({ allowedIps: form.allowedIps.filter((_, i) => i !== index) })}
                  >
                    {i18n.t("console.syncInbound.delete")}
                  </RowAction>
                </div>
              ))}
              <RowAction onClick={() => update({ allowedIps: [...form.allowedIps, ""] })}>
                {i18n.t("console.syncInbound.add")}
              </RowAction>
            </div>
          </FieldRow>

          <SectionTitle title={i18n.t("console.syncInbound.sections.security")} />
          <FieldRow label={i18n.t("console.syncInbound.fields.decrypt")}>
            <Checkbox
              aria-label={i18n.t("console.syncInbound.fields.decrypt")}
              checked={form.decryptEnabled}
              onCheckedChange={(checked) => update({ decryptEnabled: checked === true })}
            />
            <span className="text-sm text-primary">
              {i18n.t(form.decryptEnabled
                ? "console.syncInbound.decryptOn"
                : "console.syncInbound.decryptOff")}
            </span>
          </FieldRow>
          <FieldRow hint={i18n.t("console.syncInbound.sm4Hint")} label={i18n.t("console.syncInbound.fields.sm4Key")}>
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
                {i18n.t("console.syncInbound.generate")}
              </Button>
            </div>
          </FieldRow>
          <FieldRow hint={i18n.t("console.syncInbound.signHint")} label={i18n.t("console.syncInbound.fields.signKey")}>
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
                {i18n.t("console.syncInbound.generate")}
              </Button>
            </div>
          </FieldRow>
          <FieldRow hint={i18n.t("console.syncInbound.skewHint")} label={i18n.t("console.syncInbound.fields.timeSkew")}>
            <div className="flex items-center gap-2">
              <Input
                className="h-10 w-40"
                max={86_400}
                min={1}
                type="number"
                value={form.timeSkewSeconds}
                onChange={(event) => update({ timeSkewSeconds: event.target.value })}
              />
              <span className="text-sm text-muted-foreground">{i18n.t("console.syncInbound.seconds")}</span>
            </div>
          </FieldRow>
        </div>
      )}
    </MgtPage>
  );
}