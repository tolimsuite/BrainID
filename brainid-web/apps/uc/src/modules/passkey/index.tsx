import { useEffect, useState } from 'react';

import { KeyRoundIcon, PlusIcon, Trash2Icon } from 'lucide-react';

import {
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
  Skeleton,
  toast
} from '@brainid/share-ui';

import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { describeError } from '../../utils/errors';
import { ucApi, type PasskeyOptions, type PasskeyView } from '../../utils/uc-api';

function base64UrlToBytes(value: string): Uint8Array<ArrayBuffer> {
  const padded = value.replace(/-/g, '+').replace(/_/g, '/');
  const padding = '='.repeat((4 - (padded.length % 4)) % 4);
  const binary = atob(padded + padding);
  const bytes = new Uint8Array(new ArrayBuffer(binary.length));
  for (let index = 0; index < binary.length; index += 1) {
    bytes[index] = binary.charCodeAt(index);
  }
  return bytes;
}

function bytesToBase64Url(value: ArrayBuffer): string {
  const binary = String.fromCharCode(...new Uint8Array(value));
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function creationOptions(options: PasskeyOptions): PublicKeyCredentialCreationOptions {
  return {
    challenge: base64UrlToBytes(options.challenge),
    rp: options.rp,
    user: {
      id: base64UrlToBytes(options.user.id),
      name: options.user.name,
      displayName: options.user.displayName
    },
    pubKeyCredParams: options.pubKeyCredParams.map((parameter) => ({
      type: 'public-key',
      alg: parameter.alg
    })),
    timeout: options.timeout,
    attestation: options.attestation as AttestationConveyancePreference,
    authenticatorSelection: {
      authenticatorAttachment: options.authenticatorSelection
        .authenticatorAttachment as AuthenticatorAttachment | undefined,
      userVerification: options.authenticatorSelection
        .userVerification as UserVerificationRequirement | undefined,
      requireResidentKey: options.authenticatorSelection.requireResidentKey
    },
    excludeCredentials: options.excludeCredentials.map((credential) => ({
      type: 'public-key',
      id: base64UrlToBytes(credential.id)
    }))
  };
}

export function PasskeyPage() {
  const { t } = useI18n();
  const [passkeys, setPasskeys] = useState<PasskeyView[] | null>(null);
  const [disabled, setDisabled] = useState(false);
  const [busy, setBusy] = useState(false);

  async function load() {
    try {
      setPasskeys(await ucApi.passkeys());
      setDisabled(false);
    } catch (error) {
      if ((error as { response?: { status?: number } }).response?.status === 404) {
        setDisabled(true);
        setPasskeys([]);
        return;
      }
      toast.error(describeError(error, t('passkey.failed')), { id: 'passkey-load' });
    }
  }

  useEffect(() => {
    void load();
  }, []);

  async function register() {
    if (!window.PublicKeyCredential) {
      toast.error(t('passkey.unsupported'), { id: 'passkey-register' });
      return;
    }
    setBusy(true);
    try {
      const options = await ucApi.passkeyOptions();
      const credential = (await navigator.credentials.create({
        publicKey: creationOptions(options)
      })) as PublicKeyCredential | null;
      if (!credential) {
        throw new Error('Passkey registration was cancelled');
      }
      const response = credential.response as AuthenticatorAttestationResponse;
      await ucApi.passkeyRegister({
        challengeId: options.challengeId,
        credentialId: credential.id,
        attestationObject: bytesToBase64Url(response.attestationObject),
        clientDataJSON: bytesToBase64Url(response.clientDataJSON)
      });
      toast.success(t('passkey.registered'), { id: 'passkey-register' });
      await load();
    } catch (error) {
      toast.error(describeError(error, t('passkey.failed')), {
        id: 'passkey-register',
        duration: 8000
      });
    } finally {
      setBusy(false);
    }
  }

  async function remove(passkey: PasskeyView) {
    if (!window.confirm(`${t('passkey.delete')} ${passkey.displayName ?? passkey.credentialId}?`)) {
      return;
    }
    try {
      await ucApi.passkeyDelete(passkey.credentialId);
      toast.success(t('passkey.removed'), { id: 'passkey-delete' });
      await load();
    } catch (error) {
      toast.error(describeError(error, t('passkey.failed')), { id: 'passkey-delete' });
    }
  }

  return (
    <UcShell>
      <Card>
        <CardHeader>
          <CardTitle>{t('passkey.title')}</CardTitle>
          <CardDescription>{t('passkey.description')}</CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          {disabled ? (
            <p className="text-sm text-muted-foreground">{t('passkey.disabled')}</p>
          ) : !passkeys ? (
            <Skeleton className="h-16 w-full" />
          ) : passkeys.length === 0 ? (
            <p className="text-sm text-muted-foreground">{t('passkey.empty')}</p>
          ) : (
            <ul className="divide-y divide-border rounded-lg border border-border">
              {passkeys.map((passkey) => (
                <li
                  key={passkey.id}
                  className="flex items-center justify-between gap-3 px-4 py-3"
                >
                  <div className="flex min-w-0 items-center gap-3">
                    <KeyRoundIcon className="size-4 shrink-0 text-muted-foreground" />
                    <div className="min-w-0">
                      <p className="truncate text-sm font-medium">
                        {passkey.displayName || passkey.credentialId}
                      </p>
                      <p className="truncate text-xs text-muted-foreground">
                        {passkey.deviceType ?? '—'}
                        {passkey.lastUsedDate ? ` · ${passkey.lastUsedDate}` : ''}
                      </p>
                    </div>
                  </div>
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    aria-label={t('passkey.delete')}
                    onClick={() => void remove(passkey)}
                  >
                    <Trash2Icon className="size-4" />
                  </Button>
                </li>
              ))}
            </ul>
          )}
          {!disabled ? (
            <Button type="button" disabled={busy} onClick={register}>
              <PlusIcon className="size-4" />
              {t('passkey.add')}
            </Button>
          ) : null}
        </CardContent>
      </Card>
    </UcShell>
  );
}