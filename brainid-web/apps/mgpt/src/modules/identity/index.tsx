import { useEffect, useMemo, useState, type FormEvent } from 'react';

import {
  ChevronLeftIcon,
  ChevronRightIcon,
  PencilIcon,
  PlusIcon,
  PowerIcon,
  PowerOffIcon,
  RefreshCwIcon,
  SearchIcon,
  Trash2Icon,
  UploadIcon,
  WandSparklesIcon
} from 'lucide-react';

import type { UserView } from '@brainid/api-client';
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
  FieldError,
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

import { useDiscardGuard } from '../../hooks/use-discard-guard';
import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { i18n, useI18n } from '../../i18n';
import { formatDate } from '../../utils/date';
import {
  createUser,
  deleteUsers,
  fetchUsers,
  importUsers,
  randomPassword as requestRandomPassword,
  updateUser,
  updateUserStatus
} from '../../services/users';
import { describeError } from '../../utils/errors';

const PAGE_SIZES = [10, 20, 50];
const STATUS_ACTIVE = 1;
const STATUS_DISABLED = 4;
const STATUS_ALL = 'all';

type FormState = {
  id?: string;
  username: string;
  displayName: string;
  email: string;
  mobile: string;
  employeeNumber: string;
  department: string;
  userType: string;
  status: string;
  password: string;
  description: string;
};

function emptyForm(): FormState {
  return {
    username: '',
    displayName: '',
    email: '',
    mobile: '',
    employeeNumber: '',
    department: '',
    userType: '',
    status: String(STATUS_ACTIVE),
    password: '',
    description: ''
  };
}

function toForm(user: UserView): FormState {
  return {
    id: user.id,
    username: user.username ?? '',
    displayName: user.displayName ?? '',
    email: user.email ?? '',
    mobile: user.mobile ?? '',
    employeeNumber: user.employeeNumber ?? '',
    department: user.department ?? '',
    userType: user.userType ?? '',
    status: String(user.status ?? STATUS_ACTIVE),
    password: '',
    description: user.description ?? ''
  };
}

