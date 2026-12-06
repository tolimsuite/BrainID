import { useEffect, useState, type FormEvent } from 'react';

import { CopyIcon, PlusIcon, Trash2Icon } from 'lucide-react';

import {
  Badge,
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  Input,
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

import { ConfirmDialog } from '../../components/confirm-dialog';
import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { formatDate } from '../../utils/date';
import { describeError } from '../../utils/errors';
import { ucApi, type IssuedUcToken, type UcToken } from '../../utils/uc-api';
import { parseExpiresInDays, parseTokenScopes } from '../../utils/validation';

type TokenForm = {
  name: string;
  scopes: string;
  expiresInDays: string;
};

const emptyForm: TokenForm = { name: '', scopes: '', expiresInDays: '' };

export function TokensPage() {
  const { t, locale } = useI18n();
  const [tokens, setTokens] = useState<UcToken[] | null>(null);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);
  const [creating, setCreating] = useState(false);
  const [form, setForm] = useState<TokenForm>(emptyForm);
  const [formError, setFormError] = useState('');
  const [busy, setBusy] = useState(false);
  const [issued, setIssued] = useState<IssuedUcToken | null>(null);
  const [revoking, setRevoking] = useState<UcToken | null>(null);

  async function load() {
    try {
      setLoadFailed(false);
      const page = await ucApi.tokens();
      setTokens(page.items);
    } catch (error) {
      setLoadFailed(true);
      toast.error(describeError(error, t('tokens.loadFailed')), { id: 'tokens-load' });
    }
  }

  useEffect(() => {
    void load();
  }, [loadNonce, t]);

  function openCreate() {
    setForm(emptyForm);
    setFormError('');
    setCreating(true);
  }

  async function create(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) {
      return;
    }
    const name = form.name.trim();
    if (!name) {
      setFormError(t('tokens.nameRequired'));
      return;
    }
    const scopes = parseTokenScopes(form.scopes);
    if (!scopes.ok) {
      setFormError(
        t(scopes.error === 'tooManyScopes' ? 'tokens.scopesTooMany' : 'tokens.scopesInvalid')
      );
      return;
    }
    const expires = parseExpiresInDays(form.expiresInDays);
    if (!expires.ok) {
      setFormError(t('tokens.expiresInvalid'));
      return;
    }
    setFormError('');
    setBusy(true);
    try {
      const token = await ucApi.createToken({
        name,
        scopes: scopes.value,
        expiresInDays: expires.value
      });
      setCreating(false);
      setIssued(token);
      toast.success(t('tokens.created'), { id: 'tokens-create' });
      await load();
    } catch (error) {
      const message = describeError(error, t('tokens.failed'));
      setFormError(message);
      toast.error(message, { id: 'tokens-create' });
    } finally {
      setBusy(false);
    }
  }

  async function copyToken() {
    if (!issued?.token) {
      return;
    }
    try {
      await navigator.clipboard.writeText(issued.token);
      toast.success(t('tokens.copied'), { id: 'tokens-copy' });
    } catch {
      toast.error(t('tokens.copyFailed'), { id: 'tokens-copy' });
    }
  }

  async function revoke(token: UcToken) {
    setRevoking(null);
    if (!token.id) {
      return;
    }
    try {
      await ucApi.revokeToken(token.id);
      toast.success(t('tokens.revoked'), { id: 'tokens-revoke' });
      await load();
    } catch (error) {
      toast.error(describeError(error, t('tokens.revokeFailed')), { id: 'tokens-revoke' });
    }
  }

  return (
    <UcShell>
      <Card>
        <CardHeader>
          <h1 className="font-heading text-2xl font-semibold">{t('tokens.title')}</h1>
          <CardDescription>{t('tokens.description')}</CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          {loadFailed ? (
            <div
              role="alert"
              className="flex flex-col items-start gap-3 rounded-lg border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive sm:flex-row sm:items-center sm:justify-between"
            >
              <span>{t('tokens.loadFailed')}</span>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setLoadNonce((value) => value + 1)}
              >
                {t('common.retry')}
              </Button>
            </div>
          ) : !tokens ? (
            <Skeleton className="h-24 w-full" />
          ) : tokens.length === 0 ? (
            <p className="text-sm text-muted-foreground">{t('tokens.empty')}</p>
          ) : (
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>{t('tokens.name')}</TableHead>
                  <TableHead>{t('tokens.scopes')}</TableHead>
                  <TableHead>{t('tokens.status')}</TableHead>
                  <TableHead>{t('tokens.expiresAt')}</TableHead>
                  <TableHead>{t('tokens.lastUsed')}</TableHead>
                  <TableHead>{t('tokens.createdAt')}</TableHead>
                  <TableHead className="text-right">{t('tokens.actions')}</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {tokens.map((token) => (
                  <TableRow key={token.id}>
                    <TableCell>
                      <p className="font-medium">{token.name || '—'}</p>
                      <code className="text-xs text-muted-foreground">
                        {token.tokenPrefix ? `${token.tokenPrefix}…` : '—'}
                      </code>
                    </TableCell>
                    <TableCell>
                      <div className="flex max-w-56 flex-wrap gap-1">
                        {(token.scopes ?? []).length === 0 ? (
                          <span className="text-xs text-muted-foreground">—</span>
                        ) : (
                          (token.scopes ?? []).map((scope) => (
                            <Badge key={scope} variant="secondary">
                              {scope}
                            </Badge>
                          ))
                        )}
                      </div>
                    </TableCell>
                    <TableCell>
                      {token.status === 'ACTIVE' ? (
                        <StatusBadge tone="success">{t('tokens.statusActive')}</StatusBadge>
                      ) : (
                        <StatusBadge tone="danger">{t('tokens.statusRevoked')}</StatusBadge>
                      )}
                    </TableCell>
                    <TableCell className="text-xs text-muted-foreground">
                      {formatDate(token.expiresAt, locale)}
                    </TableCell>
                    <TableCell className="text-xs text-muted-foreground">
                      {formatDate(token.lastUsed, locale)}
                    </TableCell>
                    <TableCell className="text-xs text-muted-foreground">
                      {formatDate(token.createdDate, locale)}
                    </TableCell>
                    <TableCell className="text-right">
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        className="text-destructive hover:text-destructive"
                        aria-label={t('tokens.revoke')}
                        disabled={token.status !== 'ACTIVE'}
                        onClick={() => setRevoking(token)}
                      >
                        <Trash2Icon className="size-4" />
                        {t('tokens.revoke')}
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          )}
          <Button type="button" variant="brand" onClick={openCreate}>
            <PlusIcon className="size-4" />
            {t('tokens.create')}
          </Button>
        </CardContent>
      </Card>

      <Dialog
        open={creating}
        onOpenChange={(open) => {
          setCreating(open);
          if (!open) {
            setFormError('');
          }
        }}
      >
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>{t('tokens.create')}</DialogTitle>
            <DialogDescription>{t('tokens.createDescription')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={create} className="space-y-4" aria-busy={busy}>
            <FieldGroup className="gap-4">
              <Field>
                <FieldLabel htmlFor="token-name">{t('tokens.name')}</FieldLabel>
                <Input
                  id="token-name"
                  value={form.name}
                  maxLength={200}
                  placeholder={t('tokens.namePlaceholder')}
                  onChange={(event) => {
                    setForm((current) => ({ ...current, name: event.target.value }));
                    setFormError('');
                  }}
                  autoFocus
                  required
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="token-scopes">{t('tokens.scopes')}</FieldLabel>
                <Input
                  id="token-scopes"
                  value={form.scopes}
                  placeholder="openid profile"
                  onChange={(event) => {
                    setForm((current) => ({ ...current, scopes: event.target.value }));
                    setFormError('');
                  }}
                />
                <FieldDescription>{t('tokens.scopesHint')}</FieldDescription>
              </Field>
              <Field>
                <FieldLabel htmlFor="token-expiry">{t('tokens.expiresInDays')}</FieldLabel>
                <Input
                  id="token-expiry"
                  type="number"
                  min={1}
                  inputMode="numeric"
                  value={form.expiresInDays}
                  placeholder="90"
                  onChange={(event) => {
                    setForm((current) => ({ ...current, expiresInDays: event.target.value }));
                    setFormError('');
                  }}
                />
                <FieldDescription>{t('tokens.expiresHint')}</FieldDescription>
              </Field>
            </FieldGroup>
            {formError ? (
              <p role="alert" className="text-sm text-destructive">
                {formError}
              </p>
            ) : null}
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setCreating(false)}>
                {t('common.cancel')}
              </Button>
              <Button type="submit" variant="brand" disabled={busy}>
                {t('tokens.create')}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={issued !== null} onOpenChange={(open) => !open && setIssued(null)}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>{t('tokens.issuedTitle')}</DialogTitle>
            <DialogDescription>{t('tokens.issuedWarning')}</DialogDescription>
          </DialogHeader>
          <div className="flex flex-col gap-2 sm:flex-row sm:items-center">
            <code className="min-w-0 flex-1 rounded-md border border-border bg-muted px-2 py-1.5 text-xs break-all">
              {issued?.token}
            </code>
            <Button type="button" variant="outline" size="sm" onClick={() => void copyToken()}>
              <CopyIcon className="size-4" />
              {t('tokens.copyToken')}
            </Button>
          </div>
          <DialogFooter>
            <Button type="button" variant="brand" onClick={() => setIssued(null)}>
              {t('tokens.done')}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={revoking !== null}
        title={t('tokens.revoke')}
        description={
          revoking
            ? t('tokens.revokeConfirm', {
                name: revoking.name ?? revoking.tokenPrefix ?? ''
              })
            : undefined
        }
        confirmLabel={t('tokens.revoke')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={() => revoking && void revoke(revoking)}
        onOpenChange={(open) => !open && setRevoking(null)}
      />
    </UcShell>
  );
}
