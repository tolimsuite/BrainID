import { Button, Card, Checkbox, Field, FieldGroup, FieldLabel, Input } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { OrganizationImportState } from '../hooks/use-organization-import';

export function OrganizationImportPanel({ tools }: { tools: OrganizationImportState }) {
  const { t } = useI18n();

  return (
    <Card className="max-w-xl p-5">
      <p className="text-sm font-medium">{t('identityTools.importTitle')}</p>
      <p className="mt-1 text-xs text-muted-foreground">{t('identityTools.importDescription')}</p>
      <form onSubmit={tools.submit} className="mt-4">
        <FieldGroup>
          <Field>
            <FieldLabel htmlFor="org-import-file">{t('identityTools.importFile')}</FieldLabel>
            <Input
              id="org-import-file"
              type="file"
              onChange={(event) => tools.setFile(event.target.files?.[0] ?? null)}
            />
          </Field>
          <Field orientation="horizontal" className="items-center">
            <Checkbox
              id="org-import-update"
              checked={tools.updateExist}
              onCheckedChange={(checked) => tools.setUpdateExist(checked === true)}
            />
            <FieldLabel htmlFor="org-import-update">{t('identityTools.updateExist')}</FieldLabel>
          </Field>
        </FieldGroup>
        <div className="mt-4 flex justify-end">
          <Button type="submit" disabled={!tools.file || tools.importing}>
            {tools.importing ? t('common.saving') : t('identityTools.import')}
          </Button>
        </div>
      </form>
    </Card>
  );
}
