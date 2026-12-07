import { useEffect, useState } from 'react';

import type { AccessView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  addAccess,
  fetchAppsNotInAccess,
  type AccessSubjectType
} from '../../../../services/access-control';
import { describeError } from '../../../../utils/errors';

type UseAccessAddDialogOptions = {
  subjectType: AccessSubjectType;
  subjectId: string;
  includeDescendants: boolean;
  onAdded(): void;
};

export function useAccessAddDialog({
  subjectType,
  subjectId,
  includeDescendants,
  onAdded
}: UseAccessAddDialogOptions) {
  const { t } = useI18n();
  const [addOpen, setAddOpen] = useState(false);
  const [rows, setRows] = useState<AccessView[]>([]);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [adding, setAdding] = useState(false);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (!addOpen || !subjectId) {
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
  }, [subjectId, subjectType, includeDescendants, addOpen, t]);

  function openAddDialog() {
    if (!subjectId) {
      toast.error(t('accessControl.selectSubjectRequired'), { id: 'access-add' });
      return;
    }
    setAddOpen(true);
  }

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

  function toggleAll(checked: boolean) {
    setSelected(
      checked ? new Set(rows.flatMap((row) => (row.appId ? [row.appId] : []))) : new Set()
    );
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
      setAddOpen(false);
      onAdded();
    } catch (error) {
      toast.error(describeError(error, t('accessControl.addFailed')), {
        id: 'access-add'
      });
    } finally {
      setAdding(false);
    }
  }

  return {
    addOpen,
    setAddOpen,
    rows,
    selected,
    adding,
    loading,
    openAddDialog,
    toggle,
    toggleAll,
    confirm
  };
}
