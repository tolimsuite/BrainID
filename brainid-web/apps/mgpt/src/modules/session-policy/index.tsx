import { useEffect, useMemo, useState, type FormEvent } from 'react';

import {
  ChevronLeftIcon,
  ChevronRightIcon,
  GaugeIcon,
  PencilIcon,
  PlusIcon,
  RefreshCwIcon,
  Trash2Icon
} from 'lucide-react';

import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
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
  StatusBadge,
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
import { formatDate } from '../../utils/date';
import { describeError } from '../../utils/errors';
import {
  createSessionPolicy,
  deleteSessionPolicy,
  fetchSessionPolicies,
  updateSessionPolicy,
  type SessionPolicyView
} from '../../services/session-policies';

const PAGE_SIZES = [10, 20, 50];
const STATUS_ACTIVE = 1;
const STATUS_DISABLED = 0;
const MAX_CONCURRENT_LIMIT = 1000;
const IDLE_TIMEOUT_LIMIT = 86400;
const ABSOLUTE_TIMEOUT_LIMIT = 2592000;

type FormState = {
  id?: string;
  maxConcurrent: string;
  idleTimeoutSeconds: string;
  absoluteTimeoutSeconds: string;
  status: string;
};

function emptyForm(): FormState {
  return {
    maxConcurrent: '5',
    idleTimeoutSeconds: '1800',
    absoluteTimeoutSeconds: '28800',
    status: String(STATUS_ACTIVE)
  };
}

function toForm(policy: SessionPolicyView): FormState {
  return {
    id: policy.id,
    maxConcurrent: String(policy.maxConcurrent),
    idleTimeoutSeconds: String(policy.idleTimeoutSeconds),
    absoluteTimeoutSeconds: String(policy.absoluteTimeoutSeconds),
    status: String(policy.status)
  };
}

function durationLabel(seconds: number, translate: (key: string) => string): string {
  if (seconds > 0 && seconds % 86400 === 0) {
    return `${seconds / 86400} ${translate('sessionPolicies.units.days')}`;
  }
  if (seconds > 0 && seconds % 3600 === 0) {
    return `${seconds / 3600} ${translate('sessionPolicies.units.hours')}`;
  }
  if (seconds > 0 && seconds % 60 === 0) {
    return `${seconds / 60} ${translate('sessionPolicies.units.minutes')}`;
  }
  return `${seconds} ${translate('sessionPolicies.units.seconds')}`;
}

