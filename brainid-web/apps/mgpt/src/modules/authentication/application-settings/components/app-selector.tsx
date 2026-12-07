import {
  Field,
  FieldLabel,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue
} from '@brainid/share-ui';

import type { ApplicationSummary } from '../../../../services/app-admin';

export function AppSelector({
  apps,
  value,
  onChange,
  label
}: {
  apps: ApplicationSummary[];
  value: string;
  onChange: (value: string) => void;
  label: string;
}) {
  return (
    <Field className="max-w-sm">
      <FieldLabel>{label}</FieldLabel>
      <Select
        value={value}
        onValueChange={(next) => onChange(String(next ?? ''))}
        items={apps.map((app) => ({ value: app.id, label: app.appName || app.id }))}
      >
        <SelectTrigger className="w-full">
          <SelectValue />
        </SelectTrigger>
        <SelectContent>
          {apps.map((app) => (
            <SelectItem key={app.id} value={app.id}>
              {app.appName || app.id}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
    </Field>
  );
}
