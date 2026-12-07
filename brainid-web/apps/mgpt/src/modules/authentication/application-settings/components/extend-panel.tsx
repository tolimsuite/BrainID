import { useEffect, useState } from 'react';

import { Button, Field, FieldLabel, Input, Skeleton, Textarea, toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  fetchApplicationDetail,
  generateApplicationSecret,
  updateApplicationExtendAttributes,
  type ApplicationDetail,
  type ApplicationSummary
} from '../../../../services/app-admin';
import { describeError } from '../../../../utils/errors';

import { AppSelector } from './app-selector';

export function ExtendPanel({ apps }: { apps: ApplicationSummary[] }) {
  const { t } = useI18n();
  const [appId, setAppId] = useState(apps[0]?.id ?? '');
  const [json, setJson] = useState('');
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [secretType, setSecretType] = useState('aes');
  const [secret, setSecret] = useState('');

  useEffect(() => {
    if (!appId) {
      return;
    }
    let active = true;
    setLoading(true);
    fetchApplicationDetail(appId)
      .then((value) => {
        if (active) {
          setJson(JSON.stringify(value, null, 2));
        }
      })
      .catch((error) =>
        toast.error(describeError(error, t('common.loadFailed')), {
          id: 'extend-load'
        })
      )
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [appId, t]);

  async function save() {
    if (saving) {
      return;
    }
    setSaving(true);
    try {
      const parsed = JSON.parse(json) as ApplicationDetail;
      await updateApplicationExtendAttributes(parsed);
      toast.success(t('common.updated'), { id: 'extend-save' });
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'extend-save' });
    } finally {
      setSaving(false);
    }
  }

  async function generate() {
    try {
      setSecret(await generateApplicationSecret(secretType, appId));
      toast.success(t('appAdmin.extend.secretGenerated'), { id: 'extend-secret' });
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'extend-secret' });
    }
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end gap-3">
        <AppSelector apps={apps} value={appId} onChange={setAppId} label={t('appAdmin.app')} />
        <Field className="max-w-xs">
          <FieldLabel>{t('appAdmin.extend.secretType')}</FieldLabel>
          <Input value={secretType} onChange={(event) => setSecretType(event.target.value)} />
        </Field>
        <Button type="button" variant="outline" size="sm" onClick={() => void generate()}>
          {t('appAdmin.extend.generateSecret')}
        </Button>
        <Button type="button" size="sm" onClick={() => void save()} disabled={saving || !json}>
          {saving ? t('common.saving') : t('common.save')}
        </Button>
      </div>
      {secret ? <Textarea readOnly rows={2} className="font-mono text-xs" value={secret} /> : null}
      {loading ? (
        <Skeleton className="h-72 w-full" />
      ) : (
        <Textarea
          value={json}
          onChange={(event) => setJson(event.target.value)}
          rows={22}
          className="font-mono text-xs"
        />
      )}
    </div>
  );
}
