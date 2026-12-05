import { useEffect, useMemo, useState, type FormEvent } from 'react';

import {
  ChevronLeftIcon,
  ChevronRightIcon,
  PlusIcon,
  RefreshCwIcon,
  SearchIcon,
  Trash2Icon,
  UserPlusIcon
} from 'lucide-react';

import type { GroupMemberView, GroupView } from '@brainid/api-client';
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
  toast
} from '@brainid/share-ui';

import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { i18n, useI18n } from '../../i18n';
import { fetchGroups } from '../../services/groups';
import {
  addGroupMembers,
  deleteGroupMembers,
  fetchGroupMembers,
  fetchGroupMembersNotIn
} from '../../services/group-members';
import { describeError } from '../../utils/errors';

const PAGE_SIZES = [10, 20, 50];

function memberName(member: GroupMemberView): string {
  return member.displayName || member.memberName || member.username || member.memberId || '';
}

export function GroupMemberPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [groups, setGroups] = useState<GroupView[]>([]);
  const [rows, setRows] = useState<GroupMemberView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [groupFilter, setGroupFilter] = useState('');
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [addGroupId, setAddGroupId] = useState('');
  const [candidateSearch, setCandidateSearch] = useState('');
  const [candidates, setCandidates] = useState<GroupMemberView[]>([]);
  const [candidatesLoading, setCandidatesLoading] = useState(false);
  const [selectedCandidates, setSelectedCandidates] = useState<Set<string>>(() => new Set());
  const [adding, setAdding] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<GroupMemberView | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    let active = true;
    fetchGroups({ pageNumber: 1, pageSize: 100 })
      .then((result) => {
        if (active) {
          const nextGroups = result.rows ?? [];
          setGroups(nextGroups);
          setGroupFilter((current) => current || nextGroups[0]?.id || '');
        }
      })
      .catch(() => {
        if (active) {
          setGroups([]);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    let active = true;

    if (!groupFilter) {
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

    fetchGroupMembers({
      pageNumber: page,
      pageSize,
      groupId: groupFilter,
      memberName: search || undefined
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
        const message = describeError(error, i18n.t('groupMembers.loadFailed'));
        toast.error(i18n.t('groupMembers.loadFailed'), {
          id: 'group-members-load',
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
  }, [groupFilter, page, pageSize, reloadNonce, search]);

  useEffect(() => {
    if (!dialogOpen || !addGroupId) {
      setCandidates([]);
      return;
    }
    let active = true;
    setCandidatesLoading(true);
    fetchGroupMembersNotIn({
      pageNumber: 1,
      pageSize: 100,
      groupId: addGroupId,
      memberName: candidateSearch || undefined
    })
      .then((result) => {
        if (active) {
          setCandidates(result.rows ?? []);
        }
      })
      .catch((error) => {
        if (active) {
          setCandidates([]);
          toast.error(describeError(error, t('groupMembers.addDialog.loadFailed')), {
            id: 'group-members-candidates'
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
  }, [addGroupId, candidateSearch, dialogOpen, t]);

  const groupItems = useMemo(
    () =>
      groups.map((group) => ({
        value: group.id ?? '',
        label: group.groupName ?? group.groupCode ?? group.id ?? ''
      })),
    [groups]
  );

  const addGroupItems = useMemo(
    () =>
      groups.map((group) => ({
        value: group.id ?? '',
        label: group.groupName ?? group.groupCode ?? group.id ?? ''
      })),
    [groups]
  );

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPage(1);
    setSearch(searchInput.trim());
  }

  function openAddDialog() {
    const initialGroup = groupFilter || groups[0]?.id || '';
    setAddGroupId(initialGroup);
    setCandidateSearch('');
    setSelectedCandidates(new Set());
    setDialogOpen(true);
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

  async function handleAdd(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (adding) {
      return;
    }
    if (!addGroupId) {
      toast.error(t('groupMembers.addDialog.groupRequired'), { id: 'group-members-add' });
      return;
    }
    if (selectedCandidates.size === 0) {
      toast.error(t('groupMembers.addDialog.selectRequired'), { id: 'group-members-add' });
      return;
    }
    const selected = candidates.filter((candidate) =>
      selectedCandidates.has(candidate.memberId ?? candidate.id ?? '')
    );
    const group = groups.find((item) => item.id === addGroupId);

    setAdding(true);
    try {
      await addGroupMembers({
        groupId: addGroupId,
        groupName: group?.groupName,
        memberId: selected.map((candidate) => candidate.memberId ?? candidate.id ?? '').join(','),
        memberName: selected.map((candidate) => memberName(candidate)).join(','),
        type: 'USER'
      });
      toast.success(t('groupMembers.added'), { id: 'group-members-add' });
      setDialogOpen(false);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('groupMembers.addFailed')), {
        id: 'group-members-add'
      });
    } finally {
      setAdding(false);
    }
  }

  async function confirmDelete() {
    if (!deleteTarget || deleting) {
      return;
    }
    setDeleting(true);
    try {
      await deleteGroupMembers(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('groupMembers.deleted'), { id: 'group-members-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('groupMembers.deleteFailed')), {
        id: 'group-members-delete'
      });
    } finally {
      setDeleting(false);
    }
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('groupMembers.title')}</h1>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {t('groupMembers.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={openAddDialog}>
            <PlusIcon className="size-3.5" />
            {t('groupMembers.add')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <div className="flex flex-wrap items-center gap-2 border-b p-3">
          <form onSubmit={handleSearch} className="flex flex-1 items-center gap-2">
            <Input
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
              placeholder={t('groupMembers.searchPlaceholder')}
              className="h-8 max-w-xs"
            />
            <Button type="submit" variant="outline" size="sm">
              <SearchIcon className="size-3.5" />
              {t('groupMembers.search')}
            </Button>
          </form>
          <Select
            value={groupFilter}
            onValueChange={(value) => {
              if (!value) {
                return;
              }
              setGroupFilter(String(value));
              setPage(1);
            }}
            items={groupItems}
          >
            <SelectTrigger size="sm" className="w-44">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {groupItems.map((item) => (
                <SelectItem key={item.value} value={item.value}>
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>

        <Table stickyLastColumn>
          <TableHeader>
            <TableRow>
              <TableHead>{t('groupMembers.columns.member')}</TableHead>
              <TableHead>{t('groupMembers.columns.username')}</TableHead>
              <TableHead>{t('groupMembers.columns.group')}</TableHead>
              <TableHead>{t('groupMembers.columns.email')}</TableHead>
              <TableHead>{t('groupMembers.columns.mobile')}</TableHead>
              <TableHead>{t('groupMembers.columns.department')}</TableHead>
              <TableHead>{t('groupMembers.columns.type')}</TableHead>
              <TableHead className="text-right">{t('groupMembers.columns.actions')}</TableHead>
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
            ) : rows.length === 0 ? (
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
                    t('groupMembers.empty')
                  )}
                </TableCell>
              </TableRow>
            ) : (
              rows.map((member) => (
                <TableRow key={member.id}>
                  <TableCell>
                    <p className="truncate font-medium">{memberName(member)}</p>
                  </TableCell>
                  <TableCell className="text-muted-foreground">{member.username || '—'}</TableCell>
                  <TableCell>
                    <Badge variant="outline" className="font-normal">
                      {member.groupName || '—'}
                    </Badge>
                  </TableCell>
                  <TableCell className="text-muted-foreground">{member.email || '—'}</TableCell>
                  <TableCell className="text-muted-foreground">{member.mobile || '—'}</TableCell>
                  <TableCell className="text-muted-foreground">
                    {member.department || '—'}
                  </TableCell>
                  <TableCell className="text-muted-foreground">{member.type || '—'}</TableCell>
                  <TableCell>
                    <div className="flex justify-end">
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('groupMembers.delete')}
                        className="text-destructive hover:text-destructive"
                        onClick={() => setDeleteTarget(member)}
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
            {t('groupMembers.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">
              {t('groupMembers.pagination.pageSize')}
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
              {t('groupMembers.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('groupMembers.pagination.next')}
              <ChevronRightIcon className="size-3.5" />
            </Button>
          </div>
        </div>
      </Card>

      <Dialog
        open={dialogOpen}
        onOpenChange={(open) => {
          if (!adding) {
            setDialogOpen(open);
          }
        }}
      >
        <DialogContent className="sm:max-w-lg">
          <DialogHeader>
            <DialogTitle>{t('groupMembers.addDialog.title')}</DialogTitle>
            <DialogDescription>{t('groupMembers.addDialog.description')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleAdd}>
            <FieldGroup>
              <Field>
                <FieldLabel>{t('groupMembers.addDialog.group')}</FieldLabel>
                <Select
                  value={addGroupId}
                  onValueChange={(value) => {
                    setAddGroupId(String(value));
                    setSelectedCandidates(new Set());
                  }}
                  items={addGroupItems}
                >
                  <SelectTrigger className="w-full">
                    <SelectValue placeholder={t('groupMembers.addDialog.groupPlaceholder')} />
                  </SelectTrigger>
                  <SelectContent>
                    {addGroupItems.map((item) => (
                      <SelectItem key={item.value} value={item.value}>
                        {item.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </Field>

              <Field>
                <FieldLabel htmlFor="member-candidate-search">
                  {t('groupMembers.addDialog.searchLabel')}
                </FieldLabel>
                <div className="flex items-center gap-2">
                  <Input
                    id="member-candidate-search"
                    value={candidateSearch}
                    onChange={(event) => setCandidateSearch(event.target.value)}
                    placeholder={t('groupMembers.addDialog.searchPlaceholder')}
                  />
                </div>
              </Field>

              <div className="max-h-64 space-y-1 overflow-y-auto rounded-lg border p-2">
                {candidatesLoading ? (
                  <Skeleton className="h-20 w-full" />
                ) : candidates.length === 0 ? (
                  <p className="py-8 text-center text-sm text-muted-foreground">
                    {t('groupMembers.addDialog.empty')}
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
                          {memberName(candidate)}
                        </span>
                        <span className="shrink-0 text-xs text-muted-foreground">
                          {candidate.username}
                        </span>
                      </label>
                    );
                  })
                )}
              </div>
              <p className="text-xs text-muted-foreground">
                {t('groupMembers.addDialog.selected', { count: selectedCandidates.size })}
              </p>
            </FieldGroup>
            <DialogFooter className="mt-6">
              <Button
                type="button"
                variant="outline"
                disabled={adding}
                onClick={() => setDialogOpen(false)}
              >
                {t('groupMembers.addDialog.cancel')}
              </Button>
              <Button type="submit" disabled={adding}>
                <UserPlusIcon className="size-4" />
                {adding
                  ? t('groupMembers.addDialog.submitting')
                  : t('groupMembers.addDialog.submit')}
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
            <AlertDialogTitle>{t('groupMembers.deleteDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('groupMembers.deleteDialog.description', {
                name: deleteTarget ? memberName(deleteTarget) : ''
              })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>
              {t('groupMembers.deleteDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={deleting}
              onClick={(event) => {
                event.preventDefault();
                void confirmDelete();
              }}
            >
              {t('groupMembers.deleteDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
