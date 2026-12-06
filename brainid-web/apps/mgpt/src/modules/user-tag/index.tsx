import { useEffect, useMemo, useState, type FormEvent } from 'react';

import {
  ChevronLeftIcon,
  ChevronRightIcon,
  PencilIcon,
  PlusIcon,
  RefreshCwIcon,
  TagIcon,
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
  createUserTag,
  deleteUserTag,
  fetchUserTags,
  updateUserTag,
  type UserTagView
} from '../../services/user-tags';

const PAGE_SIZES = [10, 20, 50];
const STATUS_ACTIVE = 1;
const STATUS_DISABLED = 0;
const COLOR_PATTERN = /^#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{6})$/;

type FormState = {
  id?: string;
  name: string;
  color: string;
  status: string;
};

function emptyForm(): FormState {
  return {
    name: '',
    color: '',
    status: String(STATUS_ACTIVE)
  };
}

function toForm(tag: UserTagView): FormState {
  return {
    id: tag.id,
    name: tag.name ?? '',
    color: tag.color ?? '',
    status: String(tag.status ?? STATUS_ACTIVE)
  };
}

export function UserTagPage() {
  const { t, locale } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [rows, setRows] = useState<UserTagView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<UserTagView | null>(null);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<UserTagView | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchUserTags(page, pageSize)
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
        const message = describeError(error, i18n.t('tags.loadFailed'));
        toast.error(i18n.t('tags.loadFailed'), {
          id: 'tags-load',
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
      { value: String(STATUS_ACTIVE), label: t('tags.status.active') },
      { value: String(STATUS_DISABLED), label: t('tags.status.disabled') }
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

  function openEdit(tag: UserTagView) {
    setEditing(tag);
    setForm(toForm(tag));
    setDialogOpen(true);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    const name = form.name.trim();
    if (!name) {
      toast.error(t('tags.form.nameRequired'), { id: 'tag-form' });
      return;
    }
    const color = form.color.trim();
    if (color && !COLOR_PATTERN.test(color)) {
      toast.error(t('tags.form.colorInvalid'), { id: 'tag-form' });
      return;
    }

    const payload = {
      name,
      color: color || undefined,
      status: Number(form.status)
    };

    setSaving(true);
    try {
      if (editing) {
        await updateUserTag(editing.id, payload);
        toast.success(t('tags.updated'), { id: 'tag-save' });
      } else {
        await createUserTag(payload);
        toast.success(t('tags.created'), { id: 'tag-save' });
      }
      setDialogOpen(false);
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('tags.saveFailed')), { id: 'tag-save' });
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
      await deleteUserTag(deleteTarget.id);
      toast.success(t('tags.deleted'), { id: 'tag-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('tags.deleteFailed')), { id: 'tag-delete' });
    } finally {
      setDeleting(false);
    }
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('tags.title')}</h1>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {t('tags.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={openCreate}>
            <PlusIcon className="size-3.5" />
            {t('tags.create')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <Table stickyLastColumn>
          <TableHeader>
            <TableRow>
              <TableHead>{t('tags.columns.name')}</TableHead>
              <TableHead>{t('tags.columns.status')}</TableHead>
              <TableHead>{t('tags.columns.createdBy')}</TableHead>
              <TableHead>{t('tags.columns.createdDate')}</TableHead>
              <TableHead className="text-right">{t('tags.columns.actions')}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading ? (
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
                  ) : (
                    t('tags.empty')
                  )}
                </TableCell>
              </TableRow>
            ) : (
              rows.map((tag) => (
                <TableRow key={tag.id}>
                  <TableCell>
                    <div className="flex min-w-0 items-center gap-2">
                      <span
                        aria-hidden="true"
                        className="size-2.5 shrink-0 rounded-full bg-muted-foreground/30"
                        style={tag.color ? { backgroundColor: tag.color } : undefined}
                      />
                      <span className="flex items-center gap-1.5 truncate font-medium">
                        <TagIcon className="size-3.5 text-muted-foreground" />
                        {tag.name}
                      </span>
                    </div>
                  </TableCell>
                  <TableCell>
                    <StatusBadge tone={tag.status === STATUS_ACTIVE ? 'success' : 'neutral'}>
                      {tag.status === STATUS_ACTIVE
                        ? t('tags.status.active')
                        : t('tags.status.disabled')}
                    </StatusBadge>
                  </TableCell>
                  <TableCell className="text-muted-foreground">{tag.createdBy || '—'}</TableCell>
                  <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                    {formatDate(tag.createdDate, locale)}
                  </TableCell>
                  <TableCell>
                    <div className="flex justify-end gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('tags.edit')}
                        onClick={() => openEdit(tag)}
                      >
                        <PencilIcon className="size-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('tags.delete')}
                        className="text-destructive hover:text-destructive"
                        onClick={() => setDeleteTarget(tag)}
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
            {t('tags.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">{t('tags.pagination.pageSize')}</span>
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
              {t('tags.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('tags.pagination.next')}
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
              {editing ? t('tags.form.editTitle') : t('tags.form.createTitle')}
            </DialogTitle>
            <DialogDescription>{t('tags.form.description')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleSubmit}>
            <FieldGroup className="grid gap-4">
              <Field>
                <FieldLabel htmlFor="tag-name">{t('tags.form.name')}</FieldLabel>
                <Input
                  id="tag-name"
                  value={form.name}
                  maxLength={100}
                  onChange={(event) => setField('name', event.target.value)}
                  required
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="tag-color">{t('tags.form.color')}</FieldLabel>
                <div className="flex items-center gap-2">
                  <span
                    aria-hidden="true"
                    className="size-6 shrink-0 rounded-md border border-border bg-muted-foreground/20"
                    style={
                      COLOR_PATTERN.test(form.color.trim())
                        ? { backgroundColor: form.color.trim() }
                        : undefined
                    }
                  />
                  <Input
                    id="tag-color"
                    value={form.color}
                    maxLength={32}
                    placeholder={t('tags.form.colorPlaceholder')}
                    onChange={(event) => setField('color', event.target.value)}
                  />
                </div>
                <p className="text-xs text-muted-foreground">{t('tags.form.colorHint')}</p>
              </Field>
              <Field>
                <FieldLabel>{t('tags.form.status')}</FieldLabel>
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
                {t('tags.form.cancel')}
              </Button>
              <Button type="submit" disabled={saving}>
                {saving ? t('tags.form.saving') : t('tags.form.submit')}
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
            <AlertDialogTitle>{t('tags.deleteDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('tags.deleteDialog.description', { name: deleteTarget?.name ?? '' })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>
              {t('tags.deleteDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={deleting}
              onClick={(event) => {
                event.preventDefault();
                void confirmDelete();
              }}
            >
              {t('tags.deleteDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
