import { useEffect, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  createQuickAction,
  deleteQuickAction,
  fetchQuickActions,
  updateQuickAction,
  type QuickAction,
  type QuickActionInput
} from '../../../../services/quick-actions';
import { describeError } from '../../../../utils/errors';
import { PRESET_QUICK_ACTIONS } from '../model';

function toInput(action: QuickAction, sortIndex = action.sortIndex): QuickActionInput {
  return {
    label: action.label,
    description: action.description,
    icon: action.icon,
    target: action.target,
    type: action.type,
    sortIndex
  };
}

export function useQuickActions() {
  const { t } = useI18n();
  const [rows, setRows] = useState<QuickAction[]>([]);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [saving, setSaving] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);
    fetchQuickActions(1, 100)
      .then((page) => {
        if (active) {
          setRows(page.rows);
        }
      })
      .catch((error) => {
        if (active) {
          setFailed(true);
          toast.error(t('quickActions.loadFailed'), {
            id: 'quick-actions-load',
            description: describeError(error, t('common.loadFailed')),
            action: {
              label: t('common.retry'),
              onClick: () => setReloadNonce((value) => value + 1)
            }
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
  }, [reloadNonce, t]);

  function reload() {
    setReloadNonce((value) => value + 1);
  }

  async function create(input: QuickActionInput): Promise<boolean> {
    if (saving) {
      return false;
    }
    setSaving(true);
    try {
      await createQuickAction(input);
      toast.success(t('quickActions.created'), { id: 'quick-action-save' });
      reload();
      return true;
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'quick-action-save'
      });
      return false;
    } finally {
      setSaving(false);
    }
  }

  async function update(id: string, input: QuickActionInput): Promise<boolean> {
    if (saving) {
      return false;
    }
    setSaving(true);
    try {
      await updateQuickAction(id, input);
      toast.success(t('quickActions.updated'), { id: 'quick-action-save' });
      reload();
      return true;
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'quick-action-save'
      });
      return false;
    } finally {
      setSaving(false);
    }
  }

  async function remove(action: QuickAction) {
    if (saving) {
      return;
    }
    setSaving(true);
    try {
      await deleteQuickAction(action.id);
      toast.success(t('quickActions.deleted'), { id: 'quick-action-delete' });
      reload();
    } catch (error) {
      toast.error(describeError(error, t('common.deleteFailed')), {
        id: 'quick-action-delete'
      });
    } finally {
      setSaving(false);
    }
  }

  async function addPresets() {
    if (saving) {
      return;
    }
    setSaving(true);
    try {
      for (const preset of PRESET_QUICK_ACTIONS) {
        await createQuickAction({
          label: t(preset.labelKey),
          description: t(preset.descriptionKey),
          icon: preset.icon,
          target: preset.target,
          type: preset.type
        });
      }
      toast.success(t('quickActions.presetsAdded'), { id: 'quick-action-presets' });
      reload();
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'quick-action-presets'
      });
    } finally {
      setSaving(false);
    }
  }

  async function move(action: QuickAction, direction: -1 | 1) {
    if (saving) {
      return;
    }
    const index = rows.findIndex((row) => row.id === action.id);
    const targetIndex = index + direction;
    if (index < 0 || targetIndex < 0 || targetIndex >= rows.length) {
      return;
    }
    const other = rows[targetIndex];
    setSaving(true);
    try {
      await updateQuickAction(action.id, toInput(action, other.sortIndex));
      await updateQuickAction(other.id, toInput(other, action.sortIndex));
      reload();
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'quick-action-move'
      });
    } finally {
      setSaving(false);
    }
  }

  return {
    rows,
    loading,
    failed,
    saving,
    reload,
    create,
    update,
    remove,
    addPresets,
    move
  };
}
