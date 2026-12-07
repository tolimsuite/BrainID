import type { FormEvent } from 'react';

import { Button, Field, FieldDescription, FieldLabel, Input } from '@brainid/share-ui';

import { brandInputClass } from '../../../components/form-styles';
import { useI18n } from '../../../i18n';

type VerificationCompleteFormProps = {
  reference: string;
  completing: boolean;
  onReferenceChange: (value: string) => void;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
};

export function VerificationCompleteForm({
  reference,
  completing,
  onReferenceChange,
  onSubmit
}: VerificationCompleteFormProps) {
  const { t } = useI18n();

  return (
    <form
      onSubmit={onSubmit}
      className="space-y-4 border-t border-border pt-6"
      aria-busy={completing}
    >
      <Field className="max-w-md">
        <FieldLabel htmlFor="identity-reference">{t('identity.reference')}</FieldLabel>
        <Input
          id="identity-reference"
          className={brandInputClass}
          value={reference}
          onChange={(event) => onReferenceChange(event.target.value)}
        />
        <FieldDescription>{t('identity.referenceHint')}</FieldDescription>
      </Field>
      <Button type="submit" variant="outline" disabled={completing}>
        {completing ? t('identity.completing') : t('identity.complete')}
      </Button>
    </form>
  );
}
