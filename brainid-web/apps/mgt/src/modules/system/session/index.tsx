import type { SessionParametersUpdateRequest, SessionParametersView } from "@brainid/api-client";
import { Button, Input, ToggleGroup, ToggleGroupItem, toast } from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { systemParametersApi } from "../../../lib/system-parameters";
import { FieldRow } from "../../verification/channels/components/field-row";
import { SectionTitle } from "../../verification/channels/components/section-title";

const SESSION_PRESETS = ["1h", "6h", "1d", "7d", "30d", "1y", "custom"] as const;
const ACTIVE_PRESETS = ["1h", "6h", "1d", "7d", "30d", "custom"] as const;

interface Form {
  sessionValidityPreset: string;
  sessionValiditySeconds: string;
  activeTimeoutEnabled: boolean;
  activeTimeoutPreset: string;
  activeTimeoutSeconds: string;
  maxLoginCount: string;
  lockoutWindowHours: string;
  lockoutMaxAttempts: string;
}

function toForm(view: SessionParametersView): Form {
  return {
    sessionValidityPreset: view.sessionValidityPreset,
    sessionValiditySeconds: String(view.sessionValiditySeconds),
    activeTimeoutEnabled: view.activeTimeoutEnabled,
    activeTimeoutPreset: view.activeTimeoutPreset,
    activeTimeoutSeconds: String(view.activeTimeoutSeconds),
    maxLoginCount: String(view.maxLoginCount),
    lockoutWindowHours: String(view.lockoutWindowHours),
    lockoutMaxAttempts: String(view.lockoutMaxAttempts)
  };
}

function inRange(value: string, min: number, max: number): boolean {
  const number = Number(value);
  return Number.isInteger(number) && number >= min && number <= max;
}

