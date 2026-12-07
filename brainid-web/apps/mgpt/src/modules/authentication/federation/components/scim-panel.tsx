import { useState, type FormEvent } from 'react';

import { Link2Icon, PlayIcon, ScrollTextIcon } from 'lucide-react';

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

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import {
  fetchScimLogs,
  runScimConnection,
  scimConnections,
  testScimConnection,
  type ScimConnection,
  type ScimLog
} from '../../../../services/federation';
import { formatDate } from '../../../../utils/date';
import { describeError } from '../../../../utils/errors';
import { SCIM_RESOURCES } from '../model';

export function ScimPanel() {
  const { t, locale } = useI18n();
  const [scimRunTarget, setScimRunTarget] = useState<ScimConnection | null>(null);
  const [scimResource, setScimResource] = useState('users');
  const [scimRunning, setScimRunning] = useState(false);
  const [scimLogsTarget, setScimLogsTarget] = useState<ScimConnection | null>(null);
  const [scimLogs, setScimLogs] = useState<ScimLog[]>([]);
  const [scimLogsLoading, setScimLogsLoading] = useState(false);
  const [scimRefreshKey, setScimRefreshKey] = useState(0);

  async function openScimLogs(connection: ScimConnection) {
    setScimLogsTarget(connection);
    setScimLogsLoading(true);
    try {
      const page = await fetchScimLogs(connection.id);
      setScimLogs(page.rows);
    } catch (error) {
      toast.error(describeError(error, t('common.loadFailed')), { id: 'scim-logs' });
    } finally {
      setScimLogsLoading(false);
    }
  }

  async function runScim(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!scimRunTarget || scimRunning) {
      return;
    }
    setScimRunning(true);
    try {
      const result = await runScimConnection(scimRunTarget.id, scimResource);
      toast.success(
        t('federation.scim.runDone', {
          runs: result.runs?.length ?? 0
        }),
        { id: 'scim-run' }
      );
      setScimRunTarget(null);
      setScimRefreshKey((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'scim-run' });
    } finally {
      setScimRunning(false);
    }
  }

  return (
    <>
      <CrudPage<ScimConnection>
        embedded
        idPrefix="scim"
        refreshKey={scimRefreshKey}
        title={t('federation.scim.title')}
        description={t('federation.scim.description')}
        columns={[
          { key: 'name', label: t('common.name') },
          { key: 'endpoint', label: t('federation.scim.columns.endpoint') },
          { key: 'authMode', label: t('federation.scim.columns.authMode') },
          {
            key: 'enabled',
            label: t('common.status'),
            render: (row) => (
              <StatusBadge tone={row.enabled ? 'success' : 'neutral'}>
                {row.enabled ? t('risk.status.active') : t('risk.status.disabled')}
              </StatusBadge>
            )
          },
          {
            key: 'lastRun',
            label: t('federation.scim.columns.lastRun'),
            render: (row) => formatDate(row.lastRun, locale)
          }
        ]}
        fields={[
          { name: 'name', label: t('common.name'), required: true },
          { name: 'endpoint', label: t('federation.scim.form.endpoint'), required: true },
          {
            name: 'authMode',
            label: t('federation.scim.form.authMode'),
            type: 'select',
            required: true,
            options: [
              { value: 'BEARER', label: 'BEARER' },
              { value: 'BASIC', label: 'BASIC' }
            ]
          },
          { name: 'token', label: t('federation.scim.form.token'), type: 'password' },
          { name: 'username', label: t('federation.scim.form.username') },
          { name: 'password', label: t('federation.scim.form.password'), type: 'password' },
          { name: 'enabled', label: t('federation.scim.form.enabled'), type: 'checkbox' }
        ]}
        fetchPage={(page, size) => scimConnections.list({ page, size })}
        rowKey={(row) => row.id}
        createItem={(values) =>
          scimConnections.create!({
            name: String(values.name ?? ''),
            endpoint: String(values.endpoint ?? ''),
            authMode: String(values.authMode ?? ''),
            token: String(values.token ?? '') || undefined,
            username: String(values.username ?? '') || undefined,
            password: String(values.password ?? '') || undefined,
            enabled: Boolean(values.enabled)
          })
        }
        updateItem={(row, values) =>
          scimConnections.update!(row.id, {
            name: String(values.name ?? ''),
            endpoint: String(values.endpoint ?? ''),
            authMode: String(values.authMode ?? ''),
            token: String(values.token ?? '') || undefined,
            username: String(values.username ?? '') || undefined,
            password: String(values.password ?? '') || undefined,
            enabled: Boolean(values.enabled)
          })
        }
        deleteItem={(row) => scimConnections.remove!(row.id)}
        toForm={(row) =>
          row
            ? {
                name: row.name,
                endpoint: row.endpoint,
                authMode: row.authMode,
                username: row.username,
                enabled: row.enabled
              }
            : { authMode: 'BEARER', enabled: true }
        }
        extraRowActions={(row) => (
          <>
            <Button
              type="button"
              variant="ghost"
              size="icon-sm"
              aria-label={t('federation.scim.test')}
              onClick={() => {
                void testScimConnection(row.id)
                  .then((result) =>
                    result.reachable
                      ? toast.success(t('federation.scim.testSuccess'), {
                          id: 'scim-test'
                        })
                      : toast.error(result.message || t('federation.scim.testFailed'), {
                          id: 'scim-test'
                        })
                  )
                  .catch((error) =>
                    toast.error(describeError(error, t('federation.scim.testFailed')), {
                      id: 'scim-test'
                    })
                  );
              }}
            >
              <Link2Icon className="size-4" />
            </Button>
            <Button
              type="button"
              variant="ghost"
              size="icon-sm"
              aria-label={t('federation.scim.run')}
              onClick={() => setScimRunTarget(row)}
            >
              <PlayIcon className="size-4" />
            </Button>
            <Button
              type="button"
              variant="ghost"
              size="icon-sm"
              aria-label={t('federation.scim.logs')}
              onClick={() => void openScimLogs(row)}
            >
              <ScrollTextIcon className="size-4" />
            </Button>
          </>
        )}
      />

      <Dialog
        open={Boolean(scimRunTarget)}
        onOpenChange={(open) => !open && !scimRunning && setScimRunTarget(null)}
      >
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{t('federation.scim.runTitle')}</DialogTitle>
            <DialogDescription>{scimRunTarget?.name}</DialogDescription>
          </DialogHeader>
          <form onSubmit={runScim}>
            <FieldGroup>
              <Field>
                <FieldLabel>{t('federation.scim.form.resource')}</FieldLabel>
                <Select
                  value={scimResource}
                  onValueChange={(value) => setScimResource(String(value ?? 'users'))}
                  items={SCIM_RESOURCES.map((resource) => ({
                    value: resource.value,
                    label: t(resource.labelKey)
                  }))}
                >
                  <SelectTrigger className="w-full">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {SCIM_RESOURCES.map((resource) => (
                      <SelectItem key={resource.value} value={resource.value}>
                        {t(resource.labelKey)}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </Field>
            </FieldGroup>
            <DialogFooter className="mt-6">
              <Button
                type="button"
                variant="outline"
                disabled={scimRunning}
                onClick={() => setScimRunTarget(null)}
              >
                {t('common.cancel')}
              </Button>
              <Button type="submit" disabled={scimRunning}>
                {scimRunning ? t('common.saving') : t('common.save')}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog
        open={Boolean(scimLogsTarget)}
        onOpenChange={(open) => !open && setScimLogsTarget(null)}
      >
        <DialogContent className="sm:max-w-3xl">
          <DialogHeader>
            <DialogTitle>{t('federation.scim.logsTitle')}</DialogTitle>
            <DialogDescription>{scimLogsTarget?.name}</DialogDescription>
          </DialogHeader>
          <Card className="overflow-hidden p-0">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>{t('federation.scim.columns.resource')}</TableHead>
                  <TableHead>{t('common.status')}</TableHead>
                  <TableHead>{t('federation.scim.columns.created')}</TableHead>
                  <TableHead>{t('federation.scim.columns.updated')}</TableHead>
                  <TableHead>{t('federation.scim.columns.failed')}</TableHead>
                  <TableHead>{t('common.createdDate')}</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {scimLogsLoading ? (
                  <TableRow>
                    <TableCell colSpan={6}>
                      <Skeleton className="h-5 w-full" />
                    </TableCell>
                  </TableRow>
                ) : scimLogs.length === 0 ? (
                  <TableRow>
                    <TableCell
                      colSpan={6}
                      className="py-8 text-center text-sm text-muted-foreground"
                    >
                      {t('common.empty')}
                    </TableCell>
                  </TableRow>
                ) : (
                  scimLogs.map((log) => (
                    <TableRow key={log.id}>
                      <TableCell>{log.resource}</TableCell>
                      <TableCell>{log.status}</TableCell>
                      <TableCell>{log.created}</TableCell>
                      <TableCell>{log.updated}</TableCell>
                      <TableCell>{log.failed}</TableCell>
                      <TableCell className="text-xs text-muted-foreground">
                        {formatDate(log.createdDate, locale)}
                      </TableCell>
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
          </Card>
          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => setScimLogsTarget(null)}>
              {t('common.close')}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </>
  );
}
