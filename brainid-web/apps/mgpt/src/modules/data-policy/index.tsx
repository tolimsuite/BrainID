import { useEffect, useMemo, useState, type FormEvent } from 'react';

import {
  ChevronLeftIcon,
  ChevronRightIcon,
  DatabaseIcon,
  PencilIcon,
  PlusIcon,
  RefreshCwIcon,
  SearchIcon,
  ShieldCheckIcon,
  Trash2Icon
} from 'lucide-react';

import type {
  ApplicationDto,
  AttributeValue,
  ColumnMask,
  DataPolicyCondition,
  DataPolicyCreateRequest,
  DataPolicyUpdateRequest,
  DataPolicyValidateRequest,
  DataPolicyView,
  RowFilterNode
} from '@brainid/api-client';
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
  Textarea,
  toast
} from '@brainid/share-ui';

import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { i18n, useI18n } from '../../i18n';
import { fetchApplications } from '../../services/applications';
import {
  createDataPolicy,
  deleteDataPolicies,
  fetchDataPolicies,
  updateDataPolicy,
  validateDataPolicy
} from '../../services/data-policies';
import { fetchGroups } from '../../services/groups';
import { fetchRoles } from '../../services/roles';
import { fetchUsers } from '../../services/users';
import { describeError } from '../../utils/errors';

const PAGE_SIZES = [10, 20, 50];
const STATUS_ACTIVE = '1';
const STATUS_DISABLED = '9';
const DATASET_PATTERN = /^[a-z][a-z0-9_]{1,63}$/;

const SUBJECT_TYPE_OPTIONS = [
  { value: 'ALL', labelKey: 'dataPolicies.subjectTypes.all' },
  { value: 'GROUP', labelKey: 'dataPolicies.subjectTypes.group' },
  { value: 'ROLE', labelKey: 'dataPolicies.subjectTypes.role' },
  { value: 'USER', labelKey: 'dataPolicies.subjectTypes.user' }
] as const;

const EFFECT_OPTIONS = [
  { value: 'ALLOW', labelKey: 'dataPolicies.effects.allow' },
  { value: 'DENY', labelKey: 'dataPolicies.effects.deny' }
] as const;

const SCOPE_OPTIONS = [
  { value: 'ALL', labelKey: 'dataPolicies.scopes.all' },
  { value: 'NONE', labelKey: 'dataPolicies.scopes.none' },
  { value: 'SELF', labelKey: 'dataPolicies.scopes.self' },
  { value: 'DEPT', labelKey: 'dataPolicies.scopes.dept' },
  { value: 'DEPT_TREE', labelKey: 'dataPolicies.scopes.deptTree' },
  { value: 'CUSTOM', labelKey: 'dataPolicies.scopes.custom' }
] as const;

const SOURCE_OPTIONS = [
  { value: 'SUBJECT', labelKey: 'dataPolicies.sources.subject' },
  { value: 'RESOURCE', labelKey: 'dataPolicies.sources.resource' },
  { value: 'CONTEXT', labelKey: 'dataPolicies.sources.context' }
] as const;

const OP_OPTIONS = [
  { value: 'EQ', labelKey: 'dataPolicies.ops.eq' },
  { value: 'NE', labelKey: 'dataPolicies.ops.ne' },
  { value: 'IN', labelKey: 'dataPolicies.ops.in' },
  { value: 'NOT_IN', labelKey: 'dataPolicies.ops.notIn' },
  { value: 'GT', labelKey: 'dataPolicies.ops.gt' },
  { value: 'GE', labelKey: 'dataPolicies.ops.ge' },
  { value: 'LT', labelKey: 'dataPolicies.ops.lt' },
  { value: 'LE', labelKey: 'dataPolicies.ops.le' },
  { value: 'CONTAINS', labelKey: 'dataPolicies.ops.contains' }
] as const;

const MASK_STRATEGY_OPTIONS = [
  { value: 'HIDE', labelKey: 'dataPolicies.maskStrategies.hide' },
  { value: 'NULL', labelKey: 'dataPolicies.maskStrategies.null' },
  { value: 'MASK', labelKey: 'dataPolicies.maskStrategies.mask' },
  { value: 'PARTIAL', labelKey: 'dataPolicies.maskStrategies.partial' },
  { value: 'HASH', labelKey: 'dataPolicies.maskStrategies.hash' },
  { value: 'NONE', labelKey: 'dataPolicies.maskStrategies.none' }
] as const;

