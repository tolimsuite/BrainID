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
  fetchAppsNotInAccess,
  type AccessSubjectType
} from '../../services/access-control';
import { fetchGroups } from '../../services/groups';
import { fetchOrganizations } from '../../services/organizations';
import { fetchUsers } from '../../services/users';
import { describeError } from '../../utils/errors';

const PAGE_SIZES = [10, 20, 50];
const SUBJECT_TYPES: AccessSubjectType[] = ['GROUP', 'ORG', 'USER'];
const SUBJECT_LABEL_KEYS: Record<AccessSubjectType, string> = {
  GROUP: 'accessControl.subject.group',
  ORG: 'accessControl.subject.org',
  USER: 'accessControl.subject.user'
};
const SUBJECT_PLACEHOLDER_KEYS: Record<AccessSubjectType, string> = {
  GROUP: 'accessControl.subject.placeholderGroup',
  ORG: 'accessControl.subject.placeholderOrg',
  USER: 'accessControl.subject.placeholderUser'
};
const SUBJECT_EMPTY_KEYS: Record<AccessSubjectType, string> = {
  GROUP: 'accessControl.subject.emptyGroup',
  ORG: 'accessControl.subject.emptyOrg',
  USER: 'accessControl.subject.emptyUser'
};

type SubjectOption = { value: string; label: string };
type AccessRow = AccessView & {
  subjectType?: AccessSubjectType | 'ALL';
  subjectId?: string;
  includeDescendants?: number;
};

function appIconSrc(iconBase64: string | undefined): string | null {
  if (!iconBase64) {
    return null;
  }
  return iconBase64.startsWith('data:') ? iconBase64 : `data:image/png;base64,${iconBase64}`;
}

