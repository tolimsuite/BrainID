import { useEffect, useState } from 'react';

import { Button, Field, FieldLabel, Input } from '@brainid/share-ui';
import { ArrowLeftIcon } from 'lucide-react';

import { useI18n } from '../../../../i18n';

export function useCooldown() {
  const [cooldown, setCooldown] = useState(0);

  useEffect(() => {
    if (cooldown <= 0) {
      return;
    }
    const timer = window.setTimeout(() => setCooldown((value) => value - 1), 1000);
    return () => window.clearTimeout(timer);
  }, [cooldown]);

  return [cooldown, setCooldown] as const;
}

export function PanelHeader({
  title,
  hint,
  onBack
}: {
  title: string;
  hint: string;
  onBack: () => void;
}) {
  const { t } = useI18n();

  return (
    <div className="space-y-2">
      <Button type="button" variant="ghost" size="sm" className="-ml-2" onClick={onBack}>
        <ArrowLeftIcon className="size-4" aria-hidden />
        {t('login.backToSignIn')}
      </Button>
      <div className="space-y-1">
        <h2 className="text-sm font-semibold">{title}</h2>
        <p className="text-xs text-muted-foreground">{hint}</p>
      </div>
    </div>
  );
}

export function FormError({ message }: { message: string }) {
  return (
    <div
      role="alert"
      className="mb-4 rounded-lg border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
    >
      {message}
    </div>
  );
}

export function AccountField({
  id,
  value,
  onChange
}: {
  id: string;
  value: string;
  onChange: (value: string) => void;
}) {
  const { t } = useI18n();

  return (
    <Field>
      <FieldLabel htmlFor={id}>{t('login.emailOrUsername')}</FieldLabel>
      <Input
        id={id}
        name="account"
        type="text"
        autoComplete="username"
        placeholder={t('login.emailOrUsernamePlaceholder')}
        className="focus-visible:border-brand focus-visible:ring-brand/30"
        value={value}
        onChange={(event) => onChange(event.target.value)}
        required
      />
    </Field>
  );
}