type SelectItemOption = { value: string; label: string };

type ConditionDraft = {
  source: string;
  field: string;
  op: string;
  values: string;
};

type MaskDraft = {
  column: string;
  strategy: string;
  mask: string;
  keepPrefix: string;
  keepSuffix: string;
};

type FormState = {
  id?: string;
  appId: string;
  dataset: string;
  action: string;
  subjectType: string;
  subjectId: string;
  effect: string;
  scope: string;
  priority: string;
  status: string;
  conditions: ConditionDraft[];
  rowFilter: string;
  columnMasks: MaskDraft[];
};

function emptyCondition(): ConditionDraft {
  return { source: 'SUBJECT', field: '', op: 'EQ', values: '' };
}

function emptyMask(): MaskDraft {
  return { column: '', strategy: 'PARTIAL', mask: '*', keepPrefix: '3', keepSuffix: '4' };
}

function emptyForm(appId = ''): FormState {
  return {
    appId,
    dataset: '',
    action: '',
    subjectType: 'GROUP',
    subjectId: '',
    effect: 'ALLOW',
    scope: 'ALL',
    priority: '100',
    status: STATUS_ACTIVE,
    conditions: [],
    rowFilter: '',
    columnMasks: []
  };
}

function toForm(policy: DataPolicyView): FormState {
  return {
    id: policy.id,
    appId: policy.appId ?? '',
    dataset: policy.dataset ?? '',
    action: policy.action ?? '',
    subjectType: policy.subjectType ?? 'GROUP',
    subjectId: policy.subjectId ?? '',
    effect: policy.effect ?? 'ALLOW',
    scope: policy.scope ?? 'ALL',
    priority: String(policy.priority ?? 100),
    status: String(policy.status ?? 1),
    conditions: (policy.conditions ?? []).map((condition) => ({
      source: condition.source,
      field: condition.field,
      op: condition.op,
      values: (condition.values ?? []).map((value) => value.value ?? '').join(', ')
    })),
    rowFilter: policy.rowFilter ? JSON.stringify(policy.rowFilter, null, 2) : '',
    columnMasks: (policy.columnMasks ?? []).map((mask) => ({
      column: mask.column ?? '',
      strategy: mask.strategy ?? 'HIDE',
      mask: mask.mask ?? '',
      keepPrefix: mask.keepPrefix === undefined ? '' : String(mask.keepPrefix),
      keepSuffix: mask.keepSuffix === undefined ? '' : String(mask.keepSuffix)
    }))
  };
}