export function SessionPolicyPage() {
  const { t, locale } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [rows, setRows] = useState<SessionPolicyView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<SessionPolicyView | null>(null);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<SessionPolicyView | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchSessionPolicies(page, pageSize)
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
        const message = describeError(error, i18n.t('sessionPolicies.loadFailed'));
        toast.error(i18n.t('sessionPolicies.loadFailed'), {
          id: 'session-policies-load',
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
  }, [page, pageSize, reloadNonce]);

  const statusItems = useMemo(
    () => [
      { value: String(STATUS_ACTIVE), label: t('sessionPolicies.status.active') },
      { value: String(STATUS_DISABLED), label: t('sessionPolicies.status.disabled') }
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

  function openEdit(policy: SessionPolicyView) {
    setEditing(policy);
    setForm(toForm(policy));
    setDialogOpen(true);
  }

  function validate(): string | null {
    const maxConcurrent = Number(form.maxConcurrent);
    const idle = Number(form.idleTimeoutSeconds);
    const absolute = Number(form.absoluteTimeoutSeconds);
    if (
      !Number.isInteger(maxConcurrent) ||
      maxConcurrent < 1 ||
      maxConcurrent > MAX_CONCURRENT_LIMIT
    ) {
      return t('sessionPolicies.form.maxConcurrentInvalid');
    }
    if (!Number.isInteger(idle) || idle < 60 || idle > IDLE_TIMEOUT_LIMIT) {
      return t('sessionPolicies.form.idleTimeoutInvalid');
    }
    if (!Number.isInteger(absolute) || absolute < 60 || absolute > ABSOLUTE_TIMEOUT_LIMIT) {
      return t('sessionPolicies.form.absoluteTimeoutInvalid');
    }
    if (idle > absolute) {
      return t('sessionPolicies.form.timeoutOrder');
    }
    return null;
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    const invalid = validate();
    if (invalid) {
      toast.error(invalid, { id: 'session-policy-form' });
      return;
    }

    const payload = {
      maxConcurrent: Number(form.maxConcurrent),
      idleTimeoutSeconds: Number(form.idleTimeoutSeconds),
      absoluteTimeoutSeconds: Number(form.absoluteTimeoutSeconds),
      status: Number(form.status)
    };

    setSaving(true);
    try {
      if (editing) {
        await updateSessionPolicy(editing.id, payload);
        toast.success(t('sessionPolicies.updated'), { id: 'session-policy-save' });
      } else {
        await createSessionPolicy(payload);
        toast.success(t('sessionPolicies.created'), { id: 'session-policy-save' });
      }
      setDialogOpen(false);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('sessionPolicies.saveFailed')), {
        id: 'session-policy-save'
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
      await deleteSessionPolicy(deleteTarget.id);
      toast.success(t('sessionPolicies.deleted'), { id: 'session-policy-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('sessionPolicies.deleteFailed')), {
        id: 'session-policy-delete'
      });
    } finally {
      setDeleting(false);
    }
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('sessionPolicies.title')}</h1>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {t('sessionPolicies.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={openCreate}>
            <PlusIcon className="size-3.5" />
            {t('sessionPolicies.create')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <Table stickyLastColumn>
          <TableHeader>
            <TableRow>
              <TableHead>{t('sessionPolicies.columns.maxConcurrent')}</TableHead>
              <TableHead>{t('sessionPolicies.columns.idleTimeout')}</TableHead>
              <TableHead>{t('sessionPolicies.columns.absoluteTimeout')}</TableHead>
              <TableHead>{t('sessionPolicies.columns.status')}</TableHead>
              <TableHead>{t('sessionPolicies.columns.updated')}</TableHead>
              <TableHead className="text-right">{t('sessionPolicies.columns.actions')}</TableHead>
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
                    t('sessionPolicies.empty')
                  )}
                </TableCell>
              </TableRow>
            ) : (
              rows.map((policy) => (
                <TableRow key={policy.id}>
                  <TableCell>
                    <span className="flex items-center gap-2 font-medium">
                      <GaugeIcon className="size-4 text-muted-foreground" />
                      {policy.maxConcurrent}
                    </span>
                  </TableCell>
                  <TableCell className="text-muted-foreground">
                    {durationLabel(policy.idleTimeoutSeconds, t)}
                  </TableCell>
                  <TableCell className="text-muted-foreground">
                    {durationLabel(policy.absoluteTimeoutSeconds, t)}
                  </TableCell>
                  <TableCell>
                    <StatusBadge tone={policy.status === STATUS_ACTIVE ? 'success' : 'neutral'}>
                      {policy.status === STATUS_ACTIVE
                        ? t('sessionPolicies.status.active')
                        : t('sessionPolicies.status.disabled')}
                    </StatusBadge>
                  </TableCell>
                  <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                    {formatDate(policy.modifiedDate ?? policy.createdDate, locale)}
                  </TableCell>
                  <TableCell>
                    <div className="flex justify-end gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('sessionPolicies.edit')}
                        onClick={() => openEdit(policy)}
                      >
                        <PencilIcon className="size-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('sessionPolicies.delete')}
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
            {t('sessionPolicies.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">
              {t('sessionPolicies.pagination.pageSize')}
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
              {t('sessionPolicies.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('sessionPolicies.pagination.next')}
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
        <DialogContent className="sm:max-w-lg">
          <DialogHeader>
            <DialogTitle>
              {editing
                ? t('sessionPolicies.form.editTitle')
                : t('sessionPolicies.form.createTitle')}
            </DialogTitle>
            <DialogDescription>{t('sessionPolicies.form.description')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleSubmit}>
            <FieldGroup className="grid gap-4">
              <Field>
                <FieldLabel htmlFor="session-policy-max-concurrent">
                  {t('sessionPolicies.form.maxConcurrent')}
                </FieldLabel>
                <Input
                  id="session-policy-max-concurrent"
                  type="number"
                  inputMode="numeric"
                  min={1}
                  max={MAX_CONCURRENT_LIMIT}
                  value={form.maxConcurrent}
                  onChange={(event) => setField('maxConcurrent', event.target.value)}
                  required
                />
                <p className="text-xs text-muted-foreground">
                  {t('sessionPolicies.form.maxConcurrentHint')}
                </p>
              </Field>
              <Field>
                <FieldLabel htmlFor="session-policy-idle">
                  {t('sessionPolicies.form.idleTimeout')}
                </FieldLabel>
                <Input
                  id="session-policy-idle"
                  type="number"
                  inputMode="numeric"
                  min={60}
                  max={IDLE_TIMEOUT_LIMIT}
                  value={form.idleTimeoutSeconds}
                  onChange={(event) => setField('idleTimeoutSeconds', event.target.value)}
                  required
                />
                <p className="text-xs text-muted-foreground">
                  {t('sessionPolicies.form.idleTimeoutHint')}
                </p>
              </Field>
              <Field>
                <FieldLabel htmlFor="session-policy-absolute">
                  {t('sessionPolicies.form.absoluteTimeout')}
                </FieldLabel>
                <Input
                  id="session-policy-absolute"
                  type="number"
                  inputMode="numeric"
                  min={60}
                  max={ABSOLUTE_TIMEOUT_LIMIT}
                  value={form.absoluteTimeoutSeconds}
                  onChange={(event) => setField('absoluteTimeoutSeconds', event.target.value)}
                  required
                />
                <p className="text-xs text-muted-foreground">
                  {t('sessionPolicies.form.absoluteTimeoutHint')}
                </p>
              </Field>
              <Field>
                <FieldLabel>{t('sessionPolicies.form.status')}</FieldLabel>
                <Select
                  value={form.status}
                  onValueChange={(value) => setField('status', String(value))}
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
            <DialogFooter className="mt-6">
              <Button
                type="button"
                variant="outline"
                disabled={saving}
                onClick={() => setDialogOpen(false)}
              >
                {t('sessionPolicies.form.cancel')}
              </Button>
              <Button type="submit" disabled={saving}>
                {saving ? t('sessionPolicies.form.saving') : t('sessionPolicies.form.submit')}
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
            <AlertDialogTitle>{t('sessionPolicies.deleteDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('sessionPolicies.deleteDialog.description')}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>
              {t('sessionPolicies.deleteDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={deleting}
              onClick={(event) => {
                event.preventDefault();
                void confirmDelete();
              }}
            >
              {t('sessionPolicies.deleteDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
