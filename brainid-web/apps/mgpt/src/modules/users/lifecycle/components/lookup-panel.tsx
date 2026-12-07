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
import type { LookupState } from '../hooks/use-lookup';
import { LOOKUP_TYPES } from '../model';

export function LookupPanel({ tools }: { tools: LookupState }) {
  const { t } = useI18n();

  return (
    <>
      <Card className="p-5">
        <form onSubmit={tools.runLookup}>
          <FieldGroup className="grid gap-4 sm:grid-cols-3">
            <Field>
              <FieldLabel>{t('identityTools.lookupType')}</FieldLabel>
              <Select
                value={tools.lookupType}
                onValueChange={tools.changeLookupType}
                items={LOOKUP_TYPES.map((type) => ({
                  value: type,
                  label: t(`identityTools.lookupTypes.${type}`)
                }))}
              >
                <SelectTrigger className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {LOOKUP_TYPES.map((type) => (
                    <SelectItem key={type} value={type}>
                      {t(`identityTools.lookupTypes.${type}`)}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </Field>
            {tools.needsId ? (
              <Field>
                <FieldLabel htmlFor="lookup-id">{t('identityTools.lookupId')}</FieldLabel>
                <Input
                  id="lookup-id"
                  value={tools.lookupId}
                  onChange={(event) => tools.setLookupId(event.target.value)}
                  required
                />
              </Field>
            ) : null}
            {tools.lookupType === 'resourceTree' ? (
              <Field>
                <FieldLabel htmlFor="lookup-app">{t('identityTools.lookupAppId')}</FieldLabel>
                <Input
                  id="lookup-app"
                  value={tools.lookupAppId}
                  onChange={(event) => tools.setLookupAppId(event.target.value)}
                />
              </Field>
            ) : null}
          </FieldGroup>
          <div className="mt-4 flex justify-end">
            <Button type="submit" disabled={tools.lookingUp}>
              {tools.lookingUp ? t('common.loading') : t('common.search')}
            </Button>
          </div>
        </form>
      </Card>
      {tools.lookupResult ? (
        <Textarea readOnly rows={18} className="font-mono text-xs" value={tools.lookupResult} />
      ) : null}
    </>
  );
}
