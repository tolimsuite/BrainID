import {
  Field,
  FieldLabel,
  Input,
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
  Textarea
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { CreateFormState, SourceType } from '../model';

type MigrationSourceTabsProps = {
  sourceType: SourceType;
  form: CreateFormState;
  onSourceTypeChange(value: SourceType): void;
  onFieldChange: <K extends keyof CreateFormState>(key: K, value: CreateFormState[K]) => void;
};

export function MigrationSourceTabs({
  sourceType,
  form,
  onSourceTypeChange,
  onFieldChange
}: MigrationSourceTabsProps) {
  const { t } = useI18n();

  return (
    <Tabs value={sourceType} onValueChange={(value) => onSourceTypeChange(value as SourceType)}>
      <TabsList>
        <TabsTrigger value="CSV">{t('migrations.form.sourceCsv')}</TabsTrigger>
        <TabsTrigger value="JDBC">{t('migrations.form.sourceJdbc')}</TabsTrigger>
      </TabsList>
      <TabsContent value="CSV" className="mt-4">
        <Field>
          <FieldLabel htmlFor="migration-csv-file">{t('migrations.form.csvFile')}</FieldLabel>
          <Input
            id="migration-csv-file"
            type="file"
            accept=".csv,text/csv"
            onChange={(event) => onFieldChange('csvFile', event.target.files?.[0] ?? null)}
          />
          <p className="text-xs text-muted-foreground">{t('migrations.form.csvFileHint')}</p>
        </Field>
      </TabsContent>
      <TabsContent value="JDBC" className="mt-4">
        <div className="grid gap-4 sm:grid-cols-2">
          <Field className="sm:col-span-2">
            <FieldLabel htmlFor="migration-jdbc-url">{t('migrations.form.jdbcUrl')}</FieldLabel>
            <Input
              id="migration-jdbc-url"
              value={form.jdbcUrl}
              maxLength={500}
              placeholder="jdbc:postgresql://db.example.com:5432/idm"
              onChange={(event) => onFieldChange('jdbcUrl', event.target.value)}
            />
          </Field>
          <Field>
            <FieldLabel htmlFor="migration-jdbc-driver">
              {t('migrations.form.jdbcDriver')}
            </FieldLabel>
            <Input
              id="migration-jdbc-driver"
              value={form.jdbcDriver}
              maxLength={200}
              placeholder="org.postgresql.Driver"
              onChange={(event) => onFieldChange('jdbcDriver', event.target.value)}
            />
          </Field>
          <Field>
            <FieldLabel htmlFor="migration-jdbc-username">
              {t('migrations.form.jdbcUsername')}
            </FieldLabel>
            <Input
              id="migration-jdbc-username"
              value={form.jdbcUsername}
              maxLength={100}
              onChange={(event) => onFieldChange('jdbcUsername', event.target.value)}
            />
          </Field>
          <Field className="sm:col-span-2">
            <FieldLabel htmlFor="migration-jdbc-query">{t('migrations.form.jdbcQuery')}</FieldLabel>
            <Textarea
              id="migration-jdbc-query"
              value={form.jdbcQuery}
              placeholder="select username, email, display_name from users"
              onChange={(event) => onFieldChange('jdbcQuery', event.target.value)}
            />
            <p className="text-xs text-muted-foreground">{t('migrations.form.jdbcQueryHint')}</p>
          </Field>
          <Field className="sm:col-span-2">
            <FieldLabel htmlFor="migration-jdbc-table">{t('migrations.form.jdbcTable')}</FieldLabel>
            <Input
              id="migration-jdbc-table"
              value={form.jdbcTable}
              maxLength={200}
              onChange={(event) => onFieldChange('jdbcTable', event.target.value)}
            />
            <p className="text-xs text-muted-foreground">{t('migrations.form.jdbcTableHint')}</p>
          </Field>
        </div>
      </TabsContent>
    </Tabs>
  );
}
