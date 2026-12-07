import { useMemo } from 'react';

import { PlusIcon, Trash2Icon } from 'lucide-react';

import {
  Button,
  Checkbox,
  Field,
  FieldLabel,
  Input,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  ACCOUNT_ITEM_OPTIONS,
  emptyAccountItem,
  MODIFY_RULE_OPTIONS,
  REGEX_ACCOUNT_ITEMS,
  VIEW_RULE_OPTIONS,
  type AccountItem
} from '../model';

type OrganizationAccountTabProps = {
  items: AccountItem[];
  onChange(items: AccountItem[]): void;
};

export function OrganizationAccountTab({ items, onChange }: OrganizationAccountTabProps) {
  const { t } = useI18n();

  const accountOptions = useMemo(
    () =>
      ACCOUNT_ITEM_OPTIONS.map((option) => ({ value: option.value, label: t(option.labelKey) })),
    [t]
  );
  const viewRuleOptions = useMemo(
    () => VIEW_RULE_OPTIONS.map((option) => ({ value: option.value, label: t(option.labelKey) })),
    [t]
  );
  const modifyRuleOptions = useMemo(
    () => MODIFY_RULE_OPTIONS.map((option) => ({ value: option.value, label: t(option.labelKey) })),
    [t]
  );

  function patch(index: number, next: Partial<AccountItem>) {
    onChange(items.map((item, current) => (current === index ? { ...item, ...next } : item)));
  }

  function addItem() {
    const used = new Set(items.map((item) => item.name));
    const name = ACCOUNT_ITEM_OPTIONS.find((option) => !used.has(option.value))?.value;
    if (name) {
      onChange([...items, { ...emptyAccountItem(), name }]);
    }
  }

  const allUsed = items.length >= ACCOUNT_ITEM_OPTIONS.length;

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="space-y-1">
          <h2 className="text-sm font-semibold">{t('organizations.account.title')}</h2>
          <p className="max-w-2xl text-xs text-muted-foreground">
            {t('organizations.account.description')}
          </p>
        </div>
        <Button type="button" variant="outline" size="sm" disabled={allUsed} onClick={addItem}>
          <PlusIcon className="size-3.5" />
          {t('organizations.account.addItem')}
        </Button>
      </div>

      {items.length === 0 ? (
        <div className="rounded-lg border border-dashed px-6 py-10 text-center text-sm text-muted-foreground">
          {t('organizations.account.empty')}
        </div>
      ) : (
        <div className="space-y-3">
          {items.map((item, index) => {
            const usedByOthers = new Set(
              items.filter((_, current) => current !== index).map((current) => current.name)
            );
            const nameOptions = [
              ...accountOptions.filter(
                (option) => option.value === item.name || !usedByOthers.has(option.value)
              )
            ];
            if (item.name && !nameOptions.some((option) => option.value === item.name)) {
              nameOptions.push({ value: item.name, label: item.name });
            }
            const modifyOptions =
              item.viewRule === 'Admin'
                ? modifyRuleOptions.filter(
                    (option) => option.value === 'Admin' || option.value === 'Immutable'
                  )
                : modifyRuleOptions;

            return (
              <div key={`${item.name}-${index}`} className="rounded-lg border p-3">
                <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
                  <Field>
                    <FieldLabel>{t('organizations.account.name')}</FieldLabel>
                    <Select
                      value={item.name}
                      onValueChange={(value) => {
                        if (value !== null) {
                          patch(index, { name: String(value) });
                        }
                      }}
                      items={nameOptions}
                    >
                      <SelectTrigger className="w-full">
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        {nameOptions.map((option) => (
                          <SelectItem key={option.value} value={option.value}>
                            {option.label}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </Field>
                  <Field>
                    <FieldLabel>{t('organizations.account.tab')}</FieldLabel>
                    <Input
                      value={item.tab}
                      placeholder={t('organizations.account.tabPlaceholder')}
                      onChange={(event) => patch(index, { tab: event.target.value })}
                    />
                  </Field>
                  {REGEX_ACCOUNT_ITEMS.has(item.name) ? (
                    <Field>
                      <FieldLabel>{t('organizations.account.regex')}</FieldLabel>
                      <Input
                        value={item.regex}
                        className="font-mono text-xs"
                        onChange={(event) => patch(index, { regex: event.target.value })}
                      />
                    </Field>
                  ) : null}
                  <Field>
                    <FieldLabel>{t('organizations.account.viewRule')}</FieldLabel>
                    <Select
                      value={item.viewRule}
                      onValueChange={(value) => {
                        if (value !== null) {
                          patch(index, { viewRule: String(value) });
                        }
                      }}
                      items={viewRuleOptions}
                    >
                      <SelectTrigger className="w-full">
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        {viewRuleOptions.map((option) => (
                          <SelectItem key={option.value} value={option.value}>
                            {option.label}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </Field>
                  <Field>
                    <FieldLabel>{t('organizations.account.modifyRule')}</FieldLabel>
                    <Select
                      value={item.modifyRule}
                      onValueChange={(value) => {
                        if (value !== null) {
                          patch(index, { modifyRule: String(value) });
                        }
                      }}
                      items={modifyOptions}
                    >
                      <SelectTrigger className="w-full">
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        {modifyOptions.map((option) => (
                          <SelectItem key={option.value} value={option.value}>
                            {option.label}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </Field>
                  <div className="flex items-end justify-between gap-3">
                    <label className="flex h-9 cursor-pointer items-center gap-2 text-sm">
                      <Checkbox
                        checked={item.visible}
                        onCheckedChange={(checked) => patch(index, { visible: checked === true })}
                      />
                      {t('organizations.account.visible')}
                    </label>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      className="text-destructive hover:text-destructive"
                      aria-label={t('organizations.account.removeItem')}
                      onClick={() => onChange(items.filter((_, current) => current !== index))}
                    >
                      <Trash2Icon className="size-4" />
                    </Button>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
