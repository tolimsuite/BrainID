import { useEffect, useState } from 'react';

import { PlusIcon, Trash2Icon } from 'lucide-react';

import {
  Button,
  Field,
  FieldLabel,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
  Skeleton,
  Textarea,
  toast
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  APP_PROTOCOLS,
  createProtocolApplication,
  deleteProtocolApplication,
  fetchProtocolDetail,
  fetchProtocolTemplate,
  updateProtocolApplication,
  type ApplicationDetail,
  type ApplicationProtocolKey,
  type ApplicationSummary
} from '../../../../services/app-admin';
import { describeError } from '../../../../utils/errors';

import { AppSelector } from './app-selector';

export function ProtocolPanel({ apps }: { apps: ApplicationSummary[] }) {
  const { t } = useI18n();
  const [appId, setAppId] = useState(apps[0]?.id ?? '');
  const [protocol, setProtocol] = useState<string>(APP_PROTOCOLS[0].key);
  const [detail, setDetail] = useState<ApplicationDetail | null>(null);
  const [json, setJson] = useState('');
  const [isNew, setIsNew] = useState(false);
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!appId) {
      return;
    }
    let active = true;
    setLoading(true);
    fetchProtocolDetail(protocol as ApplicationProtocolKey, appId)
      .then((value) => {
        if (active) {
          setDetail(value);
          setJson(JSON.stringify(value, null, 2));
          setIsNew(false);
        }
      })
      .catch((error) => {
        if (active) {
          setDetail(null);
          setJson('');
          toast.error(describeError(error, t('common.loadFailed')), {
            id: 'protocol-detail'
          });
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
  }, [appId, protocol, t]);

  async function loadTemplate() {
    setLoading(true);
    try {
      const template = await fetchProtocolTemplate(protocol as ApplicationProtocolKey);
      setDetail(template);
      setJson(JSON.stringify(template, null, 2));
      setIsNew(true);
    } catch (error) {
      toast.error(describeError(error, t('common.loadFailed')), { id: 'protocol-detail' });
    } finally {
      setLoading(false);
    }
  }

  async function save() {
    if (saving) {
      return;
    }
    setSaving(true);
    try {
      const parsed = JSON.parse(json) as ApplicationDetail;
      const key = protocol as ApplicationProtocolKey;
      if (isNew || !parsed.id) {
        await createProtocolApplication(key, parsed);
        toast.success(t('common.created'), { id: 'protocol-save' });
      } else {
        await updateProtocolApplication(key, parsed);
        toast.success(t('common.updated'), { id: 'protocol-save' });
      }
      setIsNew(false);
      setDetail(parsed);
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'protocol-save' });
    } finally {
      setSaving(false);
    }
  }

  async function remove() {
    if (!detail?.id || isNew) {
      return;
    }
    try {
      await deleteProtocolApplication(protocol as ApplicationProtocolKey, [detail.id]);
      toast.success(t('common.deleted'), { id: 'protocol-delete' });
      setDetail(null);
      setJson('');
    } catch (error) {
      toast.error(describeError(error, t('common.deleteFailed')), { id: 'protocol-delete' });
    }
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end gap-3">
        <AppSelector apps={apps} value={appId} onChange={setAppId} label={t('appAdmin.app')} />
        <Field className="max-w-xs">
          <FieldLabel>{t('appAdmin.protocol')}</FieldLabel>
          <Select
            value={protocol}
            onValueChange={(value) => setProtocol(String(value ?? 'jwt'))}
            items={APP_PROTOCOLS.map((entry) => ({ value: entry.key, label: entry.key }))}
          >
            <SelectTrigger className="w-full">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {APP_PROTOCOLS.map((entry) => (
                <SelectItem key={entry.key} value={entry.key}>
                  {entry.key}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </Field>
        <Button type="button" variant="outline" size="sm" onClick={() => void loadTemplate()}>
          <PlusIcon className="size-3.5" />
          {t('appAdmin.protocolNew')}
        </Button>
        <Button
          type="button"
          size="sm"
          onClick={() => void save()}
          disabled={saving || !json.trim()}
        >
          {saving ? t('common.saving') : t('common.save')}
        </Button>
        {!isNew && detail?.id ? (
          <Button type="button" variant="destructive" size="sm" onClick={() => void remove()}>
            <Trash2Icon className="size-3.5" />
            {t('common.delete')}
          </Button>
        ) : null}
      </div>
      <p className="text-xs text-muted-foreground">{t('appAdmin.protocolHelp')}</p>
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
