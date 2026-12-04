import { useEffect, useMemo, useState, type FormEvent } from 'react';

import {
  ChevronLeftIcon,
  ChevronRightIcon,
  PencilIcon,
  PlusIcon,
  RefreshCwIcon,
  SearchIcon,
  Trash2Icon,
  UserPlusIcon,
  UsersIcon
} from 'lucide-react';

import type { RoleMemberView, RoleView } from '@brainid/api-client';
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
  addRoleMembers,
  createRole,
  deleteRoleMembers,
  deleteRoles,
  fetchRoleMembers,
  fetchRoleMembersNotInRole,
  fetchRoles,
  updateRole
} from '../../services/roles';
import { describeError } from '../../utils/errors';

const PAGE_SIZES = [10, 20, 50];
const STATUS_ACTIVE = 1;
const STATUS_DISABLED = 4;
const STATUS_ALL = 'all';

type FormState = {
  id?: string;
  roleCode: string;
  roleName: string;
  description: string;
  status: string;
};

function emptyForm(): FormState {
  return {
    roleCode: '',
    roleName: '',
    description: '',
    status: String(STATUS_ACTIVE)
  };
}

function toForm(role: RoleView): FormState {
  return {
    id: role.id,
    roleCode: role.roleCode ?? '',
    roleName: role.roleName ?? '',
    description: role.description ?? '',
    status: String(role.status ?? STATUS_ACTIVE)
  };
}

