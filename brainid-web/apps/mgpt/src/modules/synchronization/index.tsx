import { useEffect, useMemo, useState, type FormEvent } from 'react';

import {
  ChevronLeftIcon,
  ChevronRightIcon,
  PencilIcon,
  PlayIcon,
  PlusIcon,
  RefreshCwIcon,
  SearchIcon,
  Trash2Icon
} from 'lucide-react';

import type { Synchronizer } from '@brainid/api-client';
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
  createSynchronizer,
  deleteSynchronizers,
  fetchSynchronizer,
  fetchSynchronizers,
  runSynchronizer,
  updateSynchronizer
} from '../../services/synchronizers';
import { describeError } from '../../utils/errors';

const PAGE_SIZES = [10, 20, 50];
const STATUS_ACTIVE = '1';
const STATUS_DISABLED = '0';
const STATUS_ALL = 'all';
const SOURCE_TYPE_ALL = 'all';

const SOURCE_TYPE_OPTIONS: ReadonlyArray<{ value: string; labelKey: string }> = [
  { value: 'LDAP', labelKey: 'synchronizers.sourceTypes.ldap' },
  { value: 'MSAD', labelKey: 'synchronizers.sourceTypes.msad' },
  { value: 'JDBC', labelKey: 'synchronizers.sourceTypes.jdbc' },
  { value: 'FEISHU', labelKey: 'synchronizers.sourceTypes.feishu' },
  { value: 'DINGTALK', labelKey: 'synchronizers.sourceTypes.dingtalk' },
  { value: 'WORKWEIXIN', labelKey: 'synchronizers.sourceTypes.workweixin' }
];

const SERVICE_OPTIONS: ReadonlyArray<{ value: string; labelKey: string }> = [
  { value: 'ldapSynchronizerService', labelKey: 'synchronizers.services.ldap' },
  {
    value: 'activeDirectorySynchronizerService',
    labelKey: 'synchronizers.services.activeDirectory'
  },
  { value: 'jdbcSynchronizerService', labelKey: 'synchronizers.services.jdbc' },
  { value: 'feishuSynchronizerService', labelKey: 'synchronizers.services.feishu' },
  { value: 'dingtalkSynchronizerService', labelKey: 'synchronizers.services.dingtalk' },
  { value: 'workweixinSynchronizerService', labelKey: 'synchronizers.services.workweixin' }
];

type FormState = {
  id?: string;
  name: string;
  sourceType: string;
  service: string;
  scheduler: string;
  status: string;
  description: string;
  providerUrl: string;
  driverClass: string;
  principal: string;
  credentials: string;
  msadDomain: string;
  sslSwitch: boolean;
  trustStore: string;
  trustStorePassword: string;
  userBasedn: string;
  userFilters: string;
  orgBasedn: string;
  orgFilters: string;
};

function emptyForm(): FormState {
  return {
    name: '',
    sourceType: 'LDAP',
    service: 'ldapSynchronizerService',
    scheduler: '',
    status: STATUS_ACTIVE,
    description: '',
    providerUrl: '',
    driverClass: '',
    principal: '',
    credentials: '',
    msadDomain: '',
    sslSwitch: false,
    trustStore: '',
    trustStorePassword: '',
    userBasedn: '',
    userFilters: '',
    orgBasedn: '',
    orgFilters: ''
  };
}

