import { useEffect, useMemo, useState, type FormEvent } from 'react';

import { CloudIcon, PlugZapIcon, RefreshCwIcon, SaveIcon } from 'lucide-react';

import {
  Badge,
  Button,
  Card,
  Checkbox,
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  Input,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
  Skeleton,
  toast
} from '@brainid/share-ui';

import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { i18n, useI18n } from '../../i18n';
import {
  fetchStorageConfig,
  testStorageConfig,
  updateStorageConfig,
  type StorageConfigUpdate
} from '../../services/storage-config';
import { describeError } from '../../utils/errors';

const STORAGE_TYPES = [
  { value: 'OSS', labelKey: 'storageConfig.types.oss' },
  { value: 'MINIO', labelKey: 'storageConfig.types.minio' },
  { value: 'S3', labelKey: 'storageConfig.types.s3' }
] as const;

type FormState = {
  type: string;
  endpoint: string;
  bucket: string;
  region: string;
  accessKey: string;
  secretKey: string;
  secretConfigured: boolean;
  pathStyleAccess: boolean;
};

function emptyForm(): FormState {
  return {
    type: 'MINIO',
    endpoint: '',
    bucket: '',
    region: '',
    accessKey: '',
    secretKey: '',
    secretConfigured: false,
    pathStyleAccess: true
  };
}

