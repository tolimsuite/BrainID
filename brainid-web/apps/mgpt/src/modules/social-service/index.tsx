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

import type { SocialProvider } from '@brainid/api-client';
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
  toast
} from '@brainid/share-ui';

import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { i18n, useI18n } from '../../i18n';
import {
  createSocialProvider,
  deleteSocialProviders,
  fetchSocialProvider,
  fetchSocialProviders,
  updateSocialProvider
} from '../../services/social-providers';
import { describeError } from '../../utils/errors';

const PAGE_SIZES = [10, 20, 50];
const STATUS_ACTIVE = 1;
const STATUS_DISABLED = 0;
const STATUS_ALL = 'all';
const PROVIDER_ALL = 'all';

const PROVIDER_OPTIONS: ReadonlyArray<{ value: string; labelKey: string }> = [
  { value: 'wecom', labelKey: 'socialServices.providers.wecom' },
  { value: 'feishu', labelKey: 'socialServices.providers.feishu' },
  { value: 'dingtalk', labelKey: 'socialServices.providers.dingtalk' },
  { value: 'wechatopen', labelKey: 'socialServices.providers.wechatOpen' }
];

type FormState = {
  id?: string;
  provider: string;
  providerName: string;
  icon: string;
  clientId: string;
  clientSecret: string;
  agentId: string;
  display: boolean;
  scanCode: boolean;
  sortIndex: string;
  status: string;
};

function emptyForm(): FormState {
  return {
    provider: 'wecom',
    providerName: '',
    icon: '',
    clientId: '',
    clientSecret: '',
    agentId: '',
    display: true,
    scanCode: false,
    sortIndex: '1',
    status: String(STATUS_ACTIVE)
  };
}

