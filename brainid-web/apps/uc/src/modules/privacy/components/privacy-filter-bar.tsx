import {
  Button,
  Field,
  FieldLabel,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue
} from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import type { PrivacyStatusFilter, PrivacyTypeFilter } from '../model';

type PrivacyFilterBarProps = {
  type: PrivacyTypeFilter;
  status: PrivacyStatusFilter;
  onTypeChange: (type: PrivacyTypeFilter) => void;
  onStatusChange: (status: PrivacyStatusFilter) => void;
  onClear: () => void;
};

export function PrivacyFilterBar({
  type,
  status,
  onTypeChange,
  onStatusChange,
  onClear
}: PrivacyFilterBarProps) {
  const { t } = useI18n();
  const filtered = type !== 'ALL' || status !== 'ALL';

  return (
    <div
      role="group"
      aria-label={t('privacy.requests')}
      className="flex flex-col gap-3 sm:flex-row sm:items-end"
    >
      <Field className="sm:w-44">
        <FieldLabel htmlFor="privacy-type-filter">{t('privacy.filterType')}</FieldLabel>
        <Select
          value={type}
          onValueChange={(value) => value && onTypeChange(value as PrivacyTypeFilter)}
        >
          <SelectTrigger id="privacy-type-filter" className="w-full">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">{t('privacy.typeAll')}</SelectItem>
            <SelectItem value="EXPORT">{t('privacy.typeExport')}</SelectItem>
            <SelectItem value="DELETE">{t('privacy.typeDelete')}</SelectItem>
          </SelectContent>
        </Select>
      </Field>
      <Field className="sm:w-44">
        <FieldLabel htmlFor="privacy-status-filter">{t('privacy.filterStatus')}</FieldLabel>
        <Select
          value={status}
          onValueChange={(value) => value && onStatusChange(value as PrivacyStatusFilter)}
        >
          <SelectTrigger id="privacy-status-filter" className="w-full">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">{t('privacy.statusAll')}</SelectItem>
            <SelectItem value="PENDING">{t('privacy.statusPending')}</SelectItem>
            <SelectItem value="COMPLETED">{t('privacy.statusCompleted')}</SelectItem>
          </SelectContent>
        </Select>
      </Field>
      <Button type="button" variant="ghost" size="sm" disabled={!filtered} onClick={onClear}>
        {t('common.clearFilters')}
      </Button>
    </div>
  );
}
