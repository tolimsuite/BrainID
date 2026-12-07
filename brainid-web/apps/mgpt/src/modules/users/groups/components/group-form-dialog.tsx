import type { FormEvent } from 'react';

import type { GroupView } from '@brainid/api-client';
import {
  Button,
  Checkbox,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Field,
  FieldDescription,
  FieldGroup,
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
import type { OrganizationOption } from '../../list/user-form';
import { GROUP_CATEGORY_DYNAMIC, type GroupFormState } from '../model';

interface GroupFormDialogProps {
  open: boolean;
  editing: GroupView | null;
  form: GroupFormState;
  statusItems: { value: string; label: string }[];
  categoryItems: { value: string; label: string }[];
  parentItems: { value: string; label: string }[];
  organizationOptions: OrganizationOption[];
  saving: boolean;
  onFieldChange: <K extends keyof GroupFormState>(key: K, value: GroupFormState[K]) => void;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
  onOpenChange: (open: boolean) => void;
  onClose: () => void;
}

export function GroupFormDialog({
  open,
  editing,
  form,
  statusItems,
  categoryItems,
  parentItems,
  organizationOptions,
  saving,
  onFieldChange,
  onSubmit,
  onOpenChange,
  onClose
}: GroupFormDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-xl">
        <DialogHeader>
          <DialogTitle>
            {editing ? t('groups.form.editTitle') : t('groups.form.createTitle')}
          </DialogTitle>
          <DialogDescription>{t('groups.form.description')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit}>
          <FieldGroup className="grid gap-4 sm:grid-cols-2">
            <Field>
              <FieldLabel htmlFor="group-code">{t('groups.form.code')}</FieldLabel>
              <Input
                id="group-code"
                value={form.groupCode}
                onChange={(event) => onFieldChange('groupCode', event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="group-name">{t('groups.form.name')}</FieldLabel>
              <Input
                id="group-name"
                value={form.groupName}
                onChange={(event) => onFieldChange('groupName', event.target.value)}
                required
              />
            </Field>
            <Field>
              <FieldLabel>{t('groups.form.category')}</FieldLabel>
              <Select
                value={form.category}
                onValueChange={(value) => onFieldChange('category', String(value))}
                items={categoryItems}
              >
                <SelectTrigger className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {categoryItems.map((item) => (
                    <SelectItem key={item.value} value={item.value}>
                      {item.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
              {form.category === GROUP_CATEGORY_DYNAMIC ? (
                <FieldDescription>{t('groups.form.dynamicHint')}</FieldDescription>
              ) : null}
            </Field>
            <Field>
              <FieldLabel>{t('groups.form.parent')}</FieldLabel>
              <Select
                value={form.parentId || '__root__'}
                onValueChange={(value) =>
                  onFieldChange('parentId', value === '__root__' ? '' : String(value))
                }
                items={[
                  { value: '__root__', label: t('groups.form.rootOption') },
                  ...parentItems.filter((item) => item.value)
                ]}
              >
                <SelectTrigger className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="__root__">{t('groups.form.rootOption')}</SelectItem>
                  {parentItems
                    .filter((item) => item.value)
                    .map((item) => (
                      <SelectItem key={item.value} value={item.value}>
                        {item.label}
                      </SelectItem>
                    ))}
                </SelectContent>
              </Select>
            </Field>
            <Field>
              <FieldLabel>{t('groups.form.status')}</FieldLabel>
              <Select
                value={form.status}
                onValueChange={(value) => onFieldChange('status', String(value))}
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
            </Field>
            <Field className="sm:col-span-2">
              <FieldLabel>{t('groups.form.organizations')}</FieldLabel>
              <div className="max-h-52 space-y-1 overflow-y-auto rounded-lg border p-3">
                {organizationOptions.length === 0 ? (
                  <p className="text-sm text-muted-foreground">
                    {t('groups.form.noOrganizations')}
                  </p>
                ) : (
                  organizationOptions.map((option) => (
                    <label
                      key={option.value}
                      className="flex cursor-pointer items-center gap-2 rounded px-1 py-1.5 text-sm hover:bg-muted/50"
                    >
                      <Checkbox
                        checked={form.orgIds.includes(option.value)}
                        onCheckedChange={(checked) =>
                          onFieldChange(
                            'orgIds',
                            checked === true
                              ? [...form.orgIds, option.value]
                              : form.orgIds.filter((id) => id !== option.value)
                          )
                        }
                      />
                      <span
                        className="min-w-0 flex-1 truncate"
                        style={{ paddingLeft: `${option.depth * 0.75}rem` }}
                      >
                        {option.label}
                      </span>
                    </label>
                  ))
                )}
              </div>
              <FieldDescription>{t('groups.form.organizationsHint')}</FieldDescription>
            </Field>
            <Field className="sm:col-span-2">
              <FieldLabel htmlFor="group-description">{t('groups.form.note')}</FieldLabel>
              <Textarea
                id="group-description"
                value={form.description}
                onChange={(event) => onFieldChange('description', event.target.value)}
              />
            </Field>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button type="button" variant="outline" disabled={saving} onClick={onClose}>
              {t('groups.form.cancel')}
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? t('groups.form.saving') : t('groups.form.submit')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
