import { useEffect, useMemo, useState, type FormEvent } from 'react';

import {
  BlocksIcon,
  ChevronLeftIcon,
  ChevronRightIcon,
  PencilIcon,
  PlusIcon,
  RefreshCwIcon,
  SearchIcon,
  Trash2Icon
} from 'lucide-react';

import type { ApplicationDto } from '@brainid/api-client';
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
  createApplication,
  deleteApplications,
  fetchApplications,
  initializeApplication,
  updateApplication
} from '../../services/applications';
import { describeError } from '../../utils/errors';

const PAGE_SIZES = [10, 20, 50];
const STATUS_ACTIVE = 1;
const STATUS_DISABLED = 4;
const STATUS_ALL = 'all';
const DEFAULT_PROTOCOL = 'Basic';

const PROTOCOLS = [
  { value: 'Basic', labelKey: 'applications.protocols.basic' },
  { value: 'OAuth_v2.0', labelKey: 'applications.protocols.oauth20' },
  { value: 'OAuth_v2.1', labelKey: 'applications.protocols.oauth21' },
  { value: 'OpenID_Connect_v1.0', labelKey: 'applications.protocols.oidc' },
  { value: 'SAML_v2.0', labelKey: 'applications.protocols.saml20' },
  { value: 'CAS', labelKey: 'applications.protocols.cas' },
  { value: 'JWT', labelKey: 'applications.protocols.jwt' },
  { value: 'Token_Based', labelKey: 'applications.protocols.tokenBased' },
  { value: 'Form_Based', labelKey: 'applications.protocols.formBased' },
  { value: 'Extended_API', labelKey: 'applications.protocols.extendedApi' }
] as const;

type FormState = {
  id?: string;
  appName: string;
  loginUrl: string;
  category: string;
  protocol: string;
  vendor: string;
  vendorUrl: string;
  description: string;
  status: string;
};

function emptyForm(): FormState {
  return {
    appName: '',
    loginUrl: '',
    category: '',
    protocol: DEFAULT_PROTOCOL,
    vendor: '',
    vendorUrl: '',
    description: '',
    status: String(STATUS_ACTIVE)
  };
}

function toForm(application: ApplicationDto): FormState {
  return {
    id: application.id,
    appName: application.appName ?? '',
    loginUrl: application.loginUrl ?? '',
    category: application.category ?? '',
    protocol: application.protocol || DEFAULT_PROTOCOL,
    vendor: application.vendor ?? '',
    vendorUrl: application.vendorUrl ?? '',
    description: application.description ?? '',
    status: String(application.status ?? STATUS_ACTIVE)
  };
}

function formatDate(value: string | undefined, locale: string): string {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  return new Intl.DateTimeFormat(locale === 'en' ? 'en-US' : 'zh-CN', {
    dateStyle: 'medium',
    timeStyle: 'short'
  }).format(date);
}

function protocolLabel(protocol: string | undefined, t: (key: string) => string): string {
  const known = PROTOCOLS.find((item) => item.value === protocol);
  return known ? t(known.labelKey) : protocol || '—';
}

