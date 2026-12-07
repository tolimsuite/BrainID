import {
  Checkbox,
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  Input
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { PasswordPolicyForm, PasswordPolicyFormChange } from '../model';

interface PasswordPolicyComplexitySectionProps {
  form: PasswordPolicyForm;
  onChange: PasswordPolicyFormChange;
}

export function PasswordPolicyComplexitySection({
  form,
  onChange
}: PasswordPolicyComplexitySectionProps) {
  const { t } = useI18n();

  return (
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
              onCheckedChange={(value) => onChange('username', value === true)}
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
              onCheckedChange={(value) => onChange('alphabetical', value === true)}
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
              onCheckedChange={(value) => onChange('numerical', value === true)}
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
              onCheckedChange={(value) => onChange('qwerty', value === true)}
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
              onCheckedChange={(value) => onChange('dictionary', value === true)}
            />
            <label htmlFor="policy-dictionary" className="cursor-pointer text-sm">
              {t('passwordPolicy.form.dictionary')}
            </label>
          </div>
          <FieldDescription>{t('passwordPolicy.form.dictionaryHint')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel htmlFor="policy-occurances">{t('passwordPolicy.form.occurances')}</FieldLabel>
          <Input
            id="policy-occurances"
            type="number"
            min={0}
            value={form.occurances}
            onChange={(event) => onChange('occurances', event.target.value)}
          />
          <FieldDescription>{t('passwordPolicy.form.occurancesHint')}</FieldDescription>
        </Field>
      </FieldGroup>
    </section>
  );
}