function labelFor(items: SelectItemOption[], value: string | undefined | null): string {
  return items.find((item) => item.value === value)?.label ?? value ?? '—';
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

export function DataPolicyPage() {
  const { t, locale } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [apps, setApps] = useState<ApplicationDto[]>([]);
  const [appId, setAppId] = useState('');
  const [rows, setRows] = useState<DataPolicyView[]>([]);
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
  const [editing, setEditing] = useState<DataPolicyView | null>(null);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);
  const [validating, setValidating] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<DataPolicyView | null>(null);
  const [deleting, setDeleting] = useState(false);

  const [subjectOptions, setSubjectOptions] = useState<SelectItemOption[]>([]);
  const [subjectOptionsLoading, setSubjectOptionsLoading] = useState(false);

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

    fetchDataPolicies({
      appId,
      dataset: search || undefined,
      page,
      size: pageSize
    })
      .then((result) => {
        if (!active) {
          return;
        }
        setRows(result.rows ?? []);
        setTotal(result.records ?? 0);
        setTotalPage(result.totalPage ?? 0);
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        const message = describeError(error, i18n.t('dataPolicies.loadFailed'));
        toast.error(i18n.t('dataPolicies.loadFailed'), {
          id: 'data-policies-load',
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
  }, [appId, page, pageSize, reloadNonce, search]);

  useEffect(() => {
    let active = true;

    if (!dialogOpen || form.subjectType === 'ALL' || !form.appId) {
      setSubjectOptions([]);
      setSubjectOptionsLoading(false);
      return () => {
        active = false;
      };
    }

    setSubjectOptionsLoading(true);
    const load =
      form.subjectType === 'ROLE'
        ? fetchRoles({ appId: form.appId, pageNumber: 1, pageSize: 100 }).then((result) =>
            (result.rows ?? []).flatMap((role) =>
              role.id ? [{ value: role.id, label: role.roleName ?? role.id }] : []
            )
          )
        : form.subjectType === 'GROUP'
          ? fetchGroups({ pageNumber: 1, pageSize: 100 }).then((result) =>
              (result.rows ?? []).flatMap((group) =>
                group.id ? [{ value: group.id, label: group.groupName ?? group.id }] : []
              )
            )
          : fetchUsers({ pageNumber: 1, pageSize: 100 }).then((result) =>
              (result.rows ?? []).flatMap((user) =>
                user.id
                  ? [
                      {
                        value: user.id,
                        label:
                          [user.displayName, user.username].filter(Boolean).join(' · ') || user.id
                      }
                    ]
                  : []
              )
            );

    load
      .then((options) => {
        if (active) {
          setSubjectOptions(options);
        }
      })
      .catch(() => {
        if (active) {
          setSubjectOptions([]);
        }
      })
      .finally(() => {
        if (active) {
          setSubjectOptionsLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [dialogOpen, form.appId, form.subjectType]);

  const appItems = useMemo<SelectItemOption[]>(
    () =>
      apps.flatMap((application) =>
        application.id
          ? [{ value: application.id, label: application.appName ?? application.id }]
          : []
      ),
    [apps]
  );

  const subjectTypeItems = useMemo(
    () => SUBJECT_TYPE_OPTIONS.map((item) => ({ value: item.value, label: t(item.labelKey) })),
    [t]
  );
  const effectItems = useMemo(
    () => EFFECT_OPTIONS.map((item) => ({ value: item.value, label: t(item.labelKey) })),
    [t]
  );
  const scopeItems = useMemo(
    () => SCOPE_OPTIONS.map((item) => ({ value: item.value, label: t(item.labelKey) })),
    [t]
  );
  const sourceItems = useMemo(
    () => SOURCE_OPTIONS.map((item) => ({ value: item.value, label: t(item.labelKey) })),
    [t]
  );
  const opItems = useMemo(
    () => OP_OPTIONS.map((item) => ({ value: item.value, label: t(item.labelKey) })),
    [t]
  );
  const maskStrategyItems = useMemo(
    () => MASK_STRATEGY_OPTIONS.map((item) => ({ value: item.value, label: t(item.labelKey) })),
    [t]
  );
  const statusItems = useMemo(
    () => [
      { value: STATUS_ACTIVE, label: t('dataPolicies.status.active') },
      { value: STATUS_DISABLED, label: t('dataPolicies.status.disabled') }
    ],
    [t]
  );

  const subjectItems = useMemo<SelectItemOption[]>(() => {
    const current = form.subjectId.trim();
    if (!current || current === '*' || subjectOptions.some((item) => item.value === current)) {
      return subjectOptions;
    }
    return [{ value: current, label: current }, ...subjectOptions];
  }, [form.subjectId, subjectOptions]);

  const selectedApp = apps.find((application) => application.id === form.appId);

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function updateCondition(index: number, patch: Partial<ConditionDraft>) {
    setForm((current) => ({
      ...current,
      conditions: current.conditions.map((row, rowIndex) =>
        rowIndex === index ? { ...row, ...patch } : row
      )
    }));
  }

  function updateMask(index: number, patch: Partial<MaskDraft>) {
    setForm((current) => ({
      ...current,
      columnMasks: current.columnMasks.map((row, rowIndex) =>
        rowIndex === index ? { ...row, ...patch } : row
      )
    }));
  }

  function openCreate() {
    if (!appId) {
      toast.error(t('dataPolicies.selectAppRequired'), { id: 'data-policy-app' });
      return;
    }
    setEditing(null);
    setForm(emptyForm(appId));
    setDialogOpen(true);
  }

  function openEdit(policy: DataPolicyView) {
    setEditing(policy);
    setForm(toForm(policy));
    setDialogOpen(true);
  }

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPage(1);
    setSearch(searchInput.trim());
  }

  function buildRequest(current: FormState): DataPolicyCreateRequest {
    const dataset = current.dataset.trim();
    if (!DATASET_PATTERN.test(dataset)) {
      throw new Error(t('dataPolicies.form.datasetInvalid'));
    }

    const subjectId = current.subjectType === 'ALL' ? '*' : current.subjectId.trim();
    if (!subjectId) {
      throw new Error(t('dataPolicies.form.subjectRequired'));
    }

    const priorityRaw = current.priority.trim();
    let priority: number | undefined;
    if (priorityRaw) {
      const parsed = Number(priorityRaw);
      if (!Number.isInteger(parsed) || parsed < 0) {
        throw new Error(t('dataPolicies.form.priorityInvalid'));
      }
      priority = parsed;
    }

    const conditions: DataPolicyCondition[] = [];
    for (const draft of current.conditions) {
      const field = draft.field.trim();
      const rawValues = draft.values.trim();
      if (!field && !rawValues) {
        continue;
      }
      if (!field) {
        throw new Error(t('dataPolicies.form.conditionFieldRequired'));
      }
      if (!rawValues) {
        throw new Error(t('dataPolicies.form.conditionValuesRequired'));
      }
      const values: AttributeValue[] = rawValues
        .split(',')
        .map((value) => value.trim())
        .filter(Boolean)
        .map((value) => ({ type: 'STRING', value }));
      conditions.push({
        source: draft.source as DataPolicyCondition['source'],
        field,
        op: draft.op as DataPolicyCondition['op'],
        values
      });
    }

    const columnMasks: ColumnMask[] = [];
    for (const draft of current.columnMasks) {
      const column = draft.column.trim();
      const maskPattern = draft.mask.trim();
      if (!column && !maskPattern) {
        continue;
      }
      if (!column) {
        throw new Error(t('dataPolicies.form.maskColumnRequired'));
      }
      const strategy = draft.strategy as NonNullable<ColumnMask['strategy']>;
      if ((strategy === 'MASK' || strategy === 'PARTIAL') && !maskPattern) {
        throw new Error(t('dataPolicies.form.maskPatternRequired'));
      }
      let keepPrefix: number | undefined;
      let keepSuffix: number | undefined;
      if (strategy === 'PARTIAL') {
        keepPrefix = Number(draft.keepPrefix);
        keepSuffix = Number(draft.keepSuffix);
        if (
          !Number.isInteger(keepPrefix) ||
          keepPrefix < 0 ||
          !Number.isInteger(keepSuffix) ||
          keepSuffix < 0
        ) {
          throw new Error(t('dataPolicies.form.maskRangeInvalid'));
        }
      }
      columnMasks.push({
        column,
        strategy,
        ...(maskPattern ? { mask: maskPattern } : {}),
        ...(strategy === 'PARTIAL' ? { keepPrefix, keepSuffix } : {})
      });
    }

    let rowFilter: RowFilterNode | undefined;
    const rawRowFilter = current.rowFilter.trim();
    if (current.scope !== 'NONE' && rawRowFilter) {
      try {
        const parsed: unknown = JSON.parse(rawRowFilter);
        if (typeof parsed !== 'object' || parsed === null || Array.isArray(parsed)) {
          throw new Error('invalid');
        }
        rowFilter = parsed as RowFilterNode;
      } catch {
        throw new Error(t('dataPolicies.form.rowFilterInvalid'));
      }
    }
    if (current.scope === 'CUSTOM' && !rowFilter) {
      throw new Error(t('dataPolicies.form.rowFilterRequired'));
    }

    return {
      appId: current.appId,
      dataset,
      action: current.action.trim() || undefined,
      subjectType: current.subjectType as DataPolicyCreateRequest['subjectType'],
      subjectId,
      effect: current.effect as DataPolicyCreateRequest['effect'],
      priority,
      conditions,
      scope: current.scope as DataPolicyCreateRequest['scope'],
      rowFilter,
      columnMasks,
      status: Number(current.status)
    };
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving || validating) {
      return;
    }

    let request: DataPolicyCreateRequest;
    try {
      request = buildRequest(form);
    } catch (error) {
      toast.error(describeError(error, t('dataPolicies.saveFailed')), {
        id: 'data-policy-save'
      });
      return;
    }

    setSaving(true);
    try {
      if (editing?.id) {
        const updateRequest: DataPolicyUpdateRequest = { ...request, id: editing.id };
        await updateDataPolicy(updateRequest);
        toast.success(t('dataPolicies.updated'), { id: 'data-policy-save' });
      } else {
        await createDataPolicy(request);
        toast.success(t('dataPolicies.created'), { id: 'data-policy-save' });
      }
      setDialogOpen(false);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('dataPolicies.saveFailed')), {
        id: 'data-policy-save'
      });
    } finally {
      setSaving(false);
    }
  }

  async function handleValidate() {
    if (saving || validating) {
      return;
    }
    let request: DataPolicyCreateRequest;
    try {
      request = buildRequest(form);
    } catch (error) {
      toast.error(describeError(error, t('dataPolicies.validateFailed')), {
        id: 'data-policy-validate'
      });
      return;
    }

    setValidating(true);
    try {
      const validateRequest: DataPolicyValidateRequest = request;
      const result = await validateDataPolicy(validateRequest);
      if (result.valid) {
        toast.success(t('dataPolicies.validateOk'), { id: 'data-policy-validate' });
      } else {
        const description = (result.errors ?? [])
          .slice(0, 3)
          .map((error) => [error.field, error.message].filter(Boolean).join(' '))
          .join('; ');
        toast.error(t('dataPolicies.validateFailed'), {
          id: 'data-policy-validate',
          ...(description ? { description } : {})
        });
      }
    } catch (error) {
      toast.error(describeError(error, t('dataPolicies.validateFailed')), {
        id: 'data-policy-validate'
      });
    } finally {
      setValidating(false);
    }
  }

  async function confirmDelete() {
    if (!deleteTarget?.id || deleting) {
      return;
    }
    setDeleting(true);
    try {
      await deleteDataPolicies([deleteTarget.id]);
      toast.success(t('dataPolicies.deleted'), { id: 'data-policy-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('dataPolicies.deleteFailed')), {
        id: 'data-policy-delete'
      });
    } finally {
      setDeleting(false);
    }
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('dataPolicies.title')}</h1>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {t('dataPolicies.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={openCreate}>
            <PlusIcon className="size-3.5" />
            {t('dataPolicies.create')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <div className="flex flex-wrap items-center gap-2 border-b p-3">
          <form onSubmit={handleSearch} className="flex flex-1 items-center gap-2">
            <Input
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
              placeholder={t('dataPolicies.searchPlaceholder')}
              className="h-8 max-w-xs"
            />
            <Button type="submit" variant="outline" size="sm">
              <SearchIcon className="size-3.5" />
              {t('dataPolicies.search')}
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
              <SelectValue placeholder={t('dataPolicies.selectApp')} />
            </SelectTrigger>
            <SelectContent>
              {appItems.map((item) => (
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
              <TableHead>{t('dataPolicies.columns.dataset')}</TableHead>
              <TableHead>{t('dataPolicies.columns.subject')}</TableHead>
              <TableHead>{t('dataPolicies.columns.effect')}</TableHead>
              <TableHead>{t('dataPolicies.columns.scope')}</TableHead>
              <TableHead>{t('dataPolicies.columns.priority')}</TableHead>
              <TableHead>{t('dataPolicies.columns.status')}</TableHead>
              <TableHead>{t('dataPolicies.columns.updated')}</TableHead>
              <TableHead className="text-right">{t('dataPolicies.columns.actions')}</TableHead>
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
                    t('dataPolicies.empty')
                  )}
                </TableCell>
              </TableRow>
            ) : (
              rows.map((policy) => (
                <TableRow key={policy.id}>
                  <TableCell>
                    <div className="flex items-center gap-2">
                      <span className="grid size-8 shrink-0 place-items-center rounded-lg bg-brand-soft text-brand">
                        <DatabaseIcon className="size-4" />
                      </span>
                      <div className="min-w-0">
                        <p className="truncate font-mono text-sm font-medium">{policy.dataset}</p>
                        <p className="truncate text-xs text-muted-foreground">
                          {policy.action && policy.action !== '*'
                            ? policy.action
                            : t('dataPolicies.columns.allActions')}
                        </p>
                      </div>
                    </div>
                  </TableCell>
                  <TableCell>
                    <div className="flex flex-col gap-1">
                      <Badge variant="outline" className="w-fit font-normal">
                        {labelFor(subjectTypeItems, policy.subjectType)}
                      </Badge>
                      <span className="font-mono text-xs text-muted-foreground">
                        {policy.subjectId || '—'}
                      </span>
                    </div>
                  </TableCell>
                  <TableCell>
                    <Badge
                      variant="outline"
                      className={
                        policy.effect === 'DENY'
                          ? 'border-transparent bg-rose-500/10 text-rose-600 dark:text-rose-400'
                          : 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                      }
                    >
                      {labelFor(effectItems, policy.effect)}
                    </Badge>
                  </TableCell>
                  <TableCell className="text-sm text-muted-foreground">
                    {labelFor(scopeItems, policy.scope)}
                  </TableCell>
                  <TableCell className="font-mono text-sm">{policy.priority ?? 100}</TableCell>
                  <TableCell>
                    <Badge
                      variant="outline"
                      className={
                        policy.status === 1
                          ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                          : 'border-transparent bg-muted text-muted-foreground'
                      }
                    >
                      {policy.status === 1
                        ? t('dataPolicies.status.active')
                        : t('dataPolicies.status.disabled')}
                    </Badge>
                  </TableCell>
                  <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                    {formatDate(policy.modifiedDate, locale)}
                  </TableCell>
                  <TableCell>
                    <div className="flex justify-end gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('dataPolicies.edit')}
                        onClick={() => openEdit(policy)}
                      >
                        <PencilIcon className="size-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('dataPolicies.delete')}
                        className="text-destructive hover:text-destructive"
                        onClick={() => setDeleteTarget(policy)}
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
            {t('dataPolicies.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">
              {t('dataPolicies.pagination.pageSize')}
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
              {t('dataPolicies.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('dataPolicies.pagination.next')}
              <ChevronRightIcon className="size-3.5" />
            </Button>
          </div>
        </div>
      </Card>

      <Dialog
        open={dialogOpen}
        onOpenChange={(open) => {
          if (!saving && !validating) {
            setDialogOpen(open);
          }
        }}
      >
        <DialogContent className="flex max-h-[calc(100dvh-2rem)] flex-col gap-0 overflow-hidden p-0 sm:max-w-3xl">
          <DialogHeader className="border-b p-4 pr-12">
            <DialogTitle>
              {editing ? t('dataPolicies.form.editTitle') : t('dataPolicies.form.createTitle')}
            </DialogTitle>
            <DialogDescription>{t('dataPolicies.form.description')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
            <div className="min-h-0 flex-1 space-y-6 overflow-y-auto overscroll-contain p-4">
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel>{t('dataPolicies.form.app')}</FieldLabel>
                  <Input value={selectedApp?.appName ?? form.appId} disabled />
                </Field>
                <Field>
                  <FieldLabel htmlFor="data-policy-dataset">
                    {t('dataPolicies.form.dataset')}
                  </FieldLabel>
                  <Input
                    id="data-policy-dataset"
                    value={form.dataset}
                    placeholder="orders"
                    onChange={(event) => setField('dataset', event.target.value)}
                    required
                  />
                  <FieldDescription>{t('dataPolicies.form.datasetHint')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="data-policy-action">
                    {t('dataPolicies.form.action')}
                  </FieldLabel>
                  <Input
                    id="data-policy-action"
                    value={form.action}
                    placeholder={t('dataPolicies.form.actionPlaceholder')}
                    onChange={(event) => setField('action', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel>{t('dataPolicies.form.subjectType')}</FieldLabel>
                  <Select
                    value={form.subjectType}
                    onValueChange={(value) => {
                      if (!value) {
                        return;
                      }
                      const next = String(value);
                      setForm((current) => ({
                        ...current,
                        subjectType: next,
                        subjectId: next === 'ALL' ? '*' : ''
                      }));
                    }}
                    items={subjectTypeItems}
                  >
                    <SelectTrigger className="w-full">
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
                </Field>
                <Field>
                  <FieldLabel>{t('dataPolicies.form.subjectId')}</FieldLabel>
                  {form.subjectType === 'ALL' ? (
                    <>
                      <Input value="*" disabled />
                      <FieldDescription>{t('dataPolicies.form.subjectAllHint')}</FieldDescription>
                    </>
                  ) : subjectOptionsLoading ? (
                    <Input value="" disabled placeholder={t('common.loading')} />
                  ) : subjectOptions.length === 0 ? (
                    <Input
                      value={form.subjectId}
                      placeholder={t('dataPolicies.form.subjectIdPlaceholder')}
                      onChange={(event) => setField('subjectId', event.target.value)}
                    />
                  ) : (
                    <Select
                      value={form.subjectId || undefined}
                      onValueChange={(value) => {
                        if (value) {
                          setField('subjectId', String(value));
                        }
                      }}
                      items={subjectItems}
                    >
                      <SelectTrigger className="w-full">
                        <SelectValue placeholder={t('dataPolicies.form.subjectPlaceholder')} />
                      </SelectTrigger>
                      <SelectContent>
                        {subjectItems.map((item) => (
                          <SelectItem key={item.value} value={item.value}>
                            {item.label}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  )}
                </Field>
                <Field>
                  <FieldLabel>{t('dataPolicies.form.effect')}</FieldLabel>
                  <Select
                    value={form.effect}
                    onValueChange={(value) => {
                      if (value) {
                        setField('effect', String(value));
                      }
                    }}
                    items={effectItems}
                  >
                    <SelectTrigger className="w-full">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {effectItems.map((item) => (
                        <SelectItem key={item.value} value={item.value}>
                          {item.label}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </Field>
                <Field>
                  <FieldLabel>{t('dataPolicies.form.scope')}</FieldLabel>
                  <Select
                    value={form.scope}
                    onValueChange={(value) => {
                      if (value) {
                        setField('scope', String(value));
                      }
                    }}
                    items={scopeItems}
                  >
                    <SelectTrigger className="w-full">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {scopeItems.map((item) => (
                        <SelectItem key={item.value} value={item.value}>
                          {item.label}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </Field>
                <Field>
                  <FieldLabel htmlFor="data-policy-priority">
                    {t('dataPolicies.form.priority')}
                  </FieldLabel>
                  <Input
                    id="data-policy-priority"
                    type="number"
                    min={0}
                    value={form.priority}
                    onChange={(event) => setField('priority', event.target.value)}
                  />
                  <FieldDescription>{t('dataPolicies.form.priorityHint')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel>{t('dataPolicies.form.status')}</FieldLabel>
                  <Select
                    value={form.status}
                    onValueChange={(value) => {
                      if (value) {
                        setField('status', String(value));
                      }
                    }}
                    items={statusItems}
                  >
                    <SelectTrigger className="w-full">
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
                </Field>
              </FieldGroup>

              <section className="space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <p className="text-sm font-medium">{t('dataPolicies.form.conditions')}</p>
                    <p className="text-xs text-muted-foreground">
                      {t('dataPolicies.form.conditionsHint')}
                    </p>
                  </div>
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={() =>
                      setForm((current) => ({
                        ...current,
                        conditions: [...current.conditions, emptyCondition()]
                      }))
                    }
                  >
                    <PlusIcon className="size-3.5" />
                    {t('dataPolicies.form.addCondition')}
                  </Button>
                </div>
                {form.conditions.length === 0 ? (
                  <p className="rounded-md border border-dashed px-3 py-4 text-center text-xs text-muted-foreground">
                    {t('dataPolicies.form.conditionsEmpty')}
                  </p>
                ) : (
                  form.conditions.map((condition, index) => (
                    <div
                      key={`condition-${index}`}
                      className="grid items-start gap-2 rounded-lg border p-2 sm:grid-cols-[8rem_1fr_7rem_1.4fr_auto]"
                    >
                      <Select
                        value={condition.source}
                        onValueChange={(value) => {
                          if (value) {
                            updateCondition(index, { source: String(value) });
                          }
                        }}
                        items={sourceItems}
                      >
                        <SelectTrigger size="sm" className="w-full">
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          {sourceItems.map((item) => (
                            <SelectItem key={item.value} value={item.value}>
                              {item.label}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                      <Input
                        value={condition.field}
                        placeholder={t('dataPolicies.form.conditionFieldPlaceholder')}
                        className="h-8"
                        onChange={(event) => updateCondition(index, { field: event.target.value })}
                      />
                      <Select
                        value={condition.op}
                        onValueChange={(value) => {
                          if (value) {
                            updateCondition(index, { op: String(value) });
                          }
                        }}
                        items={opItems}
                      >
                        <SelectTrigger size="sm" className="w-full">
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          {opItems.map((item) => (
                            <SelectItem key={item.value} value={item.value}>
                              {item.label}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                      <Input
                        value={condition.values}
                        placeholder={t('dataPolicies.form.conditionValues')}
                        className="h-8"
                        onChange={(event) => updateCondition(index, { values: event.target.value })}
                      />
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('dataPolicies.form.removeCondition')}
                        onClick={() =>
                          setForm((current) => ({
                            ...current,
                            conditions: current.conditions.filter(
                              (_, rowIndex) => rowIndex !== index
                            )
                          }))
                        }
                      >
                        <Trash2Icon className="size-4" />
                      </Button>
                    </div>
                  ))
                )}
              </section>

              <section className="space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <p className="text-sm font-medium">{t('dataPolicies.form.columnMasks')}</p>
                    <p className="text-xs text-muted-foreground">
                      {t('dataPolicies.form.columnMasksHint')}
                    </p>
                  </div>
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={() =>
                      setForm((current) => ({
                        ...current,
                        columnMasks: [...current.columnMasks, emptyMask()]
                      }))
                    }
                  >
                    <PlusIcon className="size-3.5" />
                    {t('dataPolicies.form.addMask')}
                  </Button>
                </div>
                {form.columnMasks.length === 0 ? (
                  <p className="rounded-md border border-dashed px-3 py-4 text-center text-xs text-muted-foreground">
                    {t('dataPolicies.form.columnMasksEmpty')}
                  </p>
                ) : (
                  form.columnMasks.map((mask, index) => (
                    <div
                      key={`mask-${index}`}
                      className="grid items-start gap-2 rounded-lg border p-2 sm:grid-cols-[1fr_7rem_1fr_5rem_5rem_auto]"
                    >
                      <Input
                        value={mask.column}
                        placeholder={t('dataPolicies.form.maskColumnPlaceholder')}
                        className="h-8"
                        onChange={(event) => updateMask(index, { column: event.target.value })}
                      />
                      <Select
                        value={mask.strategy}
                        onValueChange={(value) => {
                          if (value) {
                            updateMask(index, { strategy: String(value) });
                          }
                        }}
                        items={maskStrategyItems}
                      >
                        <SelectTrigger size="sm" className="w-full">
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          {maskStrategyItems.map((item) => (
                            <SelectItem key={item.value} value={item.value}>
                              {item.label}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                      <Input
                        value={mask.mask}
                        placeholder={t('dataPolicies.form.maskPattern')}
                        className="h-8"
                        disabled={mask.strategy !== 'MASK' && mask.strategy !== 'PARTIAL'}
                        onChange={(event) => updateMask(index, { mask: event.target.value })}
                      />
                      <Input
                        type="number"
                        min={0}
                        value={mask.keepPrefix}
                        placeholder={t('dataPolicies.form.maskPrefix')}
                        className="h-8"
                        disabled={mask.strategy !== 'PARTIAL'}
                        onChange={(event) => updateMask(index, { keepPrefix: event.target.value })}
                      />
                      <Input
                        type="number"
                        min={0}
                        value={mask.keepSuffix}
                        placeholder={t('dataPolicies.form.maskSuffix')}
                        className="h-8"
                        disabled={mask.strategy !== 'PARTIAL'}
                        onChange={(event) => updateMask(index, { keepSuffix: event.target.value })}
                      />
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('dataPolicies.form.removeMask')}
                        onClick={() =>
                          setForm((current) => ({
                            ...current,
                            columnMasks: current.columnMasks.filter(
                              (_, rowIndex) => rowIndex !== index
                            )
                          }))
                        }
                      >
                        <Trash2Icon className="size-4" />
                      </Button>
                    </div>
                  ))
                )}
              </section>

              {form.scope !== 'NONE' ? (
                <Field>
                  <FieldLabel htmlFor="data-policy-row-filter">
                    {t('dataPolicies.form.rowFilter')}
                    {form.scope === 'CUSTOM' ? <span className="text-destructive">*</span> : null}
                  </FieldLabel>
                  <Textarea
                    id="data-policy-row-filter"
                    value={form.rowFilter}
                    placeholder={t('dataPolicies.form.rowFilterPlaceholder')}
                    className="min-h-24 font-mono text-xs"
                    onChange={(event) => setField('rowFilter', event.target.value)}
                  />
                  <FieldDescription>{t('dataPolicies.form.rowFilterHint')}</FieldDescription>
                </Field>
              ) : null}
            </div>

            <DialogFooter className="mx-0 mb-0 rounded-none">
              <Button
                type="button"
                variant="outline"
                disabled={saving || validating}
                onClick={() => void handleValidate()}
              >
                <ShieldCheckIcon className="size-3.5" />
                {validating ? t('dataPolicies.validating') : t('dataPolicies.validate')}
              </Button>
              <Button
                type="button"
                variant="outline"
                disabled={saving || validating}
                onClick={() => setDialogOpen(false)}
              >
                {t('dataPolicies.form.cancel')}
              </Button>
              <Button type="submit" disabled={saving || validating}>
                {saving ? t('dataPolicies.form.saving') : t('dataPolicies.form.submit')}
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
            <AlertDialogTitle>{t('dataPolicies.deleteDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('dataPolicies.deleteDialog.description', {
                dataset: deleteTarget?.dataset ?? '',
                subject: [
                  labelFor(subjectTypeItems, deleteTarget?.subjectType),
                  deleteTarget?.subjectId
                ]
                  .filter(Boolean)
                  .join(' ')
              })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>
              {t('dataPolicies.deleteDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={deleting}
              onClick={(event) => {
                event.preventDefault();
                void confirmDelete();
              }}
            >
              {t('dataPolicies.deleteDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
