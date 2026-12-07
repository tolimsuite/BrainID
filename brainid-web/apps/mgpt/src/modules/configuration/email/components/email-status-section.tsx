import {
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
  Textarea
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { EmailSettingsForm, SelectOption } from '../model';

interface EmailStatusSectionProps {
  form: EmailSettingsForm;
  statusItems: SelectOption[];
  onStatusChange: (value: string) => void;
  onDescriptionChange: (value: string) => void;
}

export function EmailStatusSection({
  form,
  statusItems,
  onStatusChange,
  onDescriptionChange
}: EmailStatusSectionProps) {
  const { t } = useI18n();

  return (
    <section className="p-5">
      <FieldGroup className="grid gap-4 sm:grid-cols-2">
        <Field>
          <FieldLabel>{t('emailSettings.form.status')}</FieldLabel>
          <Select
            value={form.status}
            onValueChange={(value) => {
              if (value) {
                onStatusChange(String(value));
              }
            }}
            items={statusItems}
          >
            <SelectTrigger className="w-full">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {statusItems.map((item) => (
                <SelectItem key={item.value} value={item.value}>
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
          <FieldDescription>{t('emailSettings.form.statusHint')}</FieldDescription>
        </Field>
        <Field className="sm:col-span-2">
          <FieldLabel htmlFor="email-description">{t('emailSettings.form.note')}</FieldLabel>
          <Textarea
            id="email-description"
            value={form.description}
            onChange={(event) => onDescriptionChange(event.target.value)}
          />
        </Field>
      </FieldGroup>
    </section>
  );
}
