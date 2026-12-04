import { useEffect, useMemo, useState, type FormEvent } from 'react';

import {
  ChevronLeftIcon,
  ChevronRightIcon,
  PencilIcon,
  PlusIcon,
  RefreshCwIcon,
  SearchIcon,
  Trash2Icon
} from 'lucide-react';

import type { Connector } from '@brainid/api-client';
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
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
  Textarea,
  toast
} from '@brainid/share-ui';

import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { i18n, useI18n } from '../../i18n';
import {
  createConnector,
  deleteConnectors,
  fetchConnector,
  fetchConnectors,
  updateConnector
} from '../../services/connectors';
import { describeError } from '../../utils/errors';

const PAGE_SIZES = [10, 20, 50];
const STATUS_ACTIVE = '1';
const STATUS_DISABLED = '0';
const STATUS_ALL = 'all';

type FormState = {
  id?: string;
  connName: string;
  providerUrl: string;
  principal: string;
  credentials: string;
  filters: string;
  scheduler: string;
  justInTime: boolean;
  status: string;
  description: string;
};

function emptyForm(): FormState {
  return {
    connName: '',
    providerUrl: '',
    principal: '',
    credentials: '',
    filters: '',
    scheduler: '',
    justInTime: true,
    status: STATUS_ACTIVE,
    description: ''
  };
}

function toForm(connector: Connector): FormState {
  return {
    id: connector.id,
    connName: connector.connName ?? '',
    providerUrl: connector.providerUrl ?? '',
    principal: connector.principal ?? '',
    credentials: connector.credentials ?? '',
    filters: connector.filters ?? '',
    scheduler: connector.scheduler ?? '',
    justInTime: connector.justInTime === 1,
    status: connector.status === STATUS_DISABLED ? STATUS_DISABLED : STATUS_ACTIVE,
    description: connector.description ?? ''
  };
}

function formatDate(value: string | undefined, locale: string): string {
  if (!value) {
    return '—';
  }
  const normalized = value.includes('T') ? value : value.replace(' ', 'T');
  const date = new Date(normalized);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  return new Intl.DateTimeFormat(locale === 'en' ? 'en-US' : 'zh-CN', {
    dateStyle: 'medium',
    timeStyle: 'short'
  }).format(date);
}

