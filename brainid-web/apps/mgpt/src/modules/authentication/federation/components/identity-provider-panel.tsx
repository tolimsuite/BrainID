import { useEffect, useState, type FormEvent } from 'react';

import {
  Button,
  Card,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Field,
  FieldGroup,
  FieldLabel,
  Input,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
  Skeleton,
  StatusBadge,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
  toast
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  fetchIdentityProviders,
  saveIdentityProvider,
  type IdentityProviderConfig
} from '../../../../services/federation';
import { formatDate } from '../../../../utils/date';
import { describeError } from '../../../../utils/errors';

export function IdentityProviderPanel() {
  const { t, locale } = useI18n();
  const [rows, setRows] = useState<IdentityProviderConfig[]>([]);
  const [loading, setLoading] = useState(true);
  const [editing, setEditing] = useState<IdentityProviderConfig | null>(null);
  const [form, setForm] = useState({ endpoint: '', apiKey: '', timeoutSeconds: '10', status: '1' });
  const [saving, setSaving] = useState(false);

  function load() {
    setLoading(true);
    fetchIdentityProviders(1, 50)
      .then((page) => setRows(page.rows))
      .catch((error) =>
        toast.error(describeError(error, t('common.loadFailed')), {
          id: 'identity-providers-load'
        })
      )
      .finally(() => setLoading(false));
  }

  useEffect(() => {
    load();
  }, []);

  function openEdit(row: IdentityProviderConfig) {
    setEditing(row);
    setForm({
      endpoint: row.endpoint ?? '',
      apiKey: '',
      timeoutSeconds: String(row.timeoutSeconds ?? 10),
      status: String(row.status ?? 1)
    });
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!editing || saving) {
      return;
    }
    setSaving(true);
    try {
      await saveIdentityProvider(editing.type, {
        endpoint: form.endpoint.trim(),
        apiKey: form.apiKey.trim() || undefined,
        timeoutSeconds: Number(form.timeoutSeconds),
        status: Number(form.status)
      });
      toast.success(t('common.updated'), { id: 'identity-provider-save' });
      setEditing(null);
      load();
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'identity-provider-save'
      });
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="space-y-4">
      <Card className="overflow-hidden p-0">
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>{t('federation.identityProviders.columns.type')}</TableHead>
              <TableHead>{t('federation.identityProviders.columns.endpoint')}</TableHead>
              <TableHead>{t('federation.identityProviders.columns.apiKey')}</TableHead>
              <TableHead>{t('federation.identityProviders.columns.timeout')}</TableHead>
              <TableHead>{t('common.status')}</TableHead>
              <TableHead>{t('common.modifiedDate')}</TableHead>
              <TableHead className="text-right">{t('common.actions')}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading ? (
              <TableRow>
                <TableCell colSpan={7}>
                  <Skeleton className="h-5 w-full" />
                </TableCell>
              </TableRow>
            ) : rows.length === 0 ? (
              <TableRow>
                <TableCell colSpan={7} className="py-8 text-center text-sm text-muted-foreground">
                  {t('common.empty')}
                </TableCell>
              </TableRow>
            ) : (
              rows.map((row) => (
                <TableRow key={row.id}>
                  <TableCell className="font-medium">{row.type}</TableCell>
                  <TableCell className="max-w-[16rem] truncate text-xs">{row.endpoint}</TableCell>
                  <TableCell>
                    <StatusBadge tone={row.apiKeyConfigured ? 'success' : 'neutral'}>
                      {row.apiKeyConfigured
                        ? t('federation.identityProviders.configured')
                        : t('federation.identityProviders.notConfigured')}
                    </StatusBadge>
                  </TableCell>
                  <TableCell>{row.timeoutSeconds}s</TableCell>
                  <TableCell>
                    <StatusBadge tone={row.status === 1 ? 'success' : 'neutral'}>
                      {row.status === 1 ? t('risk.status.active') : t('risk.status.disabled')}
                    </StatusBadge>
                  </TableCell>
                  <TableCell className="text-xs text-muted-foreground">
                    {formatDate(row.modifiedDate, locale)}
                  </TableCell>
                  <TableCell className="text-right">
                    <Button type="button" variant="ghost" size="sm" onClick={() => openEdit(row)}>
                      {t('common.edit')}
                    </Button>
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
      </Card>

      <Dialog open={Boolean(editing)} onOpenChange={(open) => !open && !saving && setEditing(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>
              {t('federation.identityProviders.editTitle', { type: editing?.type ?? '' })}
            </DialogTitle>
            <DialogDescription>
              {t('federation.identityProviders.editDescription')}
            </DialogDescription>
          </DialogHeader>
          <form onSubmit={submit}>
            <FieldGroup className="grid gap-4">
              <Field>
                <FieldLabel htmlFor="identity-provider-endpoint">
                  {t('federation.identityProviders.form.endpoint')}
                </FieldLabel>
                <Input
                  id="identity-provider-endpoint"
                  value={form.endpoint}
                  onChange={(event) =>
                    setForm((current) => ({ ...current, endpoint: event.target.value }))
                  }
                  required
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="identity-provider-api-key">
                  {t('federation.identityProviders.form.apiKey')}
                </FieldLabel>
                <Input
                  id="identity-provider-api-key"
                  type="password"
                  value={form.apiKey}
                  onChange={(event) =>
                    setForm((current) => ({ ...current, apiKey: event.target.value }))
                  }
                  placeholder={t('federation.identityProviders.form.apiKeyPlaceholder')}
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="identity-provider-timeout">
                  {t('federation.identityProviders.form.timeout')}
                </FieldLabel>
                <Input
                  id="identity-provider-timeout"
                  type="number"
                  min={1}
                  max={60}
                  value={form.timeoutSeconds}
                  onChange={(event) =>
                    setForm((current) => ({ ...current, timeoutSeconds: event.target.value }))
                  }
                />
              </Field>
              <Field>
                <FieldLabel>{t('common.status')}</FieldLabel>
                <Select
                  value={form.status}
                  onValueChange={(value) =>
                    setForm((current) => ({ ...current, status: String(value ?? '1') }))
                  }
                  items={[
                    { value: '1', label: t('risk.status.active') },
                    { value: '2', label: t('risk.status.disabled') }
                  ]}
                >
                  <SelectTrigger className="w-full">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="1">{t('risk.status.active')}</SelectItem>
                    <SelectItem value="2">{t('risk.status.disabled')}</SelectItem>
                  </SelectContent>
                </Select>
              </Field>
            </FieldGroup>
            <DialogFooter className="mt-6">
              <Button
                type="button"
                variant="outline"
                disabled={saving}
                onClick={() => setEditing(null)}
              >
                {t('common.cancel')}
              </Button>
              <Button type="submit" disabled={saving}>
                {saving ? t('common.saving') : t('common.save')}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>
    </div>
  );
}
