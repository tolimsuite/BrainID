import { useEffect, useMemo, useState, type FormEvent } from 'react';

import {
  AppWindowIcon,
  ChevronLeftIcon,
  ChevronRightIcon,
  PlusIcon,
  RefreshCwIcon,
  SearchIcon,
  Trash2Icon
} from 'lucide-react';

import type { AccessView, TreeNodeView } from '@brainid/api-client';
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
import { i18n, useI18n } from '../../i18n';
import {
  addAccess,
  deleteAccess,
  fetchAppsInAccess,
  fetchAppsNotInAccess
} from '../../services/access-control';
import { fetchGroups } from '../../services/groups';
import { fetchOrganizationTree } from '../../services/organizations';
import { fetchUsers } from '../../services/users';
import { describeError } from '../../utils/errors';

const PAGE_SIZES = [10, 20, 50];
const SUBJECT_ALL = 'ALL';
const SUBJECT_GROUP = 'GROUP';
const SUBJECT_USER = 'USER';
const SUBJECT_ORG = 'ORG';

type SubjectOption = { value: string; label: string; depth?: number };

function appIconSrc(iconBase64: string | undefined): string | null {
  if (!iconBase64) {
    return null;
  }
  return iconBase64.startsWith('data:') ? iconBase64 : `data:image/png;base64,${iconBase64}`;
}

function buildOrgOptions(nodes: TreeNodeView[]): SubjectOption[] {
  const knownKeys = new Set(nodes.flatMap((node) => (node.key ? [node.key] : [])));
  const childrenByParent = new Map<string, TreeNodeView[]>();
  for (const node of nodes) {
    if (!node.key) {
      continue;
    }
    const parentKey = node.parentKey && knownKeys.has(node.parentKey) ? node.parentKey : '';
    const children = childrenByParent.get(parentKey) ?? [];
    children.push(node);
    childrenByParent.set(parentKey, children);
  }

  const options: SubjectOption[] = [];
  function visit(parentKey: string, depth: number) {
    const children = [...(childrenByParent.get(parentKey) ?? [])].sort((left, right) =>
      (left.title ?? '').localeCompare(right.title ?? '')
    );
    for (const node of children) {
      if (!node.key) {
        continue;
      }
      options.push({ value: node.key, label: node.title ?? node.key, depth });
      visit(node.key, depth + 1);
    }
  }
  visit('', 0);
  return options;
}