export function ApplicationPage() {
  const { t, locale } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [rows, setRows] = useState<ApplicationDto[]>([]);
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
  const [editing, setEditing] = useState<ApplicationDto | null>(null);
  const [createTemplate, setCreateTemplate] = useState<ApplicationDto | null>(null);
  const [initializing, setInitializing] = useState(false);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<ApplicationDto | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchApplications({
      pageNumber: page,
      pageSize,
      appName: search || undefined,
      status: statusFilter === STATUS_ALL ? undefined : Number(statusFilter)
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
        const message = describeError(error, i18n.t('applications.loadFailed'));
        toast.error(i18n.t('applications.loadFailed'), {
          id: 'applications-load',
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
  }, [page, pageSize, reloadNonce, search, statusFilter]);

  const statusItems = useMemo(
    () => [
      { value: STATUS_ALL, label: t('applications.status.all') },
      { value: String(STATUS_ACTIVE), label: t('applications.status.active') },
      { value: String(STATUS_DISABLED), label: t('applications.status.disabled') }
    ],
    [t]
  );

  const formStatusItems = useMemo(
    () => [
      { value: String(STATUS_ACTIVE), label: t('applications.status.active') },
      { value: String(STATUS_DISABLED), label: t('applications.status.disabled') }
    ],
    [t]
  );

  const protocolItems = useMemo(
    () => PROTOCOLS.map((item) => ({ value: item.value, label: t(item.labelKey) })),
    [t]
  );

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  async function openCreate() {
    setInitializing(true);
    try {
      const template = await initializeApplication();
      setEditing(null);
      setCreateTemplate(template);
      setForm(toForm(template));
      setDialogOpen(true);
    } catch (error) {
      toast.error(describeError(error, t('applications.createFailed')), {
        id: 'application-init'
      });
    } finally {
      setInitializing(false);
    }
  }

  function openEdit(application: ApplicationDto) {
    setEditing(application);
    setCreateTemplate(null);
    setForm(toForm(application));
    setDialogOpen(true);
  }

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPage(1);
    setSearch(searchInput.trim());
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    const appName = form.appName.trim();
    if (!appName) {
      toast.error(t('applications.form.nameRequired'), { id: 'application-form' });
      return;
    }
    if (!form.protocol) {
      toast.error(t('applications.form.protocolRequired'), { id: 'application-form' });
      return;
    }

    const payload: ApplicationDto = {
      ...(createTemplate ?? {}),
      id: form.id ?? createTemplate?.id ?? '',
      appName,
      loginUrl: form.loginUrl.trim() || undefined,
      category: form.category.trim() || undefined,
      protocol: form.protocol,
      vendor: form.vendor.trim() || undefined,
      vendorUrl: form.vendorUrl.trim() || undefined,
      description: form.description.trim() || undefined,
      status: Number(form.status),
      visible: createTemplate?.visible ?? 1
    };

    setSaving(true);
    try {
      if (editing) {
        await updateApplication(payload);
        toast.success(t('applications.updated'), { id: 'application-save' });
      } else {
        await createApplication(payload);
        toast.success(t('applications.created'), { id: 'application-save' });
      }
      setDialogOpen(false);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('applications.saveFailed')), {
        id: 'application-save'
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
      await deleteApplications(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('applications.deleted'), { id: 'application-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('applications.deleteFailed')), {
        id: 'application-delete'
      });
    } finally {
      setDeleting(false);
    }
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('applications.title')}</h1>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {t('applications.refresh')}
          </Button>
          <Button type="button" size="sm" disabled={initializing} onClick={() => void openCreate()}>
            <PlusIcon className="size-3.5" />
            {t('applications.create')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <div className="flex flex-wrap items-center gap-2 border-b p-3">
          <form onSubmit={handleSearch} className="flex flex-1 items-center gap-2">
            <Input
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
              placeholder={t('applications.searchPlaceholder')}
              className="h-8 max-w-xs"
            />
            <Button type="submit" variant="outline" size="sm">
              <SearchIcon className="size-3.5" />
              {t('applications.search')}
            </Button>
          </form>
          <Select
            value={statusFilter}
            onValueChange={(value) => {
              if (!value) {
                return;
              }
              setStatusFilter(String(value));
              setPage(1);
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
              <TableHead>{t('applications.columns.application')}</TableHead>
              <TableHead>{t('applications.columns.category')}</TableHead>
              <TableHead>{t('applications.columns.protocol')}</TableHead>
              <TableHead>{t('applications.columns.loginUrl')}</TableHead>
              <TableHead>{t('applications.columns.status')}</TableHead>
              <TableHead>{t('applications.columns.updated')}</TableHead>
              <TableHead className="text-right">{t('applications.columns.actions')}</TableHead>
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
                    t('applications.empty')
                  )}
                </TableCell>
              </TableRow>
            ) : (
              rows.map((application) => (
                <TableRow key={application.id}>
                  <TableCell>
                    <div className="flex items-center gap-3">
                      {application.iconBase64 ? (
                        <img
                          src={
                            application.iconBase64.startsWith('data:')
                              ? application.iconBase64
                              : `data:image/png;base64,${application.iconBase64}`
                          }
                          alt=""
                          className="size-9 rounded-lg object-contain"
                        />
                      ) : (
                        <span className="grid size-9 shrink-0 place-items-center rounded-lg bg-brand-soft text-brand">
                          <BlocksIcon className="size-4" />
                        </span>
                      )}
                      <div className="min-w-0">
                        <p className="truncate font-medium">{application.appName}</p>
                        <p className="truncate text-xs text-muted-foreground">
                          {application.description || application.vendor || '—'}
                        </p>
                      </div>
                    </div>
                  </TableCell>
                  <TableCell className="text-muted-foreground">
                    {application.category || '—'}
                  </TableCell>
                  <TableCell>
                    <Badge variant="outline" className="font-normal">
                      {protocolLabel(application.protocol, t)}
                    </Badge>
                  </TableCell>
                  <TableCell className="max-w-xs truncate text-muted-foreground">
                    {application.loginUrl || '—'}
                  </TableCell>
                  <TableCell>
                    <Badge
                      variant="outline"
                      className={
                        application.status === STATUS_ACTIVE
                          ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                          : 'border-transparent bg-muted text-muted-foreground'
                      }
                    >
                      {application.status === STATUS_ACTIVE
                        ? t('applications.status.active')
                        : t('applications.status.disabled')}
                    </Badge>
                  </TableCell>
                  <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                    {formatDate(application.modifiedDate, locale)}
                  </TableCell>
                  <TableCell>
                    <div className="flex justify-end gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('applications.edit')}
                        onClick={() => openEdit(application)}
                      >
                        <PencilIcon className="size-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('applications.delete')}
                        className="text-destructive hover:text-destructive"
                        onClick={() => setDeleteTarget(application)}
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
            {t('applications.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">
              {t('applications.pagination.pageSize')}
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
              {t('applications.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('applications.pagination.next')}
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
        <DialogContent className="sm:max-w-2xl">
          <DialogHeader>
            <DialogTitle>
              {editing ? t('applications.form.editTitle') : t('applications.form.createTitle')}
            </DialogTitle>
            <DialogDescription>{t('applications.form.description')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleSubmit}>
            <FieldGroup className="grid gap-4 sm:grid-cols-2">
              <Field>
                <FieldLabel htmlFor="application-name">{t('applications.form.name')}</FieldLabel>
                <Input
                  id="application-name"
                  value={form.appName}
                  onChange={(event) => setField('appName', event.target.value)}
                  required
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="application-category">
                  {t('applications.form.category')}
                </FieldLabel>
                <Input
                  id="application-category"
                  value={form.category}
                  onChange={(event) => setField('category', event.target.value)}
                />
              </Field>
              <Field>
                <FieldLabel>{t('applications.form.protocol')}</FieldLabel>
                <Select
                  value={form.protocol}
                  onValueChange={(value) => setField('protocol', String(value))}
                  items={protocolItems}
                >
                  <SelectTrigger className="w-full">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {protocolItems.map((item) => (
                      <SelectItem key={item.value} value={item.value}>
                        {item.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </Field>
              <Field>
                <FieldLabel htmlFor="application-login-url">
                  {t('applications.form.loginUrl')}
                </FieldLabel>
                <Input
                  id="application-login-url"
                  value={form.loginUrl}
                  placeholder="https://app.example.com"
                  onChange={(event) => setField('loginUrl', event.target.value)}
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="application-vendor">
                  {t('applications.form.vendor')}
                </FieldLabel>
                <Input
                  id="application-vendor"
                  value={form.vendor}
                  onChange={(event) => setField('vendor', event.target.value)}
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="application-vendor-url">
                  {t('applications.form.vendorUrl')}
                </FieldLabel>
                <Input
                  id="application-vendor-url"
                  value={form.vendorUrl}
                  onChange={(event) => setField('vendorUrl', event.target.value)}
                />
              </Field>
              <Field>
                <FieldLabel>{t('applications.form.status')}</FieldLabel>
                <Select
                  value={form.status}
                  onValueChange={(value) => setField('status', String(value))}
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
                <FieldLabel htmlFor="application-description">
                  {t('applications.form.note')}
                </FieldLabel>
                <Textarea
                  id="application-description"
                  value={form.description}
                  onChange={(event) => setField('description', event.target.value)}
                />
              </Field>
            </FieldGroup>
            <DialogFooter className="mt-6">
              <Button
                type="button"
                variant="outline"
                disabled={saving}
                onClick={() => setDialogOpen(false)}
              >
                {t('applications.form.cancel')}
              </Button>
              <Button type="submit" disabled={saving}>
                {saving ? t('applications.form.saving') : t('applications.form.submit')}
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
            <AlertDialogTitle>{t('applications.deleteDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('applications.deleteDialog.description', {
                name: deleteTarget?.appName ?? ''
              })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>
              {t('applications.deleteDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={deleting}
              onClick={(event) => {
                event.preventDefault();
                void confirmDelete();
              }}
            >
              {t('applications.deleteDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
