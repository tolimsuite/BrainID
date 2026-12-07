import { useMemo } from 'react';

import {
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  Input,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { OrganizationOption, UserEditorForm } from '../user-form';

const NO_ORGANIZATION = '__none__';

type UserEditorOrganizationTabProps = {
  form: UserEditorForm;
  organizationOptions: OrganizationOption[];
  onFieldChange<K extends keyof UserEditorForm>(key: K, value: UserEditorForm[K]): void;
};

export function UserEditorOrganizationTab({
  form,
  organizationOptions,
  onFieldChange
}: UserEditorOrganizationTabProps) {
  const { t } = useI18n();

  const options = useMemo(() => {
    const items = [
      { value: NO_ORGANIZATION, label: t('users.editor.unassigned'), depth: 0 },
      ...organizationOptions
    ];
    if (form.orgId && !items.some((option) => option.value === form.orgId)) {
      items.push({ value: form.orgId, label: form.orgId, depth: 0 });
    }
    return items;
  }, [form.orgId, organizationOptions, t]);

  return (
    <FieldGroup className="grid gap-4 sm:grid-cols-2">
      <Field className="sm:col-span-2">
        <FieldLabel>{t('users.editor.organization')}</FieldLabel>
        <Select
          value={form.orgId || NO_ORGANIZATION}
          onValueChange={(value) =>
            onFieldChange('orgId', value === NO_ORGANIZATION ? '' : String(value))
          }
          items={options}
        >
          <SelectTrigger className="w-full">
            <SelectValue placeholder={t('users.editor.unassigned')} />
          </SelectTrigger>
          <SelectContent>
            {options.map((option) => (
              <SelectItem
                key={option.value}
                value={option.value}
                style={{ paddingLeft: `${0.375 + option.depth * 1.25}rem` }}
              >
                {option.label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        <FieldDescription>{t('users.editor.organizationHint')}</FieldDescription>
      </Field>
      <Field>
        <FieldLabel htmlFor="user-job-title">{t('users.editor.jobTitle')}</FieldLabel>
        <Input
          id="user-job-title"
          value={form.jobTitle}
          onChange={(event) => onFieldChange('jobTitle', event.target.value)}
        />
      </Field>
      <Field>
        <FieldLabel htmlFor="user-job-level">{t('users.editor.jobLevel')}</FieldLabel>
        <Input
          id="user-job-level"
          value={form.jobLevel}
          onChange={(event) => onFieldChange('jobLevel', event.target.value)}
        />
      </Field>
      <Field>
        <FieldLabel htmlFor="user-manager">{t('users.editor.manager')}</FieldLabel>
        <Input
          id="user-manager"
          value={form.manager}
          onChange={(event) => onFieldChange('manager', event.target.value)}
        />
      </Field>
      <Field>
        <FieldLabel htmlFor="user-entry-date">{t('users.editor.entryDate')}</FieldLabel>
        <Input
          id="user-entry-date"
          type="date"
          value={form.entryDate}
          onChange={(event) => onFieldChange('entryDate', event.target.value)}
        />
      </Field>
      <Field>
        <FieldLabel htmlFor="user-quit-date">{t('users.editor.quitDate')}</FieldLabel>
        <Input
          id="user-quit-date"
          type="date"
          value={form.quitDate}
          onChange={(event) => onFieldChange('quitDate', event.target.value)}
        />
      </Field>
      <Field>
        <FieldLabel htmlFor="user-work-email">{t('users.editor.workEmail')}</FieldLabel>
        <Input
          id="user-work-email"
          type="email"
          value={form.workEmail}
          onChange={(event) => onFieldChange('workEmail', event.target.value)}
        />
      </Field>
      <Field>
        <FieldLabel htmlFor="user-work-phone">{t('users.editor.workPhone')}</FieldLabel>
        <Input
          id="user-work-phone"
          value={form.workPhoneNumber}
          onChange={(event) => onFieldChange('workPhoneNumber', event.target.value)}
        />
      </Field>
    </FieldGroup>
  );
}
