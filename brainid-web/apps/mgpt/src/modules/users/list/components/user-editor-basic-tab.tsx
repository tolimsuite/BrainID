import { WandSparklesIcon } from 'lucide-react';

import {
  Button,
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  Input,
  PasswordInput,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
  Textarea
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { STATUS_ACTIVE, STATUS_DISABLED, type UserEditorForm } from '../user-form';

type UserEditorBasicTabProps = {
  form: UserEditorForm;
  editing: boolean;
  generatingPassword: boolean;
  onFieldChange<K extends keyof UserEditorForm>(key: K, value: UserEditorForm[K]): void;
  onGeneratePassword(): void;
};

export function UserEditorBasicTab({
  form,
  editing,
  generatingPassword,
  onFieldChange,
  onGeneratePassword
}: UserEditorBasicTabProps) {
  const { t } = useI18n();
  const statusItems = [
    { value: String(STATUS_ACTIVE), label: t('users.status.active') },
    { value: String(STATUS_DISABLED), label: t('users.status.disabled') }
  ];

  return (
    <FieldGroup className="grid gap-4 sm:grid-cols-2">
      <Field>
        <FieldLabel htmlFor="user-username">{t('users.form.username')}</FieldLabel>
        <Input
          id="user-username"
          value={form.username}
          disabled={editing}
          onChange={(event) => onFieldChange('username', event.target.value)}
          required
        />
        <FieldDescription>{t('users.editor.usernameHint')}</FieldDescription>
      </Field>
      <Field>
        <FieldLabel htmlFor="user-display-name">{t('users.form.displayName')}</FieldLabel>
        <Input
          id="user-display-name"
          value={form.displayName}
          onChange={(event) => onFieldChange('displayName', event.target.value)}
          required
        />
      </Field>
      <Field>
        <FieldLabel htmlFor="user-nickname">{t('users.editor.nickName')}</FieldLabel>
        <Input
          id="user-nickname"
          value={form.nickName}
          onChange={(event) => onFieldChange('nickName', event.target.value)}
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
        <FieldLabel htmlFor="user-type">{t('users.form.userType')}</FieldLabel>
        <Input
          id="user-type"
          value={form.userType}
          placeholder={t('users.form.userTypePlaceholder')}
          onChange={(event) => onFieldChange('userType', event.target.value)}
        />
      </Field>
      <Field className="sm:col-span-2">
        <FieldLabel htmlFor="user-password">{t('users.editor.password')}</FieldLabel>
        <div className="flex items-center gap-2">
          <PasswordInput
            id="user-password"
            value={form.password}
            placeholder={editing ? t('users.editor.passwordKeepHint') : undefined}
            showPasswordLabel={t('users.editor.showPassword')}
            hidePasswordLabel={t('users.editor.hidePassword')}
            onChange={(event) => onFieldChange('password', event.target.value)}
          />
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={generatingPassword}
            onClick={onGeneratePassword}
          >
            <WandSparklesIcon className="size-3.5" />
            {t('users.form.randomPassword')}
          </Button>
        </div>
        <FieldDescription>
          {editing ? t('users.editor.passwordKeepHint') : t('users.editor.passwordHint')}
        </FieldDescription>
      </Field>
      <Field className="sm:col-span-2">
        <FieldLabel htmlFor="user-description">{t('users.form.note')}</FieldLabel>
        <Textarea
          id="user-description"
          value={form.description}
          onChange={(event) => onFieldChange('description', event.target.value)}
        />
      </Field>
    </FieldGroup>
  );
}
