import { useId, useState, type ReactNode } from 'react';

import { XIcon } from 'lucide-react';

import {
  Badge,
  Button,
  Checkbox,
  Field,
  FieldDescription,
  FieldLabel,
  Input,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
  Textarea
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

type SettingsSectionProps = {
  title: string;
  description?: string;
  children: ReactNode;
};

export function SettingsSection({ title, description, children }: SettingsSectionProps) {
  return (
    <section className="space-y-4 border-b pb-6 last:border-b-0 last:pb-0">
      <div className="space-y-1">
        <h2 className="text-sm font-semibold">{title}</h2>
        {description ? <p className="text-xs text-muted-foreground">{description}</p> : null}
      </div>
      <div className="grid gap-4 sm:grid-cols-2">{children}</div>
    </section>
  );
}

type BaseSettingProps = {
  label: string;
  description?: string;
  wide?: boolean;
};

type TextSettingProps = BaseSettingProps & {
  value: string;
  placeholder?: string;
  type?: 'text' | 'password' | 'url' | 'email';
  mono?: boolean;
  onChange(value: string): void;
};

export function TextSetting({
  label,
  description,
  wide,
  value,
  placeholder,
  type = 'text',
  mono,
  onChange
}: TextSettingProps) {
  const id = useId();
  return (
    <Field className={wide ? 'sm:col-span-2' : undefined}>
      <FieldLabel htmlFor={id}>{label}</FieldLabel>
      <Input
        id={id}
        type={type}
        value={value}
        placeholder={placeholder}
        className={mono ? 'font-mono text-xs' : undefined}
        onChange={(event) => onChange(event.target.value)}
      />
      {description ? <FieldDescription>{description}</FieldDescription> : null}
    </Field>
  );
}

type TextareaSettingProps = BaseSettingProps & {
  value: string;
  rows?: number;
  placeholder?: string;
  onChange(value: string): void;
};

export function TextareaSetting({
  label,
  description,
  wide,
  value,
  rows = 3,
  placeholder,
  onChange
}: TextareaSettingProps) {
  const id = useId();
  return (
    <Field className={wide ? 'sm:col-span-2' : undefined}>
      <FieldLabel htmlFor={id}>{label}</FieldLabel>
      <Textarea
        id={id}
        rows={rows}
        value={value}
        placeholder={placeholder}
        onChange={(event) => onChange(event.target.value)}
      />
      {description ? <FieldDescription>{description}</FieldDescription> : null}
    </Field>
  );
}

type NumberSettingProps = BaseSettingProps & {
  value: number;
  min?: number;
  max?: number;
  placeholder?: string;
  onChange(value: number): void;
};

export function NumberSetting({
  label,
  description,
  wide,
  value,
  min = 0,
  max,
  placeholder,
  onChange
}: NumberSettingProps) {
  const id = useId();
  return (
    <Field className={wide ? 'sm:col-span-2' : undefined}>
      <FieldLabel htmlFor={id}>{label}</FieldLabel>
      <Input
        id={id}
        type="number"
        min={min}
        max={max}
        value={value === 0 ? '' : String(value)}
        placeholder={placeholder ?? '0'}
        onChange={(event) => onChange(Number(event.target.value) || 0)}
      />
      {description ? <FieldDescription>{description}</FieldDescription> : null}
    </Field>
  );
}

type SelectSettingProps = BaseSettingProps & {
  value: string;
  options: { value: string; label: string }[];
  onChange(value: string): void;
};

export function SelectSetting({
  label,
  description,
  wide,
  value,
  options,
  onChange
}: SelectSettingProps) {
  const id = useId();
  return (
    <Field className={wide ? 'sm:col-span-2' : undefined}>
      <FieldLabel htmlFor={id}>{label}</FieldLabel>
      <Select
        value={value}
        onValueChange={(next) => {
          if (next !== null) {
            onChange(String(next));
          }
        }}
        items={options}
      >
        <SelectTrigger id={id} className="w-full">
          <SelectValue placeholder={label} />
        </SelectTrigger>
        <SelectContent>
          {options.map((option) => (
            <SelectItem key={option.value || '__none__'} value={option.value}>
              {option.label}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
      {description ? <FieldDescription>{description}</FieldDescription> : null}
    </Field>
  );
}

type ToggleSettingProps = BaseSettingProps & {
  checked: boolean;
  onChange(checked: boolean): void;
};

export function ToggleSetting({ label, description, wide, checked, onChange }: ToggleSettingProps) {
  const id = useId();
  return (
    <label
      htmlFor={id}
      className={`flex cursor-pointer items-start gap-3 rounded-lg border p-3 transition-colors hover:bg-muted/40 ${
        wide ? 'sm:col-span-2' : ''
      }`}
    >
      <Checkbox id={id} checked={checked} onCheckedChange={(value) => onChange(value === true)} />
      <span className="min-w-0 space-y-0.5">
        <span className="block text-sm font-medium">{label}</span>
        {description ? (
          <span className="block text-xs text-muted-foreground">{description}</span>
        ) : null}
      </span>
    </label>
  );
}

type TagsSettingProps = Omit<BaseSettingProps, 'label'> & {
  label?: string;
  value: string[];
  placeholder?: string;
  onChange(value: string[]): void;
};

export function TagsSetting({
  label,
  description,
  wide,
  value,
  placeholder,
  onChange
}: TagsSettingProps) {
  const { t } = useI18n();
  const id = useId();
  const [draft, setDraft] = useState('');

  function commit() {
    const tag = draft.trim();
    if (tag && !value.includes(tag)) {
      onChange([...value, tag]);
    }
    setDraft('');
  }

  return (
    <Field className={wide ? 'sm:col-span-2' : undefined}>
      {label ? <FieldLabel htmlFor={id}>{label}</FieldLabel> : null}
      <div className="flex min-h-9 flex-wrap items-center gap-1.5 rounded-lg border bg-transparent px-2 py-1.5 focus-within:border-ring focus-within:ring-3 focus-within:ring-ring/50">
        {value.map((tag) => (
          <Badge key={tag} variant="secondary" className="gap-1 pr-1">
            {tag}
            <button
              type="button"
              className="rounded-sm p-0.5 text-muted-foreground hover:text-foreground"
              aria-label={t('organizations.common.removeTag', { tag })}
              onClick={() => onChange(value.filter((item) => item !== tag))}
            >
              <XIcon className="size-3" />
            </button>
          </Badge>
        ))}
        <Input
          id={id}
          value={draft}
          placeholder={placeholder}
          className="h-6 min-w-32 flex-1 border-0 bg-transparent px-1 py-0 shadow-none focus-visible:ring-0 dark:bg-transparent"
          onChange={(event) => setDraft(event.target.value)}
          onKeyDown={(event) => {
            if (event.key === 'Enter' || event.key === ',') {
              event.preventDefault();
              commit();
            }
            if (event.key === 'Backspace' && !draft && value.length > 0) {
              onChange(value.slice(0, -1));
            }
          }}
          onBlur={commit}
        />
        <Button type="button" variant="ghost" size="xs" disabled={!draft.trim()} onClick={commit}>
          {t('organizations.common.add')}
        </Button>
      </div>
      {description ? <FieldDescription>{description}</FieldDescription> : null}
    </Field>
  );
}

type CheckboxGroupSettingProps = BaseSettingProps & {
  value: string[];
  options: { value: string; label: string }[];
  columns?: number;
  onChange(value: string[]): void;
};

export function CheckboxGroupSetting({
  label,
  description,
  wide,
  value,
  options,
  columns = 2,
  onChange
}: CheckboxGroupSettingProps) {
  function toggle(option: string, checked: boolean) {
    onChange(checked ? [...value, option] : value.filter((item) => item !== option));
  }

  return (
    <Field className={wide ? 'sm:col-span-2' : undefined}>
      <FieldLabel>{label}</FieldLabel>
      <div
        className="grid gap-2 rounded-lg border p-3"
        style={{ gridTemplateColumns: `repeat(${columns}, minmax(0, 1fr))` }}
      >
        {options.map((option) => (
          <label key={option.value} className="flex cursor-pointer items-center gap-2 text-sm">
            <Checkbox
              checked={value.includes(option.value)}
              onCheckedChange={(checked) => toggle(option.value, checked === true)}
            />
            <span>{option.label}</span>
          </label>
        ))}
      </div>
      {description ? <FieldDescription>{description}</FieldDescription> : null}
    </Field>
  );
}
