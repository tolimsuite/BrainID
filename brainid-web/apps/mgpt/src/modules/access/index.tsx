import { useEffect, useMemo, useState } from 'react';

import {
  AppWindowIcon,
  ChevronLeftIcon,
  ChevronRightIcon,
  PlusIcon,
  RefreshCwIcon,
  SearchIcon,
  Trash2Icon
} from 'lucide-react';

import type { AccessView } from '@brainid/api-client';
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
import { useI18n } from '../../i18n';
import {
  addAccess,
  deleteAccess,
  fetchAppsInAccess,
  fetchAppsNotInAccess
} from '../../services/access-control';
import { fetchGroups } from '../../services/groups';
import { describeError } from '../../utils/errors';

const PAGE_SIZES = [10, 20, 50];

function appIconSrc(iconBase64: string | undefined): string | null {
  if (!iconBase64) {
    return null;
  }
  return iconBase64.startsWith('data:') ? iconBase64 : `data:image/png;base64,${iconBase64}`;
}

export function AccessPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [groups, setGroups] = useState<{ value: string; label: string }[]>([]);
  const [groupId, setGroupId] = useState('');
  const [rows, setRows] = useState<AccessView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [search, setSearch] = useState('');
  const [searchInput, setSearchInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [addOpen, setAddOpen] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<AccessView | null>(null);

  useEffect(() => {
    void fetchGroups({ pageNumber: 1, pageSize: 200 } as never)
      .then((result) => {
        const options = (result.rows ?? [])
          .filter((group) => group.id)
          .map((group) => ({
            value: group.id as string,
            label: group.groupName ?? (group.id as string)
          }));
        setGroups(options);
        setGroupId((current) => current || options[0]?.value || '');
      })
      .catch((error) => {
        toast.error(describeError(error, t('accessControl.loadFailed')), {
          id: 'access-groups'
        });
      });
  }, [t]);

  useEffect(() => {
    if (!groupId) {
      setRows([]);
      setTotal(0);
      setTotalPage(0);
      return;
    }
    let active = true;
    setLoading(true);
    fetchAppsInAccess({
      groupId,
      appName: search || undefined,
      pageNumber: page,
      pageSize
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
        if (active) {
          toast.error(describeError(error, t('accessControl.loadFailed')), {
            id: 'access-load'
          });
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [groupId, page, pageSize, search, reloadNonce, t]);

  const selectedGroupLabel = useMemo(
    () => groups.find((group) => group.value === groupId)?.label ?? '',
    [groupId, groups]
  );

  function submitSearch() {
    setPage(1);
    setSearch(searchInput.trim());
  }

  function openAddDialog() {
    if (!groupId) {
      toast.error(t('accessControl.selectSubjectRequired'), { id: 'access-add' });
      return;
    }
    setAddOpen(true);
  }

  async function confirmDelete() {
    if (!deleteTarget?.id) {
      return;
    }
    try {
      await deleteAccess([deleteTarget.id]);
      toast.success(t('accessControl.deleted'), { id: 'access-delete' });
      setDeleteTarget(null);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('accessControl.deleteFailed')), {
        id: 'access-delete'
      });
    }
  }

  return (
    <div ref={scope} className="flex flex-col gap-4">
      <Card>
        <div className="flex flex-wrap items-end gap-3 border-b border-border p-4">
          <div className="flex min-w-56 flex-col gap-1">
            <label className="text-xs text-muted-foreground" htmlFor="access-group">
              {t('accessControl.subject.group')}
            </label>
            <Select value={groupId} onValueChange={(value) => {
              setGroupId(value ?? '');
              setPage(1);
            }}>
              <SelectTrigger id="access-group" className="w-64">
                <SelectValue placeholder={t('accessControl.subject.placeholderGroup')} />
              </SelectTrigger>
              <SelectContent>
                {groups.length === 0 ? (
                  <SelectItem value="__none" disabled>
                    {t('accessControl.subject.emptyGroup')}
                  </SelectItem>
                ) : (
                  groups.map((group) => (
                    <SelectItem key={group.value} value={group.value}>
                      {group.label}
                    </SelectItem>
                  ))
                )}
              </SelectContent>
            </Select>
          </div>
          <div className="flex items-end gap-2">
            <Input
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
              placeholder={t('accessControl.searchPlaceholder')}
              className="w-60"
            />
            <Button type="button" variant="outline" onClick={submitSearch}>
              <SearchIcon className="size-4" />
              {t('accessControl.search')}
            </Button>
            <Button
              type="button"
              variant="ghost"
              onClick={() => setReloadNonce((value) => value + 1)}
            >
              <RefreshCwIcon className="size-4" />
              {t('accessControl.refresh')}
            </Button>
          </div>
          <div className="ml-auto">
            <Button type="button" onClick={openAddDialog}>
              <PlusIcon className="size-4" />
              {t('accessControl.add')}
            </Button>
          </div>
        </div>

        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>{t('accessControl.columns.app')}</TableHead>
              <TableHead>{t('accessControl.columns.subject')}</TableHead>
              <TableHead>{t('accessControl.columns.actions')}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading ? (
              <TableRow>
                <TableCell colSpan={3}>
                  <Skeleton className="h-9 w-full" />
                </TableCell>
              </TableRow>
            ) : rows.length === 0 ? (
              <TableRow>
                <TableCell colSpan={3} className="text-center text-sm text-muted-foreground">
                  {groupId ? t('accessControl.empty') : t('accessControl.emptyNoSubject')}
                </TableCell>
              </TableRow>
            ) : (
              rows.map((access) => {
                const iconSrc = appIconSrc(access.iconBase64);
                return (
                  <TableRow key={access.id}>
                    <TableCell>
                      <div className="flex items-center gap-2">
                        <span className="grid size-8 shrink-0 place-items-center overflow-hidden rounded-lg bg-brand-soft text-brand">
                          {iconSrc ? (
                            <img src={iconSrc} alt="" className="size-full object-cover" />
                          ) : (
                            <AppWindowIcon className="size-4" />
                          )}
                        </span>
                        <div className="min-w-0">
                          <p className="truncate font-medium">{access.appName || access.appId}</p>
                          <p className="truncate font-mono text-xs text-muted-foreground">
                            {access.appId}
                          </p>
                        </div>
                      </div>
                    </TableCell>
                    <TableCell>
                      <Badge variant="outline" className="font-normal">
                        {access.groupName || access.groupId || selectedGroupLabel}
                      </Badge>
                    </TableCell>
                    <TableCell>
                      <div className="flex justify-end">
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon-sm"
                          aria-label={t('accessControl.remove')}
                          className="text-destructive hover:text-destructive"
                          onClick={() => setDeleteTarget(access)}
                        >
                          <Trash2Icon className="size-4" />
                        </Button>
                      </div>
                    </TableCell>
                  </TableRow>
                );
              })
            )}
          </TableBody>
        </Table>

        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-border p-4 text-sm text-muted-foreground">
          <span>
            {t('accessControl.pagination.summary', {
              page: String(totalPage === 0 ? 0 : page),
              totalPage: String(totalPage),
              total: String(total)
            })}
          </span>
          <div className="flex items-center gap-2">
            <Select
              value={String(pageSize)}
              onValueChange={(value) => {
                setPageSize(Number(value));
                setPage(1);
              }}
            >
              <SelectTrigger className="w-24">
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
              size="icon-sm"
              aria-label={t('accessControl.pagination.previous')}
              disabled={page <= 1}
              onClick={() => setPage((value) => Math.max(1, value - 1))}
            >
              <ChevronLeftIcon className="size-4" />
            </Button>
            <Button
              type="button"
              variant="outline"
              size="icon-sm"
              aria-label={t('accessControl.pagination.next')}
              disabled={page >= totalPage}
              onClick={() => setPage((value) => value + 1)}
            >
              <ChevronRightIcon className="size-4" />
            </Button>
          </div>
        </div>
      </Card>

      <AddAccessDialog
        open={addOpen}
        groupId={groupId}
        groupLabel={selectedGroupLabel}
        onOpenChange={setAddOpen}
        onAdded={() => {
          setAddOpen(false);
          setReloadNonce((value) => value + 1);
        }}
      />

      <AlertDialog open={deleteTarget !== null} onOpenChange={(open) => !open && setDeleteTarget(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t('accessControl.deleteDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('accessControl.deleteDialog.description', {
                app: deleteTarget?.appName ?? deleteTarget?.appId ?? ''
              })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>{t('accessControl.deleteDialog.cancel')}</AlertDialogCancel>
            <AlertDialogAction onClick={() => void confirmDelete()}>
              {t('accessControl.deleteDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}

type AddAccessDialogProps = {
  open: boolean;
  groupId: string;
  groupLabel: string;
  onOpenChange: (open: boolean) => void;
  onAdded: () => void;
};

function AddAccessDialog({
  open,
  groupId,
  groupLabel,
  onOpenChange,
  onAdded
}: AddAccessDialogProps) {
  const { t } = useI18n();
  const [rows, setRows] = useState<AccessView[]>([]);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [adding, setAdding] = useState(false);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (!open || !groupId) {
      return;
    }
    let active = true;
    setLoading(true);
    setSelected(new Set());
    fetchAppsNotInAccess({ groupId, pageNumber: 1, pageSize: 500 })
      .then((result) => {
        if (active) {
          setRows(result.rows ?? []);
        }
      })
      .catch((error) => {
        if (active) {
          toast.error(describeError(error, t('accessControl.addDialog.loadFailed')), {
            id: 'access-add-load'
          });
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [groupId, open, t]);

  function toggle(appId: string, checked: boolean) {
    setSelected((current) => {
      const next = new Set(current);
      if (checked) {
        next.add(appId);
      } else {
        next.delete(appId);
      }
      return next;
    });
  }

  async function confirm() {
    if (adding || selected.size === 0) {
      return;
    }
    setAdding(true);
    try {
      await addAccess({ groupId, appId: [...selected].join(',') });
      toast.success(t('accessControl.added'), { id: 'access-add' });
      onAdded();
    } catch (error) {
      toast.error(describeError(error, t('accessControl.addFailed')), {
        id: 'access-add'
      });
    } finally {
      setAdding(false);
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-xl">
        <DialogHeader>
          <DialogTitle>{t('accessControl.addDialog.title')}</DialogTitle>
          <DialogDescription>
            {t('accessControl.addDialog.description', { subject: groupLabel })}
          </DialogDescription>
        </DialogHeader>
        <div className="max-h-80 space-y-2 overflow-y-auto">
          {loading ? (
            <Skeleton className="h-24 w-full" />
          ) : rows.length === 0 ? (
            <p className="text-sm text-muted-foreground">
              {t('accessControl.addDialog.empty')}
            </p>
          ) : (
            <>
              <label className="flex items-center gap-2 border-b border-border pb-2 text-sm">
                <Checkbox
                  checked={selected.size === rows.length}
                  onCheckedChange={(checked) =>
                    setSelected(
                      checked === true
                        ? new Set(rows.flatMap((row) => (row.appId ? [row.appId] : [])))
                        : new Set()
                    )
                  }
                />
                {t('accessControl.addDialog.selectAll')}
              </label>
              {rows.map((row) => (
                <label
                  key={row.appId}
                  className="flex items-center gap-2 rounded-md px-1 py-1.5 text-sm hover:bg-muted/50"
                >
                  <Checkbox
                    checked={row.appId ? selected.has(row.appId) : false}
                    onCheckedChange={(checked) =>
                      row.appId && toggle(row.appId, checked === true)
                    }
                  />
                  <span className="min-w-0 truncate">{row.appName || row.appId}</span>
                  <span className="ml-auto font-mono text-xs text-muted-foreground">
                    {row.appId}
                  </span>
                </label>
              ))}
            </>
          )}
        </div>
        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            {t('accessControl.addDialog.cancel')}
          </Button>
          <Button
            type="button"
            disabled={adding || selected.size === 0}
            onClick={() => void confirm()}
          >
            {adding ? t('accessControl.addDialog.adding') : t('accessControl.addDialog.confirm')}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}