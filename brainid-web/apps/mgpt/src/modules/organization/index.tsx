import { useEffect, useMemo, useState, type FormEvent } from 'react';

import {
  ChevronDownIcon,
  ChevronLeftIcon,
  ChevronRightIcon,
  PencilIcon,
  PlusIcon,
  RefreshCwIcon,
  SearchIcon,
  Trash2Icon
} from 'lucide-react';

import type { OrganizationView, TreeNodeView } from '@brainid/api-client';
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
import { formatDate } from '../../utils/date';
import {
  createOrganization,
  deleteOrganizations,
  fetchOrganizations,
  fetchOrganizationTree,
  updateOrganization
} from '../../services/organizations';
import { describeError, errorCode } from '../../utils/errors';

const PAGE_SIZES = [10, 20, 50];
const STATUS_ACTIVE = 1;
const STATUS_DISABLED = 4;
const ROOT_PARENT_VALUE = '__root__';

const ORGANIZATION_ERROR_KEYS: Record<string, string> = {
  ORGANIZATION_NOT_FOUND: 'organizations.errors.notFound',
  ORGANIZATION_PARENT_NOT_FOUND: 'organizations.errors.parentNotFound',
  ORGANIZATION_PARENT_SELF: 'organizations.errors.parentSelf',
  ORGANIZATION_PARENT_CYCLE: 'organizations.errors.parentCycle',
  ORGANIZATION_HAS_CHILDREN: 'organizations.errors.hasChildren',
  ROOT_ORGANIZATION_DELETE: 'organizations.errors.rootDelete'
};

type FormState = {
  id?: string;
  orgCode: string;
  orgName: string;
  fullName: string;
  parentId: string;
  type: string;
  sortIndex: string;
  status: string;
  description: string;
};

function emptyForm(): FormState {
  return {
    orgCode: '',
    orgName: '',
    fullName: '',
    parentId: '',
    type: '',
    sortIndex: '1',
    status: String(STATUS_ACTIVE),
    description: ''
  };
}

function toForm(organization: OrganizationView): FormState {
  return {
    id: organization.id,
    orgCode: organization.orgCode ?? '',
    orgName: organization.orgName ?? '',
    fullName: organization.fullName ?? '',
    parentId: organization.parentId ?? '',
    type: organization.type ?? '',
    sortIndex: String(organization.sortIndex ?? 1),
    status: String(organization.status ?? STATUS_ACTIVE),
    description: organization.description ?? ''
  };
}

function organizationErrorMessage(error: unknown, fallback: string): string {
  const code = errorCode(error);
  const key = code ? ORGANIZATION_ERROR_KEYS[code] : undefined;
  return key ? i18n.t(key) : describeError(error, fallback);
}

