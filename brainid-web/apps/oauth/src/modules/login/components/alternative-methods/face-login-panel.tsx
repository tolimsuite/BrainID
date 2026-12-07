import { useEffect, useState, type FormEvent } from 'react';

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
import { Loader2Icon, ScanFaceIcon } from 'lucide-react';

import { i18n, useI18n } from '../../../../i18n';
import { brandInputClass } from '../../../../components/form-styles';
import { localizeError } from '../../../../utils/errors';
import { trackLoginEvent } from '../../../../utils/metrics';
import { faceImageBase64, verifyFaceStream } from '../../../../utils/passwordless';
import { useFaceCamera, type FaceCameraError } from '../../hooks/use-face-camera';
import { PanelHeader } from './shared';

const CAMERA_ERROR_KEYS: Record<FaceCameraError, string> = {
  unsupported: 'login.faceCameraUnsupported',
  insecure: 'login.faceCameraInsecure',
  denied: 'login.faceCameraDenied',
  notFound: 'login.faceCameraNotFound',
  failed: 'login.faceCameraFailed'
};

const BATCH_FRAMES = 3;
const FRAME_GAP_MS = 150;
const SCAN_INTERVAL_MS = 1000;

type FaceLoginPanelProps = {
  onBack: () => void;
  onLogin: (session: BrainIdSession) => void;
};

export function FaceLoginPanel({ onBack, onLogin }: FaceLoginPanelProps) {
  const { t } = useI18n();
  const camera = useFaceCamera();
  const [username, setUsername] = useState('');
  const [scanning, setScanning] = useState(false);
  const [verifying, setVerifying] = useState(false);
  const [started, setStarted] = useState(false);

  useEffect(() => {
    if (!camera.error) {
      return;
    }
    toast.error(i18n.t(CAMERA_ERROR_KEYS[camera.error]), {
      id: 'login-face-camera',
      duration: 8000
    });
  }, [camera.error]);

  useEffect(() => {
    if (camera.status === 'error' || camera.status === 'idle') {
      setScanning(false);
    }
  }, [camera.status]);

  useEffect(() => {
    if (!scanning || camera.status !== 'streaming') {
      return;
    }
    let cancelled = false;
    let timer: ReturnType<typeof setTimeout> | undefined;

    const sleep = (ms: number) =>
      new Promise<void>((resolve) => {
        timer = setTimeout(resolve, ms);
      });

    const captureBatch = async (): Promise<string[] | null> => {
      const frames: string[] = [];
      for (let index = 0; index < BATCH_FRAMES; index += 1) {
        const frame = camera.grabFrame();
        if (frame) {
          frames.push(faceImageBase64(frame));
        }
        if (index < BATCH_FRAMES - 1) {
          await sleep(FRAME_GAP_MS);
        }
        if (cancelled) {
          return null;
        }
      }
      return frames.length > 0 ? frames : null;
    };

    const schedule = () => {
      if (cancelled) {
        return;
      }
      timer = setTimeout(() => void scan(), SCAN_INTERVAL_MS);
    };

    const scan = async () => {
      const frames = await captureBatch();
      if (cancelled) {
        return;
      }
      if (!frames) {
        schedule();
        return;
      }
      setVerifying(true);
      try {
        const session = await verifyFaceStream(username.trim(), frames);
        if (cancelled) {
          return;
        }
        if (session) {
          setScanning(false);
          trackLoginEvent('passwordless_face_succeeded');
          camera.stop();
          onLogin(session);
          return;
        }
      } catch (verifyError) {
        if (cancelled) {
          return;
        }
        trackLoginEvent('passwordless_face_failed');
        const message = localizeError(verifyError, i18n.t('login.faceFailed'), (key) =>
          i18n.t(key)
        );
        toast.error(message, { id: 'login-face', duration: 8000 });
        setScanning(false);
        camera.stop();
        return;
      } finally {
        if (!cancelled) {
          setVerifying(false);
        }
      }
      schedule();
    };

    void scan();

    return () => {
      cancelled = true;
      if (timer !== undefined) {
        clearTimeout(timer);
      }
    };
  }, [scanning, camera.status, camera.grabFrame, camera.stop, username, onLogin]);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (scanning || camera.status === 'starting') {
      return;
    }
    const value = username.trim();
    if (!value) {
      toast.error(i18n.t('login.accountRequired'), { id: 'login-face' });
      return;
    }
    setStarted(true);
    setScanning(true);
    await camera.start();
  }

  const active = scanning && camera.status === 'streaming';
  const buttonLabel = verifying
    ? t('login.faceVerifying')
    : active
      ? t('login.faceScanning')
      : started
        ? t('login.faceScanAgain')
        : t('login.faceScanStart');

  return (
    <div className="mt-6 space-y-4">
      <PanelHeader title={t('login.faceTitle')} hint={t('login.faceHint')} onBack={onBack} />
      <form noValidate onSubmit={handleSubmit}>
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
              disabled={scanning}
              onChange={(event) => setUsername(event.target.value)}
              required
            />
          </Field>
          <Field>
            <FieldLabel>{t('login.faceScan')}</FieldLabel>
            <div role="group" aria-label={t('login.faceScan')} className="space-y-3">
              <div
                className={camera.status === 'streaming' ? 'relative w-full max-w-xs' : 'hidden'}
              >
                <video
                  ref={camera.videoRef}
                  autoPlay
                  playsInline
                  muted
                  aria-label={t('login.faceScan')}
                  className="w-full rounded-xl border bg-black object-cover [transform:scaleX(-1)]"
                />
                <div className="pointer-events-none absolute inset-3 rounded-[42%] border-2 border-white/70" />
                <div className="pointer-events-none absolute inset-0 rounded-xl ring-2 ring-brand/60" />
              </div>
              {camera.status === 'streaming' ? (
                <p role="status" aria-live="polite" className="text-sm text-muted-foreground">
                  {verifying ? t('login.faceVerifying') : t('login.faceScanning')}
                </p>
              ) : null}
              <FieldDescription>{t('login.faceCameraHint')}</FieldDescription>
            </div>
          </Field>
          <Field>
            <Button
              type="submit"
              variant="brand"
              className="w-full"
              disabled={scanning || camera.status === 'starting'}
            >
              {scanning || camera.status === 'starting' ? (
                <Loader2Icon className="size-4 animate-spin" aria-hidden />
              ) : (
                <ScanFaceIcon className="size-4" aria-hidden />
              )}
              {buttonLabel}
            </Button>
          </Field>
        </FieldGroup>
      </form>
    </div>
  );
}