export function AccessPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [options, setOptions] = useState<Record<AccessSubjectType, SubjectOption[]>>({
    GROUP: [],
    ORG: [],
    USER: []
  });
  const [subjectType, setSubjectType] = useState<AccessSubjectType>('GROUP');
  const [subjectId, setSubjectId] = useState('');
  const [includeDescendants, setIncludeDescendants] = useState(false);
  const [rows, setRows] = useState<AccessRow[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [search, setSearch] = useState('');
  const [searchInput, setSearchInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [addOpen, setAddOpen] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<AccessRow | null>(null);

  useEffect(() => {
    void Promise.all([
      fetchGroups({ pageNumber: 1, pageSize: 500 }),
      fetchOrganizations({ pageNumber: 1, pageSize: 500 }),
      fetchUsers({ pageNumber: 1, pageSize: 500 })
    ])
      .then(([groups, organizations, users]) => {
        const nextOptions: Record<AccessSubjectType, SubjectOption[]> = {
          GROUP: (groups.rows ?? [])
            .filter((group) => group.id)
            .map((group) => ({
              value: group.id as string,
              label: group.groupName ?? (group.id as string)
            })),
          ORG: (organizations.rows ?? [])
            .filter((org) => org.id)
            .map((org) => ({
              value: org.id as string,
              label: org.orgName ?? org.fullName ?? (org.id as string)
            })),
          USER: (users.rows ?? [])
            .filter((user) => user.id)
            .map((user) => ({
              value: user.id as string,
              label:
                user.displayName || user.username || user.email || (user.id as string)
            }))
        };
        setOptions(nextOptions);
        setSubjectId((current) => current || nextOptions.GROUP[0]?.value || '');
      })
      .catch((error) => {
        toast.error(describeError(error, t('accessControl.loadFailed')), {
          id: 'access-groups'
        });
      });
  }, [t]);

  useEffect(() => {
    if (!subjectId) {
      setRows([]);
      setTotal(0);
      setTotalPage(0);
      return;
    }
    let active = true;
    setLoading(true);
    fetchAppsInAccess({
      subjectType,
      subjectId,
      includeDescendants: subjectType === 'ORG' ? includeDescendants : undefined,
      appName: search || undefined,
      pageNumber: page,
      pageSize
    })
      .then((result) => {
        if (!active) {
          return;
        }
        setRows((result.rows ?? []) as AccessRow[]);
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
  }, [subjectId, subjectType, includeDescendants, page, pageSize, search, reloadNonce, t]);

  const selectedSubjectLabel = useMemo(
    () => options[subjectType].find((option) => option.value === subjectId)?.label ?? '',
    [options, subjectId, subjectType]
  );

  function changeSubjectType(value: string | null) {
    if (!value) {
      return;
    }
    const nextType = value as AccessSubjectType;
    setSubjectType(nextType);
    setSubjectId(options[nextType][0]?.value ?? '');
    setIncludeDescendants(false);
    setPage(1);
  }

  function submitSearch() {
    setPage(1);
    setSearch(searchInput.trim());
  }

  function openAddDialog() {
    if (!subjectId) {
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

  function subjectDisplay(access: AccessRow): string {
    if (access.subjectType === 'ALL') {
      return t('accessControl.subject.all');
    }
    if (access.subjectType === 'GROUP') {
      return access.groupName ?? selectedSubjectLabel;
    }
    if (access.subjectType) {
      const match = options[access.subjectType].find(
        (option) => option.value === access.subjectId
      );
      return match?.label ?? access.subjectId ?? selectedSubjectLabel;
    }
    return access.groupName || access.groupId || selectedSubjectLabel;
  }

  return (
    <div ref={scope} className="flex flex-col gap-4">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('accessControl.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('accessControl.description')}</p>
      </header>
      <Card>
        <div className="flex flex-wrap items-end gap-3 border-b border-border p-4">
          <div className="flex min-w-40 flex-col gap-1">
            <label className="text-xs text-muted-foreground" htmlFor="access-subject-type">
              {t('accessControl.subject.type')}
            </label>
            <Select value={subjectType} onValueChange={changeSubjectType}>
              <SelectTrigger id="access-subject-type" className="w-40">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {SUBJECT_TYPES.map((type) => (
                  <SelectItem key={type} value={type}>
                    {t(SUBJECT_LABEL_KEYS[type])}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
          <div className="flex min-w-56 flex-col gap-1">
            <label className="text-xs text-muted-foreground" htmlFor="access-subject">
              {t(SUBJECT_LABEL_KEYS[subjectType])}
            </label>
            <Select
              value={subjectId}
              onValueChange={(value) => {
                setSubjectId(value ?? '');
                setPage(1);
              }}
            >
              <SelectTrigger id="access-subject" className="w-64">
                <SelectValue placeholder={t(SUBJECT_PLACEHOLDER_KEYS[subjectType])} />
              </SelectTrigger>
              <SelectContent>
                {options[subjectType].length === 0 ? (
                  <SelectItem value="__none" disabled>
                    {t(SUBJECT_EMPTY_KEYS[subjectType])}
                  </SelectItem>
                ) : (
                  options[subjectType].map((option) => (
                    <SelectItem key={option.value} value={option.value}>
                      {option.label}
                    </SelectItem>
                  ))
                )}
              </SelectContent>
            </Select>
          </div>
          {subjectType === 'ORG' ? (
            <label className="flex items-center gap-2 pb-1.5 text-sm">
              <Checkbox
                checked={includeDescendants}
                onCheckedChange={(checked) => {
                  setIncludeDescendants(checked === true);
                  setPage(1);
                }}
              />
              {t('accessControl.subject.includeDescendants')}
            </label>
          ) : null}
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
            <Button type="button" variant="brand" onClick={openAddDialog}>
              <PlusIcon className="size-4" />
              {t('accessControl.add')}
            </Button>
          </div>
        </div>

        <Table stickyLastColumn>
          <TableHeader>
            <TableRow>
              <TableHead>{t('accessControl.columns.app')}</TableHead>
              <TableHead>{t('accessControl.columns.subject')}</TableHead>
              <TableHead>{t('accessControl.columns.descendants')}</TableHead>
              <TableHead className="text-right">{t('accessControl.columns.actions')}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading ? (
              Array.from({ length: 4 }).map((_, index) => (
                <TableRow key={`access-skeleton-${index}`}>
                  <TableCell colSpan={4}>
                    <Skeleton className="h-9 w-full" />
                  </TableCell>
                </TableRow>
              ))
            ) : rows.length === 0 ? (
              <TableRow>
                <TableCell colSpan={4} className="py-10 text-center text-sm text-muted-foreground">
                  {subjectId ? t('accessControl.empty') : t('accessControl.emptyNoSubject')}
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
                        {subjectDisplay(access)}
                      </Badge>
                    </TableCell>
                    <TableCell className="text-sm text-muted-foreground">
                      {access.subjectType === 'ORG'
                        ? access.includeDescendants
                          ? t('accessControl.descendants.included')
                          : t('accessControl.descendants.currentOnly')
                        : '—'}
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
        subjectType={subjectType}
        subjectId={subjectId}
        subjectLabel={selectedSubjectLabel}
        includeDescendants={includeDescendants}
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
  subjectType: AccessSubjectType;
  subjectId: string;
  subjectLabel: string;
  includeDescendants: boolean;
  onOpenChange: (open: boolean) => void;
  onAdded: () => void;
};

function AddAccessDialog({
  open,
  subjectType,
  subjectId,
  subjectLabel,
  includeDescendants,
  onOpenChange,
  onAdded
}: AddAccessDialogProps) {
  const { t } = useI18n();
  const [rows, setRows] = useState<AccessView[]>([]);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [adding, setAdding] = useState(false);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (!open || !subjectId) {
      return;
    }
    let active = true;
    setLoading(true);
    setSelected(new Set());
    fetchAppsNotInAccess({
      subjectType,
      subjectId,
      includeDescendants: subjectType === 'ORG' ? includeDescendants : undefined,
      pageNumber: 1,
      pageSize: 500
    })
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
  }, [subjectId, subjectType, includeDescendants, open, t]);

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
      await addAccess({
        subjectType,
        subjectId,
        includeDescendants: subjectType === 'ORG' ? includeDescendants : undefined,
        appId: [...selected].join(',')
      });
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
            {t('accessControl.addDialog.description', { subject: subjectLabel })}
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
            variant="brand"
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