export function StoragePage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [saving, setSaving] = useState(false);
  const [testing, setTesting] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchStorageConfig()
      .then((config) => {
        if (!active) {
          return;
        }
        setForm({
          type: config.type || 'MINIO',
          endpoint: config.endpoint ?? '',
          bucket: config.bucket ?? '',
          region: config.region ?? '',
          accessKey: config.accessKey ?? '',
          secretKey: '',
          secretConfigured: config.secretConfigured,
          pathStyleAccess: config.pathStyleAccess
        });
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        toast.error(describeError(error, i18n.t('storageConfig.loadFailed')), {
          id: 'storage-load',
          action: {
            label: i18n.t('common.retry'),
            onClick: () => setReloadNonce((value) => value + 1)
          }
        });
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [reloadNonce]);

  const typeItems = useMemo(
    () => STORAGE_TYPES.map((item) => ({ value: item.value, label: t(item.labelKey) })),
    [t]
  );

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function buildRequest(): StorageConfigUpdate {
    const endpoint = form.endpoint.trim();
    const bucket = form.bucket.trim();
    const region = form.region.trim();
    const accessKey = form.accessKey.trim();
    const secretKey = form.secretKey.trim();

    if (!bucket) {
      throw new Error(t('storageConfig.form.bucketRequired'));
    }
    if (form.type !== 'S3' && !endpoint) {
      throw new Error(t('storageConfig.form.endpointRequired'));
    }
    if (form.type === 'S3' && !region) {
      throw new Error(t('storageConfig.form.regionRequired'));
    }
    if (!accessKey) {
      throw new Error(t('storageConfig.form.accessKeyRequired'));
    }
    if (!form.secretConfigured && !secretKey) {
      throw new Error(t('storageConfig.form.secretKeyRequired'));
    }

    return {
      type: form.type,
      endpoint,
      bucket,
      region,
      accessKey,
      secretKey: secretKey || undefined,
      pathStyleAccess: form.pathStyleAccess
    };
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving || testing) {
      return;
    }

    let request: StorageConfigUpdate;
    try {
      request = buildRequest();
    } catch (error) {
      toast.error(describeError(error, t('storageConfig.saveFailed')), {
        id: 'storage-save'
      });
      return;
    }

    setSaving(true);
    try {
      await updateStorageConfig(request);
      toast.success(t('storageConfig.saved'), { id: 'storage-save' });
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('storageConfig.saveFailed')), {
        id: 'storage-save'
      });
    } finally {
      setSaving(false);
    }
  }

  async function handleTest() {
    if (saving || testing) {
      return;
    }

    let request: StorageConfigUpdate;
    try {
      request = buildRequest();
    } catch (error) {
      toast.error(describeError(error, t('storageConfig.testFailed')), {
        id: 'storage-test'
      });
      return;
    }

    setTesting(true);
    try {
      const result = await testStorageConfig(request);
      if (result.success) {
        toast.success(t('storageConfig.testSuccess'), { id: 'storage-test' });
      } else {
        toast.error(t('storageConfig.testFailed'), {
          id: 'storage-test',
          ...(result.message ? { description: result.message } : {})
        });
      }
    } catch (error) {
      toast.error(describeError(error, t('storageConfig.testFailed')), {
        id: 'storage-test'
      });
    } finally {
      setTesting(false);
    }
  }

  return (
    <div ref={scope}>
      <form onSubmit={handleSubmit} className="space-y-6">
        <header className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <h1 className="font-heading text-2xl font-semibold">{t('storageConfig.title')}</h1>
            <Badge variant="outline" className="font-normal">
              {t('storageConfig.systemBadge')}
            </Badge>
          </div>
          <div className="flex items-center gap-2">
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={loading || saving || testing}
              onClick={() => setReloadNonce((value) => value + 1)}
            >
              <RefreshCwIcon className="size-3.5" />
              {t('storageConfig.refresh')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={loading || saving || testing || failed}
              onClick={() => void handleTest()}
            >
              <PlugZapIcon className="size-3.5" />
              {testing ? t('storageConfig.testing') : t('storageConfig.test')}
            </Button>
            <Button type="submit" size="sm" disabled={loading || saving || testing || failed}>
              <SaveIcon className="size-3.5" />
              {saving ? t('storageConfig.saving') : t('storageConfig.save')}
            </Button>
          </div>
        </header>

        {loading ? (
          <Card className="space-y-4 p-6">
            <Skeleton className="h-5 w-40" />
            <div className="grid gap-4 sm:grid-cols-2">
              {Array.from({ length: 6 }).map((_, index) => (
                <div key={`storage-skeleton-${index}`} className="space-y-2">
                  <Skeleton className="h-4 w-24" />
                  <Skeleton className="h-8 w-full" />
                </div>
              ))}
            </div>
          </Card>
        ) : failed ? (
          <Card className="items-center gap-3 p-10 text-center">
            <p className="text-sm text-muted-foreground">{t('storageConfig.loadFailed')}</p>
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => setReloadNonce((value) => value + 1)}
            >
              {t('common.retry')}
            </Button>
          </Card>
        ) : (
          <Card className="gap-0 overflow-hidden p-0">
            <section className="border-b p-5">
              <div className="mb-4 flex items-center gap-2">
                <span className="grid size-9 place-items-center rounded-lg bg-brand-soft text-brand">
                  <CloudIcon className="size-4" />
                </span>
                <div>
                  <h2 className="font-heading text-base font-semibold">
                    {t('storageConfig.sectionTitle')}
                  </h2>
                  <p className="text-xs text-muted-foreground">
                    {t('storageConfig.sectionDescription')}
                  </p>
                </div>
              </div>
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel>{t('storageConfig.form.type')}</FieldLabel>
                  <Select
                    value={form.type}
                    onValueChange={(value) => {
                      if (value) {
                        setField('type', String(value));
                      }
                    }}
                    items={typeItems}
                  >
                    <SelectTrigger className="w-full">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {typeItems.map((item) => (
                        <SelectItem key={item.value} value={item.value}>
                          {item.label}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                  <FieldDescription>{t('storageConfig.hints.type')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="storage-bucket">{t('storageConfig.form.bucket')}</FieldLabel>
                  <Input
                    id="storage-bucket"
                    value={form.bucket}
                    placeholder="brainid"
                    onChange={(event) => setField('bucket', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="storage-endpoint">
                    {t('storageConfig.form.endpoint')}
                  </FieldLabel>
                  <Input
                    id="storage-endpoint"
                    value={form.endpoint}
                    placeholder="https://oss-cn-hangzhou.aliyuncs.com"
                    onChange={(event) => setField('endpoint', event.target.value)}
                  />
                  <FieldDescription>
                    {form.type === 'S3'
                      ? t('storageConfig.hints.endpointOptional')
                      : t('storageConfig.hints.endpointRequired')}
                  </FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="storage-region">{t('storageConfig.form.region')}</FieldLabel>
                  <Input
                    id="storage-region"
                    value={form.region}
                    placeholder="us-east-1"
                    onChange={(event) => setField('region', event.target.value)}
                  />
                  <FieldDescription>
                    {form.type === 'S3'
                      ? t('storageConfig.hints.regionRequired')
                      : t('storageConfig.hints.regionOptional')}
                  </FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="storage-access-key">
                    {t('storageConfig.form.accessKey')}
                  </FieldLabel>
                  <Input
                    id="storage-access-key"
                    value={form.accessKey}
                    autoComplete="off"
                    onChange={(event) => setField('accessKey', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="storage-secret-key">
                    {t('storageConfig.form.secretKey')}
                  </FieldLabel>
                  <Input
                    id="storage-secret-key"
                    type="password"
                    value={form.secretKey}
                    autoComplete="new-password"
                    onChange={(event) => setField('secretKey', event.target.value)}
                  />
                  <FieldDescription>
                    {form.secretConfigured
                      ? t('storageConfig.hints.secretConfigured')
                      : t('storageConfig.hints.secretRequired')}
                  </FieldDescription>
                </Field>
                <Field className="sm:col-span-2">
                  <div className="flex items-center gap-2">
                    <Checkbox
                      id="storage-path-style"
                      checked={form.pathStyleAccess}
                      onCheckedChange={(value) => setField('pathStyleAccess', value === true)}
                    />
                    <label htmlFor="storage-path-style" className="cursor-pointer text-sm">
                      {t('storageConfig.form.pathStyleAccess')}
                    </label>
                  </div>
                  <FieldDescription>{t('storageConfig.hints.pathStyleAccess')}</FieldDescription>
                </Field>
              </FieldGroup>
            </section>
          </Card>
        )}
      </form>
    </div>
  );
}
