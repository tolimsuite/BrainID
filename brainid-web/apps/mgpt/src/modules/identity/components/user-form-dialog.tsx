import { useState, type FormEvent } from 'react';

import { WandSparklesIcon } from 'lucide-react';

import {
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Field,
  FieldError,
  FieldGroup,
  FieldLabel,
  Input,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
  Textarea,
  toast
} from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { randomPassword as requestRandomPassword } from '../../../services/users';
import { describeError } from '../../../utils/errors';
import type { FormState } from '../user-form';

type Option = { value: string; label: string };

type UserFormDialogProps = {
  open: boolean;
  editing: boolean;
  form: FormState;
  formError: string;
  saving: boolean;
  statusItems: Option[];
  onFieldChange<K extends keyof FormState>(key: K, value: FormState[K]): void;
  onSubmit(event: FormEvent<HTMLFormElement>): void;
  onCancel(): void;
  onOpenChange(open: boolean): void;
};

export function UserFormDialog({
  open,
  editing,
  form,
  formError,
  saving,
  statusItems,
  onFieldChange,
  onSubmit,
  onCancel,
  onOpenChange
}: UserFormDialogProps) {
  const { t } = useI18n();
  const [generatingPassword, setGeneratingPassword] = useState(false);

  async function handleGeneratePassword() {
    setGeneratingPassword(true);
    try {
      const password = await requestRandomPassword();
      onFieldChange('password', password);
      toast.success(t('users.form.passwordGenerated'), {
        id: 'user-password',
        description: password,
        duration: 8000
      });
    } catch (error) {
      toast.error(describeError(error, t('users.form.passwordGenerateFailed')), {
        id: 'user-password'
      });
    } finally {
      setGeneratingPassword(false);
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>
            {editing ? t('users.form.editTitle') : t('users.form.createTitle')}
          </DialogTitle>
          <DialogDescription>{t('users.form.description')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit}>
          {formError ? <FieldError id="user-form-error">{formError}</FieldError> : null}
          <FieldGroup className="grid gap-4 sm:grid-cols-2">
            <Field>
              <FieldLabel htmlFor="user-username">{t('users.form.username')}</FieldLabel>
              <Input
                id="user-username"
                value={form.username}
                disabled={editing}
                onChange={(event) => onFieldChange('username', event.target.value)}
                aria-invalid={formError ? true : undefined}
                aria-describedby={formError ? 'user-form-error' : undefined}
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="user-display-name">{t('users.form.displayName')}</FieldLabel>
              <Input
                id="user-display-name"
                value={form.displayName}
                onChange={(event) => onFieldChange('displayName', event.target.value)}
                aria-invalid={formError ? true : undefined}
                aria-describedby={formError ? 'user-form-error' : undefined}
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="user-email">{t('users.form.email')}</FieldLabel>
              <Input
                id="user-email"
                type="email"
                value={form.email}
                onChange={(event) => onFieldChange('email', event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="user-mobile">{t('users.form.mobile')}</FieldLabel>
              <Input
                id="user-mobile"
                value={form.mobile}
                onChange={(event) => onFieldChange('mobile', event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="user-employee">{t('users.form.employeeNumber')}</FieldLabel>
              <Input
                id="user-employee"
                value={form.employeeNumber}
                onChange={(event) => onFieldChange('employeeNumber', event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="user-department">{t('users.form.department')}</FieldLabel>
              <Input
                id="user-department"
                value={form.department}
                onChange={(event) => onFieldChange('department', event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="user-type">{t('users.form.userType')}</FieldLabel>
              <Input
                id="user-type"
                value={form.userType}
                placeholder={t('users.form.userTypePlaceholder')}
                onChange={(event) => onFieldChange('userType', event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel>{t('users.form.status')}</FieldLabel>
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
            {!editing ? (
              <Field>
                <FieldLabel htmlFor="user-password">{t('users.form.password')}</FieldLabel>
                <div className="flex items-center gap-2">
                  <Input
                    id="user-password"
                    value={form.password}
                    onChange={(event) => onFieldChange('password', event.target.value)}
                  />
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    disabled={generatingPassword}
                    onClick={() => void handleGeneratePassword()}
                  >
                    <WandSparklesIcon className="size-3.5" />
                    {t('users.form.randomPassword')}
                  </Button>
                </div>
              </Field>
            ) : null}
            <Field className="sm:col-span-2">
              <FieldLabel htmlFor="user-description">{t('users.form.note')}</FieldLabel>
              <Textarea
                id="user-description"
                value={form.description}
                onChange={(event) => onFieldChange('description', event.target.value)}
              />
            </Field>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button type="button" variant="outline" disabled={saving} onClick={onCancel}>
              {t('users.form.cancel')}
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? t('users.form.saving') : t('users.form.submit')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
