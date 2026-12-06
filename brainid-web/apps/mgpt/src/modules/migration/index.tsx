import { useEffect, useMemo, useState, type FormEvent } from 'react';

import {
  ChevronLeftIcon,
  ChevronRightIcon,
  CirclePlayIcon,
  EyeIcon,
  FileUpIcon,
  PlusIcon,
  RefreshCwIcon,
  RotateCcwIcon,
  SquareIcon
} from 'lucide-react';

import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  Badge,
  Button,
  Card,
  Checkbox,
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
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
  Textarea,
  toast
} from '@brainid/share-ui';

import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { i18n, useI18n } from '../../i18n';
import { formatDate } from '../../utils/date';
import { describeError } from '../../utils/errors';
import { DEFAULT_MIGRATION_MAPPING, validateMigrationMapping } from '../../utils/migration-mapping';
import {
  cancelMigrationJob,
  createCsvMigrationJob,
  createJdbcMigrationJob,
  fetchMigrationJob,
  fetchMigrationJobs,
  retryMigrationJob,
  startMigrationJob,
  type MigrationJobDetailView,
  type MigrationJobView,
  type MigrationRunSummary
} from '../../services/migrations';

const PAGE_SIZES = [10, 20, 50];
const STATUS_PENDING = 'PENDING';
const STATUS_RUNNING = 'RUNNING';
const STATUS_COMPLETED = 'COMPLETED';
const STATUS_FAILED = 'FAILED';

type SourceType = 'CSV' | 'JDBC';
type RunMode = 'start' | 'retry';

type CreateFormState = {
  name: string;
  mapping: string;
  dryRun: boolean;
  csvFile: File | null;
  jdbcUrl: string;
  jdbcDriver: string;
  jdbcUsername: string;
  jdbcQuery: string;
  jdbcTable: string;
};

function emptyCreateForm(): CreateFormState {
  return {
    name: '',
    mapping: DEFAULT_MIGRATION_MAPPING,
    dryRun: false,
    csvFile: null,
    jdbcUrl: '',
    jdbcDriver: '',
    jdbcUsername: '',
    jdbcQuery: '',
    jdbcTable: ''
  };
}

function statusTone(status: string): 'neutral' | 'success' | 'warning' | 'danger' | 'info' {
  switch (status) {
    case STATUS_PENDING:
      return 'warning';
    case STATUS_RUNNING:
      return 'info';
    case STATUS_COMPLETED:
      return 'success';
    case STATUS_FAILED:
      return 'danger';
    default:
      return 'neutral';
  }
}

function summaryCounts(summary: MigrationRunSummary | undefined): string {
  if (!summary) {
    return '—';
  }
  return `${summary.succeeded}/${summary.total}`;
}

