import { useEffect, useMemo, useState, type FormEvent } from 'react';

import {
  ChevronLeftIcon,
  ChevronRightIcon,
  KeyRoundIcon,
  PencilIcon,
  PlusIcon,
  RefreshCwIcon,
  SearchIcon,
  Trash2Icon
} from 'lucide-react';

import type { ApplicationDto, ResourceView } from '@brainid/api-client';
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
import { fetchApplications } from '../../services/applications';
import {
  createResource,
  deleteResources,
  fetchResources,
  updateResource
} from '../../services/resources';
import { describeError } from '../../utils/errors';

const PAGE_SIZES = [10, 20, 50];
const STATUS_ACTIVE = '1';
const STATUS_DISABLED = '4';

const RESOURCE_TYPES = [
  { value: 'API', labelKey: 'permissions.types.api' },
  { value: 'MENU', labelKey: 'permissions.types.menu' },
  { value: 'BUTTON', labelKey: 'permissions.types.button' },
  { value: 'DATASET', labelKey: 'permissions.types.dataset' }
] as const;

type FormState = {
  id?: string;
  appId: string;
  appName: string;
  resourceName: string;
  permission: string;
  resourceType: string;
  resourceUrl: string;
  resourceAction: string;
  parentId: string;
  parentName: string;
  description: string;
  status: string;
};

function emptyForm(appId = '', appName = ''): FormState {
  return {
    appId,
    appName,
    resourceName: '',
    permission: '',
    resourceType: 'API',
    resourceUrl: '',
    resourceAction: '',
    parentId: '',
    parentName: '',
    description: '',
    status: STATUS_ACTIVE
  };
}

