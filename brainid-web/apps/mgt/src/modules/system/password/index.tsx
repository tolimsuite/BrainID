import type { PasswordParametersView } from "@brainid/api-client";
import { Button, Checkbox, Input, ToggleGroup, ToggleGroupItem, toast } from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { systemParametersApi } from "../../../lib/system-parameters";
import { FieldRow } from "../../verification/channels/components/field-row";
import { SectionTitle } from "../../verification/channels/components/section-title";

interface Form {
  minLength: string;
  maxLength: string;
  requireDigit: boolean;
  requireLetter: boolean;
  requireSpecial: boolean;
  minClasses: string;
  expiryDays: string;
  remindDays: string;
  storePlaintext: boolean;
  hashIterations: string;
}

function toForm(view: PasswordParametersView): Form {
  return {
    minLength: String(view.minLength),
    maxLength: String(view.maxLength),
    requireDigit: view.requireDigit,
    requireLetter: view.requireLetter,
    requireSpecial: view.requireSpecial,
    minClasses: String(view.minClasses),
    expiryDays: String(view.expiryDays),
    remindDays: String(view.remindDays),
    storePlaintext: view.storePlaintext,
    hashIterations: String(view.hashIterations)
  };
}

export function SystemPasswordParametersPage() {
  useLocale();
  const [form, setForm] = useState<Form | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState(false);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    systemParametersApi
      .getPasswordParameters()
      .then((response) => {
        if (active) {
          setForm(toForm(response.data));
          setError(false);
        }
      })
      .catch(() => active && setError(true))
      .finally(() => active && setLoading(false));
    return () => { active = false; };
  }, [nonce]);

  function update(patch: Partial<Form>) {
    setForm((previous) => (previous === null ? previous : { ...previous, ...patch }));
  }

  async function save() {
    if (form === null) return;
    setSaving(true);
    try {
      const response = await systemParametersApi.updatePasswordParameters({
        passwordParametersUpdateRequest: {
          minLength: Number(form.minLength),
          maxLength: Number(form.maxLength),
          requireDigit: form.requireDigit,
          requireLetter: form.requireLetter,
          requireSpecial: form.requireSpecial,
          minClasses: Number(form.minClasses),
          expiryDays: Number(form.expiryDays),
          remindDays: Number(form.remindDays),
          storePlaintext: form.storePlaintext,
          hashIterations: Number(form.hashIterations)
        }
      });
      setForm(toForm(response.data));
      toast.success(i18n.t("console.systemPassword.messages.saved"));
    } catch {
      toast.error(i18n.t("console.systemPassword.messages.saveFailed"));
    } finally {
      setSaving(false);
    }
  }

  return (
    <MgtPage
      title={i18n.t("console.systemPassword.title")}
      actions={
        <Button disabled={form === null || saving} type="button" onClick={() => void save()}>
          {i18n.t("console.systemPassword.save")}
        </Button>
      }
    >
      {error ? (
        <div className="flex flex-col items-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
          <p className="text-sm text-muted-foreground">{i18n.t("console.systemPassword.messages.loadFailed")}</p>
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
          <SectionTitle title={i18n.t("console.systemPassword.sections.strength")} />
          <FieldRow label={i18n.t("console.systemPassword.fields.length")}>
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemPassword.lengthPrefix")}
            </span>
            <Input
              className="h-9 w-24"
              type="number"
              value={form.minLength}
              onChange={(event) => update({ minLength: event.target.value })}
            />
            <span className="text-sm text-muted-foreground">-</span>
            <Input
              className="h-9 w-24"
              type="number"
              value={form.maxLength}
              onChange={(event) => update({ maxLength: event.target.value })}
            />
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemPassword.lengthSuffix")}
            </span>
          </FieldRow>
          <FieldRow label={i18n.t("console.systemPassword.fields.strength")}>
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemPassword.classPrefix")}
            </span>
            <label className="flex items-center gap-1.5 text-sm">
              <Checkbox
                checked={form.requireDigit}
                onCheckedChange={(checked) => update({ requireDigit: checked === true })}
              />
              <span className="text-primary">{i18n.t("console.systemPassword.digit")}</span>
            </label>
            <label className="flex items-center gap-1.5 text-sm">
              <Checkbox
                checked={form.requireLetter}
                onCheckedChange={(checked) => update({ requireLetter: checked === true })}
              />
              <span className="text-primary">{i18n.t("console.systemPassword.letter")}</span>
            </label>
            <label className="flex items-center gap-1.5 text-sm">
              <Checkbox
                checked={form.requireSpecial}
                onCheckedChange={(checked) => update({ requireSpecial: checked === true })}
              />
              <span className="text-muted-foreground">{i18n.t("console.systemPassword.special")}</span>
            </label>
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemPassword.classMiddle")}
            </span>
            <Input
              className="h-9 w-20"
              type="number"
              value={form.minClasses}
              onChange={(event) => update({ minClasses: event.target.value })}
            />
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemPassword.classSuffix")}
            </span>
          </FieldRow>

          <SectionTitle title={i18n.t("console.systemPassword.sections.expiry")} />
          <FieldRow label={i18n.t("console.systemPassword.fields.expiry")}>
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemPassword.expiryPrefix")}
            </span>
            <Input
              className="h-9 w-28"
              type="number"
              value={form.expiryDays}
              onChange={(event) => update({ expiryDays: event.target.value })}
            />
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemPassword.expirySuffix")}
            </span>
          </FieldRow>
          <FieldRow label={i18n.t("console.systemPassword.fields.remind")}>
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemPassword.remindPrefix")}
            </span>
            <Input
              className="h-9 w-24"
              type="number"
              value={form.remindDays}
              onChange={(event) => update({ remindDays: event.target.value })}
            />
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemPassword.remindSuffix")}
            </span>
          </FieldRow>

          <SectionTitle title={i18n.t("console.systemPassword.sections.storage")} />
          <FieldRow
            hint={i18n.t("console.systemPassword.storageHint")}
            label={i18n.t("console.systemPassword.fields.storage")}
          >
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemPassword.storagePrefix")}
            </span>
            <ToggleGroup
              aria-label={i18n.t("console.systemPassword.fields.storage")}
              deselectable={false}
              value={[form.storePlaintext ? "store" : "skip"]}
              onValueChange={(values) => update({ storePlaintext: values[0] === "store" })}
            >
              <ToggleGroupItem size="sm" value="store">
                {i18n.t("console.systemPassword.store")}
              </ToggleGroupItem>
              <ToggleGroupItem size="sm" value="skip">
                {i18n.t("console.systemPassword.skip")}
              </ToggleGroupItem>
            </ToggleGroup>
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemPassword.storageSuffix")}
            </span>
          </FieldRow>
          <FieldRow
            hint={i18n.t("console.systemPassword.iterationsHint")}
            label={i18n.t("console.systemPassword.fields.iterations")}
          >
            <Input
              className="h-9 w-40"
              type="number"
              value={form.hashIterations}
              onChange={(event) => update({ hashIterations: event.target.value })}
            />
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemPassword.iterationsSuffix")}
            </span>
          </FieldRow>
        </div>
      )}
    </MgtPage>
  );
}