export function OrganizationPage() {
  const { t, locale } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [rows, setRows] = useState<OrganizationView[]>([]);
  const [treeNodes, setTreeNodes] = useState<TreeNodeView[]>([]);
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
  const [editing, setEditing] = useState<OrganizationView | null>(null);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<OrganizationView | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [collapsedKeys, setCollapsedKeys] = useState<Set<string>>(() => new Set());

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchOrganizations({ pageNumber: page, pageSize, orgName: search || undefined })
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
        const message = describeError(error, i18n.t('organizations.loadFailed'));
        toast.error(i18n.t('organizations.loadFailed'), {
          id: 'organizations-load',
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
  }, [page, pageSize, search, reloadNonce]);

  useEffect(() => {
    let active = true;
    fetchOrganizationTree()
      .then((tree) => {
        if (active) {
          setTreeNodes(tree.nodes ?? []);
        }
      })
      .catch(() => {
        if (active) {
          setTreeNodes([]);
        }
      });
    return () => {
      active = false;
    };
  }, [reloadNonce]);

  const parentByOrgId = useMemo(
    () =>
      new Map(
        treeNodes
          .filter((node): node is TreeNodeView & { key: string } => Boolean(node.key))
          .map((node) => [node.key, node.parentKey ?? ''])
      ),
    [treeNodes]
  );

  const depthByOrgId = useMemo(() => {
    const depths = new Map<string, number>();

    function depthOf(id: string): number {
      let depth = 0;
      let current = id;
      const visited = new Set<string>();
      while (current && !visited.has(current) && depth < 20) {
        visited.add(current);
        const parent = parentByOrgId.get(current);
        if (!parent || parent === current || parent === '0' || parent === '-1') {
          break;
        }
        depth += 1;
        current = parent;
      }
      return depth;
    }

    for (const node of treeNodes) {
      if (node.key) {
        depths.set(node.key, depthOf(node.key));
      }
    }

    for (const organization of rows) {
      if (organization.id && !depths.has(organization.id)) {
        depths.set(organization.id, depthOf(organization.id));
      }
    }
    return depths;
  }, [parentByOrgId, rows, treeNodes]);

  const rowsByParent = useMemo(() => {
    const byParent = new Map<string, OrganizationView[]>();
    for (const organization of rows) {
      const parentId = organization.parentId;
      if (!parentId) {
        continue;
      }
      const children = byParent.get(parentId) ?? [];
      children.push(organization);
      byParent.set(parentId, children);
    }
    return byParent;
  }, [rows]);

  const hiddenOrgIds = useMemo(() => {
    const hidden = new Set<string>();

    function hideChildren(parentId: string) {
      for (const child of rowsByParent.get(parentId) ?? []) {
        if (!child.id) {
          continue;
        }
        hidden.add(child.id);
        hideChildren(child.id);
      }
    }

    for (const key of collapsedKeys) {
      hideChildren(key);
    }
    return hidden;
  }, [collapsedKeys, rowsByParent]);

  const visibleRows = useMemo(
    () => rows.filter((organization) => !organization.id || !hiddenOrgIds.has(organization.id)),
    [hiddenOrgIds, rows]
  );

  const parentItems = useMemo(() => {
    const nodesByParent = new Map<string, TreeNodeView[]>();
    const keys = new Set(
      treeNodes.filter((node) => Boolean(node.key)).map((node) => node.key as string)
    );

    for (const node of treeNodes) {
      if (!node.key) {
        continue;
      }
      const parentKey =
        node.parentKey && node.parentKey !== node.key && keys.has(node.parentKey)
          ? node.parentKey
          : '';
      const children = nodesByParent.get(parentKey) ?? [];
      children.push(node);
      nodesByParent.set(parentKey, children);
    }

    const items: { value: string; label: string; depth: number }[] = [
      { value: ROOT_PARENT_VALUE, label: t('organizations.form.rootOption'), depth: 0 }
    ];
    const visited = new Set<string>();

    function visit(parentKey: string, depth: number) {
      const children = [...(nodesByParent.get(parentKey) ?? [])].sort(
        (left, right) =>
          ((left.attrs as OrganizationView | undefined)?.sortIndex ?? 0) -
            ((right.attrs as OrganizationView | undefined)?.sortIndex ?? 0) ||
          (left.codePath ?? left.title ?? '').localeCompare(right.codePath ?? right.title ?? '')
      );
      for (const node of children) {
        if (!node.key || visited.has(node.key) || node.key === form.id) {
          continue;
        }
        visited.add(node.key);
        items.push({
          value: node.key,
          label: node.title ?? node.key,
          depth
        });
        visit(node.key, depth + 1);
      }
    }

    visit('', 0);
    return items;
  }, [form.id, t, treeNodes]);

  const statusItems = useMemo(
    () => [
      { value: String(STATUS_ACTIVE), label: t('organizations.status.active') },
      { value: String(STATUS_DISABLED), label: t('organizations.status.disabled') }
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

  function openEdit(organization: OrganizationView) {
    setEditing(organization);
    setForm(toForm(organization));
    setDialogOpen(true);
  }

  function toggleCollapsed(id: string) {
    setCollapsedKeys((current) => {
      const next = new Set(current);
      if (next.has(id)) {
        next.delete(id);
      } else {
        next.add(id);
      }
      return next;
    });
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
    const orgCode = form.orgCode.trim();
    const orgName = form.orgName.trim();
    if (!orgCode) {
      toast.error(t('organizations.form.codeRequired'), { id: 'organization-form' });
      return;
    }
    if (!orgName) {
      toast.error(t('organizations.form.nameRequired'), { id: 'organization-form' });
      return;
    }

    const payload: OrganizationView = {
      id: form.id,
      orgCode,
      orgName,
      fullName: form.fullName.trim() || undefined,
      parentId: form.parentId || undefined,
      type: form.type.trim() || undefined,
      sortIndex: Number(form.sortIndex) || 0,
      status: Number(form.status),
      description: form.description.trim() || undefined
    };

    setSaving(true);
    try {
      if (editing) {
        await updateOrganization(payload);
        toast.success(t('organizations.updated'), { id: 'organization-save' });
      } else {
        await createOrganization(payload);
        toast.success(t('organizations.created'), { id: 'organization-save' });
      }
      setDialogOpen(false);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(organizationErrorMessage(error, t('organizations.saveFailed')), {
        id: 'organization-save'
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
      await deleteOrganizations(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('organizations.deleted'), { id: 'organization-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(organizationErrorMessage(error, t('organizations.deleteFailed')), {
        id: 'organization-delete'
      });
    } finally {
      setDeleting(false);
    }
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('organizations.title')}</h1>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {t('organizations.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={openCreate}>
            <PlusIcon className="size-3.5" />
            {t('organizations.create')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <div className="flex flex-wrap items-center gap-2 border-b p-3">
          <form onSubmit={handleSearch} className="flex flex-1 items-center gap-2">
            <Input
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
              placeholder={t('organizations.searchPlaceholder')}
              className="h-8 max-w-xs"
            />
            <Button type="submit" variant="outline" size="sm">
              <SearchIcon className="size-3.5" />
              {t('organizations.search')}
            </Button>
          </form>
        </div>

        <Table stickyLastColumn>
          <TableHeader>
            <TableRow>
              <TableHead>{t('organizations.columns.name')}</TableHead>
              <TableHead>{t('organizations.columns.code')}</TableHead>
              <TableHead>{t('organizations.columns.parent')}</TableHead>
              <TableHead>{t('organizations.columns.type')}</TableHead>
              <TableHead>{t('organizations.columns.status')}</TableHead>
              <TableHead className="text-right">{t('organizations.columns.sort')}</TableHead>
              <TableHead>{t('organizations.columns.updated')}</TableHead>
              <TableHead className="text-right">{t('organizations.columns.actions')}</TableHead>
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
                    t('organizations.empty')
                  )}
                </TableCell>
              </TableRow>
            ) : (
              visibleRows.map((organization) => {
                const hasChildren = organization.id
                  ? (rowsByParent.get(organization.id)?.length ?? 0) > 0
                  : false;
                const isCollapsed = organization.id ? collapsedKeys.has(organization.id) : false;
                const depth = organization.id ? (depthByOrgId.get(organization.id) ?? 0) : 0;
                return (
                  <TableRow key={organization.id}>
                    <TableCell>
                      <div
                        className="flex items-center gap-1"
                        style={{ paddingLeft: `${depth * 1.25}rem` }}
                      >
                        {hasChildren ? (
                          <Button
                            type="button"
                            variant="ghost"
                            size="icon-xs"
                            aria-label={
                              isCollapsed ? t('organizations.expand') : t('organizations.collapse')
                            }
                            onClick={() => organization.id && toggleCollapsed(organization.id)}
                          >
                            {isCollapsed ? (
                              <ChevronRightIcon className="size-3.5" />
                            ) : (
                              <ChevronDownIcon className="size-3.5" />
                            )}
                          </Button>
                        ) : (
                          <span className="size-6 shrink-0" />
                        )}
                        <div className="min-w-0">
                          <p className="truncate font-medium">{organization.orgName}</p>
                          {organization.fullName ? (
                            <p className="truncate text-xs text-muted-foreground">
                              {organization.fullName}
                            </p>
                          ) : null}
                        </div>
                      </div>
                    </TableCell>
                    <TableCell className="font-mono text-xs">{organization.orgCode}</TableCell>
                    <TableCell className="text-muted-foreground">
                      {organization.parentName || '—'}
                    </TableCell>
                    <TableCell className="text-muted-foreground">
                      {organization.type || '—'}
                    </TableCell>
                    <TableCell>
                      <Badge
                        variant="outline"
                        className={
                          organization.status === STATUS_ACTIVE
                            ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                            : 'border-transparent bg-muted text-muted-foreground'
                        }
                      >
                        {organization.status === STATUS_ACTIVE
                          ? t('organizations.status.active')
                          : t('organizations.status.disabled')}
                      </Badge>
                    </TableCell>
                    <TableCell className="text-right tabular-nums">
                      {organization.sortIndex ?? 0}
                    </TableCell>
                    <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                      {formatDate(organization.modifiedDate, locale)}
                    </TableCell>
                    <TableCell>
                      <div className="flex justify-end gap-1">
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon-sm"
                          aria-label={t('organizations.edit')}
                          onClick={() => openEdit(organization)}
                        >
                          <PencilIcon className="size-4" />
                        </Button>
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon-sm"
                          aria-label={t('organizations.delete')}
                          title={
                            organization.isPrimary === 1
                              ? t('organizations.rootDeleteHint')
                              : t('organizations.delete')
                          }
                          className="text-destructive hover:text-destructive"
                          disabled={organization.isPrimary === 1}
                          onClick={() => setDeleteTarget(organization)}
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
            {t('organizations.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">
              {t('organizations.pagination.pageSize')}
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
              {t('organizations.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('organizations.pagination.next')}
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
              {editing ? t('organizations.form.editTitle') : t('organizations.form.createTitle')}
            </DialogTitle>
            <DialogDescription>{t('organizations.form.description')}</DialogDescription>
          </DialogHeader>

          <form noValidate onSubmit={handleSubmit}>
            <FieldGroup>
              <div className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel htmlFor="org-code">{t('organizations.form.code')}</FieldLabel>
                  <Input
                    id="org-code"
                    value={form.orgCode}
                    onChange={(event) => setField('orgCode', event.target.value)}
                    autoFocus
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="org-name">{t('organizations.form.name')}</FieldLabel>
                  <Input
                    id="org-name"
                    value={form.orgName}
                    onChange={(event) => setField('orgName', event.target.value)}
                  />
                </Field>
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="org-full-name">
                    {t('organizations.form.fullName')}
                  </FieldLabel>
                  <Input
                    id="org-full-name"
                    value={form.fullName}
                    onChange={(event) => setField('fullName', event.target.value)}
                  />
                </Field>
                <Field className="sm:col-span-2">
                  <FieldLabel>{t('organizations.form.parent')}</FieldLabel>
                  <Select
                    value={form.parentId || ROOT_PARENT_VALUE}
                    onValueChange={(value) =>
                      setField('parentId', value === ROOT_PARENT_VALUE ? '' : String(value))
                    }
                    items={parentItems}
                  >
                    <SelectTrigger className="w-full">
                      <SelectValue placeholder={t('organizations.form.rootOption')} />
                    </SelectTrigger>
                    <SelectContent>
                      {parentItems.map((item) => (
                        <SelectItem
                          key={item.value}
                          value={item.value}
                          style={{ paddingLeft: `${0.375 + item.depth * 1.25}rem` }}
                        >
                          {item.label}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </Field>
                <Field>
                  <FieldLabel htmlFor="org-type">{t('organizations.form.type')}</FieldLabel>
                  <Input
                    id="org-type"
                    value={form.type}
                    placeholder={t('organizations.form.typePlaceholder')}
                    onChange={(event) => setField('type', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="org-sort">{t('organizations.form.sort')}</FieldLabel>
                  <Input
                    id="org-sort"
                    inputMode="numeric"
                    value={form.sortIndex}
                    onChange={(event) => setField('sortIndex', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel>{t('organizations.form.status')}</FieldLabel>
                  <Select
                    value={form.status}
                    onValueChange={(value) => setField('status', String(value))}
                    items={statusItems}
                  >
                    <SelectTrigger className="w-full">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value={String(STATUS_ACTIVE)}>
                        {t('organizations.status.active')}
                      </SelectItem>
                      <SelectItem value={String(STATUS_DISABLED)}>
                        {t('organizations.status.disabled')}
                      </SelectItem>
                    </SelectContent>
                  </Select>
                </Field>
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="org-description">{t('organizations.form.note')}</FieldLabel>
                  <Textarea
                    id="org-description"
                    rows={3}
                    value={form.description}
                    onChange={(event) => setField('description', event.target.value)}
                  />
                </Field>
              </div>
            </FieldGroup>

            <DialogFooter className="mt-6">
              <Button
                type="button"
                variant="outline"
                disabled={saving}
                onClick={() => setDialogOpen(false)}
              >
                {t('organizations.form.cancel')}
              </Button>
              <Button type="submit" disabled={saving}>
                {saving ? t('organizations.form.saving') : t('organizations.form.submit')}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <AlertDialog
        open={deleteTarget !== null}
        onOpenChange={(open) => {
          if (!open && !deleting) {
            setDeleteTarget(null);
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t('organizations.deleteDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('organizations.deleteDialog.description', {
                name: deleteTarget?.orgName ?? ''
              })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>
              {t('organizations.deleteDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              className="bg-destructive text-white hover:bg-destructive/90"
              disabled={deleting}
              onClick={(event) => {
                event.preventDefault();
                void confirmDelete();
              }}
            >
              {deleting ? t('common.loading') : t('organizations.deleteDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