export function AccessPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [subjectType, setSubjectType] = useState(SUBJECT_ALL);
  const [subjectId, setSubjectId] = useState('*');
  const [includeDescendants, setIncludeDescendants] = useState(false);
  const [groupOptions, setGroupOptions] = useState<SubjectOption[]>([]);
  const [userOptions, setUserOptions] = useState<SubjectOption[]>([]);
  const [orgOptions, setOrgOptions] = useState<SubjectOption[]>([]);
  const [subjectLoading, setSubjectLoading] = useState(true);

  const [rows, setRows] = useState<AccessView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [candidateSearchInput, setCandidateSearchInput] = useState('');
  const [candidateSearch, setCandidateSearch] = useState('');
  const [candidates, setCandidates] = useState<AccessView[]>([]);
  const [candidatesLoading, setCandidatesLoading] = useState(false);
  const [candidatesFailed, setCandidatesFailed] = useState(false);
  const [candidateReloadNonce, setCandidateReloadNonce] = useState(0);
  const [selectedAppIds, setSelectedAppIds] = useState<Set<string>>(() => new Set());
  const [adding, setAdding] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<AccessView | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    let active = true;
    Promise.all([
      fetchGroups({ pageNumber: 1, pageSize: 100 })
        .then((result) =>
          (result.rows ?? []).flatMap((group) =>
            group.id ? [{ value: group.id, label: group.groupName ?? group.id }] : []
          )
        )
        .catch(() => []),
      fetchUsers({ pageNumber: 1, pageSize: 100 })
        .then((result) =>
          (result.rows ?? []).flatMap((user) =>
            user.id
              ? [
                  {
                    value: user.id,
                    label: [user.displayName, user.username].filter(Boolean).join(' · ') || user.id
                  }
                ]
              : []
          )
        )
        .catch(() => []),
      fetchOrganizationTree()
        .then((tree) => buildOrgOptions(tree.nodes ?? []))
        .catch(() => [])
    ])
      .then(([groups, users, organizations]) => {
        if (!active) {
          return;
        }
        setGroupOptions(groups);
        setUserOptions(users);
        setOrgOptions(organizations);
      })
      .finally(() => {
        if (active) {
          setSubjectLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, []);

  const subjectTypeItems = useMemo(
    () => [
      { value: SUBJECT_ALL, label: t('accessControl.subject.all') },
      { value: SUBJECT_GROUP, label: t('accessControl.subject.group') },
      { value: SUBJECT_USER, label: t('accessControl.subject.user') },
      { value: SUBJECT_ORG, label: t('accessControl.subject.org') }
    ],
    [t]
  );

  const subjectOptions = useMemo(() => {
    if (subjectType === SUBJECT_GROUP) {
      return groupOptions;
    }
    if (subjectType === SUBJECT_USER) {
      return userOptions;
    }
    if (subjectType === SUBJECT_ORG) {
      return orgOptions;
    }
    return [];
  }, [groupOptions, orgOptions, subjectType, userOptions]);

  useEffect(() => {
    if (subjectType === SUBJECT_ALL || subjectLoading) {
      return;
    }
    if (!subjectOptions.some((option) => option.value === subjectId)) {
      setSubjectId(subjectOptions[0]?.value ?? '');
    }
  }, [subjectId, subjectLoading, subjectOptions, subjectType]);

  const subjectReady = subjectType === SUBJECT_ALL || (Boolean(subjectId) && subjectId !== '*');

  const selectedSubjectLabel =
    subjectType === SUBJECT_ALL
      ? t('accessControl.subject.all')
      : (subjectOptions.find((option) => option.value === subjectId)?.label ?? subjectId);

  function subjectDisplayName(access: AccessView): string {
    switch (access.subjectType) {
      case SUBJECT_ALL:
        return t('accessControl.subject.all');
      case SUBJECT_GROUP:
        return access.groupName || access.groupId || access.subjectId || '—';
      case SUBJECT_USER:
        return (
          userOptions.find((option) => option.value === access.subjectId)?.label ??
          access.subjectId ??
          '—'
        );
      case SUBJECT_ORG:
        return (
          orgOptions.find((option) => option.value === access.subjectId)?.label ??
          access.subjectId ??
          '—'
        );
      default:
        return access.subjectId || '—';
    }
  }

  const subjectPlaceholder =
    subjectType === SUBJECT_GROUP
      ? t('accessControl.subject.placeholderGroup')
      : subjectType === SUBJECT_USER
        ? t('accessControl.subject.placeholderUser')
        : t('accessControl.subject.placeholderOrg');

  const subjectEmptyHint =
    subjectType === SUBJECT_GROUP
      ? t('accessControl.subject.emptyGroup')
      : subjectType === SUBJECT_USER
        ? t('accessControl.subject.emptyUser')
        : t('accessControl.subject.emptyOrg');

  useEffect(() => {
    let active = true;

    if (!subjectReady) {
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

    fetchAppsInAccess({
      subjectType,
      subjectId: subjectType === SUBJECT_ALL ? '*' : subjectId,
      includeDescendants: subjectType === SUBJECT_ORG ? includeDescendants : undefined,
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
        if (!active) {
          return;
        }
        setFailed(true);
        const message = describeError(error, i18n.t('accessControl.loadFailed'));
        toast.error(i18n.t('accessControl.loadFailed'), {
          id: 'access-control-load',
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
  }, [
    includeDescendants,
    page,
    pageSize,
    reloadNonce,
    search,
    subjectId,
    subjectReady,
    subjectType
  ]);

  useEffect(() => {
    let active = true;

    if (!dialogOpen || !subjectReady) {
      setCandidates([]);
      setCandidatesLoading(false);
      return () => {
        active = false;
      };
    }

    setCandidatesLoading(true);
    setCandidatesFailed(false);

    fetchAppsNotInAccess({
      subjectType,
      subjectId: subjectType === SUBJECT_ALL ? '*' : subjectId,
      includeDescendants: subjectType === SUBJECT_ORG ? includeDescendants : undefined,
      appName: candidateSearch || undefined,
      pageNumber: 1,
      pageSize: 100
    })
      .then((result) => {
        if (active) {
          setCandidates(result.rows ?? []);
        }
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setCandidatesFailed(true);
        toast.error(describeError(error, t('accessControl.addDialog.loadFailed')), {
          id: 'access-candidates-load'
        });
      })
      .finally(() => {
        if (active) {
          setCandidatesLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [
    candidateReloadNonce,
    candidateSearch,
    dialogOpen,
    includeDescendants,
    subjectId,
    subjectReady,
    subjectType,
    t
  ]);

  const candidateAppIds = useMemo(
    () =>
      candidates.flatMap((candidate) =>
        candidate.appId ? [candidate.appId] : candidate.id ? [candidate.id] : []
      ),
    [candidates]
  );

  const allCandidatesSelected =
    candidateAppIds.length > 0 && candidateAppIds.every((appId) => selectedAppIds.has(appId));

  function setFieldSubjectType(value: string) {
    setSubjectType(value);
    setSubjectId(value === SUBJECT_ALL ? '*' : '');
    setIncludeDescendants(false);
    setPage(1);
  }

  function setFieldSubject(value: string) {
    setSubjectId(value);
    setPage(1);
  }

  function setFieldIncludeDescendants(value: boolean) {
    setIncludeDescendants(value);
    setPage(1);
  }

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPage(1);
    setSearch(searchInput.trim());
  }

  function openAddDialog() {
    if (!subjectReady) {
      toast.error(t('accessControl.selectSubjectRequired'), { id: 'access-subject-required' });
      return;
    }
    setCandidateSearchInput('');
    setCandidateSearch('');
    setSelectedAppIds(new Set());
    setCandidateReloadNonce((value) => value + 1);
    setDialogOpen(true);
  }

  function toggleCandidate(appId: string, checked: boolean) {
    setSelectedAppIds((current) => {
      const next = new Set(current);
      if (checked) {
        next.add(appId);
      } else {
        next.delete(appId);
      }
      return next;
    });
  }

  function toggleAllCandidates(checked: boolean) {
    setSelectedAppIds(new Set(checked ? candidateAppIds : []));
  }

  async function confirmAdd() {
    if (adding || selectedAppIds.size === 0) {
      return;
    }
    setAdding(true);
    try {
      await addAccess({
        appId: [...selectedAppIds].join(','),
        subjectType,
        subjectId: subjectType === SUBJECT_ALL ? '*' : subjectId,
        groupId: subjectType === SUBJECT_GROUP ? subjectId : undefined,
        includeDescendants: subjectType === SUBJECT_ORG ? includeDescendants : false
      });
      toast.success(t('accessControl.added'), { id: 'access-add' });
      setDialogOpen(false);
      setSelectedAppIds(new Set());
      setPage(1);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('accessControl.addFailed')), { id: 'access-add' });
    } finally {
      setAdding(false);
    }
  }

  async function confirmDelete() {
    if (!deleteTarget?.id || deleting) {
      return;
    }
    setDeleting(true);
    try {
      await deleteAccess([deleteTarget.id]);
      toast.success(t('accessControl.deleted'), { id: 'access-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('accessControl.deleteFailed')), {
        id: 'access-delete'
      });
    } finally {
      setDeleting(false);
    }
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('accessControl.title')}</h1>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {t('accessControl.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={openAddDialog}>
            <PlusIcon className="size-3.5" />
            {t('accessControl.add')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <div className="flex flex-wrap items-center gap-2 border-b p-3">
          <form onSubmit={handleSearch} className="flex flex-1 items-center gap-2">
            <Input
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
              placeholder={t('accessControl.searchPlaceholder')}
              className="h-8 max-w-xs"
            />
            <Button type="submit" variant="outline" size="sm">
              <SearchIcon className="size-3.5" />
              {t('accessControl.search')}
            </Button>
          </form>
          <Select
            value={subjectType}
            onValueChange={(value) => {
              if (value) {
                setFieldSubjectType(String(value));
              }
            }}
            items={subjectTypeItems}
          >
            <SelectTrigger size="sm" className="w-32">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {subjectTypeItems.map((item) => (
                <SelectItem key={item.value} value={item.value}>
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
          {subjectType !== SUBJECT_ALL ? (
            subjectLoading ? (
              <Input value="" disabled placeholder={t('common.loading')} className="h-7 w-48" />
            ) : subjectOptions.length === 0 ? (
              <Input value="" disabled placeholder={subjectEmptyHint} className="h-7 w-48" />
            ) : (
              <Select
                value={subjectId || undefined}
                onValueChange={(value) => {
                  if (value) {
                    setFieldSubject(String(value));
                  }
                }}
                items={subjectOptions}
              >
                <SelectTrigger size="sm" className="w-48">
                  <SelectValue placeholder={subjectPlaceholder} />
                </SelectTrigger>
                <SelectContent>
                  {subjectOptions.map((item) => (
                    <SelectItem
                      key={item.value}
                      value={item.value}
                      style={
                        item.depth === undefined
                          ? undefined
                          : { paddingLeft: `${0.375 + item.depth * 1.25}rem` }
                      }
                    >
                      {item.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            )
          ) : null}
          {subjectType === SUBJECT_ORG ? (
            <div className="flex items-center gap-2">
              <Checkbox
                id="access-include-descendants"
                checked={includeDescendants}
                onCheckedChange={(value) => setFieldIncludeDescendants(value === true)}
              />
              <label
                htmlFor="access-include-descendants"
                className="cursor-pointer text-sm text-muted-foreground"
              >
                {t('accessControl.subject.includeDescendants')}
              </label>
            </div>
          ) : null}
        </div>

        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>{t('accessControl.columns.app')}</TableHead>
              <TableHead>{t('accessControl.columns.subject')}</TableHead>
              <TableHead>{t('accessControl.columns.descendants')}</TableHead>
              <TableHead>{t('accessControl.columns.status')}</TableHead>
              <TableHead className="text-right">{t('accessControl.columns.actions')}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading || subjectLoading ? (
              Array.from({ length: 5 }).map((_, index) => (
                <TableRow key={`skeleton-${index}`}>
                  <TableCell colSpan={5}>
                    <Skeleton className="h-5 w-full" />
                  </TableCell>
                </TableRow>
              ))
            ) : rows.length === 0 ? (
              <TableRow>
                <TableCell colSpan={5} className="py-10 text-center text-sm text-muted-foreground">
                  {failed ? (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() => setReloadNonce((value) => value + 1)}
                    >
                      {t('common.retry')}
                    </Button>
                  ) : subjectReady ? (
                    t('accessControl.empty')
                  ) : (
                    t('accessControl.emptyNoSubject')
                  )}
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
                      <div className="flex flex-col gap-1">
                        <Badge variant="outline" className="w-fit font-normal">
                          {subjectTypeItems.find(
                            (item) => item.value === (access.subjectType ?? '')
                          )?.label ?? access.subjectType}
                        </Badge>
                        <span className="text-xs text-muted-foreground">
                          {subjectDisplayName(access)}
                        </span>
                      </div>
                    </TableCell>
                    <TableCell>
                      {access.subjectType === SUBJECT_ORG ? (
                        <Badge variant="outline" className="font-normal">
                          {access.includeDescendants === 1
                            ? t('accessControl.descendants.included')
                            : t('accessControl.descendants.currentOnly')}
                        </Badge>
                      ) : (
                        <span className="text-muted-foreground">—</span>
                      )}
                    </TableCell>
                    <TableCell>
                      <Badge
                        variant="outline"
                        className={
                          access.status === 1
                            ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                            : 'border-transparent bg-muted text-muted-foreground'
                        }
                      >
                        {access.status === 1
                          ? t('accessControl.status.active')
                          : t('accessControl.status.disabled')}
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

        <div className="flex flex-wrap items-center justify-between gap-3 border-t bg-muted/20 px-3 py-2">
          <p className="text-xs text-muted-foreground">
            {t('accessControl.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">
              {t('accessControl.pagination.pageSize')}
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
              {t('accessControl.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('accessControl.pagination.next')}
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
        <DialogContent className="flex max-h-[calc(100dvh-2rem)] flex-col gap-0 overflow-hidden p-0 sm:max-w-2xl">
          <DialogHeader className="border-b p-4 pr-12">
            <DialogTitle>{t('accessControl.addDialog.title')}</DialogTitle>
            <DialogDescription>
              {t('accessControl.addDialog.description', { subject: selectedSubjectLabel })}
            </DialogDescription>
          </DialogHeader>
          <div className="flex min-h-0 flex-1 flex-col">
            <div className="space-y-3 border-b p-4">
              <form
                onSubmit={(event) => {
                  event.preventDefault();
                  setSelectedAppIds(new Set());
                  setCandidateSearch(candidateSearchInput.trim());
                }}
                className="flex items-center gap-2"
              >
                <Input
                  value={candidateSearchInput}
                  onChange={(event) => setCandidateSearchInput(event.target.value)}
                  placeholder={t('accessControl.addDialog.searchPlaceholder')}
                  className="h-8"
                />
                <Button type="submit" variant="outline" size="sm">
                  <SearchIcon className="size-3.5" />
                  {t('accessControl.addDialog.search')}
                </Button>
              </form>
              <div className="flex items-center gap-2">
                <Checkbox
                  id="access-select-all-candidates"
                  checked={allCandidatesSelected}
                  disabled={candidateAppIds.length === 0}
                  onCheckedChange={(value) => toggleAllCandidates(value === true)}
                />
                <label
                  htmlFor="access-select-all-candidates"
                  className="cursor-pointer text-sm text-muted-foreground"
                >
                  {t('accessControl.addDialog.selectAll')}
                </label>
                <span className="ml-auto text-xs text-muted-foreground">
                  {t('accessControl.addDialog.selectedCount', {
                    count: selectedAppIds.size
                  })}
                </span>
              </div>
            </div>
            <div className="min-h-0 flex-1 overflow-y-auto overscroll-contain p-4">
              {candidatesLoading ? (
                <div className="space-y-2">
                  {Array.from({ length: 4 }).map((_, index) => (
                    <Skeleton key={`candidate-skeleton-${index}`} className="h-14 w-full" />
                  ))}
                </div>
              ) : candidatesFailed ? (
                <div className="py-8 text-center">
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={() => setCandidateReloadNonce((value) => value + 1)}
                  >
                    {t('common.retry')}
                  </Button>
                </div>
              ) : candidates.length === 0 ? (
                <p className="py-8 text-center text-sm text-muted-foreground">
                  {t('accessControl.addDialog.empty')}
                </p>
              ) : (
                <div className="space-y-2">
                  {candidates.map((candidate) => {
                    const appId = candidate.appId ?? candidate.id ?? '';
                    const iconSrc = appIconSrc(candidate.iconBase64);
                    return (
                      <div
                        key={candidate.id ?? appId}
                        className="flex items-center gap-3 rounded-lg border p-3"
                      >
                        <Checkbox
                          checked={selectedAppIds.has(appId)}
                          onCheckedChange={(value) => toggleCandidate(appId, value === true)}
                          aria-label={candidate.appName ?? appId}
                        />
                        <span className="grid size-8 shrink-0 place-items-center overflow-hidden rounded-lg bg-brand-soft text-brand">
                          {iconSrc ? (
                            <img src={iconSrc} alt="" className="size-full object-cover" />
                          ) : (
                            <AppWindowIcon className="size-4" />
                          )}
                        </span>
                        <div className="min-w-0">
                          <p className="truncate font-medium">
                            {candidate.appName || candidate.appId}
                          </p>
                          <p className="truncate font-mono text-xs text-muted-foreground">
                            {candidate.appId}
                          </p>
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
            <DialogFooter className="mx-0 mb-0 rounded-none">
              <Button
                type="button"
                variant="outline"
                disabled={adding}
                onClick={() => setDialogOpen(false)}
              >
                {t('accessControl.addDialog.cancel')}
              </Button>
              <Button
                type="button"
                disabled={adding || selectedAppIds.size === 0}
                onClick={() => void confirmAdd()}
              >
                {adding
                  ? t('accessControl.addDialog.adding')
                  : t('accessControl.addDialog.confirm')}
              </Button>
            </DialogFooter>
          </div>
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
            <AlertDialogTitle>{t('accessControl.deleteDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('accessControl.deleteDialog.description', {
                app: deleteTarget?.appName ?? deleteTarget?.appId ?? ''
              })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>
              {t('accessControl.deleteDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={deleting}
              onClick={(event) => {
                event.preventDefault();
                void confirmDelete();
              }}
            >
              {t('accessControl.deleteDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
