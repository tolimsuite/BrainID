import type { CaptchaSettingsView } from "@brainid/api-client";
import { SlidersVerticalIcon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button, Checkbox, toast } from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { RowAction } from "../../../components/row-action";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { systemParametersApi } from "../../../lib/system-parameters";
import { FieldRow } from "../../verification/channels/components/field-row";
import { ProviderBanner } from "../../verification/channels/components/provider-banner";
import { SectionTitle } from "../../verification/channels/components/section-title";

const ADMIN_KEYS = ["adminLogin"] as const;
const CENTER_KEYS = [
  "passwordLogin",
  "phoneLogin",
  "emailLogin",
  "recoverPassword",
  "bindPhone",
  "securityVerify",
  "changePhone",
  "changeEmail"
] as const;

export function SystemCaptchaPage() {
  useLocale();
  const [form, setForm] = useState<CaptchaSettingsView | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState(false);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    systemParametersApi
      .getCaptchaSettings()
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
      const response = await systemParametersApi.updateCaptchaSettings({
        captchaSettingsUpdateRequest: form
      });
      setForm(response.data);
      toast.success(i18n.t("console.systemCaptcha.messages.saved"));
    } catch {
      toast.error(i18n.t("console.systemCaptcha.messages.saveFailed"));
    } finally {
      setSaving(false);
    }
  }

  return (
    <MgtPage
      title={i18n.t("console.systemCaptcha.title")}
      actions={
        <Button disabled={form === null || saving} type="button" onClick={() => void save()}>
          {i18n.t("console.systemCaptcha.save")}
        </Button>
      }
    >
      {error ? (
        <div className="flex flex-col items-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
          <p className="text-sm text-muted-foreground">{i18n.t("console.systemCaptcha.messages.loadFailed")}</p>
          <Button size="sm" type="button" variant="outline" onClick={() => setNonce((v) => v + 1)}>
            {i18n.t("console.logs.common.retry")}
          </Button>
        </div>
      ) : loading || form === null ? (
        <p className="py-12 text-center text-sm text-muted-foreground">
          {i18n.t("console.applications.table.loading")}
        </p>
      ) : (
        <div className="mx-auto flex w-full min-w-0 max-w-5xl flex-col gap-6 overflow-x-hidden">
          <div className="flex flex-col gap-2">
            <ProviderBanner
              description={i18n.t("console.systemCaptcha.bannerDescription")}
              icon={<HugeiconsIcon className="size-9 text-primary" icon={SlidersVerticalIcon} />}
              title={i18n.t("console.systemCaptcha.bannerTitle")}
            />
            <div>
              <RowAction onClick={() => toast.info(i18n.t("console.systemCaptcha.messages.testHint"))}>
                {i18n.t("console.systemCaptcha.test")}
              </RowAction>
            </div>
          </div>

          <SectionTitle title={i18n.t("console.systemCaptcha.sections.admin")} />
          {ADMIN_KEYS.map((key) => (
            <FieldRow hint={i18n.t("console.systemCaptcha.hints.adminLogin")}
              key={key} label={i18n.t(`console.systemCaptcha.fields.${key}`)}>
              <Checkbox
                aria-label={i18n.t(`console.systemCaptcha.fields.${key}`)}
                checked={form[key]}
                onCheckedChange={(checked) => setForm({ ...form, [key]: checked === true })}
              />
              <span className="text-sm text-primary">{i18n.t("console.systemCaptcha.popup")}</span>
            </FieldRow>
          ))}

          <SectionTitle title={i18n.t("console.systemCaptcha.sections.center")} />
          {CENTER_KEYS.map((key) => (
            <FieldRow
              hint={i18n.has(`console.systemCaptcha.hints.${key}`)
                ? i18n.t(`console.systemCaptcha.hints.${key}`)
                : undefined}
              key={key}
              label={i18n.t(`console.systemCaptcha.fields.${key}`)}
            >
              <Checkbox
                aria-label={i18n.t(`console.systemCaptcha.fields.${key}`)}
                checked={form[key]}
                onCheckedChange={(checked) => setForm({ ...form, [key]: checked === true })}
              />
              <span className="text-sm text-primary">{i18n.t("console.systemCaptcha.popup")}</span>
            </FieldRow>
          ))}
        </div>
      )}
    </MgtPage>
  );
}