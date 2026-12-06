import { useEffect, useMemo, useState, type FormEvent } from 'react';

import {
  ChevronLeftIcon,
  ChevronRightIcon,
  PencilIcon,
  PlusIcon,
  RefreshCwIcon,
  SendIcon,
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
  createSiemTarget,
  deleteSiemTarget,
  fetchSiemTargets,
  testSiemTarget,
  updateSiemTarget,
  type SiemTargetRequest,
  type SiemTargetView
} from '../../services/siem';

const PAGE_SIZES = [10, 20, 50];
const STATUS_ACTIVE = 1;
const STATUS_DISABLED = 0;
const FACILITY_LIMIT = 23;

type FormState = {
  id?: string;
  name: string;
  host: string;
  port: string;
  protocol: string;
  format: string;
  facility: string;
  tls: boolean;
  status: string;
};

function emptyForm(): FormState {
  return {
    name: '',
    host: '',
    port: '514',
    protocol: 'UDP',
    format: 'RFC5424',
    facility: '1',
    tls: false,
    status: String(STATUS_ACTIVE)
  };
}

function toForm(target: SiemTargetView): FormState {
  return {
    id: target.id,
    name: target.name ?? '',
    host: target.host ?? '',
    port: String(target.port ?? 514),
    protocol: target.protocol ?? 'UDP',
    format: target.format ?? 'RFC5424',
    facility: String(target.facility ?? 1),
    tls: Boolean(target.tls),
    status: String(target.status ?? STATUS_ACTIVE)
  };
}

