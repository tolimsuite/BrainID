import { useEffect, useState, type FormEvent } from 'react';

import { KeyRoundIcon, RefreshCwIcon, SaveIcon, ShieldCheckIcon, TimerIcon } from 'lucide-react';

import type { PasswordPolicy } from '@brainid/api-client';
import {
  Badge,
  Button,
  Card,
  Checkbox,
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  Input,
  Skeleton,
  toast
} from '@brainid/share-ui';

import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { i18n, useI18n } from '../../i18n';
import { fetchPasswordPolicy, updatePasswordPolicy } from '../../services/password-policy';
import { describeError } from '../../utils/errors';

type FormState = {
  minLength: string;
  maxLength: string;
  lowerCase: string;
  upperCase: string;
  digits: string;
  specialChar: string;
  attempts: string;
  duration: string;
  expiration: string;
  history: string;
  occurances: string;
  username: boolean;
  alphabetical: boolean;
  numerical: boolean;
  qwerty: boolean;
  dictionary: boolean;
};

function emptyForm(): FormState {
  return {
    minLength: '8',
    maxLength: '32',
    lowerCase: '1',
    upperCase: '1',
    digits: '1',
    specialChar: '1',
    attempts: '5',
    duration: '30',
    expiration: '90',
    history: '0',
    occurances: '0',
    username: false,
    alphabetical: false,
    numerical: false,
    qwerty: false,
    dictionary: false
  };
}

function toForm(policy: PasswordPolicy): FormState {
  return {
    minLength: String(policy.minLength ?? 0),
    maxLength: String(policy.maxLength ?? 0),
    lowerCase: String(policy.lowerCase ?? 0),
    upperCase: String(policy.upperCase ?? 0),
    digits: String(policy.digits ?? 0),
    specialChar: String(policy.specialChar ?? 0),
    attempts: String(policy.attempts ?? 0),
    duration: String(policy.duration ?? 0),
    expiration: String(policy.expiration ?? 0),
    history: String(policy.history ?? 0),
    occurances: String(policy.occurances ?? 0),
    username: (policy.username ?? 0) > 0,
    alphabetical: (policy.alphabetical ?? 0) > 0,
    numerical: (policy.numerical ?? 0) > 0,
    qwerty: (policy.qwerty ?? 0) > 0,
    dictionary: (policy.dictionary ?? 0) > 0
  };
}

function toNumber(value: string): number {
  const parsed = Number(value);
  return Number.isFinite(parsed) && parsed >= 0 ? Math.round(parsed) : 0;
}