export function IdentityPage() {
  const { t, locale } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [rows, setRows] = useState<UserView[]>([]);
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
  const [editing, setEditing] = useState<UserView | null>(null);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState('');
  const { markClean, handleOpenChange } = useDiscardGuard(
    form,
    dialogOpen,
    setDialogOpen,
    t
  );
  const [generatingPassword, setGeneratingPassword] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<UserView | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [selectedIds, setSelectedIds] = useState<Set<string>>(() => new Set());
  const [bulkAction, setBulkAction] = useState(false);
  const [bulkDeleteOpen, setBulkDeleteOpen] = useState(false);
  const [importOpen, setImportOpen] = useState(false);
  const [importFile, setImportFile] = useState<File | null>(null);
  const [updateExist, setUpdateExist] = useState(false);
  const [importing, setImporting] = useState(false);

  useEffect(() => {
    setSelectedIds(new Set());
  }, [page, pageSize, search, statusFilter]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchUsers({
      pageNumber: page,
      pageSize,
      username: search || undefined,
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
        const message = describeError(error, i18n.t('users.loadFailed'));
        toast.error(i18n.t('users.loadFailed'), {
          id: 'users-load',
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
      { value: STATUS_ALL, label: t('users.status.all') },
      { value: String(STATUS_ACTIVE), label: t('users.status.active') },
      { value: String(STATUS_DISABLED), label: t('users.status.disabled') }
    ],
    [t]
  );

  const formStatusItems = useMemo(
    () => [
      { value: String(STATUS_ACTIVE), label: t('users.status.active') },
      { value: String(STATUS_DISABLED), label: t('users.status.disabled') }
    ],
    [t]
  );

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    const next = emptyForm();
    setEditing(null);
    setForm(next);
    markClean(next);
    setFormError('');
    setDialogOpen(true);
  }

  function openEdit(user: UserView) {
    setEditing(user);
    const next = toForm(user);
    setForm(next);
    markClean(next);
    setFormError('');
    setDialogOpen(true);
  }

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPage(1);
    setSearch(searchInput.trim());
  }

  async function handleGeneratePassword() {
    setGeneratingPassword(true);
    try {
      const password = await requestRandomPassword();
      setField('password', password);
      toast.success(t('users.form.passwordGenerated'), {
        id: 'user-password',
        description: password,
        duration: 8000
      });
    } catch (error) {
      toast.error(describeError(error, t('users.form.passwordGenerateFailed')), {
        id: 'user-password'
      });
    } finally {
      setGeneratingPassword(false);
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    const username = form.username.trim();
    const displayName = form.displayName.trim();
    setFormError('');
    if (!username) {
      const message = t('users.form.usernameRequired');
      setFormError(message);
      toast.error(message, { id: 'user-form' });
      return;
    }
    if (!displayName) {
      const message = t('users.form.displayNameRequired');
      setFormError(message);
      toast.error(message, { id: 'user-form' });
      return;
    }

    const payload: UserView = {
      id: form.id,
      username,
      displayName,
      email: form.email.trim() || undefined,
      mobile: form.mobile.trim() || undefined,
      employeeNumber: form.employeeNumber.trim() || undefined,
      department: form.department.trim() || undefined,
      userType: form.userType.trim() || undefined,
      status: Number(form.status),
      password: form.password || undefined,
      description: form.description.trim() || undefined
    };

    setSaving(true);
    try {
      if (editing) {
        await updateUser(payload);
        toast.success(t('users.updated'), { id: 'user-save' });
      } else {
        await createUser(payload);
        toast.success(t('users.created'), { id: 'user-save' });
      }
      setDialogOpen(false);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      const message = describeError(error, t('users.saveFailed'));
      setFormError(message);
      toast.error(message, { id: 'user-save', duration: 8000 });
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
      await deleteUsers(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('users.deleted'), { id: 'user-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('users.deleteFailed')), { id: 'user-delete' });
    } finally {
      setDeleting(false);
    }
  }

  function toggleSelection(id: string | undefined, checked: boolean) {
    if (!id) {
      return;
    }
    setSelectedIds((current) => {
      const next = new Set(current);
      if (checked) {
        next.add(id);
      } else {
        next.delete(id);
      }
      return next;
    });
  }

  function toggleAll(checked: boolean) {
    setSelectedIds(
      checked ? new Set(rows.flatMap((user) => (user.id ? [user.id] : []))) : new Set()
    );
  }

  async function handleBulkStatus(status: number) {
    if (selectedIds.size === 0 || bulkAction) {
      return;
    }
    setBulkAction(true);
    try {
      await Promise.all([...selectedIds].map((id) => updateUserStatus({ id, status })));
      toast.success(status === STATUS_ACTIVE ? t('users.bulkEnabled') : t('users.bulkDisabled'), {
        id: 'users-bulk'
      });
      setSelectedIds(new Set());
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('users.bulkFailed')), { id: 'users-bulk' });
    } finally {
      setBulkAction(false);
    }
  }

  async function confirmBulkDelete() {
    if (selectedIds.size === 0 || bulkAction) {
      return;
    }
    setBulkAction(true);
    try {
      await deleteUsers([...selectedIds]);
      toast.success(t('users.bulkDeleted'), { id: 'users-bulk' });
      setBulkDeleteOpen(false);
      setSelectedIds(new Set());
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('users.deleteFailed')), { id: 'users-bulk' });
    } finally {
      setBulkAction(false);
    }
  }

  async function handleImport(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (importing) {
      return;
    }
    if (!importFile) {
      toast.error(t('users.batchAddDialog.fileRequired'), { id: 'users-import' });
      return;
    }
    setImporting(true);
    try {
      await importUsers(importFile, updateExist);
      toast.success(t('users.batchAddDialog.success'), { id: 'users-import' });
      setImportOpen(false);
      setImportFile(null);
      setUpdateExist(false);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('users.batchAddDialog.failed')), {
        id: 'users-import'
      });
    } finally {
      setImporting(false);
    }
  }

  const allSelected =
    rows.length > 0 && rows.every((user) => Boolean(user.id && selectedIds.has(user.id)));
  const someSelected = selectedIds.size > 0 && !allSelected;

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('users.title')}</h1>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {t('users.refresh')}
          </Button>
          <Button type="button" variant="outline" size="sm" onClick={() => setImportOpen(true)}>
            <UploadIcon className="size-3.5" />
            {t('users.batchAdd')}
          </Button>
          <Button type="button" size="sm" onClick={openCreate}>
            <PlusIcon className="size-3.5" />
            {t('users.create')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <div className="flex flex-wrap items-center gap-2 border-b p-3">
          <form onSubmit={handleSearch} className="flex flex-1 items-center gap-2">
            <Input
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
              placeholder={t('users.searchPlaceholder')}
              className="h-8 max-w-xs"
            />
            <Button type="submit" variant="outline" size="sm">
              <SearchIcon className="size-3.5" />
              {t('users.search')}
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

        {selectedIds.size > 0 ? (
          <div className="flex flex-wrap items-center gap-2 border-b bg-muted/30 px-3 py-2">
            <span className="text-xs text-muted-foreground">
              {t('users.selected', { count: selectedIds.size })}
            </span>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={bulkAction}
              onClick={() => void handleBulkStatus(STATUS_ACTIVE)}
            >
              <PowerIcon className="size-3.5" />
              {t('users.bulkEnable')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={bulkAction}
              onClick={() => void handleBulkStatus(STATUS_DISABLED)}
            >
              <PowerOffIcon className="size-3.5" />
              {t('users.bulkDisable')}
            </Button>
            <Button
              type="button"
              variant="destructive"
              size="sm"
              disabled={bulkAction}
              onClick={() => setBulkDeleteOpen(true)}
            >
              <Trash2Icon className="size-3.5" />
              {t('users.bulkDelete')}
            </Button>
            <Button
              type="button"
              variant="ghost"
              size="sm"
              disabled={bulkAction}
              onClick={() => setSelectedIds(new Set())}
            >
              {t('users.clearSelection')}
            </Button>
          </div>
        ) : null}

        <Table stickyLastColumn>
          <TableHeader>
            <TableRow>
              <TableHead className="w-10">
                <Checkbox
                  checked={allSelected ? true : someSelected ? 'indeterminate' : false}
                  onCheckedChange={(value) => toggleAll(value === true)}
                  aria-label={t('users.selectAll')}
                />
              </TableHead>
              <TableHead>{t('users.columns.user')}</TableHead>
              <TableHead>{t('users.columns.email')}</TableHead>
              <TableHead>{t('users.columns.mobile')}</TableHead>
              <TableHead>{t('users.columns.department')}</TableHead>
              <TableHead>{t('users.columns.type')}</TableHead>
              <TableHead>{t('users.columns.status')}</TableHead>
              <TableHead>{t('users.columns.lastLogin')}</TableHead>
              <TableHead className="text-right">{t('users.columns.actions')}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading ? (
              Array.from({ length: 5 }).map((_, index) => (
                <TableRow key={`skeleton-${index}`}>
                  <TableCell colSpan={9}>
                    <Skeleton className="h-5 w-full" />
                  </TableCell>
                </TableRow>
              ))
            ) : rows.length === 0 ? (
              <TableRow>
                <TableCell colSpan={9} className="py-10 text-center text-sm text-muted-foreground">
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
                    t('users.empty')
                  )}
                </TableCell>
              </TableRow>
            ) : (
              rows.map((user) => (
                <TableRow key={user.id}>
                  <TableCell>
                    <Checkbox
                      checked={Boolean(user.id && selectedIds.has(user.id))}
                      onCheckedChange={(value) => toggleSelection(user.id, value === true)}
                      aria-label={t('users.selectUser', {
                        name: user.displayName || user.username || ''
                      })}
                    />
                  </TableCell>
                  <TableCell>
                    <div className="min-w-0">
                      <p className="truncate font-medium">{user.displayName || user.username}</p>
                      <p className="truncate text-xs text-muted-foreground">{user.username}</p>
                    </div>
                  </TableCell>
                  <TableCell className="text-muted-foreground">{user.email || '—'}</TableCell>
                  <TableCell className="text-muted-foreground">{user.mobile || '—'}</TableCell>
                  <TableCell className="text-muted-foreground">{user.department || '—'}</TableCell>
                  <TableCell className="text-muted-foreground">{user.userType || '—'}</TableCell>
                  <TableCell>
                    <Badge
                      variant="outline"
                      className={
                        user.status === STATUS_ACTIVE
                          ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                          : 'border-transparent bg-muted text-muted-foreground'
                      }
                    >
                      {user.status === STATUS_ACTIVE
                        ? t('users.status.active')
                        : t('users.status.disabled')}
                    </Badge>
                  </TableCell>
                  <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                    {formatDate(user.lastLoginTime, locale)}
                  </TableCell>
                  <TableCell>
                    <div className="flex justify-end gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('users.edit')}
                        onClick={() => openEdit(user)}
                      >
                        <PencilIcon className="size-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('users.delete')}
                        className="text-destructive hover:text-destructive"
                        onClick={() => setDeleteTarget(user)}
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
            {t('users.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">{t('users.pagination.pageSize')}</span>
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
              {t('users.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('users.pagination.next')}
              <ChevronRightIcon className="size-3.5" />
            </Button>
          </div>
        </div>
      </Card>

      <Dialog
        open={dialogOpen}
        onOpenChange={(open) => {
          if (!saving) {
            handleOpenChange(open);
          }
        }}
      >
        <DialogContent className="sm:max-w-2xl">
          <DialogHeader>
            <DialogTitle>
              {editing ? t('users.form.editTitle') : t('users.form.createTitle')}
            </DialogTitle>
            <DialogDescription>{t('users.form.description')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleSubmit}>
            {formError ? <FieldError>{formError}</FieldError> : null}
            <FieldGroup className="grid gap-4 sm:grid-cols-2">
              <Field>
                <FieldLabel htmlFor="user-username">{t('users.form.username')}</FieldLabel>
                <Input
                  id="user-username"
                  value={form.username}
                  disabled={Boolean(editing)}
                  onChange={(event) => setField('username', event.target.value)}
                  required
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="user-display-name">{t('users.form.displayName')}</FieldLabel>
                <Input
                  id="user-display-name"
                  value={form.displayName}
                  onChange={(event) => setField('displayName', event.target.value)}
                  required
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="user-email">{t('users.form.email')}</FieldLabel>
                <Input
                  id="user-email"
                  type="email"
                  value={form.email}
                  onChange={(event) => setField('email', event.target.value)}
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="user-mobile">{t('users.form.mobile')}</FieldLabel>
                <Input
                  id="user-mobile"
                  value={form.mobile}
                  onChange={(event) => setField('mobile', event.target.value)}
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="user-employee">{t('users.form.employeeNumber')}</FieldLabel>
                <Input
                  id="user-employee"
                  value={form.employeeNumber}
                  onChange={(event) => setField('employeeNumber', event.target.value)}
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="user-department">{t('users.form.department')}</FieldLabel>
                <Input
                  id="user-department"
                  value={form.department}
                  onChange={(event) => setField('department', event.target.value)}
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="user-type">{t('users.form.userType')}</FieldLabel>
                <Input
                  id="user-type"
                  value={form.userType}
                  placeholder={t('users.form.userTypePlaceholder')}
                  onChange={(event) => setField('userType', event.target.value)}
                />
              </Field>
              <Field>
                <FieldLabel>{t('users.form.status')}</FieldLabel>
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
              {!editing ? (
                <Field>
                  <FieldLabel htmlFor="user-password">{t('users.form.password')}</FieldLabel>
                  <div className="flex items-center gap-2">
                    <Input
                      id="user-password"
                      value={form.password}
                      onChange={(event) => setField('password', event.target.value)}
                    />
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      disabled={generatingPassword}
                      onClick={() => void handleGeneratePassword()}
                    >
                      <WandSparklesIcon className="size-3.5" />
                      {t('users.form.randomPassword')}
                    </Button>
                  </div>
                </Field>
              ) : null}
              <Field className="sm:col-span-2">
                <FieldLabel htmlFor="user-description">{t('users.form.note')}</FieldLabel>
                <Textarea
                  id="user-description"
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
                {t('users.form.cancel')}
              </Button>
              <Button type="submit" disabled={saving}>
                {saving ? t('users.form.saving') : t('users.form.submit')}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog
        open={importOpen}
        onOpenChange={(open) => {
          if (!importing) {
            setImportOpen(open);
            if (!open) {
              setImportFile(null);
              setUpdateExist(false);
            }
          }
        }}
      >
        <DialogContent className="sm:max-w-lg">
          <DialogHeader>
            <DialogTitle>{t('users.batchAddDialog.title')}</DialogTitle>
            <DialogDescription>{t('users.batchAddDialog.description')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleImport}>
            <FieldGroup>
              <Field>
                <FieldLabel htmlFor="user-import-file">{t('users.batchAddDialog.file')}</FieldLabel>
                <Input
                  id="user-import-file"
                  type="file"
                  accept=".xlsx,.xls"
                  onChange={(event) => setImportFile(event.target.files?.[0] ?? null)}
                />
                <p className="text-xs text-muted-foreground">
                  {t('users.batchAddDialog.fileHint')}
                </p>
              </Field>
              <Field orientation="horizontal" className="items-center">
                <Checkbox
                  id="user-import-update"
                  checked={updateExist}
                  onCheckedChange={(value) => setUpdateExist(value === true)}
                />
                <FieldLabel htmlFor="user-import-update">
                  {t('users.batchAddDialog.updateExist')}
                </FieldLabel>
              </Field>
            </FieldGroup>
            <DialogFooter className="mt-6">
              <Button
                type="button"
                variant="outline"
                disabled={importing}
                onClick={() => setImportOpen(false)}
              >
                {t('users.form.cancel')}
              </Button>
              <Button type="submit" disabled={importing}>
                {importing ? t('users.form.saving') : t('users.batchAddDialog.submit')}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <AlertDialog open={bulkDeleteOpen} onOpenChange={setBulkDeleteOpen}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t('users.bulkDeleteDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('users.bulkDeleteDialog.description', { count: selectedIds.size })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={bulkAction}>
              {t('users.bulkDeleteDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={bulkAction}
              onClick={(event) => {
                event.preventDefault();
                void confirmBulkDelete();
              }}
            >
              {t('users.bulkDeleteDialog.confirm')}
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
            <AlertDialogTitle>{t('users.deleteDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('users.deleteDialog.description', {
                name: deleteTarget?.displayName || deleteTarget?.username || ''
              })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>
              {t('users.deleteDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={deleting}
              onClick={(event) => {
                event.preventDefault();
                void confirmDelete();
              }}
            >
              {t('users.deleteDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