function toForm(resource: ResourceView, appId: string, appName: string): FormState {
  return {
    id: resource.id,
    appId: resource.appId ?? appId,
    appName: resource.appName ?? appName,
    resourceName: resource.resourceName ?? '',
    permission: resource.permission ?? '',
    resourceType: resource.resourceType ?? 'API',
    resourceUrl: resource.resourceUrl ?? '',
    resourceAction: resource.resourceAction ?? '',
    parentId: resource.parentId ?? '',
    parentName: resource.parentName ?? '',
    description: resource.description ?? '',
    status: resource.status ?? STATUS_ACTIVE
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

export function PermissionPage() {
  const { t, locale } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [apps, setApps] = useState<ApplicationDto[]>([]);
  const [appId, setAppId] = useState('');
  const [rows, setRows] = useState<ResourceView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [typeFilter, setTypeFilter] = useState('all');
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<ResourceView | null>(null);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<ResourceView | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    let active = true;
    fetchApplications({ pageNumber: 1, pageSize: 100 })
      .then((result) => {
        if (active) {
          const nextApps = result.rows ?? [];
          setApps(nextApps);
          setAppId((current) => current || nextApps[0]?.id || '');
        }
      })
      .catch(() => {
        if (active) {
          setApps([]);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    let active = true;

    if (!appId) {
      setRows([]);
      setTotal(0);
      setTotalPage(0);
      setLoading(false);
      return () => {
        active = false;
      };
    }

    setLoading(true);
    setFailed(false);

    fetchResources({
      appId,
      pageNumber: page,
      pageSize,
      resourceName: search || undefined,
      resourceType: typeFilter === 'all' ? undefined : typeFilter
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
        const message = describeError(error, i18n.t('permissions.loadFailed'));
        toast.error(i18n.t('permissions.loadFailed'), {
          id: 'permissions-load',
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
  }, [appId, page, pageSize, reloadNonce, search, typeFilter]);

  const appItems = useMemo(
    () =>
      apps.map((application) => ({
        value: application.id,
        label: application.appName
      })),
    [apps]
  );

  const typeItems = useMemo(
    () => [
      { value: 'all', label: t('permissions.types.all') },
      ...RESOURCE_TYPES.map((item) => ({ value: item.value, label: t(item.labelKey) }))
    ],
    [t]
  );

  const formTypeItems = useMemo(
    () => RESOURCE_TYPES.map((item) => ({ value: item.value, label: t(item.labelKey) })),
    [t]
  );

  const selectedApp = apps.find((application) => application.id === appId);

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    if (!appId) {
      toast.error(t('permissions.selectAppRequired'), { id: 'permission-app' });
      return;
    }
    setEditing(null);
    setForm(emptyForm(appId, selectedApp?.appName ?? ''));
    setDialogOpen(true);
  }

  function openEdit(resource: ResourceView) {
    setEditing(resource);
    setForm(toForm(resource, appId, selectedApp?.appName ?? ''));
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
    const resourceName = form.resourceName.trim();
    const permission = form.permission.trim();
    if (!resourceName) {
      toast.error(t('permissions.form.nameRequired'), { id: 'permission-form' });
      return;
    }
    if (!permission) {
      toast.error(t('permissions.form.permissionRequired'), { id: 'permission-form' });
      return;
    }

    const payload: ResourceView = {
      ...(editing ?? {}),
      id: editing?.id,
      appId: form.appId,
      appName: form.appName,
      resourceName,
      permission,
      resourceType: form.resourceType,
      resourceUrl: form.resourceUrl.trim() || undefined,
      resourceAction: form.resourceAction.trim() || undefined,
      parentId: form.parentId || undefined,
      parentName: form.parentName || undefined,
      description: form.description.trim() || undefined,
      status: form.status
    };

    setSaving(true);
    try {
      if (editing) {
        await updateResource(payload);
        toast.success(t('permissions.updated'), { id: 'permission-save' });
      } else {
        await createResource(payload);
        toast.success(t('permissions.created'), { id: 'permission-save' });
      }
      setDialogOpen(false);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('permissions.saveFailed')), {
        id: 'permission-save'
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
      await deleteResources(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('permissions.deleted'), { id: 'permission-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('permissions.deleteFailed')), {
        id: 'permission-delete'
      });
    } finally {
      setDeleting(false);
    }
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('permissions.title')}</h1>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {t('permissions.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={openCreate}>
            <PlusIcon className="size-3.5" />
            {t('permissions.create')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <div className="flex flex-wrap items-center gap-2 border-b p-3">
          <form onSubmit={handleSearch} className="flex flex-1 items-center gap-2">
            <Input
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
              placeholder={t('permissions.searchPlaceholder')}
              className="h-8 max-w-xs"
            />
            <Button type="submit" variant="outline" size="sm">
              <SearchIcon className="size-3.5" />
              {t('permissions.search')}
            </Button>
          </form>
          <Select
            value={appId}
            onValueChange={(value) => {
              if (!value) {
                return;
              }
              setAppId(String(value));
              setPage(1);
            }}
            items={appItems}
          >
            <SelectTrigger size="sm" className="w-44">
              <SelectValue placeholder={t('permissions.selectApp')} />
            </SelectTrigger>
            <SelectContent>
              {appItems.map((item) => (
                <SelectItem key={item.value} value={item.value}>
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
          <Select
            value={typeFilter}
            onValueChange={(value) => {
              if (!value) {
                return;
              }
              setTypeFilter(String(value));
              setPage(1);
            }}
            items={typeItems}
          >
            <SelectTrigger size="sm" className="w-28">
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
        </div>

        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>{t('permissions.columns.name')}</TableHead>
              <TableHead>{t('permissions.columns.code')}</TableHead>
              <TableHead>{t('permissions.columns.type')}</TableHead>
              <TableHead>{t('permissions.columns.path')}</TableHead>
              <TableHead>{t('permissions.columns.status')}</TableHead>
              <TableHead>{t('permissions.columns.updated')}</TableHead>
              <TableHead className="text-right">{t('permissions.columns.actions')}</TableHead>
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
                    t('permissions.empty')
                  )}
                </TableCell>
              </TableRow>
            ) : (
              rows.map((resource) => (
                <TableRow key={resource.id}>
                  <TableCell>
                    <div className="flex items-center gap-2">
                      <span className="grid size-8 shrink-0 place-items-center rounded-lg bg-brand-soft text-brand">
                        <KeyRoundIcon className="size-4" />
                      </span>
                      <div className="min-w-0">
                        <p className="truncate font-medium">{resource.resourceName}</p>
                        <p className="truncate text-xs text-muted-foreground">
                          {resource.description || resource.parentName || '—'}
                        </p>
                      </div>
                    </div>
                  </TableCell>
                  <TableCell className="font-mono text-xs">{resource.permission || '—'}</TableCell>
                  <TableCell>
                    <Badge variant="outline" className="font-normal">
                      {resource.resourceType || '—'}
                    </Badge>
                  </TableCell>
                  <TableCell className="max-w-xs truncate text-muted-foreground">
                    {[resource.resourceAction, resource.resourceUrl].filter(Boolean).join(' ') ||
                      '—'}
                  </TableCell>
                  <TableCell>
                    <Badge
                      variant="outline"
                      className={
                        resource.status === STATUS_ACTIVE
                          ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                          : 'border-transparent bg-muted text-muted-foreground'
                      }
                    >
                      {resource.status === STATUS_ACTIVE
                        ? t('permissions.status.active')
                        : t('permissions.status.disabled')}
                    </Badge>
                  </TableCell>
                  <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                    {formatDate(resource.modifiedDate, locale)}
                  </TableCell>
                  <TableCell>
                    <div className="flex justify-end gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('permissions.edit')}
                        onClick={() => openEdit(resource)}
                      >
                        <PencilIcon className="size-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('permissions.delete')}
                        className="text-destructive hover:text-destructive"
                        onClick={() => setDeleteTarget(resource)}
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
            {t('permissions.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">
              {t('permissions.pagination.pageSize')}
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
              {t('permissions.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('permissions.pagination.next')}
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
              {editing ? t('permissions.form.editTitle') : t('permissions.form.createTitle')}
            </DialogTitle>
            <DialogDescription>{t('permissions.form.description')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleSubmit}>
            <FieldGroup className="grid gap-4 sm:grid-cols-2">
              <Field>
                <FieldLabel htmlFor="permission-name">{t('permissions.form.name')}</FieldLabel>
                <Input
                  id="permission-name"
                  value={form.resourceName}
                  onChange={(event) => setField('resourceName', event.target.value)}
                  required
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="permission-code">
                  {t('permissions.form.permission')}
                </FieldLabel>
                <Input
                  id="permission-code"
                  value={form.permission}
                  placeholder="api:order:read"
                  onChange={(event) => setField('permission', event.target.value)}
                  required
                />
              </Field>
              <Field>
                <FieldLabel>{t('permissions.form.type')}</FieldLabel>
                <Select
                  value={form.resourceType}
                  onValueChange={(value) => setField('resourceType', String(value))}
                  items={formTypeItems}
                >
                  <SelectTrigger className="w-full">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {formTypeItems.map((item) => (
                      <SelectItem key={item.value} value={item.value}>
                        {item.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </Field>
              <Field>
                <FieldLabel>{t('permissions.form.status')}</FieldLabel>
                <Select
                  value={form.status}
                  onValueChange={(value) => setField('status', String(value))}
                  items={[
                    { value: STATUS_ACTIVE, label: t('permissions.status.active') },
                    { value: STATUS_DISABLED, label: t('permissions.status.disabled') }
                  ]}
                >
                  <SelectTrigger className="w-full">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value={STATUS_ACTIVE}>{t('permissions.status.active')}</SelectItem>
                    <SelectItem value={STATUS_DISABLED}>
                      {t('permissions.status.disabled')}
                    </SelectItem>
                  </SelectContent>
                </Select>
              </Field>
              <Field>
                <FieldLabel htmlFor="permission-url">{t('permissions.form.url')}</FieldLabel>
                <Input
                  id="permission-url"
                  value={form.resourceUrl}
                  placeholder="/api/orders"
                  onChange={(event) => setField('resourceUrl', event.target.value)}
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="permission-action">{t('permissions.form.action')}</FieldLabel>
                <Input
                  id="permission-action"
                  value={form.resourceAction}
                  placeholder="GET"
                  onChange={(event) => setField('resourceAction', event.target.value)}
                />
              </Field>
              <Field className="sm:col-span-2">
                <FieldLabel htmlFor="permission-description">
                  {t('permissions.form.note')}
                </FieldLabel>
                <Textarea
                  id="permission-description"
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
                {t('permissions.form.cancel')}
              </Button>
              <Button type="submit" disabled={saving}>
                {saving ? t('permissions.form.saving') : t('permissions.form.submit')}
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
            <AlertDialogTitle>{t('permissions.deleteDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('permissions.deleteDialog.description', {
                name: deleteTarget?.resourceName ?? ''
              })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>
              {t('permissions.deleteDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={deleting}
              onClick={(event) => {
                event.preventDefault();
                void confirmDelete();
              }}
            >
              {t('permissions.deleteDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
