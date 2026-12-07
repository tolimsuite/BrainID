import { useEffect, useMemo, useState } from 'react';

import { Trash2Icon } from 'lucide-react';

import type { UserView } from '@brainid/api-client';
import {
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
  Skeleton,
  toast
} from '@brainid/share-ui';

import { i18n, useI18n } from '../../../../i18n';
import {
  assignUserTag,
  fetchUserTagsOfUser,
  unassignUserTag,
  type UserTagView
} from '../../../../services/user-tags';
import { describeError } from '../../../../utils/errors';

type UserTagsDialogProps = {
  user: UserView | null;
  tags: UserTagView[];
  onClose(): void;
};

export function UserTagsDialog({ user, tags, onClose }: UserTagsDialogProps) {
  const { t } = useI18n();
  const [userTags, setUserTags] = useState<UserTagView[]>([]);
  const [userTagsLoading, setUserTagsLoading] = useState(false);
  const [userTagsNonce, setUserTagsNonce] = useState(0);
  const [assignTagId, setAssignTagId] = useState('');
  const [tagAction, setTagAction] = useState(false);

  useEffect(() => {
    if (!user?.id) {
      setUserTags([]);
      return;
    }
    let active = true;
    setUserTagsLoading(true);
    fetchUserTagsOfUser(user.id, 1, 100)
      .then((result) => {
        if (active) {
          setUserTags(result.rows ?? []);
        }
      })
      .catch((error) => {
        if (active) {
          setUserTags([]);
          toast.error(describeError(error, i18n.t('users.tagsDialog.loadFailed')), {
            id: 'user-tags-load'
          });
        }
      })
      .finally(() => {
        if (active) {
          setUserTagsLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [user, userTagsNonce]);

  const assignableTags = useMemo(
    () => tags.filter((tag) => !userTags.some((assigned) => assigned.id === tag.id)),
    [tags, userTags]
  );

  function close() {
    if (tagAction) {
      return;
    }
    setAssignTagId('');
    onClose();
  }

  async function handleAssignTag() {
    if (!user?.id || tagAction) {
      return;
    }
    if (!assignTagId) {
      toast.error(t('users.tagsDialog.tagRequired'), { id: 'user-tags' });
      return;
    }
    setTagAction(true);
    try {
      await assignUserTag(user.id, assignTagId);
      toast.success(t('users.tagsDialog.assignSuccess'), { id: 'user-tags' });
      setAssignTagId('');
      setUserTagsNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('users.tagsDialog.assignFailed')), {
        id: 'user-tags'
      });
    } finally {
      setTagAction(false);
    }
  }

  async function handleUnassignTag(tag: UserTagView) {
    if (!user?.id || tagAction) {
      return;
    }
    setTagAction(true);
    try {
      await unassignUserTag(user.id, tag.id);
      toast.success(t('users.tagsDialog.removed'), { id: 'user-tags' });
      setUserTagsNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('users.tagsDialog.removeFailed')), {
        id: 'user-tags'
      });
    } finally {
      setTagAction(false);
    }
  }

  return (
    <Dialog
      open={Boolean(user)}
      onOpenChange={(open) => {
        if (!open) {
          close();
        }
      }}
    >
      <DialogContent className="sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>{t('users.tagsDialog.title')}</DialogTitle>
          <DialogDescription>
            {t('users.tagsDialog.description', {
              name: user?.displayName || user?.username || ''
            })}
          </DialogDescription>
        </DialogHeader>
        <div className="space-y-4">
          <div>
            <p className="mb-2 text-sm font-medium">{t('users.tagsDialog.assigned')}</p>
            <div className="max-h-40 space-y-1 overflow-y-auto rounded-lg border p-2">
              {userTagsLoading ? (
                <Skeleton className="h-16 w-full" />
              ) : userTags.length === 0 ? (
                <p className="py-4 text-center text-sm text-muted-foreground">
                  {t('users.tagsDialog.empty')}
                </p>
              ) : (
                userTags.map((tag) => (
                  <div
                    key={tag.id}
                    className="flex items-center gap-2 rounded-md px-2 py-1.5 hover:bg-muted"
                  >
                    <span
                      aria-hidden="true"
                      className="size-2.5 shrink-0 rounded-full bg-muted-foreground/30"
                      style={tag.color ? { backgroundColor: tag.color } : undefined}
                    />
                    <span className="min-w-0 flex-1 truncate text-sm">{tag.name}</span>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-xs"
                      aria-label={t('users.tagsDialog.remove')}
                      className="text-destructive hover:text-destructive"
                      disabled={tagAction}
                      onClick={() => void handleUnassignTag(tag)}
                    >
                      <Trash2Icon className="size-3.5" />
                    </Button>
                  </div>
                ))
              )}
            </div>
          </div>
          <div>
            <p className="mb-2 text-sm font-medium">{t('users.tagsDialog.assign')}</p>
            {assignableTags.length === 0 ? (
              <p className="text-xs text-muted-foreground">{t('users.tagsDialog.noAvailable')}</p>
            ) : (
              <div className="flex items-center gap-2">
                <Select
                  value={assignTagId}
                  onValueChange={(value) => setAssignTagId(String(value))}
                  items={assignableTags.map((tag) => ({ value: tag.id, label: tag.name }))}
                >
                  <SelectTrigger className="w-full">
                    <SelectValue placeholder={t('users.tagsDialog.selectTag')} />
                  </SelectTrigger>
                  <SelectContent>
                    {assignableTags.map((tag) => (
                      <SelectItem key={tag.id} value={tag.id}>
                        {tag.name}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
                <Button
                  type="button"
                  disabled={tagAction || !assignTagId}
                  onClick={() => void handleAssignTag()}
                >
                  {t('users.tagsDialog.assign')}
                </Button>
              </div>
            )}
          </div>
        </div>
        <DialogFooter className="mt-2">
          <Button type="button" variant="outline" onClick={close}>
            {t('users.tagsDialog.close')}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
