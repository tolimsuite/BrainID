import { useEffect, useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { i18n, useI18n } from '../../../../i18n';
import {
  createUserTag,
  deleteUserTag,
  fetchUserTags,
  updateUserTag,
  type UserTagView
} from '../../../../services/user-tags';
import { describeError } from '../../../../utils/errors';
import { COLOR_PATTERN, emptyTagForm, toTagForm, toTagPayload, type TagForm } from '../model';

export function useUserTags() {
  const { t } = useI18n();

  const [rows, setRows] = useState<UserTagView[]>([]);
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
  const [editing, setEditing] = useState<UserTagView | null>(null);
  const [form, setForm] = useState<TagForm>(() => emptyTagForm());
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<UserTagView | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchUserTags(page, pageSize, search || undefined)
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
  }, [page, pageSize, search, reloadNonce]);

  function reload() {
    setReloadNonce((value) => value + 1);
  }

  function submitSearch() {
    setPage(1);
    setSearch(searchInput.trim());
  }

  function setField<K extends keyof TagForm>(key: K, value: TagForm[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    setEditing(null);
    setForm(emptyTagForm());
    setDialogOpen(true);
  }

  function openEdit(tag: UserTagView) {
    setEditing(tag);
    setForm(toTagForm(tag));
    setDialogOpen(true);
  }

  function changeDialogOpen(open: boolean) {
    if (!saving) {
      setDialogOpen(open);
    }
  }

  function closeDialog() {
    setDialogOpen(false);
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

    const payload = toTagPayload(form);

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

  function requestDelete(tag: UserTagView) {
    setDeleteTarget(tag);
  }

  function changeDeleteOpen(open: boolean) {
    if (!open && !deleting) {
      setDeleteTarget(null);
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

  function changePageSize(value: string) {
    if (!value) {
      return;
    }
    setPageSize(Number(value));
    setPage(1);
  }

  function previousPage() {
    setPage((current) => Math.max(1, current - 1));
  }

  function nextPage() {
    setPage((current) => current + 1);
  }

  return {
    rows,
    total,
    totalPage,
    page,
    pageSize,
    searchInput,
    loading,
    failed,
    dialogOpen,
    editing,
    form,
    saving,
    deleteTarget,
    deleting,
    setSearchInput,
    submitSearch,
    setField,
    reload,
    openCreate,
    openEdit,
    changeDialogOpen,
    closeDialog,
    handleSubmit,
    requestDelete,
    changeDeleteOpen,
    confirmDelete,
    changePageSize,
    previousPage,
    nextPage
  };
}