export function MigrationPage() {
  const { t, locale } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [rows, setRows] = useState<MigrationJobView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  const [createOpen, setCreateOpen] = useState(false);
  const [sourceType, setSourceType] = useState<SourceType>('CSV');
  const [form, setForm] = useState<CreateFormState>(() => emptyCreateForm());
  const [creating, setCreating] = useState(false);

  const [detailJobId, setDetailJobId] = useState<string | null>(null);
  const [detail, setDetail] = useState<MigrationJobDetailView | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);

  const [runTarget, setRunTarget] = useState<MigrationJobView | null>(null);
  const [runMode, setRunMode] = useState<RunMode>('start');
  const [runPassword, setRunPassword] = useState('');
  const [running, setRunning] = useState(false);
  const [actionJobId, setActionJobId] = useState<string | null>(null);
  const [cancelTarget, setCancelTarget] = useState<MigrationJobView | null>(null);
  const [cancelling, setCancelling] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchMigrationJobs(page, pageSize)
      .then((result) => {
        if (!active) {
          return;
        }
        setRows(result.rows ?? []);
        setTotal(result.total ?? 0);
        setTotalPage(result.totalPage ?? 0);
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        const message = describeError(error, i18n.t('migrations.loadFailed'));
        toast.error(i18n.t('migrations.loadFailed'), {
          id: 'migrations-load',
          description: message,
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
  }, [page, pageSize, reloadNonce]);

  useEffect(() => {
    if (!detailJobId) {
      setDetail(null);
      return;
    }
    let active = true;
    setDetailLoading(true);
    fetchMigrationJob(detailJobId)
      .then((result) => {
        if (active) {
          setDetail(result);
        }
      })
      .catch((error) => {
        if (active) {
          setDetailJobId(null);
          toast.error(describeError(error, t('migrations.detail.loadFailed')), {
            id: 'migration-detail'
          });
        }
      })
      .finally(() => {
        if (active) {
          setDetailLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [detailJobId, t]);

  function setField<K extends keyof CreateFormState>(key: K, value: CreateFormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    setForm(emptyCreateForm());
    setSourceType('CSV');
    setCreateOpen(true);
  }

  function validateForm(): string | null {
    if (!form.name.trim()) {
      return t('migrations.form.nameRequired');
    }
    if (sourceType === 'CSV' && !form.csvFile) {
      return t('migrations.form.fileRequired');
    }
    if (sourceType === 'JDBC') {
      if (!form.jdbcUrl.trim()) {
        return t('migrations.form.jdbcUrlRequired');
      }
      if (!form.jdbcDriver.trim()) {
        return t('migrations.form.jdbcDriverRequired');
      }
      if (!form.jdbcUsername.trim()) {
        return t('migrations.form.jdbcUsernameRequired');
      }
      if (!form.jdbcQuery.trim() && !form.jdbcTable.trim()) {
        return t('migrations.form.jdbcQueryRequired');
      }
    }
    const mappingError = validateMigrationMapping(form.mapping);
    if (mappingError === 'usernameRequired') {
      return t('migrations.form.mappingUsernameRequired');
    }
    if (mappingError) {
      return t('migrations.form.mappingInvalid');
    }
    return null;
  }

  async function handleCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (creating) {
      return;
    }
    const invalid = validateForm();
    if (invalid) {
      toast.error(invalid, { id: 'migration-form' });
      return;
    }

    setCreating(true);
    try {
      if (sourceType === 'CSV' && form.csvFile) {
        await createCsvMigrationJob({
          name: form.name.trim(),
          mapping: form.mapping,
          file: form.csvFile,
          dryRun: form.dryRun
        });
      } else {
        await createJdbcMigrationJob({
          name: form.name.trim(),
          url: form.jdbcUrl.trim(),
          driverClass: form.jdbcDriver.trim(),
          username: form.jdbcUsername.trim(),
          query: form.jdbcQuery.trim() || undefined,
          table: form.jdbcTable.trim() || undefined,
          mapping: form.mapping,
          dryRun: form.dryRun
        });
      }
      toast.success(t('migrations.created'), { id: 'migration-create' });
      setCreateOpen(false);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('migrations.createFailed')), {
        id: 'migration-create'
      });
    } finally {
      setCreating(false);
    }
  }

  async function runJob(job: MigrationJobView, mode: RunMode, password?: string) {
    setActionJobId(job.id);
    try {
      const result =
        mode === 'start'
          ? await startMigrationJob(job.id, password)
          : await retryMigrationJob(job.id, password);
      toast.success(mode === 'start' ? t('migrations.started') : t('migrations.retried'), {
        id: 'migration-run'
      });
      setRunTarget(null);
      setDetail(result);
      setDetailJobId(result.id);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('migrations.runFailed')), { id: 'migration-run' });
    } finally {
      setActionJobId(null);
    }
  }

  function handleStart(job: MigrationJobView) {
    if (job.sourceType === 'JDBC') {
      setRunMode('start');
      setRunTarget(job);
      setRunPassword('');
      return;
    }
    void runJob(job, 'start');
  }

  function handleRetry(job: MigrationJobView) {
    if (job.sourceType === 'JDBC') {
      setRunMode('retry');
      setRunTarget(job);
      setRunPassword('');
      return;
    }
    void runJob(job, 'retry');
  }

  async function confirmRun(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!runTarget || running) {
      return;
    }
    if (!runPassword.trim()) {
      toast.error(t('migrations.run.passwordRequired'), { id: 'migration-run' });
      return;
    }
    setRunning(true);
    try {
      await runJob(runTarget, runMode, runPassword.trim());
    } finally {
      setRunning(false);
    }
  }

  async function confirmCancel() {
    if (!cancelTarget || cancelling) {
      return;
    }
    setCancelling(true);
    try {
      await cancelMigrationJob(cancelTarget.id);
      toast.success(t('migrations.cancelled'), { id: 'migration-cancel' });
      setCancelTarget(null);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('migrations.cancelFailed')), {
        id: 'migration-cancel'
      });
    } finally {
      setCancelling(false);
    }
  }

  const mappingEntries = useMemo(() => {
    if (!detail?.mapping) {
      return [];
    }
    return (['users', 'organizations', 'groups'] as const).flatMap((section) =>
      (detail.mapping?.[section] ?? []).map((entry) => ({
        section,
        target: entry.target,
        source: entry.source
      }))
    );
  }, [detail]);

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('migrations.title')}</h1>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {t('migrations.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={openCreate}>
            <PlusIcon className="size-3.5" />
            {t('migrations.create')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <Table stickyLastColumn>
          <TableHeader>
            <TableRow>
              <TableHead>{t('migrations.columns.name')}</TableHead>
              <TableHead>{t('migrations.columns.sourceType')}</TableHead>
              <TableHead>{t('migrations.columns.status')}</TableHead>
              <TableHead>{t('migrations.columns.summary')}</TableHead>
              <TableHead>{t('migrations.columns.createdDate')}</TableHead>
              <TableHead>{t('migrations.columns.completedDate')}</TableHead>
              <TableHead className="text-right">{t('migrations.columns.actions')}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading ? (
              Array.from({ length: 5 }).map((_, index) => (
                <TableRow key={`skeleton-${index}`}>
                  <TableCell colSpan={7}>
                    <Skeleton className="h-5 w-full" />
                  </TableCell>
                </TableRow>
              ))
            ) : rows.length === 0 ? (
              <TableRow>
                <TableCell colSpan={7} className="py-10 text-center text-sm text-muted-foreground">
                  {failed ? (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() => setReloadNonce((value) => value + 1)}
                    >
                      {t('common.retry')}
                    </Button>
                  ) : (
                    t('migrations.empty')
                  )}
                </TableCell>
              </TableRow>
            ) : (
              rows.map((job) => (
                <TableRow key={job.id}>
                  <TableCell>
                    <p className="truncate font-medium">{job.name}</p>
                    {job.summary?.dryRun ? (
                      <p className="text-xs text-muted-foreground">{t('migrations.dryRunBadge')}</p>
                    ) : null}
                  </TableCell>
                  <TableCell>
                    <Badge variant="outline">{job.sourceType}</Badge>
                  </TableCell>
                  <TableCell>
                    <StatusBadge tone={statusTone(job.status)}>
                      {t(`migrations.status.${job.status.toLowerCase()}`)}
                    </StatusBadge>
                  </TableCell>
                  <TableCell className="text-muted-foreground">
                    {summaryCounts(job.summary)}
                  </TableCell>
                  <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                    {formatDate(job.createdDate, locale)}
                  </TableCell>
                  <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                    {formatDate(job.completedDate, locale)}
                  </TableCell>
                  <TableCell>
                    <div className="flex justify-end gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('migrations.actions.view')}
                        onClick={() => {
                          setDetail(null);
                          setDetailJobId(job.id);
                        }}
                      >
                        <EyeIcon className="size-4" />
                      </Button>
                      {job.status === STATUS_PENDING ? (
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon-sm"
                          aria-label={t('migrations.actions.start')}
                          disabled={actionJobId === job.id}
                          onClick={() => handleStart(job)}
                        >
                          <CirclePlayIcon className="size-4" />
                        </Button>
                      ) : null}
                      {job.status === STATUS_FAILED ? (
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon-sm"
                          aria-label={t('migrations.actions.retry')}
                          disabled={actionJobId === job.id}
                          onClick={() => handleRetry(job)}
                        >
                          <RotateCcwIcon className="size-4" />
                        </Button>
                      ) : null}
                      {job.status === STATUS_PENDING || job.status === STATUS_RUNNING ? (
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon-sm"
                          aria-label={t('migrations.actions.cancel')}
                          className="text-destructive hover:text-destructive"
                          onClick={() => setCancelTarget(job)}
                        >
                          <SquareIcon className="size-4" />
                        </Button>
                      ) : null}
                    </div>
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>

        <div className="flex flex-wrap items-center justify-between gap-3 border-t bg-muted/20 px-3 py-2">
          <p className="text-xs text-muted-foreground">
            {t('migrations.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">
              {t('migrations.pagination.pageSize')}
            </span>
            <Select
              value={String(pageSize)}
              onValueChange={(value) => {
                if (!value) {
                  return;
                }
                setPageSize(Number(value));
                setPage(1);
              }}
              items={PAGE_SIZES.map((size) => ({ value: String(size), label: String(size) }))}
            >
              <SelectTrigger size="sm" className="w-20">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {PAGE_SIZES.map((size) => (
                  <SelectItem key={size} value={String(size)}>
                    {size}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page <= 1 || loading}
              onClick={() => setPage((current) => Math.max(1, current - 1))}
            >
              <ChevronLeftIcon className="size-3.5" />
              {t('migrations.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('migrations.pagination.next')}
              <ChevronRightIcon className="size-3.5" />
            </Button>
          </div>
        </div>
      </Card>

      <Dialog
        open={createOpen}
        onOpenChange={(open) => {
          if (!creating) {
            setCreateOpen(open);
          }
        }}
      >
        <DialogContent className="sm:max-w-2xl">
          <DialogHeader>
            <DialogTitle>{t('migrations.form.createTitle')}</DialogTitle>
            <DialogDescription>{t('migrations.form.description')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleCreate}>
            <FieldGroup className="grid gap-4">
              <Field>
                <FieldLabel htmlFor="migration-name">{t('migrations.form.name')}</FieldLabel>
                <Input
                  id="migration-name"
                  value={form.name}
                  maxLength={100}
                  onChange={(event) => setField('name', event.target.value)}
                  required
                />
              </Field>
              <Tabs
                value={sourceType}
                onValueChange={(value) => setSourceType(value as SourceType)}
              >
                <TabsList>
                  <TabsTrigger value="CSV">{t('migrations.form.sourceCsv')}</TabsTrigger>
                  <TabsTrigger value="JDBC">{t('migrations.form.sourceJdbc')}</TabsTrigger>
                </TabsList>
                <TabsContent value="CSV" className="mt-4">
                  <Field>
                    <FieldLabel htmlFor="migration-csv-file">
                      {t('migrations.form.csvFile')}
                    </FieldLabel>
                    <Input
                      id="migration-csv-file"
                      type="file"
                      accept=".csv,text/csv"
                      onChange={(event) => setField('csvFile', event.target.files?.[0] ?? null)}
                    />
                    <p className="text-xs text-muted-foreground">
                      {t('migrations.form.csvFileHint')}
                    </p>
                  </Field>
                </TabsContent>
                <TabsContent value="JDBC" className="mt-4">
                  <div className="grid gap-4 sm:grid-cols-2">
                    <Field className="sm:col-span-2">
                      <FieldLabel htmlFor="migration-jdbc-url">
                        {t('migrations.form.jdbcUrl')}
                      </FieldLabel>
                      <Input
                        id="migration-jdbc-url"
                        value={form.jdbcUrl}
                        maxLength={500}
                        placeholder="jdbc:postgresql://db.example.com:5432/idm"
                        onChange={(event) => setField('jdbcUrl', event.target.value)}
                      />
                    </Field>
                    <Field>
                      <FieldLabel htmlFor="migration-jdbc-driver">
                        {t('migrations.form.jdbcDriver')}
                      </FieldLabel>
                      <Input
                        id="migration-jdbc-driver"
                        value={form.jdbcDriver}
                        maxLength={200}
                        placeholder="org.postgresql.Driver"
                        onChange={(event) => setField('jdbcDriver', event.target.value)}
                      />
                    </Field>
                    <Field>
                      <FieldLabel htmlFor="migration-jdbc-username">
                        {t('migrations.form.jdbcUsername')}
                      </FieldLabel>
                      <Input
                        id="migration-jdbc-username"
                        value={form.jdbcUsername}
                        maxLength={100}
                        onChange={(event) => setField('jdbcUsername', event.target.value)}
                      />
                    </Field>
                    <Field className="sm:col-span-2">
                      <FieldLabel htmlFor="migration-jdbc-query">
                        {t('migrations.form.jdbcQuery')}
                      </FieldLabel>
                      <Textarea
                        id="migration-jdbc-query"
                        value={form.jdbcQuery}
                        placeholder="select username, email, display_name from users"
                        onChange={(event) => setField('jdbcQuery', event.target.value)}
                      />
                      <p className="text-xs text-muted-foreground">
                        {t('migrations.form.jdbcQueryHint')}
                      </p>
                    </Field>
                    <Field className="sm:col-span-2">
                      <FieldLabel htmlFor="migration-jdbc-table">
                        {t('migrations.form.jdbcTable')}
                      </FieldLabel>
                      <Input
                        id="migration-jdbc-table"
                        value={form.jdbcTable}
                        maxLength={200}
                        onChange={(event) => setField('jdbcTable', event.target.value)}
                      />
                      <p className="text-xs text-muted-foreground">
                        {t('migrations.form.jdbcTableHint')}
                      </p>
                    </Field>
                  </div>
                </TabsContent>
              </Tabs>
              <Field>
                <FieldLabel htmlFor="migration-mapping">{t('migrations.form.mapping')}</FieldLabel>
                <Textarea
                  id="migration-mapping"
                  className="min-h-32 font-mono text-xs"
                  value={form.mapping}
                  onChange={(event) => setField('mapping', event.target.value)}
                />
                <p className="text-xs text-muted-foreground">{t('migrations.form.mappingHint')}</p>
              </Field>
              <Field orientation="horizontal" className="items-center">
                <Checkbox
                  id="migration-dry-run"
                  checked={form.dryRun}
                  onCheckedChange={(value) => setField('dryRun', value === true)}
                />
                <FieldLabel htmlFor="migration-dry-run">{t('migrations.form.dryRun')}</FieldLabel>
                <p className="text-xs text-muted-foreground">{t('migrations.form.dryRunHint')}</p>
              </Field>
            </FieldGroup>
            <DialogFooter className="mt-6">
              <Button
                type="button"
                variant="outline"
                disabled={creating}
                onClick={() => setCreateOpen(false)}
              >
                {t('migrations.form.cancel')}
              </Button>
              <Button type="submit" disabled={creating}>
                {creating ? (
                  t('migrations.form.saving')
                ) : (
                  <>
                    <FileUpIcon className="size-4" />
                    {t('migrations.form.submit')}
                  </>
                )}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog
        open={Boolean(detailJobId)}
        onOpenChange={(open) => {
          if (!open) {
            setDetailJobId(null);
          }
        }}
      >
        <DialogContent className="sm:max-w-2xl">
          <DialogHeader>
            <DialogTitle>{detail?.name ?? t('migrations.detail.title')}</DialogTitle>
            <DialogDescription>{t('migrations.detail.description')}</DialogDescription>
          </DialogHeader>
          {detailLoading ? (
            <Skeleton className="h-40 w-full" />
          ) : detail ? (
            <div className="space-y-4">
              <div className="flex flex-wrap items-center gap-2">
                <Badge variant="outline">{detail.sourceType}</Badge>
                <StatusBadge tone={statusTone(detail.status)}>
                  {t(`migrations.status.${detail.status.toLowerCase()}`)}
                </StatusBadge>
                {detail.dryRun ? (
                  <Badge variant="outline">{t('migrations.dryRunBadge')}</Badge>
                ) : null}
              </div>
              <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
                {[
                  ['total', detail.summary?.total ?? 0],
                  ['succeeded', detail.summary?.succeeded ?? 0],
                  ['skipped', detail.summary?.skipped ?? 0],
                  ['failed', detail.summary?.failed ?? 0]
                ].map(([key, value]) => (
                  <div key={String(key)} className="rounded-lg border p-3">
                    <p className="text-xs text-muted-foreground">
                      {t(`migrations.detail.summary.${key}`)}
                    </p>
                    <p className="font-heading text-lg font-semibold">{value}</p>
                  </div>
                ))}
              </div>
              {detail.summary?.messages?.length ? (
                <div>
                  <p className="mb-1 text-sm font-medium">{t('migrations.detail.messages')}</p>
                  <div className="max-h-32 overflow-y-auto rounded-lg border bg-muted/20 p-2 text-xs text-muted-foreground">
                    {detail.summary.messages.map((message, index) => (
                      <p key={`${index}-${message}`}>{message}</p>
                    ))}
                  </div>
                </div>
              ) : null}
              <div className="grid gap-3 sm:grid-cols-2">
                <div className="rounded-lg border p-3 text-xs">
                  <p className="mb-1 text-sm font-medium">{t('migrations.detail.source')}</p>
                  {detail.source ? (
                    <div className="space-y-1 text-muted-foreground">
                      {detail.source.fileName ? <p>{detail.source.fileName}</p> : null}
                      {detail.source.url ? <p className="break-all">{detail.source.url}</p> : null}
                      {detail.source.driverClass ? <p>{detail.source.driverClass}</p> : null}
                      {detail.source.username ? <p>{detail.source.username}</p> : null}
                      {detail.source.query ? (
                        <p className="break-all font-mono">{detail.source.query}</p>
                      ) : null}
                    </div>
                  ) : (
                    <p className="text-muted-foreground">—</p>
                  )}
                </div>
                <div className="rounded-lg border p-3 text-xs">
                  <p className="mb-1 text-sm font-medium">{t('migrations.detail.mapping')}</p>
                  {mappingEntries.length ? (
                    <div className="max-h-32 space-y-1 overflow-y-auto text-muted-foreground">
                      {mappingEntries.map((entry) => (
                        <p key={`${entry.section}-${entry.target}`} className="font-mono">
                          {entry.section}.{entry.target} ← {entry.source}
                        </p>
                      ))}
                    </div>
                  ) : (
                    <p className="text-muted-foreground">—</p>
                  )}
                </div>
              </div>
            </div>
          ) : null}
          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => setDetailJobId(null)}>
              {t('migrations.detail.close')}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog
        open={Boolean(runTarget)}
        onOpenChange={(open) => {
          if (!open && !running) {
            setRunTarget(null);
          }
        }}
      >
        <DialogContent className="sm:max-w-md">
          <DialogHeader>
            <DialogTitle>
              {runMode === 'start'
                ? t('migrations.run.startTitle')
                : t('migrations.run.retryTitle')}
            </DialogTitle>
            <DialogDescription>
              {t('migrations.run.description', { name: runTarget?.name ?? '' })}
            </DialogDescription>
          </DialogHeader>
          <form onSubmit={confirmRun}>
            <FieldGroup>
              <Field>
                <FieldLabel htmlFor="migration-run-password">
                  {t('migrations.run.password')}
                </FieldLabel>
                <Input
                  id="migration-run-password"
                  type="password"
                  autoComplete="off"
                  value={runPassword}
                  onChange={(event) => setRunPassword(event.target.value)}
                  required
                />
                <p className="text-xs text-muted-foreground">{t('migrations.run.passwordHint')}</p>
              </Field>
            </FieldGroup>
            <DialogFooter className="mt-6">
              <Button
                type="button"
                variant="outline"
                disabled={running}
                onClick={() => setRunTarget(null)}
              >
                {t('migrations.run.cancel')}
              </Button>
              <Button type="submit" disabled={running}>
                {running
                  ? t('migrations.run.running')
                  : runMode === 'start'
                    ? t('migrations.actions.start')
                    : t('migrations.actions.retry')}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <AlertDialog
        open={Boolean(cancelTarget)}
        onOpenChange={(open) => {
          if (!open && !cancelling) {
            setCancelTarget(null);
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t('migrations.cancelDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('migrations.cancelDialog.description', { name: cancelTarget?.name ?? '' })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={cancelling}>
              {t('migrations.cancelDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={cancelling}
              onClick={(event) => {
                event.preventDefault();
                void confirmCancel();
              }}
            >
              {t('migrations.cancelDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>

      <AlertDialog open={Boolean(actionJobId) && !runTarget} onOpenChange={() => undefined}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t('migrations.runningTitle')}</AlertDialogTitle>
            <AlertDialogDescription>{t('migrations.runningDescription')}</AlertDialogDescription>
          </AlertDialogHeader>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
