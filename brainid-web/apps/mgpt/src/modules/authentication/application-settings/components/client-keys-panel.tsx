import { useEffect, useState, type FormEvent } from 'react';

import { KeyRoundIcon, Trash2Icon } from 'lucide-react';

import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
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
  Skeleton,
  StatusBadge,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
  Textarea,
  toast
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  createClientKey,
  deleteClientKey,
  disableClientKey,
  fetchClientKeys,
  type ApplicationSummary,
  type OAuthClientKey
} from '../../../../services/app-admin';
import { formatDate } from '../../../../utils/date';
import { describeError } from '../../../../utils/errors';
import { emptyClientKeyForm, type ClientKeyForm } from '../model';

import { AppSelector } from './app-selector';

export function ClientKeysPanel({ apps }: { apps: ApplicationSummary[] }) {
  const { t, locale } = useI18n();
  const [appId, setAppId] = useState(apps[0]?.id ?? '');
  const [keys, setKeys] = useState<OAuthClientKey[]>([]);
  const [loading, setLoading] = useState(true);
  const [createOpen, setCreateOpen] = useState(false);
  const [form, setForm] = useState<ClientKeyForm>(emptyClientKeyForm);
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<OAuthClientKey | null>(null);
  const [refreshKey, setRefreshKey] = useState(0);

  useEffect(() => {
    if (!appId) {
      return;
    }
    let active = true;
    setLoading(true);
    fetchClientKeys(appId)
      .then((page) => {
        if (active) {
          setKeys(page.rows);
        }
      })
      .catch((error) => {
        if (active) {
          toast.error(describeError(error, t('common.loadFailed')), {
            id: 'client-keys-load'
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
  }, [appId, refreshKey, t]);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    setSaving(true);
    try {
      await createClientKey(appId, form);
      toast.success(t('common.created'), { id: 'client-key-save' });
      setCreateOpen(false);
      setForm(emptyClientKeyForm());
      setRefreshKey((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'client-key-save' });
    } finally {
      setSaving(false);
    }
  }

  async function disable(key: OAuthClientKey) {
    try {
      await disableClientKey(appId, key.id);
      toast.success(t('common.updated'), { id: 'client-key-action' });
      setRefreshKey((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'client-key-action'
      });
    }
  }

  async function remove() {
    if (!deleteTarget) {
      return;
    }
    try {
      await deleteClientKey(appId, deleteTarget.id);
      toast.success(t('common.deleted'), { id: 'client-key-delete' });
      setDeleteTarget(null);
      setRefreshKey((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('common.deleteFailed')), {
        id: 'client-key-delete'
      });
    }
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end gap-3">
        <AppSelector apps={apps} value={appId} onChange={setAppId} label={t('appAdmin.app')} />
        <Button type="button" size="sm" onClick={() => setCreateOpen(true)}>
          <KeyRoundIcon className="size-3.5" />
          {t('appAdmin.keys.create')}
        </Button>
      </div>
      <Card className="overflow-hidden p-0">
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>{t('appAdmin.keys.columns.kid')}</TableHead>
              <TableHead>{t('appAdmin.keys.columns.alg')}</TableHead>
              <TableHead>{t('common.status')}</TableHead>
              <TableHead>{t('appAdmin.keys.columns.createdDate')}</TableHead>
              <TableHead className="text-right">{t('common.actions')}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading ? (
              <TableRow>
                <TableCell colSpan={5}>
                  <Skeleton className="h-5 w-full" />
                </TableCell>
              </TableRow>
            ) : keys.length === 0 ? (
              <TableRow>
                <TableCell colSpan={5} className="py-8 text-center text-sm text-muted-foreground">
                  {t('common.empty')}
                </TableCell>
              </TableRow>
            ) : (
              keys.map((key) => (
                <TableRow key={key.id}>
                  <TableCell className="font-mono text-xs">{key.kid}</TableCell>
                  <TableCell>{key.alg}</TableCell>
                  <TableCell>
                    <StatusBadge tone={key.status === 'ACTIVE' ? 'success' : 'neutral'}>
                      {key.status}
                    </StatusBadge>
                  </TableCell>
                  <TableCell className="text-xs text-muted-foreground">
                    {formatDate(key.createdDate, locale)}
                  </TableCell>
                  <TableCell className="text-right">
                    {key.status === 'ACTIVE' ? (
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        onClick={() => void disable(key)}
                      >
                        {t('appAdmin.keys.disable')}
                      </Button>
                    ) : null}
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('common.delete')}
                      onClick={() => setDeleteTarget(key)}
                    >
                      <Trash2Icon className="size-4" />
                    </Button>
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
      </Card>

      <Dialog open={createOpen} onOpenChange={(open) => !saving && setCreateOpen(open)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{t('appAdmin.keys.create')}</DialogTitle>
            <DialogDescription>{t('appAdmin.keys.createDescription')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={submit}>
            <FieldGroup className="grid gap-4">
              <Field>
                <FieldLabel htmlFor="client-key-kid">{t('appAdmin.keys.columns.kid')}</FieldLabel>
                <Input
                  id="client-key-kid"
                  value={form.kid}
                  onChange={(event) =>
                    setForm((current) => ({ ...current, kid: event.target.value }))
                  }
                  required
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="client-key-alg">{t('appAdmin.keys.columns.alg')}</FieldLabel>
                <Input
                  id="client-key-alg"
                  value={form.alg}
                  onChange={(event) =>
                    setForm((current) => ({ ...current, alg: event.target.value }))
                  }
                  required
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="client-key-public">
                  {t('appAdmin.keys.form.publicKey')}
                </FieldLabel>
                <Textarea
                  id="client-key-public"
                  value={form.publicKey}
                  onChange={(event) =>
                    setForm((current) => ({ ...current, publicKey: event.target.value }))
                  }
                  rows={8}
                  className="font-mono text-xs"
                  required
                />
              </Field>
            </FieldGroup>
            <DialogFooter className="mt-6">
              <Button
                type="button"
                variant="outline"
                disabled={saving}
                onClick={() => setCreateOpen(false)}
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

      <AlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => !open && setDeleteTarget(null)}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t('common.deleteTitle')}</AlertDialogTitle>
            <AlertDialogDescription>{deleteTarget?.kid}</AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>{t('common.cancel')}</AlertDialogCancel>
            <AlertDialogAction
              onClick={(event) => {
                event.preventDefault();
                void remove();
              }}
            >
              {t('common.delete')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