function toForm(synchronizer: Synchronizer): FormState {
  return {
    id: synchronizer.id,
    name: synchronizer.name ?? '',
    sourceType: synchronizer.sourceType ?? 'LDAP',
    service: synchronizer.service ?? '',
    scheduler: synchronizer.scheduler ?? '',
    status: synchronizer.status === STATUS_DISABLED ? STATUS_DISABLED : STATUS_ACTIVE,
    description: synchronizer.description ?? '',
    providerUrl: synchronizer.providerUrl ?? '',
    driverClass: synchronizer.driverClass ?? '',
    principal: synchronizer.principal ?? '',
    credentials: synchronizer.credentials ?? '',
    msadDomain: synchronizer.msadDomain ?? '',
    sslSwitch: synchronizer.sslSwitch === '1',
    trustStore: synchronizer.trustStore ?? '',
    trustStorePassword: synchronizer.trustStorePassword ?? '',
    userBasedn: synchronizer.userBasedn ?? '',
    userFilters: synchronizer.userFilters ?? '',
    orgBasedn: synchronizer.orgBasedn ?? '',
    orgFilters: synchronizer.orgFilters ?? ''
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

export function SynchronizationPage() {
  const { t, locale } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [rows, setRows] = useState<Synchronizer[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [sourceTypeFilter, setSourceTypeFilter] = useState(SOURCE_TYPE_ALL);
  const [statusFilter, setStatusFilter] = useState(STATUS_ALL);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<Synchronizer | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<Synchronizer | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [runTarget, setRunTarget] = useState<Synchronizer | null>(null);
  const [running, setRunning] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchSynchronizers({
      pageNumber: page,
      pageSize,
      name: search || undefined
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
        const message = describeError(error, i18n.t('synchronizers.loadFailed'));
        toast.error(i18n.t('synchronizers.loadFailed'), {
          id: 'synchronizers-load',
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

  const sourceTypeItems = useMemo(
    () => [
      { value: SOURCE_TYPE_ALL, label: t('synchronizers.sourceTypes.all') },
      ...SOURCE_TYPE_OPTIONS.map((item) => ({ value: item.value, label: t(item.labelKey) }))
    ],
    [t]
  );

  const statusItems = useMemo(
    () => [
      { value: STATUS_ALL, label: t('synchronizers.status.all') },
      { value: STATUS_ACTIVE, label: t('synchronizers.status.active') },
      { value: STATUS_DISABLED, label: t('synchronizers.status.disabled') }
    ],
    [t]
  );

  const formStatusItems = useMemo(
    () => [
      { value: STATUS_ACTIVE, label: t('synchronizers.status.active') },
      { value: STATUS_DISABLED, label: t('synchronizers.status.disabled') }
    ],
    [t]
  );

  const formSourceTypeItems = useMemo(() => {
    const items = SOURCE_TYPE_OPTIONS.map((item) => ({
      value: item.value,
      label: t(item.labelKey)
    }));
    if (form.sourceType && !items.some((item) => item.value === form.sourceType)) {
      items.push({ value: form.sourceType, label: form.sourceType });
    }
    return items;
  }, [form.sourceType, t]);

  const formServiceItems = useMemo(() => {
    const items = SERVICE_OPTIONS.map((item) => ({
      value: item.value,
      label: t(item.labelKey)
    }));
    if (form.service && !items.some((item) => item.value === form.service)) {
      items.push({ value: form.service, label: form.service });
    }
    return items;
  }, [form.service, t]);

  const visibleRows = useMemo(
    () =>
      rows.filter((synchronizer) => {
        if (sourceTypeFilter !== SOURCE_TYPE_ALL && synchronizer.sourceType !== sourceTypeFilter) {
          return false;
        }
        if (statusFilter !== STATUS_ALL && synchronizer.status !== statusFilter) {
          return false;
        }
        return true;
      }),
    [rows, sourceTypeFilter, statusFilter]
  );

  function sourceTypeLabel(value: string | undefined): string {
    if (!value) {
      return '—';
    }
    return sourceTypeItems.find((item) => item.value === value)?.label ?? value;
  }

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    setEditing(null);
    setForm(emptyForm());
    setDialogOpen(true);
  }

  function openEdit(synchronizer: Synchronizer) {
    setEditing(synchronizer);
    setForm(toForm(synchronizer));
    setDialogOpen(true);
    if (!synchronizer.id) {
      return;
    }
    setDetailLoading(true);
    fetchSynchronizer(synchronizer.id)
      .then((detail) => setForm(toForm(detail)))
      .catch((error) => {
        toast.error(describeError(error, t('synchronizers.detailFailed')), {
          id: 'synchronizer-detail'
        });
      })
      .finally(() => setDetailLoading(false));
  }

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPage(1);
    setSearch(searchInput.trim());
  }

  function buildPayload(): Synchronizer {
    const name = form.name.trim();
    if (!name) {
      throw new Error(t('synchronizers.form.nameRequired'));
    }
    const service = form.service.trim();
    if (!service) {
      throw new Error(t('synchronizers.form.serviceRequired'));
    }

    return {
      id: form.id,
      name,
      sourceType: form.sourceType || undefined,
      service,
      scheduler: form.scheduler.trim() || undefined,
      status: form.status,
      description: form.description.trim() || undefined,
      providerUrl: form.providerUrl.trim() || undefined,
      driverClass: form.driverClass.trim() || undefined,
      principal: form.principal.trim() || undefined,
      credentials: form.credentials.trim() || undefined,
      msadDomain: form.msadDomain.trim() || undefined,
      sslSwitch: form.sslSwitch ? '1' : '0',
      trustStore: form.trustStore.trim() || undefined,
      trustStorePassword: form.trustStorePassword.trim() || undefined,
      userBasedn: form.userBasedn.trim() || undefined,
      userFilters: form.userFilters.trim() || undefined,
      orgBasedn: form.orgBasedn.trim() || undefined,
      orgFilters: form.orgFilters.trim() || undefined
    };
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving || detailLoading) {
      return;
    }

    let payload: Synchronizer;
    try {
      payload = buildPayload();
    } catch (error) {
      toast.error(describeError(error, t('synchronizers.saveFailed')), {
        id: 'synchronizer-save'
      });
      return;
    }

    setSaving(true);
    try {
      if (editing) {
        await updateSynchronizer(payload);
        toast.success(t('synchronizers.updated'), { id: 'synchronizer-save' });
      } else {
        await createSynchronizer(payload);
        toast.success(t('synchronizers.created'), { id: 'synchronizer-save' });
      }
      setDialogOpen(false);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('synchronizers.saveFailed')), {
        id: 'synchronizer-save'
      });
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
      await deleteSynchronizers(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('synchronizers.deleted'), { id: 'synchronizer-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('synchronizers.deleteFailed')), {
        id: 'synchronizer-delete'
      });
    } finally {
      setDeleting(false);
    }
  }

  async function confirmRun() {
    if (!runTarget?.id || running) {
      return;
    }
    setRunning(true);
    try {
      await runSynchronizer(runTarget.id);
      toast.success(t('synchronizers.runStarted'), { id: 'synchronizer-run' });
      setRunTarget(null);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('synchronizers.runFailed')), {
        id: 'synchronizer-run'
      });
    } finally {
      setRunning(false);
    }
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('synchronizers.title')}</h1>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {t('synchronizers.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={openCreate}>
            <PlusIcon className="size-3.5" />
            {t('synchronizers.create')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <div className="flex flex-wrap items-center gap-2 border-b p-3">
          <form onSubmit={handleSearch} className="flex flex-1 items-center gap-2">
            <Input
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
              placeholder={t('synchronizers.searchPlaceholder')}
              className="h-8 max-w-xs"
            />
            <Button type="submit" variant="outline" size="sm">
              <SearchIcon className="size-3.5" />
              {t('synchronizers.search')}
            </Button>
          </form>
          <Select
            value={sourceTypeFilter}
            onValueChange={(value) => {
              if (!value) {
                return;
              }
              setSourceTypeFilter(String(value));
            }}
            items={sourceTypeItems}
          >
            <SelectTrigger size="sm" className="w-40">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {sourceTypeItems.map((item) => (
                <SelectItem key={item.value} value={item.value}>
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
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
              <TableHead>{t('synchronizers.columns.name')}</TableHead>
              <TableHead>{t('synchronizers.columns.sourceType')}</TableHead>
              <TableHead>{t('synchronizers.columns.service')}</TableHead>
              <TableHead>{t('synchronizers.columns.scheduler')}</TableHead>
              <TableHead>{t('synchronizers.columns.status')}</TableHead>
              <TableHead>{t('synchronizers.columns.updated')}</TableHead>
              <TableHead className="text-right">{t('synchronizers.columns.actions')}</TableHead>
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
            ) : visibleRows.length === 0 ? (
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
                    t('synchronizers.empty')
                  )}
                </TableCell>
              </TableRow>
            ) : (
              visibleRows.map((synchronizer) => (
                <TableRow key={synchronizer.id}>
                  <TableCell>
                    <div className="min-w-0 max-w-xs">
                      <p className="truncate font-medium">{synchronizer.name || '—'}</p>
                      <p className="truncate text-xs text-muted-foreground">
                        {synchronizer.description || '—'}
                      </p>
                    </div>
                  </TableCell>
                  <TableCell>
                    <Badge variant="outline" className="font-normal">
                      {sourceTypeLabel(synchronizer.sourceType)}
                    </Badge>
                  </TableCell>
                  <TableCell className="font-mono text-xs">{synchronizer.service || '—'}</TableCell>
                  <TableCell className="whitespace-nowrap font-mono text-xs text-muted-foreground">
                    {synchronizer.scheduler || '—'}
                  </TableCell>
                  <TableCell>
                    <Badge
                      variant="outline"
                      className={
                        synchronizer.status === STATUS_ACTIVE
                          ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                          : 'border-transparent bg-muted text-muted-foreground'
                      }
                    >
                      {synchronizer.status === STATUS_ACTIVE
                        ? t('synchronizers.status.active')
                        : t('synchronizers.status.disabled')}
                    </Badge>
                  </TableCell>
                  <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                    {formatDate(synchronizer.modifiedDate, locale)}
                  </TableCell>
                  <TableCell>
                    <div className="flex justify-end gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('synchronizers.run')}
                        disabled={synchronizer.status !== STATUS_ACTIVE}
                        onClick={() => setRunTarget(synchronizer)}
                      >
                        <PlayIcon className="size-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('synchronizers.edit')}
                        onClick={() => openEdit(synchronizer)}
                      >
                        <PencilIcon className="size-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('synchronizers.delete')}
                        className="text-destructive hover:text-destructive"
                        onClick={() => setDeleteTarget(synchronizer)}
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
            {t('synchronizers.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">
              {t('synchronizers.pagination.pageSize')}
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
              {t('synchronizers.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('synchronizers.pagination.next')}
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
        <DialogContent className="flex max-h-[calc(100dvh-2rem)] flex-col gap-0 overflow-hidden p-0 sm:max-w-3xl">
          <DialogHeader className="border-b p-4 pr-12">
            <DialogTitle>
              {editing ? t('synchronizers.form.editTitle') : t('synchronizers.form.createTitle')}
            </DialogTitle>
            <DialogDescription>{t('synchronizers.form.description')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
            <div className="min-h-0 flex-1 space-y-6 overflow-y-auto overscroll-contain p-4">
              <section className="space-y-3">
                <h3 className="font-heading text-sm font-semibold">
                  {t('synchronizers.form.sectionBasic')}
                </h3>
                <FieldGroup className="grid gap-4 sm:grid-cols-2">
                  <Field>
                    <FieldLabel htmlFor="synchronizer-name">
                      {t('synchronizers.form.name')}
                    </FieldLabel>
                    <Input
                      id="synchronizer-name"
                      value={form.name}
                      onChange={(event) => setField('name', event.target.value)}
                      required
                    />
                  </Field>
                  <Field>
                    <FieldLabel>{t('synchronizers.form.sourceType')}</FieldLabel>
                    <Select
                      value={form.sourceType}
                      onValueChange={(value) => {
                        if (value) {
                          setField('sourceType', String(value));
                        }
                      }}
                      items={formSourceTypeItems}
                    >
                      <SelectTrigger className="w-full">
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        {formSourceTypeItems.map((item) => (
                          <SelectItem key={item.value} value={item.value}>
                            {item.label}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </Field>
                  <Field>
                    <FieldLabel>{t('synchronizers.form.service')}</FieldLabel>
                    <Select
                      value={form.service}
                      onValueChange={(value) => {
                        if (value) {
                          setField('service', String(value));
                        }
                      }}
                      items={formServiceItems}
                    >
                      <SelectTrigger className="w-full">
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        {formServiceItems.map((item) => (
                          <SelectItem key={item.value} value={item.value}>
                            {item.label}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                    <FieldDescription>{t('synchronizers.form.serviceHint')}</FieldDescription>
                  </Field>
                  <Field>
                    <FieldLabel>{t('synchronizers.form.status')}</FieldLabel>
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
                    <FieldLabel htmlFor="synchronizer-scheduler">
                      {t('synchronizers.form.scheduler')}
                    </FieldLabel>
                    <Input
                      id="synchronizer-scheduler"
                      value={form.scheduler}
                      placeholder="0 0 2 * * ?"
                      className="font-mono"
                      onChange={(event) => setField('scheduler', event.target.value)}
                    />
                    <FieldDescription>{t('synchronizers.form.schedulerHint')}</FieldDescription>
                  </Field>
                  <Field className="sm:col-span-2">
                    <FieldLabel htmlFor="synchronizer-description">
                      {t('synchronizers.form.note')}
                    </FieldLabel>
                    <Textarea
                      id="synchronizer-description"
                      value={form.description}
                      onChange={(event) => setField('description', event.target.value)}
                    />
                  </Field>
                </FieldGroup>
              </section>

              <section className="space-y-3">
                <h3 className="font-heading text-sm font-semibold">
                  {t('synchronizers.form.sectionConnection')}
                </h3>
                <FieldGroup className="grid gap-4 sm:grid-cols-2">
                  <Field>
                    <FieldLabel htmlFor="synchronizer-provider-url">
                      {t('synchronizers.form.providerUrl')}
                    </FieldLabel>
                    <Input
                      id="synchronizer-provider-url"
                      value={form.providerUrl}
                      placeholder="ldap://ldap.example.com:389"
                      onChange={(event) => setField('providerUrl', event.target.value)}
                    />
                  </Field>
                  <Field>
                    <FieldLabel htmlFor="synchronizer-driver-class">
                      {t('synchronizers.form.driverClass')}
                    </FieldLabel>
                    <Input
                      id="synchronizer-driver-class"
                      value={form.driverClass}
                      placeholder="com.mysql.cj.jdbc.Driver"
                      className="font-mono"
                      onChange={(event) => setField('driverClass', event.target.value)}
                    />
                  </Field>
                  <Field>
                    <FieldLabel htmlFor="synchronizer-principal">
                      {t('synchronizers.form.principal')}
                    </FieldLabel>
                    <Input
                      id="synchronizer-principal"
                      value={form.principal}
                      autoComplete="off"
                      onChange={(event) => setField('principal', event.target.value)}
                    />
                  </Field>
                  <Field>
                    <FieldLabel htmlFor="synchronizer-credentials">
                      {t('synchronizers.form.credentials')}
                    </FieldLabel>
                    <Input
                      id="synchronizer-credentials"
                      type="password"
                      value={form.credentials}
                      autoComplete="new-password"
                      disabled={detailLoading}
                      onChange={(event) => setField('credentials', event.target.value)}
                    />
                    <FieldDescription>{t('synchronizers.form.credentialsHint')}</FieldDescription>
                  </Field>
                  <Field>
                    <FieldLabel htmlFor="synchronizer-msad-domain">
                      {t('synchronizers.form.msadDomain')}
                    </FieldLabel>
                    <Input
                      id="synchronizer-msad-domain"
                      value={form.msadDomain}
                      placeholder={t('synchronizers.form.msadDomainPlaceholder')}
                      onChange={(event) => setField('msadDomain', event.target.value)}
                    />
                  </Field>
                  <Field>
                    <FieldLabel htmlFor="synchronizer-trust-store">
                      {t('synchronizers.form.trustStore')}
                    </FieldLabel>
                    <Input
                      id="synchronizer-trust-store"
                      value={form.trustStore}
                      placeholder="/etc/brainid/truststore.jks"
                      className="font-mono"
                      onChange={(event) => setField('trustStore', event.target.value)}
                    />
                  </Field>
                  <Field>
                    <FieldLabel htmlFor="synchronizer-trust-store-password">
                      {t('synchronizers.form.trustStorePassword')}
                    </FieldLabel>
                    <Input
                      id="synchronizer-trust-store-password"
                      type="password"
                      value={form.trustStorePassword}
                      autoComplete="new-password"
                      onChange={(event) => setField('trustStorePassword', event.target.value)}
                    />
                  </Field>
                  <Field>
                    <div className="flex h-9 items-center gap-2">
                      <Checkbox
                        id="synchronizer-ssl-switch"
                        checked={form.sslSwitch}
                        onCheckedChange={(value) => setField('sslSwitch', value === true)}
                      />
                      <label htmlFor="synchronizer-ssl-switch" className="cursor-pointer text-sm">
                        {t('synchronizers.form.sslSwitch')}
                      </label>
                    </div>
                    <FieldDescription>{t('synchronizers.form.sslHint')}</FieldDescription>
                  </Field>
                </FieldGroup>
              </section>

              <section className="space-y-3">
                <h3 className="font-heading text-sm font-semibold">
                  {t('synchronizers.form.sectionRules')}
                </h3>
                <FieldGroup className="grid gap-4 sm:grid-cols-2">
                  <Field>
                    <FieldLabel htmlFor="synchronizer-user-basedn">
                      {t('synchronizers.form.userBasedn')}
                    </FieldLabel>
                    <Input
                      id="synchronizer-user-basedn"
                      value={form.userBasedn}
                      placeholder="ou=users,dc=example,dc=com"
                      className="font-mono"
                      onChange={(event) => setField('userBasedn', event.target.value)}
                    />
                  </Field>
                  <Field>
                    <FieldLabel htmlFor="synchronizer-user-filters">
                      {t('synchronizers.form.userFilters')}
                    </FieldLabel>
                    <Input
                      id="synchronizer-user-filters"
                      value={form.userFilters}
                      placeholder="(objectClass=person)"
                      className="font-mono"
                      onChange={(event) => setField('userFilters', event.target.value)}
                    />
                  </Field>
                  <Field>
                    <FieldLabel htmlFor="synchronizer-org-basedn">
                      {t('synchronizers.form.orgBasedn')}
                    </FieldLabel>
                    <Input
                      id="synchronizer-org-basedn"
                      value={form.orgBasedn}
                      placeholder="ou=groups,dc=example,dc=com"
                      className="font-mono"
                      onChange={(event) => setField('orgBasedn', event.target.value)}
                    />
                  </Field>
                  <Field>
                    <FieldLabel htmlFor="synchronizer-org-filters">
                      {t('synchronizers.form.orgFilters')}
                    </FieldLabel>
                    <Input
                      id="synchronizer-org-filters"
                      value={form.orgFilters}
                      placeholder="(objectClass=groupOfNames)"
                      className="font-mono"
                      onChange={(event) => setField('orgFilters', event.target.value)}
                    />
                  </Field>
                </FieldGroup>
              </section>
            </div>
            <DialogFooter className="mx-0 mb-0 rounded-none">
              <Button
                type="button"
                variant="outline"
                disabled={saving}
                onClick={() => setDialogOpen(false)}
              >
                {t('synchronizers.form.cancel')}
              </Button>
              <Button type="submit" disabled={saving || detailLoading}>
                {saving ? t('synchronizers.form.saving') : t('synchronizers.form.submit')}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <AlertDialog
        open={Boolean(runTarget)}
        onOpenChange={(open) => {
          if (!open && !running) {
            setRunTarget(null);
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t('synchronizers.runDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('synchronizers.runDialog.description', {
                name: runTarget?.name ?? ''
              })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={running}>
              {t('synchronizers.runDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={running}
              onClick={(event) => {
                event.preventDefault();
                void confirmRun();
              }}
            >
              {running
                ? t('synchronizers.runDialog.running')
                : t('synchronizers.runDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>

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
            <AlertDialogTitle>{t('synchronizers.deleteDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('synchronizers.deleteDialog.description', {
                name: deleteTarget?.name ?? ''
              })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>
              {t('synchronizers.deleteDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={deleting}
              onClick={(event) => {
                event.preventDefault();
                void confirmDelete();
              }}
            >
              {t('synchronizers.deleteDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