export function PasswordPolicyPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [saving, setSaving] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchPasswordPolicy()
      .then((policy) => {
        if (!active || !policy) {
          return;
        }
        setForm(toForm(policy));
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        toast.error(describeError(error, i18n.t('passwordPolicy.loadFailed')), {
          id: 'password-policy-load',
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
  }, [reloadNonce]);

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function buildRequest(): PasswordPolicy {
    const minLength = toNumber(form.minLength);
    const maxLength = toNumber(form.maxLength);
    if (minLength < 1) {
      throw new Error(t('passwordPolicy.form.minLengthRequired'));
    }
    if (maxLength > 0 && maxLength < minLength) {
      throw new Error(t('passwordPolicy.form.maxLengthInvalid'));
    }

    return {
      minLength,
      maxLength,
      lowerCase: toNumber(form.lowerCase),
      upperCase: toNumber(form.upperCase),
      digits: toNumber(form.digits),
      specialChar: toNumber(form.specialChar),
      attempts: toNumber(form.attempts),
      duration: toNumber(form.duration),
      expiration: toNumber(form.expiration),
      history: toNumber(form.history),
      occurances: toNumber(form.occurances),
      username: form.username ? 1 : 0,
      alphabetical: form.alphabetical ? 1 : 0,
      numerical: form.numerical ? 1 : 0,
      qwerty: form.qwerty ? 1 : 0,
      dictionary: form.dictionary ? 1 : 0
    };
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }

    let request: PasswordPolicy;
    try {
      request = buildRequest();
    } catch (error) {
      toast.error(describeError(error, t('passwordPolicy.saveFailed')), {
        id: 'password-policy-save'
      });
      return;
    }

    setSaving(true);
    try {
      await updatePasswordPolicy(request);
      toast.success(t('passwordPolicy.saved'), { id: 'password-policy-save' });
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('passwordPolicy.saveFailed')), {
        id: 'password-policy-save'
      });
    } finally {
      setSaving(false);
    }
  }

  return (
    <div ref={scope}>
      <form onSubmit={handleSubmit} className="space-y-6">
        <header className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <h1 className="font-heading text-2xl font-semibold">{t('passwordPolicy.title')}</h1>
            <Badge variant="outline" className="font-normal">
              {t('passwordPolicy.systemBadge')}
            </Badge>
          </div>
          <div className="flex items-center gap-2">
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={loading || saving}
              onClick={() => setReloadNonce((value) => value + 1)}
            >
              <RefreshCwIcon className="size-3.5" />
              {t('passwordPolicy.refresh')}
            </Button>
            <Button type="submit" size="sm" disabled={loading || saving || failed}>
              <SaveIcon className="size-3.5" />
              {saving ? t('passwordPolicy.saving') : t('passwordPolicy.save')}
            </Button>
          </div>
        </header>

        {loading ? (
          <Card className="space-y-4 p-6">
            <Skeleton className="h-5 w-40" />
            <div className="grid gap-4 sm:grid-cols-2">
              {Array.from({ length: 6 }).map((_, index) => (
                <div key={`password-policy-skeleton-${index}`} className="space-y-2">
                  <Skeleton className="h-4 w-24" />
                  <Skeleton className="h-8 w-full" />
                </div>
              ))}
            </div>
          </Card>
        ) : failed ? (
          <Card className="items-center gap-3 p-10 text-center">
            <p className="text-sm text-muted-foreground">{t('passwordPolicy.loadFailed')}</p>
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => setReloadNonce((value) => value + 1)}
            >
              {t('common.retry')}
            </Button>
          </Card>
        ) : (
          <Card className="gap-0 overflow-hidden p-0">
            <section className="border-b p-5">
              <div className="mb-4 flex items-center gap-2">
                <span className="grid size-9 place-items-center rounded-lg bg-brand-soft text-brand">
                  <KeyRoundIcon className="size-4" />
                </span>
                <div>
                  <h2 className="font-heading text-base font-semibold">
                    {t('passwordPolicy.sectionLength')}
                  </h2>
                  <p className="text-xs text-muted-foreground">
                    {t('passwordPolicy.sectionLengthDescription')}
                  </p>
                </div>
              </div>
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel htmlFor="policy-min-length">
                    {t('passwordPolicy.form.minLength')}
                  </FieldLabel>
                  <Input
                    id="policy-min-length"
                    type="number"
                    min={1}
                    value={form.minLength}
                    onChange={(event) => setField('minLength', event.target.value)}
                  />
                  <FieldDescription>{t('passwordPolicy.form.minLengthHint')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="policy-max-length">
                    {t('passwordPolicy.form.maxLength')}
                  </FieldLabel>
                  <Input
                    id="policy-max-length"
                    type="number"
                    min={0}
                    value={form.maxLength}
                    onChange={(event) => setField('maxLength', event.target.value)}
                  />
                  <FieldDescription>{t('passwordPolicy.form.maxLengthHint')}</FieldDescription>
                </Field>
              </FieldGroup>
            </section>

            <section className="border-b p-5">
              <div className="mb-4 flex items-center gap-2">
                <span className="grid size-9 place-items-center rounded-lg bg-brand-soft text-brand">
                  <ShieldCheckIcon className="size-4" />
                </span>
                <div>
                  <h2 className="font-heading text-base font-semibold">
                    {t('passwordPolicy.sectionCharacters')}
                  </h2>
                  <p className="text-xs text-muted-foreground">
                    {t('passwordPolicy.sectionCharactersDescription')}
                  </p>
                </div>
              </div>
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel htmlFor="policy-lower-case">
                    {t('passwordPolicy.form.lowerCase')}
                  </FieldLabel>
                  <Input
                    id="policy-lower-case"
                    type="number"
                    min={0}
                    value={form.lowerCase}
                    onChange={(event) => setField('lowerCase', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="policy-upper-case">
                    {t('passwordPolicy.form.upperCase')}
                  </FieldLabel>
                  <Input
                    id="policy-upper-case"
                    type="number"
                    min={0}
                    value={form.upperCase}
                    onChange={(event) => setField('upperCase', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="policy-digits">{t('passwordPolicy.form.digits')}</FieldLabel>
                  <Input
                    id="policy-digits"
                    type="number"
                    min={0}
                    value={form.digits}
                    onChange={(event) => setField('digits', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="policy-special-char">
                    {t('passwordPolicy.form.specialChar')}
                  </FieldLabel>
                  <Input
                    id="policy-special-char"
                    type="number"
                    min={0}
                    value={form.specialChar}
                    onChange={(event) => setField('specialChar', event.target.value)}
                  />
                  <FieldDescription>{t('passwordPolicy.form.charCountHint')}</FieldDescription>
                </Field>
              </FieldGroup>
            </section>

            <section className="border-b p-5">
              <div className="mb-4">
                <h2 className="font-heading text-base font-semibold">
                  {t('passwordPolicy.sectionComplexity')}
                </h2>
                <p className="text-xs text-muted-foreground">
                  {t('passwordPolicy.sectionComplexityDescription')}
                </p>
              </div>
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <div className="flex h-9 items-center gap-2">
                    <Checkbox
                      id="policy-username"
                      checked={form.username}
                      onCheckedChange={(value) => setField('username', value === true)}
                    />
                    <label htmlFor="policy-username" className="cursor-pointer text-sm">
                      {t('passwordPolicy.form.username')}
                    </label>
                  </div>
                  <FieldDescription>{t('passwordPolicy.form.usernameHint')}</FieldDescription>
                </Field>
                <Field>
                  <div className="flex h-9 items-center gap-2">
                    <Checkbox
                      id="policy-alphabetical"
                      checked={form.alphabetical}
                      onCheckedChange={(value) => setField('alphabetical', value === true)}
                    />
                    <label htmlFor="policy-alphabetical" className="cursor-pointer text-sm">
                      {t('passwordPolicy.form.alphabetical')}
                    </label>
                  </div>
                  <FieldDescription>{t('passwordPolicy.form.alphabeticalHint')}</FieldDescription>
                </Field>
                <Field>
                  <div className="flex h-9 items-center gap-2">
                    <Checkbox
                      id="policy-numerical"
                      checked={form.numerical}
                      onCheckedChange={(value) => setField('numerical', value === true)}
                    />
                    <label htmlFor="policy-numerical" className="cursor-pointer text-sm">
                      {t('passwordPolicy.form.numerical')}
                    </label>
                  </div>
                  <FieldDescription>{t('passwordPolicy.form.numericalHint')}</FieldDescription>
                </Field>
                <Field>
                  <div className="flex h-9 items-center gap-2">
                    <Checkbox
                      id="policy-qwerty"
                      checked={form.qwerty}
                      onCheckedChange={(value) => setField('qwerty', value === true)}
                    />
                    <label htmlFor="policy-qwerty" className="cursor-pointer text-sm">
                      {t('passwordPolicy.form.qwerty')}
                    </label>
                  </div>
                  <FieldDescription>{t('passwordPolicy.form.qwertyHint')}</FieldDescription>
                </Field>
                <Field>
                  <div className="flex h-9 items-center gap-2">
                    <Checkbox
                      id="policy-dictionary"
                      checked={form.dictionary}
                      onCheckedChange={(value) => setField('dictionary', value === true)}
                    />
                    <label htmlFor="policy-dictionary" className="cursor-pointer text-sm">
                      {t('passwordPolicy.form.dictionary')}
                    </label>
                  </div>
                  <FieldDescription>{t('passwordPolicy.form.dictionaryHint')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="policy-occurances">
                    {t('passwordPolicy.form.occurances')}
                  </FieldLabel>
                  <Input
                    id="policy-occurances"
                    type="number"
                    min={0}
                    value={form.occurances}
                    onChange={(event) => setField('occurances', event.target.value)}
                  />
                  <FieldDescription>{t('passwordPolicy.form.occurancesHint')}</FieldDescription>
                </Field>
              </FieldGroup>
            </section>

            <section className="p-5">
              <div className="mb-4 flex items-center gap-2">
                <span className="grid size-9 place-items-center rounded-lg bg-brand-soft text-brand">
                  <TimerIcon className="size-4" />
                </span>
                <div>
                  <h2 className="font-heading text-base font-semibold">
                    {t('passwordPolicy.sectionLockout')}
                  </h2>
                  <p className="text-xs text-muted-foreground">
                    {t('passwordPolicy.sectionLockoutDescription')}
                  </p>
                </div>
              </div>
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel htmlFor="policy-attempts">
                    {t('passwordPolicy.form.attempts')}
                  </FieldLabel>
                  <Input
                    id="policy-attempts"
                    type="number"
                    min={0}
                    value={form.attempts}
                    onChange={(event) => setField('attempts', event.target.value)}
                  />
                  <FieldDescription>{t('passwordPolicy.form.attemptsHint')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="policy-duration">
                    {t('passwordPolicy.form.duration')}
                  </FieldLabel>
                  <Input
                    id="policy-duration"
                    type="number"
                    min={0}
                    value={form.duration}
                    onChange={(event) => setField('duration', event.target.value)}
                  />
                  <FieldDescription>{t('passwordPolicy.form.durationHint')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="policy-expiration">
                    {t('passwordPolicy.form.expiration')}
                  </FieldLabel>
                  <Input
                    id="policy-expiration"
                    type="number"
                    min={0}
                    value={form.expiration}
                    onChange={(event) => setField('expiration', event.target.value)}
                  />
                  <FieldDescription>{t('passwordPolicy.form.expirationHint')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="policy-history">
                    {t('passwordPolicy.form.history')}
                  </FieldLabel>
                  <Input
                    id="policy-history"
                    type="number"
                    min={0}
                    value={form.history}
                    onChange={(event) => setField('history', event.target.value)}
                  />
                  <FieldDescription>{t('passwordPolicy.form.historyHint')}</FieldDescription>
                </Field>
              </FieldGroup>
            </section>
          </Card>
        )}
      </form>
    </div>
  );
}