export function ConnectorPage() {
  const { t, locale } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [rows, setRows] = useState<Connector[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState(STATUS_ALL);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<Connector | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<Connector | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchConnectors({
      pageNumber: page,
      pageSize,
      connName: search || undefined
    })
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
        const message = describeError(error, i18n.t('connectors.loadFailed'));
        toast.error(i18n.t('connectors.loadFailed'), {
          id: 'connectors-load',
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
  }, [page, pageSize, reloadNonce, search]);

  const statusItems = useMemo(
    () => [
      { value: STATUS_ALL, label: t('connectors.status.all') },
      { value: STATUS_ACTIVE, label: t('connectors.status.active') },
      { value: STATUS_DISABLED, label: t('connectors.status.disabled') }
    ],
    [t]
  );

  const formStatusItems = useMemo(
    () => [
      { value: STATUS_ACTIVE, label: t('connectors.status.active') },
      { value: STATUS_DISABLED, label: t('connectors.status.disabled') }
    ],
    [t]
  );

  const visibleRows = useMemo(
    () =>
      rows.filter((connector) => statusFilter === STATUS_ALL || connector.status === statusFilter),
    [rows, statusFilter]
  );

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    setEditing(null);
    setForm(emptyForm());
    setDialogOpen(true);
  }

  function openEdit(connector: Connector) {
    setEditing(connector);
    setForm(toForm(connector));
    setDialogOpen(true);
    if (!connector.id) {
      return;
    }
    setDetailLoading(true);
    fetchConnector(connector.id)
      .then((detail) => setForm(toForm(detail)))
      .catch((error) => {
        toast.error(describeError(error, t('connectors.detailFailed')), {
          id: 'connector-detail'
        });
      })
      .finally(() => setDetailLoading(false));
  }

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPage(1);
    setSearch(searchInput.trim());
  }

  function buildPayload(): Connector {
    const connName = form.connName.trim();
    if (!connName) {
      throw new Error(t('connectors.form.nameRequired'));
    }

    return {
      id: form.id,
      connName,
      providerUrl: form.providerUrl.trim() || undefined,
      principal: form.principal.trim() || undefined,
      credentials: form.credentials.trim() || undefined,
      filters: form.filters.trim() || undefined,
      scheduler: form.scheduler.trim() || undefined,
      justInTime: form.justInTime ? 1 : 0,
      status: form.status,
      description: form.description.trim() || undefined
    };
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving || detailLoading) {
      return;
    }

    let payload: Connector;
    try {
      payload = buildPayload();
    } catch (error) {
      toast.error(describeError(error, t('connectors.saveFailed')), { id: 'connector-save' });
      return;
    }

    setSaving(true);
    try {
      if (editing) {
        await updateConnector(payload);
        toast.success(t('connectors.updated'), { id: 'connector-save' });
      } else {
        await createConnector(payload);
        toast.success(t('connectors.created'), { id: 'connector-save' });
      }
      setDialogOpen(false);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('connectors.saveFailed')), { id: 'connector-save' });
    } finally {
      setSaving(false);
    }
  }

  async function confirmDelete() {
    if (!deleteTarget || deleting) {
      return;
    }
    setDeleting(true);
    try {
      await deleteConnectors(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('connectors.deleted'), { id: 'connector-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('connectors.deleteFailed')), { id: 'connector-delete' });
    } finally {
      setDeleting(false);
    }
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('connectors.title')}</h1>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {t('connectors.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={openCreate}>
            <PlusIcon className="size-3.5" />
            {t('connectors.create')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <div className="flex flex-wrap items-center gap-2 border-b p-3">
          <form onSubmit={handleSearch} className="flex flex-1 items-center gap-2">
            <Input
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
              placeholder={t('connectors.searchPlaceholder')}
              className="h-8 max-w-xs"
            />
            <Button type="submit" variant="outline" size="sm">
              <SearchIcon className="size-3.5" />
              {t('connectors.search')}
            </Button>
          </form>
          <Select
            value={statusFilter}
            onValueChange={(value) => {
              if (!value) {
                return;
              }
              setStatusFilter(String(value));
            }}
            items={statusItems}
          >
            <SelectTrigger size="sm" className="w-28">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {statusItems.map((item) => (
                <SelectItem key={item.value} value={item.value}>
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>

        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>{t('connectors.columns.name')}</TableHead>
              <TableHead>{t('connectors.columns.providerUrl')}</TableHead>
              <TableHead>{t('connectors.columns.principal')}</TableHead>
              <TableHead>{t('connectors.columns.justInTime')}</TableHead>
              <TableHead>{t('connectors.columns.scheduler')}</TableHead>
              <TableHead>{t('connectors.columns.status')}</TableHead>
              <TableHead>{t('connectors.columns.updated')}</TableHead>
              <TableHead className="text-right">{t('connectors.columns.actions')}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading ? (
              Array.from({ length: 5 }).map((_, index) => (
                <TableRow key={`skeleton-${index}`}>
                  <TableCell colSpan={8}>
                    <Skeleton className="h-5 w-full" />
                  </TableCell>
                </TableRow>
              ))
            ) : visibleRows.length === 0 ? (
              <TableRow>
                <TableCell colSpan={8} className="py-10 text-center text-sm text-muted-foreground">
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
                    t('connectors.empty')
                  )}
                </TableCell>
              </TableRow>
            ) : (
              visibleRows.map((connector) => (
                <TableRow key={connector.id}>
                  <TableCell>
                    <div className="min-w-0 max-w-xs">
                      <p className="truncate font-medium">{connector.connName || '—'}</p>
                      <p className="truncate text-xs text-muted-foreground">
                        {connector.description || '—'}
                      </p>
                    </div>
                  </TableCell>
                  <TableCell className="max-w-xs truncate font-mono text-xs text-muted-foreground">
                    {connector.providerUrl || '—'}
                  </TableCell>
                  <TableCell className="whitespace-nowrap font-mono text-xs">
                    {connector.principal || '—'}
                  </TableCell>
                  <TableCell>
                    <Badge
                      variant="outline"
                      className={
                        connector.justInTime === 1
                          ? 'border-transparent bg-sky-500/10 text-sky-600 dark:text-sky-400'
                          : 'border-transparent bg-muted text-muted-foreground'
                      }
                    >
                      {connector.justInTime === 1
                        ? t('connectors.justInTime.on')
                        : t('connectors.justInTime.off')}
                    </Badge>
                  </TableCell>
                  <TableCell className="whitespace-nowrap font-mono text-xs text-muted-foreground">
                    {connector.scheduler || '—'}
                  </TableCell>
                  <TableCell>
                    <Badge
                      variant="outline"
                      className={
                        connector.status === STATUS_ACTIVE
                          ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                          : 'border-transparent bg-muted text-muted-foreground'
                      }
                    >
                      {connector.status === STATUS_ACTIVE
                        ? t('connectors.status.active')
                        : t('connectors.status.disabled')}
                    </Badge>
                  </TableCell>
                  <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                    {formatDate(connector.modifiedDate, locale)}
                  </TableCell>
                  <TableCell>
                    <div className="flex justify-end gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('connectors.edit')}
                        onClick={() => openEdit(connector)}
                      >
                        <PencilIcon className="size-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('connectors.delete')}
                        className="text-destructive hover:text-destructive"
                        onClick={() => setDeleteTarget(connector)}
                      >
                        <Trash2Icon className="size-4" />
                      </Button>
                    </div>
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>

        <div className="flex flex-wrap items-center justify-between gap-3 border-t bg-muted/20 px-3 py-2">
          <p className="text-xs text-muted-foreground">
            {t('connectors.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">
              {t('connectors.pagination.pageSize')}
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
              {t('connectors.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('connectors.pagination.next')}
              <ChevronRightIcon className="size-3.5" />
            </Button>
          </div>
        </div>
      </Card>

      <Dialog
        open={dialogOpen}
        onOpenChange={(open) => {
          if (!saving) {
            setDialogOpen(open);
          }
        }}
      >
        <DialogContent className="flex max-h-[calc(100dvh-2rem)] flex-col gap-0 overflow-hidden p-0 sm:max-w-2xl">
          <DialogHeader className="border-b p-4 pr-12">
            <DialogTitle>
              {editing ? t('connectors.form.editTitle') : t('connectors.form.createTitle')}
            </DialogTitle>
            <DialogDescription>{t('connectors.form.description')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
            <div className="min-h-0 flex-1 space-y-6 overflow-y-auto overscroll-contain p-4">
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel htmlFor="connector-name">{t('connectors.form.name')}</FieldLabel>
                  <Input
                    id="connector-name"
                    value={form.connName}
                    onChange={(event) => setField('connName', event.target.value)}
                    required
                  />
                </Field>
                <Field>
                  <FieldLabel>{t('connectors.form.status')}</FieldLabel>
                  <Select
                    value={form.status}
                    onValueChange={(value) => {
                      if (value) {
                        setField('status', String(value));
                      }
                    }}
                    items={formStatusItems}
                  >
                    <SelectTrigger className="w-full">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {formStatusItems.map((item) => (
                        <SelectItem key={item.value} value={item.value}>
                          {item.label}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </Field>
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="connector-provider-url">
                    {t('connectors.form.providerUrl')}
                  </FieldLabel>
                  <Input
                    id="connector-provider-url"
                    value={form.providerUrl}
                    placeholder="https://hr.example.com/api"
                    onChange={(event) => setField('providerUrl', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="connector-principal">
                    {t('connectors.form.principal')}
                  </FieldLabel>
                  <Input
                    id="connector-principal"
                    value={form.principal}
                    autoComplete="off"
                    onChange={(event) => setField('principal', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="connector-credentials">
                    {t('connectors.form.credentials')}
                  </FieldLabel>
                  <Input
                    id="connector-credentials"
                    type="password"
                    value={form.credentials}
                    autoComplete="new-password"
                    disabled={detailLoading}
                    onChange={(event) => setField('credentials', event.target.value)}
                  />
                  <FieldDescription>{t('connectors.form.credentialsHint')}</FieldDescription>
                </Field>
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="connector-scheduler">
                    {t('connectors.form.scheduler')}
                  </FieldLabel>
                  <Input
                    id="connector-scheduler"
                    value={form.scheduler}
                    placeholder="0 0 1 * * ?"
                    className="font-mono"
                    onChange={(event) => setField('scheduler', event.target.value)}
                  />
                  <FieldDescription>{t('connectors.form.schedulerHint')}</FieldDescription>
                </Field>
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="connector-filters">
                    {t('connectors.form.filters')}
                  </FieldLabel>
                  <Textarea
                    id="connector-filters"
                    value={form.filters}
                    placeholder="status=ACTIVE"
                    className="font-mono"
                    onChange={(event) => setField('filters', event.target.value)}
                  />
                  <FieldDescription>{t('connectors.form.filtersHint')}</FieldDescription>
                </Field>
                <Field className="sm:col-span-2">
                  <div className="flex items-center gap-2">
                    <Checkbox
                      id="connector-just-in-time"
                      checked={form.justInTime}
                      onCheckedChange={(value) => setField('justInTime', value === true)}
                    />
                    <label htmlFor="connector-just-in-time" className="cursor-pointer text-sm">
                      {t('connectors.form.justInTime')}
                    </label>
                  </div>
                  <FieldDescription>{t('connectors.form.justInTimeHint')}</FieldDescription>
                </Field>
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="connector-description">
                    {t('connectors.form.note')}
                  </FieldLabel>
                  <Textarea
                    id="connector-description"
                    value={form.description}
                    onChange={(event) => setField('description', event.target.value)}
                  />
                </Field>
              </FieldGroup>
            </div>
            <DialogFooter className="mx-0 mb-0 rounded-none">
              <Button
                type="button"
                variant="outline"
                disabled={saving}
                onClick={() => setDialogOpen(false)}
              >
                {t('connectors.form.cancel')}
              </Button>
              <Button type="submit" disabled={saving || detailLoading}>
                {saving ? t('connectors.form.saving') : t('connectors.form.submit')}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <AlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => {
          if (!open && !deleting) {
            setDeleteTarget(null);
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t('connectors.deleteDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('connectors.deleteDialog.description', {
                name: deleteTarget?.connName ?? ''
              })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>
              {t('connectors.deleteDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={deleting}
              onClick={(event) => {
                event.preventDefault();
                void confirmDelete();
              }}
            >
              {t('connectors.deleteDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
