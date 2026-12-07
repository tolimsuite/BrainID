import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { isValidAvatarFile } from '../../../utils/avatar';
import { describeError } from '../../../utils/errors';
import { ucApi, type UcProfile } from '../../../utils/uc-api';
import { emptyProfileForm, toProfileForm, type ProfileFormValues } from '../model';

function readFileAsDataUrl(file: File): Promise<string> {
  return new Promise<string>((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result));
    reader.onerror = () => reject(reader.error);
    reader.readAsDataURL(file);
  });
}

export function useProfile() {
  const { t } = useI18n();
  const tRef = useRef(t);
  tRef.current = t;
  const [profile, setProfile] = useState<UcProfile | null>(null);
  const [form, setForm] = useState<ProfileFormValues>(emptyProfileForm);
  const [initialForm, setInitialForm] = useState<ProfileFormValues>(emptyProfileForm);
  const [picture, setPicture] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [removingAvatar, setRemovingAvatar] = useState(false);
  const [loading, setLoading] = useState(true);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setLoadFailed(false);
    void (async () => {
      try {
        const data = await ucApi.profile();
        if (!active) {
          return;
        }
        const next = toProfileForm(data);
        setProfile(data);
        setPicture(data.picture ?? null);
        setForm(next);
        setInitialForm(next);
      } catch (error) {
        if (active) {
          setLoadFailed(true);
          toast.error(describeError(error, tRef.current('profile.loadFailed')), {
            id: 'profile-load'
          });
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    })();
    return () => {
      active = false;
    };
  }, [loadNonce]);

  const dirty = useMemo(
    () => JSON.stringify(form) !== JSON.stringify(initialForm),
    [form, initialForm]
  );

  useEffect(() => {
    if (!dirty) {
      return;
    }
    const handleBeforeUnload = (event: BeforeUnloadEvent) => {
      event.preventDefault();
      event.returnValue = tRef.current('profile.unsaved');
    };
    window.addEventListener('beforeunload', handleBeforeUnload);
    return () => window.removeEventListener('beforeunload', handleBeforeUnload);
  }, [dirty]);

  function update(field: keyof ProfileFormValues, value: string) {
    setForm((current) => ({ ...current, [field]: value }));
  }

  function reset() {
    setForm(initialForm);
  }

  function applyProfile(updated: UcProfile) {
    setProfile(updated);
  }

  function retry() {
    setLoadNonce((value) => value + 1);
  }

  async function uploadAvatar(file: File) {
    if (uploading) {
      return;
    }
    if (!isValidAvatarFile(file)) {
      toast.error(t('profile.avatarInvalid'), { id: 'profile-avatar' });
      return;
    }
    setUploading(true);
    try {
      const image = await readFileAsDataUrl(file);
      const updated = await ucApi.updateAvatar(image);
      setPicture(updated.picture ?? image);
      setProfile(updated);
      const next = toProfileForm(updated);
      setForm(next);
      setInitialForm(next);
      toast.success(t('profile.avatarUpdated'), { id: 'profile-avatar' });
    } catch (error) {
      toast.error(describeError(error, t('profile.avatarFailed')), {
        id: 'profile-avatar'
      });
    } finally {
      setUploading(false);
    }
  }

  async function removeAvatar() {
    if (removingAvatar) {
      return;
    }
    setRemovingAvatar(true);
    try {
      await ucApi.removeAvatar();
      setPicture(null);
      setProfile((current) => (current ? { ...current, picture: undefined } : current));
      toast.success(t('profile.avatarRemoved'), { id: 'profile-avatar' });
    } catch (error) {
      toast.error(describeError(error, t('profile.avatarRemoveFailed')), {
        id: 'profile-avatar'
      });
    } finally {
      setRemovingAvatar(false);
    }
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    setSaving(true);
    try {
      const updated = await ucApi.updateProfile(form);
      setProfile(updated);
      const next = toProfileForm(updated);
      setForm(next);
      setInitialForm(next);
      toast.success(t('profile.saved'), { id: 'profile-save' });
    } catch (error) {
      toast.error(describeError(error, t('profile.failed')), { id: 'profile-save' });
    } finally {
      setSaving(false);
    }
  }

  return {
    profile,
    form,
    picture,
    saving,
    uploading,
    removingAvatar,
    loading,
    loadFailed,
    dirty,
    update,
    reset,
    retry,
    applyProfile,
    uploadAvatar,
    removeAvatar,
    submit
  };
}