function toForm(provider: SocialProvider): FormState {
  return {
    id: provider.id,
    provider: provider.provider ?? 'wecom',
    providerName: provider.providerName ?? '',
    icon: provider.icon ?? '',
    clientId: provider.clientId ?? '',
    clientSecret: provider.clientSecret ?? '',
    agentId: provider.agentId ?? '',
    display: provider.display === 'true',
    scanCode: provider.scanCode === 'true',
    sortIndex: String(provider.sortIndex ?? 1),
    status: String(provider.status === STATUS_DISABLED ? STATUS_DISABLED : STATUS_ACTIVE)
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

export function SocialServicePage() {
  const { t, locale } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [rows, setRows] = useState<SocialProvider[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [providerFilter, setProviderFilter] = useState(PROVIDER_ALL);
  const [statusFilter, setStatusFilter] = useState(STATUS_ALL);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<SocialProvider | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<SocialProvider | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchSocialProviders({
      pageNumber: page,
      pageSize,
      providerName: search || undefined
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
        const message = describeError(error, i18n.t('socialServices.loadFailed'));
        toast.error(i18n.t('socialServices.loadFailed'), {
          id: 'social-services-load',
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

  const providerItems = useMemo(
    () => [
      { value: PROVIDER_ALL, label: t('socialServices.providers.all') },
      ...PROVIDER_OPTIONS.map((item) => ({ value: item.value, label: t(item.labelKey) }))
    ],
    [t]
  );

  const formProviderItems = useMemo(() => {
    const items = PROVIDER_OPTIONS.map((item) => ({
      value: item.value,
      label: t(item.labelKey)
    }));
    if (form.provider && !items.some((item) => item.value === form.provider)) {
      items.push({ value: form.provider, label: form.provider });
    }
    return items;
  }, [form.provider, t]);

  const statusItems = useMemo(
    () => [
      { value: STATUS_ALL, label: t('socialServices.status.all') },
      { value: String(STATUS_ACTIVE), label: t('socialServices.status.active') },
      { value: String(STATUS_DISABLED), label: t('socialServices.status.disabled') }
    ],
    [t]
  );

  const formStatusItems = useMemo(
    () => [
      { value: String(STATUS_ACTIVE), label: t('socialServices.status.active') },
      { value: String(STATUS_DISABLED), label: t('socialServices.status.disabled') }
    ],
    [t]
  );

  const visibleRows = useMemo(
    () =>
      rows.filter((provider) => {
        if (providerFilter !== PROVIDER_ALL && provider.provider !== providerFilter) {
          return false;
        }
        if (statusFilter !== STATUS_ALL && provider.status !== Number(statusFilter)) {
          return false;
        }
        return true;
      }),
    [rows, providerFilter, statusFilter]
  );

  function providerLabel(value: string | undefined): string {
    if (!value) {
      return '—';
    }
    return providerItems.find((item) => item.value === value)?.label ?? value;
  }

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    setEditing(null);
    setForm(emptyForm());
    setDialogOpen(true);
  }

  function openEdit(provider: SocialProvider) {
    setEditing(provider);
    setForm(toForm(provider));
    setDialogOpen(true);
    if (!provider.id) {
      return;
    }
    setDetailLoading(true);
    fetchSocialProvider(provider.id)
      .then((detail) => setForm(toForm(detail)))
      .catch((error) => {
        toast.error(describeError(error, t('socialServices.detailFailed')), {
          id: 'social-provider-detail'
        });
      })
      .finally(() => setDetailLoading(false));
  }

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPage(1);
    setSearch(searchInput.trim());
  }

  function buildPayload(): SocialProvider {
    const providerName = form.providerName.trim();
    if (!providerName) {
      throw new Error(t('socialServices.form.providerNameRequired'));
    }
    const clientId = form.clientId.trim();
    if (!clientId) {
      throw new Error(t('socialServices.form.clientIdRequired'));
    }
    const clientSecret = form.clientSecret.trim();
    if (!editing && !clientSecret) {
      throw new Error(t('socialServices.form.clientSecretRequired'));
    }
    const sortIndex = Number(form.sortIndex);

    return {
      id: form.id,
      provider: form.provider,
      providerName,
      icon: form.icon.trim() || undefined,
      clientId,
      clientSecret: clientSecret || undefined,
      agentId: form.agentId.trim() || undefined,
      display: form.display ? 'true' : 'false',
      scanCode: form.scanCode ? 'true' : 'false',
      sortIndex: Number.isFinite(sortIndex) ? sortIndex : 1,
      status: Number(form.status)
    };
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving || detailLoading) {
      return;
    }

    let payload: SocialProvider;
    try {
      payload = buildPayload();
    } catch (error) {
      toast.error(describeError(error, t('socialServices.saveFailed')), {
        id: 'social-provider-save'
      });
      return;
    }

    setSaving(true);
    try {
      if (editing) {
        await updateSocialProvider(payload);
        toast.success(t('socialServices.updated'), { id: 'social-provider-save' });
      } else {
        await createSocialProvider(payload);
        toast.success(t('socialServices.created'), { id: 'social-provider-save' });
      }
      setDialogOpen(false);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('socialServices.saveFailed')), {
        id: 'social-provider-save'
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
      await deleteSocialProviders(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('socialServices.deleted'), { id: 'social-provider-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('socialServices.deleteFailed')), {
        id: 'social-provider-delete'
      });
    } finally {
      setDeleting(false);
    }
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('socialServices.title')}</h1>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {t('socialServices.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={openCreate}>
            <PlusIcon className="size-3.5" />
            {t('socialServices.create')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <div className="flex flex-wrap items-center gap-2 border-b p-3">
          <form onSubmit={handleSearch} className="flex flex-1 items-center gap-2">
            <Input
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
              placeholder={t('socialServices.searchPlaceholder')}
              className="h-8 max-w-xs"
            />
            <Button type="submit" variant="outline" size="sm">
              <SearchIcon className="size-3.5" />
              {t('socialServices.search')}
            </Button>
          </form>
          <Select
            value={providerFilter}
            onValueChange={(value) => {
              if (!value) {
                return;
              }
              setProviderFilter(String(value));
            }}
            items={providerItems}
          >
            <SelectTrigger size="sm" className="w-36">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {providerItems.map((item) => (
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
              <TableHead>{t('socialServices.columns.service')}</TableHead>
              <TableHead>{t('socialServices.columns.clientId')}</TableHead>
              <TableHead>{t('socialServices.columns.display')}</TableHead>
              <TableHead>{t('socialServices.columns.scanCode')}</TableHead>
              <TableHead>{t('socialServices.columns.status')}</TableHead>
              <TableHead>{t('socialServices.columns.sort')}</TableHead>
              <TableHead>{t('socialServices.columns.updated')}</TableHead>
              <TableHead className="text-right">{t('socialServices.columns.actions')}</TableHead>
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
                    t('socialServices.empty')
                  )}
                </TableCell>
              </TableRow>
            ) : (
              visibleRows.map((provider) => (
                <TableRow key={provider.id}>
                  <TableCell>
                    <div className="min-w-0 max-w-xs">
                      <p className="truncate font-medium">{provider.providerName || '—'}</p>
                      <p className="truncate font-mono text-xs text-muted-foreground">
                        {providerLabel(provider.provider)}
                      </p>
                    </div>
                  </TableCell>
                  <TableCell className="max-w-xs truncate font-mono text-xs text-muted-foreground">
                    {provider.clientId || '—'}
                  </TableCell>
                  <TableCell>
                    <Badge
                      variant="outline"
                      className={
                        provider.display === 'true'
                          ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                          : 'border-transparent bg-muted text-muted-foreground'
                      }
                    >
                      {provider.display === 'true'
                        ? t('socialServices.display.shown')
                        : t('socialServices.display.hidden')}
                    </Badge>
                  </TableCell>
                  <TableCell>
                    {provider.scanCode === 'true' ? (
                      <Badge
                        variant="outline"
                        className="border-transparent bg-sky-500/10 text-sky-600 dark:text-sky-400"
                      >
                        {t('socialServices.scanCode.on')}
                      </Badge>
                    ) : (
                      <span className="text-xs text-muted-foreground">—</span>
                    )}
                  </TableCell>
                  <TableCell>
                    <Badge
                      variant="outline"
                      className={
                        provider.status === STATUS_ACTIVE
                          ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                          : 'border-transparent bg-muted text-muted-foreground'
                      }
                    >
                      {provider.status === STATUS_ACTIVE
                        ? t('socialServices.status.active')
                        : t('socialServices.status.disabled')}
                    </Badge>
                  </TableCell>
                  <TableCell className="text-sm text-muted-foreground">
                    {provider.sortIndex ?? '—'}
                  </TableCell>
                  <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                    {formatDate(provider.modifiedDate, locale)}
                  </TableCell>
                  <TableCell>
                    <div className="flex justify-end gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('socialServices.edit')}
                        onClick={() => openEdit(provider)}
                      >
                        <PencilIcon className="size-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('socialServices.delete')}
                        className="text-destructive hover:text-destructive"
                        onClick={() => setDeleteTarget(provider)}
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
            {t('socialServices.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">
              {t('socialServices.pagination.pageSize')}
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
              {t('socialServices.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('socialServices.pagination.next')}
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
              {editing ? t('socialServices.form.editTitle') : t('socialServices.form.createTitle')}
            </DialogTitle>
            <DialogDescription>{t('socialServices.form.description')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
            <div className="min-h-0 flex-1 space-y-6 overflow-y-auto overscroll-contain p-4">
              <section className="space-y-3">
                <h3 className="font-heading text-sm font-semibold">
                  {t('socialServices.form.sectionBasic')}
                </h3>
                <FieldGroup className="grid gap-4 sm:grid-cols-2">
                  <Field>
                    <FieldLabel>{t('socialServices.form.provider')}</FieldLabel>
                    <Select
                      value={form.provider}
                      onValueChange={(value) => {
                        if (value) {
                          setField('provider', String(value));
                        }
                      }}
                      items={formProviderItems}
                    >
                      <SelectTrigger className="w-full">
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        {formProviderItems.map((item) => (
                          <SelectItem key={item.value} value={item.value}>
                            {item.label}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </Field>
                  <Field>
                    <FieldLabel htmlFor="social-provider-name">
                      {t('socialServices.form.providerName')}
                    </FieldLabel>
                    <Input
                      id="social-provider-name"
                      value={form.providerName}
                      onChange={(event) => setField('providerName', event.target.value)}
                      required
                    />
                  </Field>
                  <Field className="sm:col-span-2">
                    <FieldLabel htmlFor="social-provider-icon">
                      {t('socialServices.form.icon')}
                    </FieldLabel>
                    <Input
                      id="social-provider-icon"
                      value={form.icon}
                      placeholder="https://static.example.com/wecom.svg"
                      onChange={(event) => setField('icon', event.target.value)}
                    />
                    <FieldDescription>{t('socialServices.form.iconHint')}</FieldDescription>
                  </Field>
                </FieldGroup>
              </section>

              <section className="space-y-3">
                <h3 className="font-heading text-sm font-semibold">
                  {t('socialServices.form.sectionCredential')}
                </h3>
                <FieldGroup className="grid gap-4 sm:grid-cols-2">
                  <Field>
                    <FieldLabel htmlFor="social-provider-client-id">
                      {t('socialServices.form.clientId')}
                    </FieldLabel>
                    <Input
                      id="social-provider-client-id"
                      value={form.clientId}
                      autoComplete="off"
                      className="font-mono"
                      onChange={(event) => setField('clientId', event.target.value)}
                      required
                    />
                  </Field>
                  <Field>
                    <FieldLabel htmlFor="social-provider-client-secret">
                      {t('socialServices.form.clientSecret')}
                    </FieldLabel>
                    <Input
                      id="social-provider-client-secret"
                      type="password"
                      value={form.clientSecret}
                      autoComplete="new-password"
                      disabled={detailLoading}
                      onChange={(event) => setField('clientSecret', event.target.value)}
                    />
                    <FieldDescription>{t('socialServices.form.clientSecretHint')}</FieldDescription>
                  </Field>
                  <Field className="sm:col-span-2">
                    <FieldLabel htmlFor="social-provider-agent-id">
                      {t('socialServices.form.agentId')}
                    </FieldLabel>
                    <Input
                      id="social-provider-agent-id"
                      value={form.agentId}
                      className="font-mono"
                      onChange={(event) => setField('agentId', event.target.value)}
                    />
                    <FieldDescription>{t('socialServices.form.agentIdHint')}</FieldDescription>
                  </Field>
                </FieldGroup>
              </section>

              <section className="space-y-3">
                <h3 className="font-heading text-sm font-semibold">
                  {t('socialServices.form.sectionPolicy')}
                </h3>
                <FieldGroup className="grid gap-4 sm:grid-cols-2">
                  <Field>
                    <FieldLabel htmlFor="social-provider-sort">
                      {t('socialServices.form.sortIndex')}
                    </FieldLabel>
                    <Input
                      id="social-provider-sort"
                      type="number"
                      min={0}
                      value={form.sortIndex}
                      onChange={(event) => setField('sortIndex', event.target.value)}
                    />
                    <FieldDescription>{t('socialServices.form.sortIndexHint')}</FieldDescription>
                  </Field>
                  <Field>
                    <FieldLabel>{t('socialServices.form.status')}</FieldLabel>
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
                  <Field>
                    <div className="flex h-9 items-center gap-2">
                      <Checkbox
                        id="social-provider-display"
                        checked={form.display}
                        onCheckedChange={(value) => setField('display', value === true)}
                      />
                      <label htmlFor="social-provider-display" className="cursor-pointer text-sm">
                        {t('socialServices.form.display')}
                      </label>
                    </div>
                    <FieldDescription>{t('socialServices.form.displayHint')}</FieldDescription>
                  </Field>
                  <Field>
                    <div className="flex h-9 items-center gap-2">
                      <Checkbox
                        id="social-provider-scan"
                        checked={form.scanCode}
                        onCheckedChange={(value) => setField('scanCode', value === true)}
                      />
                      <label htmlFor="social-provider-scan" className="cursor-pointer text-sm">
                        {t('socialServices.form.scanCode')}
                      </label>
                    </div>
                    <FieldDescription>{t('socialServices.form.scanCodeHint')}</FieldDescription>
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
                {t('socialServices.form.cancel')}
              </Button>
              <Button type="submit" disabled={saving || detailLoading}>
                {saving ? t('socialServices.form.saving') : t('socialServices.form.submit')}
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
            <AlertDialogTitle>{t('socialServices.deleteDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('socialServices.deleteDialog.description', {
                name: deleteTarget?.providerName ?? ''
              })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>
              {t('socialServices.deleteDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={deleting}
              onClick={(event) => {
                event.preventDefault();
                void confirmDelete();
              }}
            >
              {t('socialServices.deleteDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
