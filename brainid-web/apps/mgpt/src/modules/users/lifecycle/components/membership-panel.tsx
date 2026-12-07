import {
  Button,
  Card,
  Checkbox,
  Field,
  FieldGroup,
  FieldLabel,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { BulkMembershipState } from '../hooks/use-bulk-membership';
import type { LifecycleOptions } from '../hooks/use-lifecycle-options';

function parseIds(value: string): string[] {
  return value
    .split(',')
    .map((item) => item.trim())
    .filter(Boolean);
}

function toggleId(value: string, id: string): string {
  const ids = parseIds(value);
  return ids.includes(id) ? ids.filter((item) => item !== id).join(',') : [...ids, id].join(',');
}

export function MembershipPanel({
  tools,
  options
}: {
  tools: BulkMembershipState;
  options: LifecycleOptions;
}) {
  const { t } = useI18n();

  function toggleRole(id: string, label: string) {
    const ids = parseIds(tools.roleBulk.roleIds);
    const names = parseIds(tools.roleBulk.roleNames);
    const index = ids.indexOf(id);
    const nextIds = [...ids];
    const nextNames = [...names];
    if (index >= 0) {
      nextIds.splice(index, 1);
      nextNames.splice(index, 1);
    } else {
      nextIds.push(id);
      nextNames.push(label);
    }
    tools.setRoleBulk({
      ...tools.roleBulk,
      roleIds: nextIds.join(','),
      roleNames: nextNames.join(',')
    });
  }

  return (
    <>
      <Card className="p-5">
        <p className="text-sm font-medium">{t('identityTools.groupBulkTitle')}</p>
        <p className="mt-1 text-xs text-muted-foreground">
          {t('identityTools.groupBulkDescription')}
        </p>
        <form onSubmit={tools.submitGroupBulk} className="mt-4">
          <FieldGroup className="grid gap-4">
            <Field>
              <FieldLabel>{t('identityTools.username')}</FieldLabel>
              <Select
                value={tools.groupBulk.username}
                onValueChange={(value) => {
                  if (value !== null) {
                    tools.setGroupBulk((current) => ({ ...current, username: String(value) }));
                  }
                }}
                items={options.usernameOptions}
              >
                <SelectTrigger className="w-full">
                  <SelectValue placeholder={t('identityTools.selectUser')} />
                </SelectTrigger>
                <SelectContent>
                  {options.usernameOptions.map((option) => (
                    <SelectItem key={option.value} value={option.value}>
                      {option.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </Field>
            <Field>
              <FieldLabel>{t('identityTools.groupIds')}</FieldLabel>
              <div className="max-h-52 space-y-1 overflow-y-auto rounded-lg border p-3">
                {options.groupOptions.map((option) => (
                  <label
                    key={option.value}
                    className="flex cursor-pointer items-center gap-2 text-sm"
                  >
                    <Checkbox
                      checked={parseIds(tools.groupBulk.groupIds).includes(option.value)}
                      onCheckedChange={() =>
                        tools.setGroupBulk((current) => ({
                          ...current,
                          groupIds: toggleId(current.groupIds, option.value)
                        }))
                      }
                    />
                    {option.label}
                  </label>
                ))}
              </div>
            </Field>
          </FieldGroup>
          <div className="mt-4 flex justify-end">
            <Button type="submit" disabled={tools.bulkSaving}>
              {tools.bulkSaving ? t('common.saving') : t('common.save')}
            </Button>
          </div>
        </form>
      </Card>

      <Card className="p-5">
        <p className="text-sm font-medium">{t('identityTools.roleBulkTitle')}</p>
        <p className="mt-1 text-xs text-muted-foreground">
          {t('identityTools.roleBulkDescription')}
        </p>
        <form onSubmit={tools.submitRoleBulk} className="mt-4">
          <FieldGroup className="grid gap-4">
            <Field>
              <FieldLabel>{t('identityTools.username')}</FieldLabel>
              <Select
                value={tools.roleBulk.username}
                onValueChange={(value) => {
                  if (value !== null) {
                    tools.setRoleBulk((current) => ({ ...current, username: String(value) }));
                  }
                }}
                items={options.usernameOptions}
              >
                <SelectTrigger className="w-full">
                  <SelectValue placeholder={t('identityTools.selectUser')} />
                </SelectTrigger>
                <SelectContent>
                  {options.usernameOptions.map((option) => (
                    <SelectItem key={option.value} value={option.value}>
                      {option.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </Field>
            <Field>
              <FieldLabel>{t('identityTools.roleIds')}</FieldLabel>
              <div className="max-h-52 space-y-1 overflow-y-auto rounded-lg border p-3">
                {options.roleOptions.map((option) => (
                  <label
                    key={option.value}
                    className="flex cursor-pointer items-center gap-2 text-sm"
                  >
                    <Checkbox
                      checked={parseIds(tools.roleBulk.roleIds).includes(option.value)}
                      onCheckedChange={() => toggleRole(option.value, option.label)}
                    />
                    {option.label}
                  </label>
                ))}
              </div>
              <p className="text-xs text-muted-foreground">{t('identityTools.roleNamesHelp')}</p>
            </Field>
          </FieldGroup>
          <div className="mt-4 flex justify-end">
            <Button type="submit" disabled={tools.bulkSaving}>
              {tools.bulkSaving ? t('common.saving') : t('common.save')}
            </Button>
          </div>
        </form>
      </Card>
    </>
  );
}