export function SiemPage() {
  const { t, locale } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [rows, setRows] = useState<SiemTargetView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<SiemTargetView | null>(null);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<SiemTargetView | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [testTarget, setTestTarget] = useState<SiemTargetView | null>(null);
  const [testing, setTesting] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchSiemTargets(page, pageSize)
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
        const message = describeError(error, i18n.t('siem.loadFailed'));
        toast.error(i18n.t('siem.loadFailed'), {
          id: 'siem-load',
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
      { value: String(STATUS_ACTIVE), label: t('siem.status.active') },
      { value: String(STATUS_DISABLED), label: t('siem.status.disabled') }
    ],
    [t]
  );

  const protocolItems = useMemo(
    () => [
      { value: 'UDP', label: 'UDP' },
      { value: 'TCP', label: 'TCP' }
    ],
    []
  );

  const formatItems = useMemo(
    () => [
      { value: 'RFC5424', label: 'RFC 5424' },
      { value: 'CEF', label: 'CEF' }
    ],
    []
  );

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    setEditing(null);
    setForm(emptyForm());
    setDialogOpen(true);
  }

  function openEdit(target: SiemTargetView) {
    setEditing(target);
    setForm(toForm(target));
    setDialogOpen(true);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    const name = form.name.trim();
    const host = form.host.trim();
    const port = Number(form.port);
    const facility = Number(form.facility);
    if (!name) {
      toast.error(t('siem.form.nameRequired'), { id: 'siem-form' });
      return;
    }
    if (!host) {
      toast.error(t('siem.form.hostRequired'), { id: 'siem-form' });
      return;
    }
    if (!Number.isInteger(port) || port < 1 || port > 65535) {
      toast.error(t('siem.form.portInvalid'), { id: 'siem-form' });
      return;
    }
    if (!Number.isInteger(facility) || facility < 0 || facility > FACILITY_LIMIT) {
      toast.error(t('siem.form.facilityInvalid'), { id: 'siem-form' });
      return;
    }
    if (form.tls && form.protocol !== 'TCP') {
      toast.error(t('siem.form.tlsRequiresTcp'), { id: 'siem-form' });
      return;
    }

    const payload: SiemTargetRequest = {
      name,
      host,
      port,
      protocol: form.protocol,
      format: form.format,
      facility,
      tls: form.tls,
      status: Number(form.status)
    };

    setSaving(true);
    try {
      if (editing) {
        await updateSiemTarget(editing.id, payload);
        toast.success(t('siem.updated'), { id: 'siem-save' });
      } else {
        await createSiemTarget(payload);
        toast.success(t('siem.created'), { id: 'siem-save' });
      }
      setDialogOpen(false);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('siem.saveFailed')), { id: 'siem-save' });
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
      await deleteSiemTarget(deleteTarget.id);
      toast.success(t('siem.deleted'), { id: 'siem-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('siem.deleteFailed')), { id: 'siem-delete' });
    } finally {
      setDeleting(false);
    }
  }

  async function confirmTest() {
    if (!testTarget || testing) {
      return;
    }
    setTesting(true);
    try {
      const result = await testSiemTarget(testTarget.id);
      if (result.delivered) {
        toast.success(t('siem.test.delivered'), {
          id: 'siem-test',
          description: t('siem.test.deliveredDescription', { name: testTarget.name })
        });
      } else {
        toast.error(t('siem.test.undelivered'), {
          id: 'siem-test',
          description: result.error || t('siem.test.undeliveredDescription'),
          duration: 8000
        });
      }
      setTestTarget(null);
    } catch (error) {
      toast.error(describeError(error, t('siem.test.failed')), { id: 'siem-test' });
    } finally {
      setTesting(false);
    }
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('siem.title')}</h1>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {t('siem.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={openCreate}>
            <PlusIcon className="size-3.5" />
            {t('siem.create')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <Table stickyLastColumn>
          <TableHeader>
            <TableRow>
              <TableHead>{t('siem.columns.name')}</TableHead>
              <TableHead>{t('siem.columns.endpoint')}</TableHead>
              <TableHead>{t('siem.columns.format')}</TableHead>
              <TableHead>{t('siem.columns.facility')}</TableHead>
              <TableHead>{t('siem.columns.tls')}</TableHead>
              <TableHead>{t('siem.columns.status')}</TableHead>
              <TableHead>{t('siem.columns.createdDate')}</TableHead>
              <TableHead className="text-right">{t('siem.columns.actions')}</TableHead>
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
                    t('siem.empty')
                  )}
                </TableCell>
              </TableRow>
            ) : (
              rows.map((target) => (
                <TableRow key={target.id}>
                  <TableCell>
                    <p className="truncate font-medium">{target.name}</p>
                  </TableCell>
                  <TableCell className="font-mono text-xs text-muted-foreground">
                    {target.protocol.toLowerCase()}://{target.host}:{target.port}
                  </TableCell>
                  <TableCell>
                    <StatusBadge tone="info">{target.format}</StatusBadge>
                  </TableCell>
                  <TableCell className="text-muted-foreground">{target.facility}</TableCell>
                  <TableCell className="text-muted-foreground">
                    {target.tls ? t('siem.tls.enabled') : t('siem.tls.disabled')}
                  </TableCell>
                  <TableCell>
                    <StatusBadge tone={target.status === STATUS_ACTIVE ? 'success' : 'neutral'}>
                      {target.status === STATUS_ACTIVE
                        ? t('siem.status.active')
                        : t('siem.status.disabled')}
                    </StatusBadge>
                  </TableCell>
                  <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                    {formatDate(target.createdDate, locale)}
                  </TableCell>
                  <TableCell>
                    <div className="flex justify-end gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('siem.test.action')}
                        onClick={() => setTestTarget(target)}
                      >
                        <SendIcon className="size-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('siem.edit')}
                        onClick={() => openEdit(target)}
                      >
                        <PencilIcon className="size-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('siem.delete')}
                        className="text-destructive hover:text-destructive"
                        onClick={() => setDeleteTarget(target)}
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
            {t('siem.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">{t('siem.pagination.pageSize')}</span>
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
              {t('siem.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('siem.pagination.next')}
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
              {editing ? t('siem.form.editTitle') : t('siem.form.createTitle')}
            </DialogTitle>
            <DialogDescription>{t('siem.form.description')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleSubmit}>
            <FieldGroup className="grid gap-4 sm:grid-cols-2">
              <Field className="sm:col-span-2">
                <FieldLabel htmlFor="siem-name">{t('siem.form.name')}</FieldLabel>
                <Input
                  id="siem-name"
                  value={form.name}
                  maxLength={128}
                  onChange={(event) => setField('name', event.target.value)}
                  required
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="siem-host">{t('siem.form.host')}</FieldLabel>
                <Input
                  id="siem-host"
                  value={form.host}
                  maxLength={255}
                  placeholder={t('siem.form.hostPlaceholder')}
                  onChange={(event) => setField('host', event.target.value)}
                  required
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="siem-port">{t('siem.form.port')}</FieldLabel>
                <Input
                  id="siem-port"
                  type="number"
                  inputMode="numeric"
                  min={1}
                  max={65535}
                  value={form.port}
                  onChange={(event) => setField('port', event.target.value)}
                  required
                />
              </Field>
              <Field>
                <FieldLabel>{t('siem.form.protocol')}</FieldLabel>
                <Select
                  value={form.protocol}
                  onValueChange={(value) => {
                    const protocol = String(value);
                    setField('protocol', protocol);
                    if (protocol !== 'TCP') {
                      setField('tls', false);
                    }
                  }}
                  items={protocolItems}
                >
                  <SelectTrigger className="w-full">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {protocolItems.map((item) => (
                      <SelectItem key={item.value} value={item.value}>
                        {item.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </Field>
              <Field>
                <FieldLabel>{t('siem.form.format')}</FieldLabel>
                <Select
                  value={form.format}
                  onValueChange={(value) => setField('format', String(value))}
                  items={formatItems}
                >
                  <SelectTrigger className="w-full">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {formatItems.map((item) => (
                      <SelectItem key={item.value} value={item.value}>
                        {item.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </Field>
              <Field>
                <FieldLabel htmlFor="siem-facility">{t('siem.form.facility')}</FieldLabel>
                <Input
                  id="siem-facility"
                  type="number"
                  inputMode="numeric"
                  min={0}
                  max={FACILITY_LIMIT}
                  value={form.facility}
                  onChange={(event) => setField('facility', event.target.value)}
                  required
                />
                <p className="text-xs text-muted-foreground">{t('siem.form.facilityHint')}</p>
              </Field>
              <Field>
                <FieldLabel>{t('siem.form.status')}</FieldLabel>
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
              <Field orientation="horizontal" className="items-center sm:col-span-2">
                <Checkbox
                  id="siem-tls"
                  checked={form.tls}
                  disabled={form.protocol !== 'TCP'}
                  onCheckedChange={(value) => setField('tls', value === true)}
                />
                <FieldLabel htmlFor="siem-tls">{t('siem.form.tls')}</FieldLabel>
                <p className="text-xs text-muted-foreground">{t('siem.form.tlsHint')}</p>
              </Field>
            </FieldGroup>
            <DialogFooter className="mt-6">
              <Button
                type="button"
                variant="outline"
                disabled={saving}
                onClick={() => setDialogOpen(false)}
              >
                {t('siem.form.cancel')}
              </Button>
              <Button type="submit" disabled={saving}>
                {saving ? t('siem.form.saving') : t('siem.form.submit')}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <AlertDialog
        open={Boolean(testTarget)}
        onOpenChange={(open) => {
          if (!open && !testing) {
            setTestTarget(null);
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t('siem.test.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('siem.test.description', { name: testTarget?.name ?? '' })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={testing}>{t('siem.test.cancel')}</AlertDialogCancel>
            <AlertDialogAction
              disabled={testing}
              onClick={(event) => {
                event.preventDefault();
                void confirmTest();
              }}
            >
              {testing ? t('siem.test.sending') : t('siem.test.confirm')}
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
            <AlertDialogTitle>{t('siem.deleteDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('siem.deleteDialog.description', { name: deleteTarget?.name ?? '' })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>
              {t('siem.deleteDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={deleting}
              onClick={(event) => {
                event.preventDefault();
                void confirmDelete();
              }}
            >
              {t('siem.deleteDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