function roleMemberName(member: RoleMemberView): string {
  return member.memberName || member.username || member.memberId || '';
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

export function RolePage() {
  const { t, locale } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [rows, setRows] = useState<RoleView[]>([]);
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
  const [editing, setEditing] = useState<RoleView | null>(null);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<RoleView | null>(null);
  const [deleting, setDeleting] = useState(false);

  const [memberRole, setMemberRole] = useState<RoleView | null>(null);
  const [members, setMembers] = useState<RoleMemberView[]>([]);
  const [membersLoading, setMembersLoading] = useState(false);
  const [candidates, setCandidates] = useState<RoleMemberView[]>([]);
  const [candidatesLoading, setCandidatesLoading] = useState(false);
  const [candidateSearch, setCandidateSearch] = useState('');
  const [selectedCandidates, setSelectedCandidates] = useState<Set<string>>(() => new Set());
  const [memberAction, setMemberAction] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchRoles({
      pageNumber: page,
      pageSize,
      roleName: search || undefined,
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
        const message = describeError(error, i18n.t('roles.loadFailed'));
        toast.error(i18n.t('roles.loadFailed'), {
          id: 'roles-load',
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

  useEffect(() => {
    if (!memberRole?.id) {
      setMembers([]);
      setCandidates([]);
      return;
    }
    let active = true;
    setMembersLoading(true);
    fetchRoleMembers({ roleId: memberRole.id, pageNumber: 1, pageSize: 100 })
      .then((result) => {
        if (active) {
          setMembers(result.rows ?? []);
        }
      })
      .catch((error) => {
        if (active) {
          setMembers([]);
          toast.error(describeError(error, t('roles.members.loadFailed')), {
            id: 'role-members-load'
          });
        }
      })
      .finally(() => {
        if (active) {
          setMembersLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [memberRole, t]);

  useEffect(() => {
    if (!memberRole?.id) {
      return;
    }
    let active = true;
    setCandidatesLoading(true);
    fetchRoleMembersNotInRole({
      roleId: memberRole.id,
      memberName: candidateSearch || undefined,
      pageNumber: 1,
      pageSize: 100
    })
      .then((result) => {
        if (active) {
          setCandidates(result.rows ?? []);
        }
      })
      .catch((error) => {
        if (active) {
          setCandidates([]);
          toast.error(describeError(error, t('roles.members.loadFailed')), {
            id: 'role-members-candidates'
          });
        }
      })
      .finally(() => {
        if (active) {
          setCandidatesLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [candidateSearch, memberRole, t]);

  const statusItems = useMemo(
    () => [
      { value: STATUS_ALL, label: t('roles.status.all') },
      { value: String(STATUS_ACTIVE), label: t('roles.status.active') },
      { value: String(STATUS_DISABLED), label: t('roles.status.disabled') }
    ],
    [t]
  );

  const formStatusItems = useMemo(
    () => [
      { value: String(STATUS_ACTIVE), label: t('roles.status.active') },
      { value: String(STATUS_DISABLED), label: t('roles.status.disabled') }
    ],
    [t]
  );

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    setEditing(null);
    setForm(emptyForm());
    setDialogOpen(true);
  }

  function openEdit(role: RoleView) {
    setEditing(role);
    setForm(toForm(role));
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
    const roleName = form.roleName.trim();
    if (!roleName) {
      toast.error(t('roles.form.nameRequired'), { id: 'role-form' });
      return;
    }

    const payload: RoleView = {
      id: form.id,
      roleCode: form.roleCode.trim() || undefined,
      roleName,
      description: form.description.trim() || undefined,
      status: Number(form.status)
    };

    setSaving(true);
    try {
      if (editing) {
        await updateRole(payload);
        toast.success(t('roles.updated'), { id: 'role-save' });
      } else {
        await createRole(payload);
        toast.success(t('roles.created'), { id: 'role-save' });
      }
      setDialogOpen(false);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('roles.saveFailed')), { id: 'role-save' });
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
      await deleteRoles(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('roles.deleted'), { id: 'role-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('roles.deleteFailed')), { id: 'role-delete' });
    } finally {
      setDeleting(false);
    }
  }

  function openMembers(role: RoleView) {
    setMemberRole(role);
    setCandidateSearch('');
    setSelectedCandidates(new Set());
  }

  function toggleCandidate(id: string | undefined, checked: boolean) {
    if (!id) {
      return;
    }
    setSelectedCandidates((current) => {
      const next = new Set(current);
      if (checked) {
        next.add(id);
      } else {
        next.delete(id);
      }
      return next;
    });
  }

  async function handleAddMembers() {
    if (!memberRole?.id || selectedCandidates.size === 0 || memberAction) {
      return;
    }
    const selected = candidates.filter((candidate) =>
      selectedCandidates.has(candidate.memberId ?? candidate.id ?? '')
    );
    setMemberAction(true);
    try {
      await addRoleMembers({
        roleId: memberRole.id,
        roleName: memberRole.roleName,
        memberId: selected.map((candidate) => candidate.memberId ?? candidate.id ?? '').join(','),
        memberName: selected.map((candidate) => roleMemberName(candidate)).join(','),
        type: 'USER'
      });
      toast.success(t('roles.members.added'), { id: 'role-members' });
      setSelectedCandidates(new Set());
      setMemberRole({ ...memberRole });
    } catch (error) {
      toast.error(describeError(error, t('roles.members.addFailed')), {
        id: 'role-members'
      });
    } finally {
      setMemberAction(false);
    }
  }

  async function handleRemoveMember(member: RoleMemberView) {
    if (!member.id || memberAction) {
      return;
    }
    setMemberAction(true);
    try {
      await deleteRoleMembers([member.id]);
      toast.success(t('roles.members.removed'), { id: 'role-members' });
      setMemberRole(memberRole ? { ...memberRole } : null);
    } catch (error) {
      toast.error(describeError(error, t('roles.members.removeFailed')), {
        id: 'role-members'
      });
    } finally {
      setMemberAction(false);
    }
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('roles.title')}</h1>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {t('roles.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={openCreate}>
            <PlusIcon className="size-3.5" />
            {t('roles.create')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <div className="flex flex-wrap items-center gap-2 border-b p-3">
          <form onSubmit={handleSearch} className="flex flex-1 items-center gap-2">
            <Input
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
              placeholder={t('roles.searchPlaceholder')}
              className="h-8 max-w-xs"
            />
            <Button type="submit" variant="outline" size="sm">
              <SearchIcon className="size-3.5" />
              {t('roles.search')}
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
              <TableHead>{t('roles.columns.name')}</TableHead>
              <TableHead>{t('roles.columns.code')}</TableHead>
              <TableHead>{t('roles.columns.description')}</TableHead>
              <TableHead>{t('roles.columns.status')}</TableHead>
              <TableHead>{t('roles.columns.updated')}</TableHead>
              <TableHead className="text-right">{t('roles.columns.actions')}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading ? (
              Array.from({ length: 5 }).map((_, index) => (
                <TableRow key={`skeleton-${index}`}>
                  <TableCell colSpan={6}>
                    <Skeleton className="h-5 w-full" />
                  </TableCell>
                </TableRow>
              ))
            ) : rows.length === 0 ? (
              <TableRow>
                <TableCell colSpan={6} className="py-10 text-center text-sm text-muted-foreground">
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
                    t('roles.empty')
                  )}
                </TableCell>
              </TableRow>
            ) : (
              rows.map((role) => (
                <TableRow key={role.id}>
                  <TableCell>
                    <div className="min-w-0">
                      <p className="truncate font-medium">{role.roleName}</p>
                      {role.isdefault === 1 ? (
                        <p className="text-xs text-muted-foreground">{t('roles.defaultRole')}</p>
                      ) : null}
                    </div>
                  </TableCell>
                  <TableCell className="font-mono text-xs">{role.roleCode || '—'}</TableCell>
                  <TableCell className="max-w-xs truncate text-muted-foreground">
                    {role.description || '—'}
                  </TableCell>
                  <TableCell>
                    <Badge
                      variant="outline"
                      className={
                        role.status === STATUS_ACTIVE
                          ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                          : 'border-transparent bg-muted text-muted-foreground'
                      }
                    >
                      {role.status === STATUS_ACTIVE
                        ? t('roles.status.active')
                        : t('roles.status.disabled')}
                    </Badge>
                  </TableCell>
                  <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                    {formatDate(role.modifiedDate, locale)}
                  </TableCell>
                  <TableCell>
                    <div className="flex justify-end gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('roles.members.title')}
                        onClick={() => openMembers(role)}
                      >
                        <UsersIcon className="size-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('roles.edit')}
                        onClick={() => openEdit(role)}
                      >
                        <PencilIcon className="size-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('roles.delete')}
                        className="text-destructive hover:text-destructive"
                        onClick={() => setDeleteTarget(role)}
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
            {t('roles.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">{t('roles.pagination.pageSize')}</span>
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
              {t('roles.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('roles.pagination.next')}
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
        <DialogContent className="sm:max-w-xl">
          <DialogHeader>
            <DialogTitle>
              {editing ? t('roles.form.editTitle') : t('roles.form.createTitle')}
            </DialogTitle>
            <DialogDescription>{t('roles.form.description')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleSubmit}>
            <FieldGroup className="grid gap-4 sm:grid-cols-2">
              <Field>
                <FieldLabel htmlFor="role-code">{t('roles.form.code')}</FieldLabel>
                <Input
                  id="role-code"
                  value={form.roleCode}
                  onChange={(event) => setField('roleCode', event.target.value)}
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="role-name">{t('roles.form.name')}</FieldLabel>
                <Input
                  id="role-name"
                  value={form.roleName}
                  onChange={(event) => setField('roleName', event.target.value)}
                  required
                />
              </Field>
              <Field>
                <FieldLabel>{t('roles.form.status')}</FieldLabel>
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
                <FieldLabel htmlFor="role-description">{t('roles.form.note')}</FieldLabel>
                <Textarea
                  id="role-description"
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
                {t('roles.form.cancel')}
              </Button>
              <Button type="submit" disabled={saving}>
                {saving ? t('roles.form.saving') : t('roles.form.submit')}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(memberRole)} onOpenChange={(open) => !open && setMemberRole(null)}>
        <DialogContent className="sm:max-w-2xl">
          <DialogHeader>
            <DialogTitle>{t('roles.members.title')}</DialogTitle>
            <DialogDescription>
              {t('roles.members.description', { name: memberRole?.roleName ?? '' })}
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-4">
            <div>
              <p className="mb-2 text-sm font-medium">{t('roles.members.current')}</p>
              <div className="max-h-40 space-y-1 overflow-y-auto rounded-lg border p-2">
                {membersLoading ? (
                  <Skeleton className="h-16 w-full" />
                ) : members.length === 0 ? (
                  <p className="py-4 text-center text-sm text-muted-foreground">
                    {t('roles.members.empty')}
                  </p>
                ) : (
                  members.map((member) => (
                    <div
                      key={member.id}
                      className="flex items-center gap-2 rounded-md px-2 py-1.5 hover:bg-muted"
                    >
                      <span className="min-w-0 flex-1 truncate text-sm">
                        {roleMemberName(member)}
                      </span>
                      <span className="shrink-0 text-xs text-muted-foreground">
                        {member.username}
                      </span>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-xs"
                        aria-label={t('roles.members.remove')}
                        className="text-destructive hover:text-destructive"
                        disabled={memberAction}
                        onClick={() => void handleRemoveMember(member)}
                      >
                        <Trash2Icon className="size-3.5" />
                      </Button>
                    </div>
                  ))
                )}
              </div>
            </div>

            <div>
              <p className="mb-2 text-sm font-medium">{t('roles.members.addTitle')}</p>
              <Input
                value={candidateSearch}
                onChange={(event) => setCandidateSearch(event.target.value)}
                placeholder={t('roles.members.searchPlaceholder')}
                className="mb-2"
              />
              <div className="max-h-40 space-y-1 overflow-y-auto rounded-lg border p-2">
                {candidatesLoading ? (
                  <Skeleton className="h-16 w-full" />
                ) : candidates.length === 0 ? (
                  <p className="py-4 text-center text-sm text-muted-foreground">
                    {t('roles.members.noCandidates')}
                  </p>
                ) : (
                  candidates.map((candidate) => {
                    const id = candidate.memberId ?? candidate.id ?? '';
                    return (
                      <label
                        key={id}
                        className="flex cursor-pointer items-center gap-2 rounded-md px-2 py-1.5 hover:bg-muted"
                      >
                        <Checkbox
                          checked={selectedCandidates.has(id)}
                          onCheckedChange={(value) => toggleCandidate(id, value === true)}
                        />
                        <span className="min-w-0 flex-1 truncate text-sm">
                          {roleMemberName(candidate)}
                        </span>
                        <span className="shrink-0 text-xs text-muted-foreground">
                          {candidate.username}
                        </span>
                      </label>
                    );
                  })
                )}
              </div>
            </div>
          </div>
          <DialogFooter className="mt-2">
            <Button type="button" variant="outline" onClick={() => setMemberRole(null)}>
              {t('roles.members.close')}
            </Button>
            <Button
              type="button"
              disabled={memberAction || selectedCandidates.size === 0}
              onClick={() => void handleAddMembers()}
            >
              <UserPlusIcon className="size-4" />
              {t('roles.members.add', { count: selectedCandidates.size })}
            </Button>
          </DialogFooter>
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
            <AlertDialogTitle>{t('roles.deleteDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('roles.deleteDialog.description', { name: deleteTarget?.roleName ?? '' })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>
              {t('roles.deleteDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={deleting}
              onClick={(event) => {
                event.preventDefault();
                void confirmDelete();
              }}
            >
              {t('roles.deleteDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
