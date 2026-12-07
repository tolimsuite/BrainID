import {
  Button,
  Card,
  Field,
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
import type { LifecycleOptions } from '../hooks/use-lifecycle-options';
import type { UserToolsState } from '../hooks/use-user-tools';

export function UserToolsPanel({
  tools,
  options
}: {
  tools: UserToolsState;
  options: LifecycleOptions;
}) {
  const { t } = useI18n();

  return (
    <>
      <Card className="p-5">
        <p className="text-sm font-medium">{t('identityTools.mergeTitle')}</p>
        <p className="mt-1 text-xs text-muted-foreground">{t('identityTools.mergeDescription')}</p>
        <form onSubmit={tools.submitMerge} className="mt-4">
          <FieldGroup className="grid gap-4">
            <Field>
              <FieldLabel>{t('identityTools.targetUser')}</FieldLabel>
              <Select
                value={tools.mergeForm.targetUserId}
                onValueChange={(value) => {
                  if (value !== null) {
                    tools.setMergeForm((current) => ({
                      ...current,
                      targetUserId: String(value)
                    }));
                  }
                }}
                items={options.userOptions}
              >
                <SelectTrigger className="w-full">
                  <SelectValue placeholder={t('identityTools.selectUser')} />
                </SelectTrigger>
                <SelectContent>
                  {options.userOptions.map((option) => (
                    <SelectItem key={option.value} value={option.value}>
                      {option.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </Field>
            <Field>
              <FieldLabel>{t('identityTools.sourceUser')}</FieldLabel>
              <Select
                value={tools.mergeForm.sourceUserId}
                onValueChange={(value) => {
                  if (value !== null) {
                    tools.setMergeForm((current) => ({
                      ...current,
                      sourceUserId: String(value)
                    }));
                  }
                }}
                items={options.userOptions}
              >
                <SelectTrigger className="w-full">
                  <SelectValue placeholder={t('identityTools.selectUser')} />
                </SelectTrigger>
                <SelectContent>
                  {options.userOptions.map((option) => (
                    <SelectItem key={option.value} value={option.value}>
                      {option.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </Field>
          </FieldGroup>
          <div className="mt-4 flex justify-end">
            <Button type="submit" disabled={tools.merging}>
              {tools.merging ? t('common.saving') : t('identityTools.merge')}
            </Button>
          </div>
        </form>
        {tools.mergeResult ? (
          <Textarea
            readOnly
            rows={8}
            className="mt-4 font-mono text-xs"
            value={tools.mergeResult}
          />
        ) : null}
      </Card>

      <Card className="p-5">
        <p className="text-sm font-medium">{t('identityTools.authnTitle')}</p>
        <p className="mt-1 text-xs text-muted-foreground">{t('identityTools.authnDescription')}</p>
        <form onSubmit={tools.submitAuthn} className="mt-4">
          <FieldGroup className="grid gap-4">
            <Field>
              <FieldLabel>{t('identityTools.userId')}</FieldLabel>
              <Select
                value={tools.authnForm.userId}
                onValueChange={(value) => {
                  if (value !== null) {
                    tools.setAuthnForm((current) => ({ ...current, userId: String(value) }));
                  }
                }}
                items={options.userOptions}
              >
                <SelectTrigger className="w-full">
                  <SelectValue placeholder={t('identityTools.selectUser')} />
                </SelectTrigger>
                <SelectContent>
                  {options.userOptions.map((option) => (
                    <SelectItem key={option.value} value={option.value}>
                      {option.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </Field>
            <Field>
              <FieldLabel htmlFor="authn-type">{t('identityTools.authnType')}</FieldLabel>
              <Input
                id="authn-type"
                type="number"
                value={tools.authnForm.authnType}
                onChange={(event) =>
                  tools.setAuthnForm((current) => ({ ...current, authnType: event.target.value }))
                }
                required
              />
              <p className="text-xs text-muted-foreground">{t('identityTools.authnTypeHelp')}</p>
            </Field>
          </FieldGroup>
          <div className="mt-4 flex justify-end">
            <Button type="submit" disabled={tools.updatingAuthn}>
              {tools.updatingAuthn ? t('common.saving') : t('common.save')}
            </Button>
          </div>
        </form>
      </Card>
    </>
  );
}
