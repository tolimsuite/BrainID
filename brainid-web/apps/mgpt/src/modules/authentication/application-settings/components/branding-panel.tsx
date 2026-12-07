import { useEffect, useState, type FormEvent } from 'react';

import { Button, Field, FieldLabel, Input, Textarea, toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  fetchApplicationBranding,
  saveApplicationBranding,
  type ApplicationBranding,
  type ApplicationSummary
} from '../../../../services/app-admin';
import { describeError } from '../../../../utils/errors';
import { BRANDING_FIELDS, emptyBrandingForm, type BrandingForm } from '../model';

import { AppSelector } from './app-selector';

export function BrandingPanel({ apps }: { apps: ApplicationSummary[] }) {
  const { t } = useI18n();
  const [appId, setAppId] = useState(apps[0]?.id ?? '');
  const [branding, setBranding] = useState<ApplicationBranding | null>(null);
  const [form, setForm] = useState<BrandingForm>(emptyBrandingForm);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!appId) {
      return;
    }
    let active = true;
    fetchApplicationBranding(appId)
      .then((value) => {
        if (!active) {
          return;
        }
        setBranding(value);
        setForm({
          displayName: value.displayName ?? '',
          logoUrl: value.logoUrl ?? '',
          backgroundColor: value.backgroundColor ?? '',
          primaryColor: value.primaryColor ?? '',
          footerText: value.footerText ?? '',
          customCss: value.customCss ?? ''
        });
      })
      .catch((error) =>
        toast.error(describeError(error, t('common.loadFailed')), {
          id: 'branding-load'
        })
      );
    return () => {
      active = false;
    };
  }, [appId, t]);

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    setSaving(true);
    try {
      const saved = await saveApplicationBranding(appId, form);
      setBranding(saved);
      toast.success(t('common.updated'), { id: 'branding-save' });
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'branding-save' });
    } finally {
      setSaving(false);
    }
  }

  return (
    <form onSubmit={save} className="space-y-4">
      <AppSelector apps={apps} value={appId} onChange={setAppId} label={t('appAdmin.app')} />
      <div className="grid gap-4 sm:grid-cols-2">
        {BRANDING_FIELDS.map(([key, labelKey]) => (
          <Field key={key}>
            <FieldLabel htmlFor={`branding-${key}`}>{t(labelKey)}</FieldLabel>
            <Input
              id={`branding-${key}`}
              value={form[key]}
              onChange={(event) =>
                setForm((current) => ({ ...current, [key]: event.target.value }))
              }
            />
          </Field>
        ))}
        <Field className="sm:col-span-2">
          <FieldLabel htmlFor="branding-css">{t('appAdmin.branding.customCss')}</FieldLabel>
          <Textarea
            id="branding-css"
            value={form.customCss}
            onChange={(event) =>
              setForm((current) => ({ ...current, customCss: event.target.value }))
            }
            rows={6}
            className="font-mono text-xs"
          />
        </Field>
      </div>
      <div className="flex justify-end">
        <Button type="submit" disabled={saving || !branding}>
          {saving ? t('common.saving') : t('common.save')}
        </Button>
      </div>
    </form>
  );
}
