import type {
  VerificationSecuritySettingsUpdateRequest,
  VerificationSecuritySettingsView
} from "@brainid/api-client";
import { Button, Input, Tabs, TabsContent, TabsList, TabsTrigger, toast } from "@brainid/share-ui";
import type { ReactNode } from "react";
import { useEffect, useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { verificationSecurityApi } from "../../../lib/verification-security";

interface SecurityForm {
  ipDailyLimit: string;
  smsDailyLimit: string;
  emailDailyLimit: string;
  sendIntervalSeconds: string;
  codeTtlSeconds: string;
  maxAttempts: string;
}

function toForm(view: VerificationSecuritySettingsView): SecurityForm {
  return {
    ipDailyLimit: String(view.ipDailyLimit),
    smsDailyLimit: String(view.smsDailyLimit),
    emailDailyLimit: String(view.emailDailyLimit),
    sendIntervalSeconds: String(view.sendIntervalSeconds),
    codeTtlSeconds: String(view.codeTtlSeconds),
    maxAttempts: String(view.maxAttempts)
  };
}

function inRange(value: string, min: number, max: number): boolean {
  const number = Number(value);
  return Number.isInteger(number) && number >= min && number <= max;
}

function FieldRow({
  children,
  hint,
  label
}: Readonly<{ children: ReactNode; hint?: string; label: string }>) {
  return (
    <div className="grid grid-cols-[170px_minmax(0,1fr)] items-start gap-x-4">
      <div className="pt-2 text-right text-sm text-foreground">
        <span className="mr-0.5 align-middle text-destructive">*</span>
        {label}:
      </div>
      <div className="flex flex-wrap items-center gap-x-2 gap-y-1.5 pt-1.5">
        {children}
        {hint ? <span className="text-sm text-muted-foreground">{hint}</span> : null}
      </div>
    </div>
  );
}

export function VerificationSecurityPage() {
  useLocale();
  const [form, setForm] = useState<SecurityForm | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(false);
  const [saving, setSaving] = useState(false);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    verificationSecurityApi
      .getVerificationSecuritySettings()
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

  function update(patch: Partial<SecurityForm>) {
    setForm((previous) => (previous === null ? previous : { ...previous, ...patch }));
  }

  async function save() {
    if (form === null) {
      return;
    }
    const valid = inRange(form.ipDailyLimit, 1, 10_000)
      && inRange(form.smsDailyLimit, 1, 10_000)
      && inRange(form.emailDailyLimit, 1, 10_000)
      && inRange(form.sendIntervalSeconds, 1, 3600)
      && inRange(form.codeTtlSeconds, 60, 3600)
      && inRange(form.maxAttempts, 1, 20);
    if (!valid) {
      toast.error(i18n.t("console.verificationSecurity.messages.invalidFields"));
      return;
    }
    const request: VerificationSecuritySettingsUpdateRequest = {
      ipDailyLimit: Number(form.ipDailyLimit),
      smsDailyLimit: Number(form.smsDailyLimit),
      emailDailyLimit: Number(form.emailDailyLimit),
      sendIntervalSeconds: Number(form.sendIntervalSeconds),
      codeTtlSeconds: Number(form.codeTtlSeconds),
      maxAttempts: Number(form.maxAttempts)
    };
    setSaving(true);
    try {
      const response = await verificationSecurityApi.updateVerificationSecuritySettings({
        verificationSecuritySettingsUpdateRequest: request
      });
      setForm(toForm(response.data));
      toast.success(i18n.t("console.verificationSecurity.messages.saved"));
    } catch {
      toast.error(i18n.t("console.verificationSecurity.messages.saveFailed"));
    } finally {
      setSaving(false);
    }
  }

  return (
    <MgtPage
      title={i18n.t("console.verificationSecurity.title")}
      actions={
        <Button disabled={form === null || saving} type="button" onClick={() => void save()}>
          {i18n.t("console.verificationSecurity.save")}
        </Button>
      }
    >
      <Tabs value="antiAbuse">
        <TabsList aria-label={i18n.t("console.verificationSecurity.title")} variant="line">
          <TabsTrigger value="antiAbuse">
            {i18n.t("console.verificationSecurity.tabs.antiAbuse")}
          </TabsTrigger>
        </TabsList>
        <TabsContent className="mt-6" value="antiAbuse">
          {error ? (
            <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
              <p className="text-sm text-muted-foreground">
                {i18n.t("console.verificationSecurity.messages.loadFailed")}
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
            <div className="flex max-w-5xl flex-col gap-8">
              <FieldRow
                hint={i18n.t("console.verificationSecurity.fields.ipHint")}
                label={i18n.t("console.verificationSecurity.fields.ipDailyLimit")}
              >
                <span className="text-sm text-muted-foreground">
                  {i18n.t("console.verificationSecurity.fields.ipPrefix")}
                </span>
                <Input
                  className="h-9 w-28"
                  max={10_000}
                  min={1}
                  type="number"
                  value={form.ipDailyLimit}
                  onChange={(event) => update({ ipDailyLimit: event.target.value })}
                />
                <span className="text-sm text-muted-foreground">
                  {i18n.t("console.verificationSecurity.fields.ipSuffix")}
                </span>
              </FieldRow>

              <FieldRow
                hint={i18n.t("console.verificationSecurity.fields.smsHint")}
                label={i18n.t("console.verificationSecurity.fields.smsDailyLimit")}
              >
                <span className="text-sm text-muted-foreground">
                  {i18n.t("console.verificationSecurity.fields.smsPrefix")}
                </span>
                <Input
                  className="h-9 w-28"
                  max={10_000}
                  min={1}
                  type="number"
                  value={form.smsDailyLimit}
                  onChange={(event) => update({ smsDailyLimit: event.target.value })}
                />
                <span className="text-sm text-muted-foreground">
                  {i18n.t("console.verificationSecurity.fields.smsSuffix")}
                </span>
              </FieldRow>

              <FieldRow
                hint={i18n.t("console.verificationSecurity.fields.emailHint")}
                label={i18n.t("console.verificationSecurity.fields.emailDailyLimit")}
              >
                <span className="text-sm text-muted-foreground">
                  {i18n.t("console.verificationSecurity.fields.emailPrefix")}
                </span>
                <Input
                  className="h-9 w-28"
                  max={10_000}
                  min={1}
                  type="number"
                  value={form.emailDailyLimit}
                  onChange={(event) => update({ emailDailyLimit: event.target.value })}
                />
                <span className="text-sm text-muted-foreground">
                  {i18n.t("console.verificationSecurity.fields.emailSuffix")}
                </span>
              </FieldRow>

              <FieldRow label={i18n.t("console.verificationSecurity.fields.sendIntervalSeconds")}>
                <span className="text-sm text-muted-foreground">
                  {i18n.t("console.verificationSecurity.fields.intervalPrefix")}
                </span>
                <Input
                  className="h-9 w-28"
                  max={3600}
                  min={1}
                  type="number"
                  value={form.sendIntervalSeconds}
                  onChange={(event) => update({ sendIntervalSeconds: event.target.value })}
                />
                <span className="text-sm text-muted-foreground">
                  {i18n.t("console.verificationSecurity.fields.intervalSuffix")}
                </span>
              </FieldRow>

              <FieldRow
                hint={i18n.t("console.verificationSecurity.fields.ttlHint")}
                label={i18n.t("console.verificationSecurity.fields.codeTtlSeconds")}
              >
                <span className="text-sm text-muted-foreground">
                  {i18n.t("console.verificationSecurity.fields.ttlPrefix")}
                </span>
                <Input
                  className="h-9 w-28"
                  max={3600}
                  min={60}
                  type="number"
                  value={form.codeTtlSeconds}
                  onChange={(event) => update({ codeTtlSeconds: event.target.value })}
                />
                <span className="text-sm text-muted-foreground">
                  {i18n.t("console.verificationSecurity.fields.ttlSuffix")}
                </span>
              </FieldRow>

              <FieldRow
                hint={i18n.t("console.verificationSecurity.fields.attemptsHint")}
                label={i18n.t("console.verificationSecurity.fields.maxAttempts")}
              >
                <span className="text-sm text-muted-foreground">
                  {i18n.t("console.verificationSecurity.fields.attemptsPrefix")}
                </span>
                <Input
                  className="h-9 w-28"
                  max={20}
                  min={1}
                  type="number"
                  value={form.maxAttempts}
                  onChange={(event) => update({ maxAttempts: event.target.value })}
                />
                <span className="text-sm text-muted-foreground">
                  {i18n.t("console.verificationSecurity.fields.attemptsSuffix")}
                </span>
              </FieldRow>
            </div>
          )}
        </TabsContent>
      </Tabs>
    </MgtPage>
  );
}