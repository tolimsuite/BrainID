import { useRef, useState, type ChangeEvent, type FormEvent } from 'react';

import type { BrainIdSession } from '@brainid/authentication';
import {
  Button,
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  Input,
  toast
} from '@brainid/share-ui';
import { ImageUpIcon } from 'lucide-react';

import { i18n, useI18n } from '../../../../i18n';
import { FormAlert } from '../../../../components/form-alert';
import { brandInputClass } from '../../../../components/form-styles';
import { localizeError } from '../../../../utils/errors';
import { trackLoginEvent } from '../../../../utils/metrics';
import {
  FACE_IMAGE_MAX_BYTES,
  faceImageBase64,
  verifyFaceLogin
} from '../../../../utils/passwordless';
import { PanelHeader } from './shared';

type FaceLoginPanelProps = {
  onBack: () => void;
  onLogin: (session: BrainIdSession) => void;
};

export function FaceLoginPanel({ onBack, onLogin }: FaceLoginPanelProps) {
  const { t } = useI18n();
  const [username, setUsername] = useState('');
  const [image, setImage] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const fileRef = useRef<HTMLInputElement>(null);

  function handleFileChange(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    event.target.value = '';
    if (!file) {
      return;
    }
    if (!file.type.startsWith('image/')) {
      toast.error(i18n.t('login.faceImageInvalid'), { id: 'login-face' });
      return;
    }
    if (file.size > FACE_IMAGE_MAX_BYTES) {
      toast.error(i18n.t('login.faceImageTooLarge'), { id: 'login-face' });
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        setImage(reader.result);
        setError('');
      }
    };
    reader.onerror = () => toast.error(i18n.t('login.faceImageInvalid'), { id: 'login-face' });
    reader.readAsDataURL(file);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    const value = username.trim();
    if (!value) {
      const message = i18n.t('login.accountRequired');
      setError(message);
      toast.error(message, { id: 'login-face' });
      return;
    }
    if (!image) {
      const message = i18n.t('login.faceImageRequired');
      setError(message);
      toast.error(message, { id: 'login-face' });
      return;
    }
    setSubmitting(true);
    setError('');
    try {
      const session = await verifyFaceLogin(value, faceImageBase64(image));
      trackLoginEvent('passwordless_face_succeeded');
      onLogin(session);
    } catch (verifyError) {
      trackLoginEvent('passwordless_face_failed');
      const message = localizeError(verifyError, i18n.t('login.faceFailed'), (key) => i18n.t(key));
      setError(message);
      toast.error(message, { id: 'login-face', duration: 8000 });
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="mt-6 space-y-4">
      <PanelHeader title={t('login.faceTitle')} hint={t('login.faceHint')} onBack={onBack} />
      <form noValidate onSubmit={handleSubmit}>
        {error ? <FormAlert message={error} className="mb-4" /> : null}
        <FieldGroup>
          <Field>
            <FieldLabel htmlFor="face-username">{t('login.faceUsername')}</FieldLabel>
            <Input
              id="face-username"
              name="username"
              type="text"
              autoComplete="username"
              className={brandInputClass}
              value={username}
              onChange={(event) => {
                setUsername(event.target.value);
                setError('');
              }}
              required
            />
          </Field>
          <Field>
            <FieldLabel htmlFor="face-image">{t('login.faceImage')}</FieldLabel>
            <input
              id="face-image"
              ref={fileRef}
              type="file"
              accept="image/*"
              className="sr-only"
              onChange={handleFileChange}
            />
            {image ? (
              <img
                src={image}
                alt={t('login.faceImage')}
                className="size-28 rounded-xl border object-cover"
              />
            ) : null}
            <div className="flex items-center gap-2">
              <Button
                type="button"
                variant="outline"
                className="shrink-0"
                onClick={() => fileRef.current?.click()}
              >
                <ImageUpIcon className="size-4" aria-hidden />
                {image ? t('login.faceChangeImage') : t('login.faceChooseImage')}
              </Button>
              <FieldDescription>{t('login.faceImageHint')}</FieldDescription>
            </div>
          </Field>
          <Field>
            <Button type="submit" variant="brand" className="w-full" disabled={submitting}>
              {submitting ? t('login.faceSubmitting') : t('login.faceSubmit')}
            </Button>
          </Field>
        </FieldGroup>
      </form>
    </div>
  );
}
