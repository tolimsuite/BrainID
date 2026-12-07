import { useEffect, useState, type FormEvent } from 'react';

import { ChevronDownIcon } from 'lucide-react';

import {
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
  Field,
  FieldGroup,
  FieldLabel,
  Input,
  InputGroup,
  InputGroupAddon,
  InputGroupButton,
  InputGroupInput,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
  Textarea,
  toast
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type {
  QuickAction,
  QuickActionInput,
  QuickActionType
} from '../../../../services/quick-actions';
import { QUICK_ACTION_ICON_KEYS, quickActionMenuOptions } from '../model';

type ExternalProtocol = 'https' | 'http';

type FormState = {
  label: string;
  description: string;
  icon: string;
  target: string;
  type: QuickActionType;
  protocol: ExternalProtocol;
};

function emptyForm(): FormState {
  return {
    label: '',
    description: '',
    icon: 'grid',
    target: '',
    type: 'INTERNAL',
    protocol: 'https'
  };
}

function splitExternalTarget(target: string): { protocol: ExternalProtocol; value: string } {
  const match = /^(https?):\/\/(.*)$/i.exec(target);
  if (!match) {
    return { protocol: 'https', value: target };
  }
  return {
    protocol: match[1].toLowerCase() as ExternalProtocol,
    value: match[2]
  };
}

function toForm(action: QuickAction): FormState {
  const external = action.type === 'EXTERNAL' ? splitExternalTarget(action.target) : null;
  return {
    label: action.label,
    description: action.description ?? '',
    icon: action.icon || 'grid',
    target: external ? external.value : action.target,
    type: action.type,
    protocol: external?.protocol ?? 'https'
  };
}

export function QuickActionDialog({
  open,
  action,
  saving,
  onOpenChange,
  onSubmit
}: {
  open: boolean;
  action: QuickAction | null;
  saving: boolean;
  onOpenChange: (open: boolean) => void;
  onSubmit: (input: QuickActionInput) => Promise<boolean>;
}) {
  const { t } = useI18n();
  const [form, setForm] = useState<FormState>(() => emptyForm());

  useEffect(() => {
    if (open) {
      setForm(action ? toForm(action) : emptyForm());
    }
  }, [action, open]);

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    const label = form.label.trim();
    const target = form.target.trim();
    if (!label) {
      toast.error(t('quickActions.form.labelRequired'), { id: 'quick-action-form' });
      return;
    }
    if (!target) {
      toast.error(t('quickActions.form.targetRequired'), { id: 'quick-action-form' });
      return;
    }
    if (form.type === 'INTERNAL' && (!target.startsWith('/') || target.startsWith('//'))) {
      toast.error(t('quickActions.form.internalTargetInvalid'), { id: 'quick-action-form' });
      return;
    }
    const externalTarget = /^https?:\/\//i.test(target) ? target : `${form.protocol}://${target}`;
    if (form.type === 'EXTERNAL' && !/^https?:\/\/[^\s/]+/i.test(externalTarget)) {
      toast.error(t('quickActions.form.externalTargetInvalid'), { id: 'quick-action-form' });
      return;
    }
    const saved = await onSubmit({
      label,
      description: form.description.trim() || undefined,
      icon: form.icon,
      target: form.type === 'EXTERNAL' ? externalTarget : target,
      type: form.type,
      sortIndex: action?.sortIndex
    });
    if (saved) {
      onOpenChange(false);
    }
  }

  const typeItems = [
    { value: 'INTERNAL', label: t('quickActions.form.internal') },
    { value: 'EXTERNAL', label: t('quickActions.form.external') }
  ];
  const menuItems = quickActionMenuOptions().map((option) => ({
    value: option.value,
    label: `${t(option.groupKey)} / ${t(option.labelKey)}`
  }));
  const targetItems =
    form.target && !menuItems.some((item) => item.value === form.target)
      ? [{ value: form.target, label: form.target }, ...menuItems]
      : menuItems;
  const iconItems = QUICK_ACTION_ICON_KEYS.map((key) => ({
    value: key,
    label: t(`quickActions.icons.${key}`)
  }));

  return (
    <Dialog open={open} onOpenChange={(next) => !saving && onOpenChange(next)}>
      <DialogContent className="sm:max-w-xl">
        <DialogHeader>
          <DialogTitle>
            {action ? t('quickActions.form.editTitle') : t('quickActions.form.createTitle')}
          </DialogTitle>
          <DialogDescription>{t('quickActions.form.description')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={submit}>
          <FieldGroup className="grid gap-4">
            <Field>
              <FieldLabel htmlFor="quick-action-label">{t('quickActions.form.label')}</FieldLabel>
              <Input
                id="quick-action-label"
                value={form.label}
                maxLength={100}
                onChange={(event) => setField('label', event.target.value)}
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="quick-action-description">
                {t('quickActions.form.descriptionField')}
              </FieldLabel>
              <Textarea
                id="quick-action-description"
                value={form.description}
                maxLength={255}
                rows={2}
                onChange={(event) => setField('description', event.target.value)}
              />
            </Field>
            <div className="grid gap-4 sm:grid-cols-2">
              <Field>
                <FieldLabel>{t('quickActions.form.icon')}</FieldLabel>
                <Select
                  value={form.icon}
                  onValueChange={(value) => setField('icon', String(value ?? 'grid'))}
                  items={iconItems}
                >
                  <SelectTrigger className="w-full">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {QUICK_ACTION_ICON_KEYS.map((key) => (
                      <SelectItem key={key} value={key} label={t(`quickActions.icons.${key}`)}>
                        {t(`quickActions.icons.${key}`)}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </Field>
              <Field>
                <FieldLabel>{t('quickActions.form.type')}</FieldLabel>
                <Select
                  value={form.type}
                  onValueChange={(value) => {
                    const nextType = String(value ?? 'INTERNAL') as QuickActionType;
                    setForm((current) => ({
                      ...current,
                      type: nextType,
                      target: current.type === nextType ? current.target : '',
                      protocol: nextType === 'EXTERNAL' ? current.protocol : 'https'
                    }));
                  }}
                  items={typeItems}
                >
                  <SelectTrigger className="w-full">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {typeItems.map((item) => (
                      <SelectItem key={item.value} value={item.value}>
                        {item.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </Field>
            </div>
            <Field>
              <FieldLabel htmlFor="quick-action-target">{t('quickActions.form.target')}</FieldLabel>
              {form.type === 'INTERNAL' ? (
                <Select
                  value={form.target || null}
                  onValueChange={(value) => setField('target', String(value ?? ''))}
                  items={targetItems}
                >
                  <SelectTrigger id="quick-action-target" className="w-full">
                    <SelectValue placeholder={t('quickActions.form.selectTarget')} />
                  </SelectTrigger>
                  <SelectContent>
                    {targetItems.map((item) => (
                      <SelectItem key={item.value} value={item.value} label={item.label}>
                        {item.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              ) : (
                <InputGroup>
                  <InputGroupAddon align="inline-start">
                    <DropdownMenu>
                      <DropdownMenuTrigger
                        render={
                          <InputGroupButton variant="ghost" className="gap-1 pr-1.5 text-xs">
                            {form.protocol}://
                            <ChevronDownIcon className="size-3" />
                          </InputGroupButton>
                        }
                      />
                      <DropdownMenuContent align="start" sideOffset={8}>
                        <DropdownMenuItem onClick={() => setField('protocol', 'https')}>
                          https://
                        </DropdownMenuItem>
                        <DropdownMenuItem onClick={() => setField('protocol', 'http')}>
                          http://
                        </DropdownMenuItem>
                      </DropdownMenuContent>
                    </DropdownMenu>
                  </InputGroupAddon>
                  <InputGroupInput
                    id="quick-action-target"
                    value={form.target}
                    maxLength={500}
                    placeholder="example.com/dashboard"
                    onChange={(event) => setField('target', event.target.value)}
                    required
                  />
                </InputGroup>
              )}
              <p className="text-xs text-muted-foreground">
                {form.type === 'INTERNAL'
                  ? t('quickActions.form.internalHint')
                  : t('quickActions.form.externalHint')}
              </p>
            </Field>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button
              type="button"
              variant="outline"
              disabled={saving}
              onClick={() => onOpenChange(false)}
            >
              {t('common.cancel')}
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? t('common.saving') : t('common.save')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