export function SystemSessionParametersPage() {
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
      .getSessionParameters()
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
    if (form.sessionValidityPreset === "custom"
      && !inRange(form.sessionValiditySeconds, 60, 31_536_000)) {
      toast.error(i18n.t("console.systemSession.messages.invalid"));
      return;
    }
    if (form.activeTimeoutEnabled
      && form.activeTimeoutPreset === "custom"
      && !inRange(form.activeTimeoutSeconds, 60, 31_536_000)) {
      toast.error(i18n.t("console.systemSession.messages.invalid"));
      return;
    }
    if (!inRange(form.maxLoginCount, 1, 1000)
      || !inRange(form.lockoutWindowHours, 1, 168)
      || !inRange(form.lockoutMaxAttempts, 1, 100)) {
      toast.error(i18n.t("console.systemSession.messages.invalid"));
      return;
    }
    setSaving(true);
    try {
      const response = await systemParametersApi.updateSessionParameters({
        sessionParametersUpdateRequest: {
          sessionValidityPreset: form
            .sessionValidityPreset as SessionParametersUpdateRequest["sessionValidityPreset"],
          sessionValiditySeconds: form.sessionValidityPreset === "custom"
            ? Number(form.sessionValiditySeconds) : undefined,
          activeTimeoutEnabled: form.activeTimeoutEnabled,
          activeTimeoutPreset: form
            .activeTimeoutPreset as SessionParametersUpdateRequest["activeTimeoutPreset"],
          activeTimeoutSeconds: form.activeTimeoutPreset === "custom"
            ? Number(form.activeTimeoutSeconds) : undefined,
          maxLoginCount: Number(form.maxLoginCount),
          lockoutWindowHours: Number(form.lockoutWindowHours),
          lockoutMaxAttempts: Number(form.lockoutMaxAttempts)
        }
      });
      setForm(toForm(response.data));
      toast.success(i18n.t("console.systemSession.messages.saved"));
    } catch {
      toast.error(i18n.t("console.systemSession.messages.saveFailed"));
    } finally {
      setSaving(false);
    }
  }

  return (
    <MgtPage
      title={i18n.t("console.systemSession.title")}
      actions={
        <Button disabled={form === null || saving} type="button" onClick={() => void save()}>
          {i18n.t("console.systemSession.save")}
        </Button>
      }
    >
      {error ? (
        <div className="flex flex-col items-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
          <p className="text-sm text-muted-foreground">{i18n.t("console.systemSession.messages.loadFailed")}</p>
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
          <SectionTitle title={i18n.t("console.systemSession.sections.control")} />
          <FieldRow label={i18n.t("console.systemSession.fields.sessionValidity")}>
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemSession.sessionValidityPrefix")}
            </span>
            <ToggleGroup
              aria-label={i18n.t("console.systemSession.fields.sessionValidity")}
              deselectable={false}
              value={[form.sessionValidityPreset]}
              onValueChange={(values) =>
                update({ sessionValidityPreset: values[0] ?? "30d" })}
            >
              {SESSION_PRESETS.map((preset) => (
                <ToggleGroupItem key={preset} size="sm" value={preset}>
                  {i18n.t(`console.systemSession.presets.${preset}`)}
                </ToggleGroupItem>
              ))}
            </ToggleGroup>
            {form.sessionValidityPreset === "custom" ? (
              <>
                <Input
                  className="h-9 w-28"
                  type="number"
                  value={form.sessionValiditySeconds}
                  onChange={(event) => update({ sessionValiditySeconds: event.target.value })}
                />
                <span className="text-sm text-muted-foreground">
                  {i18n.t("console.systemSession.seconds")}
                </span>
              </>
            ) : null}
          </FieldRow>
          <FieldRow label={i18n.t("console.systemSession.fields.activeTimeout")}>
            <ToggleGroup
              aria-label={i18n.t("console.systemSession.fields.activeTimeout")}
              deselectable={false}
              value={[form.activeTimeoutEnabled ? "limited" : "unlimited"]}
              onValueChange={(values) =>
                update({ activeTimeoutEnabled: values[0] === "limited" })}
            >
              <ToggleGroupItem size="sm" value="unlimited">
                {i18n.t("console.systemSession.unlimited")}
              </ToggleGroupItem>
              <ToggleGroupItem size="sm" value="limited">
                {i18n.t("console.systemSession.limited")}
              </ToggleGroupItem>
            </ToggleGroup>
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemSession.activePrefix")}
            </span>
            <ToggleGroup
              aria-label={i18n.t("console.systemSession.fields.activeTimeout")}
              deselectable={false}
              disabled={!form.activeTimeoutEnabled}
              value={[form.activeTimeoutPreset]}
              onValueChange={(values) =>
                update({ activeTimeoutPreset: values[0] ?? "1h" })}
            >
              {ACTIVE_PRESETS.map((preset) => (
                <ToggleGroupItem key={preset} size="sm" value={preset}>
                  {i18n.t(`console.systemSession.presets.${preset}`)}
                </ToggleGroupItem>
              ))}
            </ToggleGroup>
            {form.activeTimeoutPreset === "custom" ? (
              <Input
                className="h-9 w-28"
                disabled={!form.activeTimeoutEnabled}
                type="number"
                value={form.activeTimeoutSeconds}
                onChange={(event) => update({ activeTimeoutSeconds: event.target.value })}
              />
            ) : null}
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemSession.activeSuffix")}
            </span>
          </FieldRow>
          <p className="pl-[166px] text-xs leading-5 text-muted-foreground">
            {i18n.t("console.systemSession.activeHint")}
            <span className="text-destructive">
              {i18n.t("console.systemSession.activeHintState")}
            </span>
          </p>
          <FieldRow label={i18n.t("console.systemSession.fields.maxLoginCount")}>
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemSession.maxLoginPrefix")}
            </span>
            <Input
              className="h-9 w-28"
              max={1000}
              min={1}
              type="number"
              value={form.maxLoginCount}
              onChange={(event) => update({ maxLoginCount: event.target.value })}
            />
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemSession.maxLoginSuffix")}
            </span>
          </FieldRow>

          <SectionTitle title={i18n.t("console.systemSession.sections.throttle")} />
          <FieldRow label={i18n.t("console.systemSession.fields.lockout")}>
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemSession.lockoutPrefix")}
            </span>
            <Input
              className="h-9 w-24"
              max={168}
              min={1}
              type="number"
              value={form.lockoutWindowHours}
              onChange={(event) => update({ lockoutWindowHours: event.target.value })}
            />
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemSession.lockoutMiddle")}
            </span>
            <Input
              className="h-9 w-24"
              max={100}
              min={1}
              type="number"
              value={form.lockoutMaxAttempts}
              onChange={(event) => update({ lockoutMaxAttempts: event.target.value })}
            />
            <span className="text-sm text-muted-foreground">
              {i18n.t("console.systemSession.lockoutSuffix")}
            </span>
          </FieldRow>
        </div>
      )}
    </MgtPage>
  );
}