import type { VerificationTemplateView } from "@brainid/api-client";
import {
  Button,
  Input,
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
  Textarea,
  ToggleGroup,
  ToggleGroupItem,
  toast
} from "@brainid/share-ui";
import { useEffect, useRef, useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { verificationRecordsApi } from "../../../lib/verification-records";

const SMS_BUSINESSES = [
  "sms_login", "sms_bind", "sms_change", "sms_change_password", "sms_recover"
] as const;
const EMAIL_BUSINESSES = [
  "email_login", "email_bind", "email_change", "email_change_password", "email_recover"
] as const;
type Channel = "sms" | "email";
type Business = (typeof SMS_BUSINESSES)[number] | (typeof EMAIL_BUSINESSES)[number];

const VARIABLES = [
  { token: "{{code}}", nameKey: "console.verificationTemplates.variableNames.code" },
  { token: "{{expireMinutes}}", nameKey: "console.verificationTemplates.variableNames.expireMinutes" },
  { token: "{{appName}}", nameKey: "console.verificationTemplates.variableNames.appName" }
] as const;

const DEFAULT_SMS_BODY = "您的验证码为：{{code}}，{{expireMinutes}} 分钟内有效。";
const DEFAULT_EMAIL_SUBJECT = "【BrainID】验证码通知";
const DEFAULT_EMAIL_BODY =
  "<p>您好，</p><p>您的验证码为：<strong>{{code}}</strong>，{{expireMinutes}} 分钟内有效。</p><p>如非本人操作，请忽略此邮件。</p>";

interface TemplateForm {
  subject: string;
  body: string;
}

function defaults(business: Business): TemplateForm {
  return business.startsWith("email_")
    ? { subject: DEFAULT_EMAIL_SUBJECT, body: DEFAULT_EMAIL_BODY }
    : { subject: "", body: DEFAULT_SMS_BODY };
}

function renderVariables(text: string): string {
  return text
    .replaceAll("{{code}}", "123456")
    .replaceAll("{{expireMinutes}}", "5")
    .replaceAll("{{appName}}", "BrainID");
}

function emailDocument(body: string): string {
  return `<!doctype html><html><head><meta charset="utf-8"><style>`
    + `body{margin:0;padding:24px;background:#ffffff;color:#1f2329;font:14px/1.7 -apple-system,BlinkMacSystemFont,'Segoe UI',sans-serif}`
    + `p{margin:0 0 12px}a{color:#2563eb}</style></head><body>${renderVariables(body)}</body></html>`;
}

export function VerificationTemplatesPage() {
  useLocale();
  const [channel, setChannel] = useState<Channel>("sms");
  const [selected, setSelected] = useState<Record<Channel, Business>>({
    sms: "sms_login",
    email: "email_login"
  });
  const [forms, setForms] = useState<Record<Business, TemplateForm>>(() => {
    const initial = {} as Record<Business, TemplateForm>;
    for (const business of [...SMS_BUSINESSES, ...EMAIL_BUSINESSES]) {
      initial[business] = defaults(business);
    }
    return initial;
  });
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const bodyRef = useRef<HTMLTextAreaElement>(null);
  const current = selected[channel];

  useEffect(() => {
    let active = true;
    verificationRecordsApi
      .getVerificationTemplates()
      .then((response) => {
        if (!active) return;
        setForms((previous) => {
          const next = { ...previous };
          for (const view of response.data as VerificationTemplateView[]) {
            next[view.business as Business] = {
              subject: view.subject ?? "",
              body: view.body
            };
          }
          return next;
        });
      })
      .catch(() => undefined)
      .finally(() => active && setLoading(false));
    return () => { active = false; };
  }, []);

  function insertVariable(token: string) {
    const element = bodyRef.current;
    const body = forms[current].body;
    if (element === null) {
      update({ body: body + token });
      return;
    }
    const start = element.selectionStart ?? body.length;
    const end = element.selectionEnd ?? body.length;
    update({ body: body.slice(0, start) + token + body.slice(end) });
    requestAnimationFrame(() => {
      element.focus();
      const cursor = start + token.length;
      element.setSelectionRange(cursor, cursor);
    });
  }

  function update(patch: Partial<TemplateForm>) {
    setForms((previous) => ({
      ...previous,
      [current]: { ...previous[current], ...patch }
    }));
  }

  async function save() {
    setSaving(true);
    try {
      await verificationRecordsApi.updateVerificationTemplate({
        business: current,
        verificationTemplateUpdateRequest: forms[current]
      });
      toast.success(i18n.t("console.verificationTemplates.messages.saved"));
    } catch {
      toast.error(i18n.t("console.verificationTemplates.messages.saveFailed"));
    } finally {
      setSaving(false);
    }
  }

  const form = forms[current];
  const businesses = channel === "sms" ? SMS_BUSINESSES : EMAIL_BUSINESSES;

  return (
    <MgtPage
      title={i18n.t("console.verificationTemplates.title")}
      actions={
        <div className="flex items-center gap-2">
          <Button
            disabled={loading || saving}
            type="button"
            variant="outline"
            onClick={() =>
              setForms((previous) => ({ ...previous, [current]: defaults(current) }))}
          >
            {i18n.t("console.verificationTemplates.restore")}
          </Button>
          <Button disabled={loading || saving} type="button" onClick={() => void save()}>
            {i18n.t("console.verificationTemplates.save")}
          </Button>
        </div>
      }
    >
      <Tabs value={channel} onValueChange={(value) => setChannel(value as Channel)}>
        <TabsList aria-label={i18n.t("console.verificationTemplates.title")} variant="line">
          <TabsTrigger value="sms">{i18n.t("console.verificationTemplates.tabs.sms")}</TabsTrigger>
          <TabsTrigger value="email">{i18n.t("console.verificationTemplates.tabs.email")}</TabsTrigger>
        </TabsList>
        {(["sms", "email"] as const).map((type) => (
          <TabsContent className="mt-4" key={type} value={type}>
            <ToggleGroup
              aria-label={i18n.t("console.verificationRecords.filters.business")}
              className="mb-5 flex-wrap"
              deselectable={false}
              value={[selected[type]]}
              onValueChange={(values) =>
                setSelected((previous) => ({
                  ...previous,
                  [type]: (values[0] as Business | undefined) ?? previous[type]
                }))}
            >
              {(type === "sms" ? SMS_BUSINESSES : EMAIL_BUSINESSES).map((business) => (
                <ToggleGroupItem key={business} size="sm" value={business}>
                  {i18n.t(`console.verificationRecords.businesses.${business}`)}
                </ToggleGroupItem>
              ))}
            </ToggleGroup>

            <div className="mx-auto flex w-full max-w-6xl flex-col gap-3">
              <div className="flex flex-wrap items-center gap-2">
                <span className="text-xs text-muted-foreground">
                  {i18n.t("console.verificationTemplates.variables")}：
                </span>
                {VARIABLES.filter((variable) =>
                  type === "email" || variable.token !== "{{appName}}").map((variable) => (
                  <Button
                    key={variable.token}
                    className="h-7 px-2 text-xs"
                    title={variable.token}
                    type="button"
                    variant="outline"
                    onClick={() => insertVariable(variable.token)}
                  >
                    {i18n.t(variable.nameKey)}
                  </Button>
                ))}
              </div>
              {type === "email" ? (
                <Input
                  className="h-10 w-full"
                  placeholder={i18n.t("console.verificationTemplates.subject")}
                  value={form.subject}
                  onChange={(event) => update({ subject: event.target.value })}
                />
              ) : null}
              <div className="mt-1 grid grid-cols-1 items-start gap-6 lg:grid-cols-2">
                <div className="flex flex-col gap-3">
                  <Textarea
                    ref={bodyRef}
                    className="min-h-80 font-mono text-xs"
                    value={form.body}
                    onChange={(event) => update({ body: event.target.value })}
                  />
                </div>

                <div className="overflow-hidden rounded-lg border border-border bg-card">
                  <div className="border-b border-border px-5 py-4">
                    <p className="text-[11px] uppercase tracking-wide text-muted-foreground">
                      {i18n.t("console.verificationTemplates.preview")}
                    </p>
                    {type === "email" ? (
                      <>
                        <p className="mt-1 text-base font-semibold leading-6">
                          {form.subject === ""
                            ? i18n.t("console.verificationTemplates.subject")
                            : renderVariables(form.subject)}
                        </p>
                        <p className="mt-2 text-xs text-muted-foreground">
                          BrainID &lt;noreply@brainid.local&gt;
                        </p>
                        <p className="text-xs text-muted-foreground">
                          {i18n.t("console.verificationTemplates.previewTo")}
                        </p>
                      </>
                    ) : null}
                  </div>
                  {type === "email" ? (
                    <iframe
                      className="h-80 w-full bg-white"
                      sandbox=""
                      srcDoc={emailDocument(form.body)}
                      title="email-preview"
                    />
                  ) : (
                    <div className="bg-muted/30 px-4 py-6">
                      <div className="mx-auto max-w-sm rounded-xl border border-border bg-background px-4 py-3 text-sm leading-6 shadow-sm">
                        {renderVariables(form.body)}
                      </div>
                    </div>
                  )}
                </div>
              </div>
            </div>
          </TabsContent>
        ))}
      </Tabs>
    </MgtPage>
  );
}