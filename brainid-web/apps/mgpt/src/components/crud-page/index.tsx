import { useEffect, useMemo, useRef, useState, type FormEvent, type ReactNode } from 'react';

import {
  ChevronLeftIcon,
  ChevronRightIcon,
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
import { useI18n } from '../../i18n';
import type { ApiPage, CrudValues } from '../../services/http';
import { describeError } from '../../utils/errors';

export type CrudFieldType =
  'text' | 'password' | 'number' | 'textarea' | 'select' | 'checkbox' | 'datetime' | 'json';

export interface CrudFieldOption {
  value: string;
  label: string;
}

export interface CrudField {
  name: string;
  label: string;
  type?: CrudFieldType;
  required?: boolean;
  placeholder?: string;
  help?: string;
  options?: CrudFieldOption[];
  min?: number;
  max?: number;
  rows?: number;
  editDisabled?: boolean;
}

export interface CrudColumn<T> {
  key: string;
  label: string;
  render?: (row: T) => ReactNode;
  className?: string;
}

interface CrudPageProps<T> {
  title: string;
  description?: string;
  embedded?: boolean;
  idPrefix: string;
  columns: CrudColumn<T>[];
  fields?: CrudField[];
  fetchPage: (page: number, size: number) => Promise<ApiPage<T>>;
  rowKey: (row: T) => string;
  createItem?: (values: CrudValues) => Promise<unknown>;
  updateItem?: (row: T, values: CrudValues) => Promise<unknown>;
  deleteItem?: (row: T) => Promise<unknown>;
  toForm?: (row?: T) => CrudValues;
  extraRowActions?: (row: T) => ReactNode;
  toolbar?: ReactNode;
  createLabel?: string;
  refreshLabel?: string;
  emptyLabel?: string;
  deleteTitle?: string;
  deleteDescription?: (row: T) => string;
  pageSize?: number;
  refreshKey?: number;
}

type FormState = Record<string, string | boolean>;

function toFormState(values: CrudValues | undefined): FormState {
  const next: FormState = {};
  if (!values) {
    return next;
  }
  for (const [key, value] of Object.entries(values)) {
    if (typeof value === 'boolean') {
      next[key] = value;
    } else if (value === undefined || value === null) {
      next[key] = '';
    } else {
      next[key] = String(value);
    }
  }
  return next;
}

export function CrudPage<T>({
  title,
  description,
  embedded = false,
  idPrefix,
  columns,
  fields = [],
  fetchPage,
  rowKey,
  createItem,
  updateItem,
  deleteItem,
  toForm,
  extraRowActions,
  toolbar,
  createLabel,
  refreshLabel,
  emptyLabel,
  deleteTitle,
  deleteDescription,
  pageSize: initialPageSize = 20,
  refreshKey = 0
}: CrudPageProps<T>) {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [rows, setRows] = useState<T[]>([]);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(initialPageSize);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<T | null>(null);
  const [form, setForm] = useState<FormState>({});
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<T | null>(null);
  const [deleting, setDeleting] = useState(false);
  const fetchPageRef = useRef(fetchPage);

  useEffect(() => {
    fetchPageRef.current = fetchPage;
  }, [fetchPage]);

  const pageSizes = useMemo(() => [10, 20, 50], []);
  const showActions = Boolean(updateItem || deleteItem || extraRowActions);
  const canCreate = Boolean(createItem && fields.length > 0);
  const heading = embedded ? 'h2' : 'h1';

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);
    fetchPageRef
      .current(page, pageSize)
      .then((result) => {
        if (!active) {
          return;
        }
        setRows(result.rows);
        setTotal(result.total);
        setTotalPage(result.totalPage);
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        toast.error(t('common.loadFailed'), {
          id: `${idPrefix}-load`,
          description: describeError(error, t('common.loadFailed')),
          action: {
            label: t('common.retry'),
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
  }, [idPrefix, page, pageSize, refreshKey, reloadNonce, t]);

  function openCreate() {
    setEditing(null);
    setForm(toFormState(toForm?.()));
    setDialogOpen(true);
  }

  function openEdit(row: T) {
    setEditing(row);
    setForm(toFormState(toForm?.(row)));
    setDialogOpen(true);
  }

  function setField(name: string, value: string | boolean) {
    setForm((current) => ({ ...current, [name]: value }));
  }

  function buildValues(): CrudValues {
    const values: CrudValues = {};
    for (const field of fields) {
      const raw = form[field.name];
      if (field.type === 'checkbox') {
        values[field.name] = Boolean(raw);
        continue;
      }
      const text = typeof raw === 'string' ? raw : '';
      if (!text.trim()) {
        values[field.name] = undefined;
        continue;
      }
      if (field.type === 'number') {
        values[field.name] = Number(text);
      } else if (field.type === 'json') {
        values[field.name] = JSON.parse(text);
      } else {
        values[field.name] = text.trim();
      }
    }
    return values;
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving || (!editing && !createItem) || (editing && !updateItem)) {
      return;
    }
    for (const field of fields) {
      const raw = form[field.name];
      if (field.required && (typeof raw !== 'string' || !raw.trim())) {
        toast.error(t('common.fieldRequired', { field: field.label }), {
          id: `${idPrefix}-form`
        });
        return;
      }
      if (field.type === 'json' && typeof raw === 'string' && raw.trim()) {
        try {
          JSON.parse(raw);
        } catch {
          toast.error(t('common.invalidJson', { field: field.label }), {
            id: `${idPrefix}-form`
          });
          return;
        }
      }
    }
    setSaving(true);
    try {
      const values = buildValues();
      if (editing) {
        await updateItem?.(editing, values);
        toast.success(t('common.updated'), { id: `${idPrefix}-save` });
      } else {
        await createItem?.(values);
        toast.success(t('common.created'), { id: `${idPrefix}-save` });
      }
      setDialogOpen(false);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: `${idPrefix}-save`
      });
    } finally {
      setSaving(false);
    }
  }

  async function confirmDelete() {
    if (!deleteTarget || deleting || !deleteItem) {
      return;
    }
    setDeleting(true);
    try {
      await deleteItem(deleteTarget);
      toast.success(t('common.deleted'), { id: `${idPrefix}-delete` });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('common.deleteFailed')), {
        id: `${idPrefix}-delete`
      });
    } finally {
      setDeleting(false);
    }
  }

  const Heading = heading;
  const columnCount = columns.length + (showActions ? 1 : 0);

  return (
    <div ref={scope} className="space-y-4">
      <header className="flex flex-wrap items-start justify-between gap-3">
        <div className="space-y-1">
          <Heading
            className={
              embedded
                ? 'font-heading text-lg font-semibold'
                : 'font-heading text-2xl font-semibold'
            }
          >
            {title}
          </Heading>
          {description ? <p className="text-sm text-muted-foreground">{description}</p> : null}
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {toolbar}
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {refreshLabel ?? t('common.refresh')}
          </Button>
          {canCreate ? (
            <Button type="button" size="sm" onClick={openCreate}>
              <PlusIcon className="size-3.5" />
              {createLabel ?? t('common.create')}
            </Button>
          ) : null}
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <Table stickyLastColumn={showActions}>
          <TableHeader>
            <TableRow>
              {columns.map((column) => (
                <TableHead key={column.key} className={column.className}>
                  {column.label}
                </TableHead>
              ))}
              {showActions ? (
                <TableHead className="text-right">{t('common.actions')}</TableHead>
              ) : null}
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading ? (
              Array.from({ length: 4 }).map((_, index) => (
                <TableRow key={`${idPrefix}-skeleton-${index}`}>
                  <TableCell colSpan={columnCount}>
                    <Skeleton className="h-5 w-full" />
                  </TableCell>
                </TableRow>
              ))
            ) : rows.length === 0 ? (
              <TableRow>
                <TableCell
                  colSpan={columnCount}
                  className="py-10 text-center text-sm text-muted-foreground"
                >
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
                    (emptyLabel ?? t('common.empty'))
                  )}
                </TableCell>
              </TableRow>
            ) : (
              rows.map((row) => (
                <TableRow key={rowKey(row)}>
                  {columns.map((column) => (
                    <TableCell key={column.key} className={column.className}>
                      {column.render
                        ? column.render(row)
                        : String((row as Record<string, unknown>)[column.key] ?? '—')}
                    </TableCell>
                  ))}
                  {showActions ? (
                    <TableCell>
                      <div className="flex justify-end gap-1">
                        {extraRowActions?.(row)}
                        {updateItem ? (
                          <Button
                            type="button"
                            variant="ghost"
                            size="icon-sm"
                            aria-label={t('common.edit')}
                            onClick={() => openEdit(row)}
                          >
                            <PencilIcon className="size-4" />
                          </Button>
                        ) : null}
                        {deleteItem ? (
                          <Button
                            type="button"
                            variant="ghost"
                            size="icon-sm"
                            aria-label={t('common.delete')}
                            className="text-destructive hover:text-destructive"
                            onClick={() => setDeleteTarget(row)}
                          >
                            <Trash2Icon className="size-4" />
                          </Button>
                        ) : null}
                      </div>
                    </TableCell>
                  ) : null}
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>

        <div className="flex flex-wrap items-center justify-between gap-3 border-t bg-muted/20 px-3 py-2">
          <p className="text-xs text-muted-foreground">
            {t('common.paginationSummary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">{t('common.pageSize')}</span>
            <Select
              value={String(pageSize)}
              onValueChange={(value) => {
                if (!value) {
                  return;
                }
                setPageSize(Number(value));
                setPage(1);
              }}
              items={pageSizes.map((size) => ({ value: String(size), label: String(size) }))}
            >
              <SelectTrigger size="sm" className="w-20">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {pageSizes.map((size) => (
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
              {t('common.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('common.next')}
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
        <DialogContent className="max-h-[85vh] overflow-y-auto sm:max-w-2xl">
          <DialogHeader>
            <DialogTitle>{editing ? t('common.editTitle') : t('common.createTitle')}</DialogTitle>
            <DialogDescription>{title}</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleSubmit}>
            <FieldGroup className="grid gap-4">
              {fields.map((field) => {
                const value = form[field.name];
                const disabled = Boolean(editing && field.editDisabled);
                if (field.type === 'checkbox') {
                  return (
                    <Field key={field.name} orientation="horizontal">
                      <Checkbox
                        id={`${idPrefix}-${field.name}`}
                        checked={Boolean(value)}
                        disabled={disabled}
                        onCheckedChange={(checked) => setField(field.name, checked === true)}
                      />
                      <FieldLabel htmlFor={`${idPrefix}-${field.name}`}>{field.label}</FieldLabel>
                    </Field>
                  );
                }
                if (field.type === 'select') {
                  return (
                    <Field key={field.name}>
                      <FieldLabel htmlFor={`${idPrefix}-${field.name}`}>{field.label}</FieldLabel>
                      <Select
                        value={typeof value === 'string' ? value : ''}
                        disabled={disabled}
                        onValueChange={(next) => setField(field.name, String(next ?? ''))}
                        items={field.options ?? []}
                      >
                        <SelectTrigger id={`${idPrefix}-${field.name}`} className="w-full">
                          <SelectValue placeholder={field.placeholder} />
                        </SelectTrigger>
                        <SelectContent>
                          {(field.options ?? []).map((option) => (
                            <SelectItem key={option.value} value={option.value}>
                              {option.label}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                      {field.help ? (
                        <p className="text-xs text-muted-foreground">{field.help}</p>
                      ) : null}
                    </Field>
                  );
                }
                if (field.type === 'textarea' || field.type === 'json') {
                  return (
                    <Field key={field.name}>
                      <FieldLabel htmlFor={`${idPrefix}-${field.name}`}>{field.label}</FieldLabel>
                      <Textarea
                        id={`${idPrefix}-${field.name}`}
                        value={typeof value === 'string' ? value : ''}
                        disabled={disabled}
                        placeholder={field.placeholder}
                        rows={field.rows ?? (field.type === 'json' ? 8 : 4)}
                        onChange={(event) => setField(field.name, event.target.value)}
                      />
                      {field.help ? (
                        <p className="text-xs text-muted-foreground">{field.help}</p>
                      ) : null}
                    </Field>
                  );
                }
                return (
                  <Field key={field.name}>
                    <FieldLabel htmlFor={`${idPrefix}-${field.name}`}>{field.label}</FieldLabel>
                    <Input
                      id={`${idPrefix}-${field.name}`}
                      type={
                        field.type === 'password'
                          ? 'password'
                          : field.type === 'datetime'
                            ? 'datetime-local'
                            : field.type === 'number'
                              ? 'number'
                              : 'text'
                      }
                      value={typeof value === 'string' ? value : ''}
                      disabled={disabled}
                      placeholder={field.placeholder}
                      min={field.min}
                      max={field.max}
                      onChange={(event) => setField(field.name, event.target.value)}
                    />
                    {field.help ? (
                      <p className="text-xs text-muted-foreground">{field.help}</p>
                    ) : null}
                  </Field>
                );
              })}
            </FieldGroup>
            <DialogFooter className="mt-6">
              <Button
                type="button"
                variant="outline"
                disabled={saving}
                onClick={() => setDialogOpen(false)}
              >
                {t('common.cancel')}
              </Button>
              <Button type="submit" disabled={saving}>
                {saving ? t('common.saving') : t('common.save')}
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
            <AlertDialogTitle>{deleteTitle ?? t('common.deleteTitle')}</AlertDialogTitle>
            <AlertDialogDescription>
              {deleteTarget && deleteDescription
                ? deleteDescription(deleteTarget)
                : t('common.deleteDescription')}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>{t('common.cancel')}</AlertDialogCancel>
            <AlertDialogAction
              disabled={deleting}
              onClick={(event) => {
                event.preventDefault();
                void confirmDelete();
              }}
            >
              {deleting ? t('common.deleting') : t('common.delete')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
