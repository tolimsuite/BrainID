import type { GlobalParametersView } from "@brainid/api-client";
import { Button, Switch, toast } from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { systemParametersApi } from "../../../lib/system-parameters";
import { FieldRow } from "../../verification/channels/components/field-row";

const KEYS = [
  "recoverPasswordEnabled",
  "passwordLoginEnabled",
  "phoneLoginEnabled",
  "emailLoginEnabled"
] as const;

export function SystemGlobalParametersPage() {
  useLocale();
  const [form, setForm] = useState<GlobalParametersView | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState(false);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    systemParametersApi
      .getGlobalParameters()
      .then((response) => {
        if (active) {
          setForm(response.data);
          setError(false);
        }
      })
      .catch(() => active && setError(true))
      .finally(() => active && setLoading(false));
    return () => { active = false; };
  }, [nonce]);

  async function save() {
    if (form === null) return;
    setSaving(true);
    try {
      const response = await systemParametersApi.updateGlobalParameters({
        globalParametersUpdateRequest: form
      });
      setForm(response.data);
      toast.success(i18n.t("console.systemGlobal.messages.saved"));
    } catch {
      toast.error(i18n.t("console.systemGlobal.messages.saveFailed"));
    } finally {
      setSaving(false);
    }
  }

  return (
    <MgtPage
      title={i18n.t("console.systemGlobal.title")}
      actions={
        <Button disabled={form === null || saving} type="button" onClick={() => void save()}>
          {i18n.t("console.systemGlobal.save")}
        </Button>
      }
    >
      {error ? (
        <div className="flex flex-col items-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
          <p className="text-sm text-muted-foreground">{i18n.t("console.systemGlobal.messages.loadFailed")}</p>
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
          {KEYS.map((key) => (
            <FieldRow key={key} label={i18n.t(`console.systemGlobal.fields.${key}`)}>
              <Switch
                aria-label={i18n.t(`console.systemGlobal.fields.${key}`)}
                checked={form[key]}
                onCheckedChange={(checked) => setForm({ ...form, [key]: checked })}
              />
              <span className="text-sm text-muted-foreground">
                {i18n.t(`console.systemGlobal.hints.${key}`)}
              </span>
            </FieldRow>
          ))}
        </div>
      )}
    </MgtPage>
  );
}