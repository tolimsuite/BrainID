import {
  Button,
  Field,
  FieldLabel,
  Input,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue
} from '@brainid/share-ui';
import { SearchIcon } from 'lucide-react';

import { brandInputClass } from '../../../components/form-styles';
import { useI18n } from '../../../i18n';
import type { DeviceStateFilter } from '../model';

type DevicesFilterBarProps = {
  query: string;
  state: DeviceStateFilter;
  onQueryChange: (value: string) => void;
  onStateChange: (state: DeviceStateFilter) => void;
  onClear: () => void;
};

export function DevicesFilterBar({
  query,
  state,
  onQueryChange,
  onStateChange,
  onClear
}: DevicesFilterBarProps) {
  const { t } = useI18n();
  const filtered = query.trim() !== '' || state !== 'ALL';

  return (
    <div
      role="search"
      aria-label={t('common.search')}
      className="flex flex-col gap-3 sm:flex-row sm:items-end"
    >
      <Field className="sm:flex-1">
        <FieldLabel htmlFor="devices-search">{t('common.search')}</FieldLabel>
        <div className="relative">
          <SearchIcon
            className="pointer-events-none absolute top-1/2 left-2.5 size-4 -translate-y-1/2 text-muted-foreground"
            aria-hidden
          />
          <Input
            id="devices-search"
            type="search"
            className={`pl-8 ${brandInputClass}`}
            placeholder={t('devices.searchPlaceholder')}
            value={query}
            onChange={(event) => onQueryChange(event.target.value)}
          />
        </div>
      </Field>
      <Field className="sm:w-44">
        <FieldLabel htmlFor="devices-state-filter">{t('devices.filterState')}</FieldLabel>
        <Select
          value={state}
          onValueChange={(value) => value && onStateChange(value as DeviceStateFilter)}
        >
          <SelectTrigger id="devices-state-filter" className="w-full">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">{t('devices.stateAll')}</SelectItem>
            <SelectItem value="TRUSTED">{t('devices.stateTrusted')}</SelectItem>
            <SelectItem value="REVOKED">{t('devices.stateRevoked')}</SelectItem>
            <SelectItem value="UNTRUSTED">{t('devices.stateUntrusted')}</SelectItem>
          </SelectContent>
        </Select>
      </Field>
      <Button type="button" variant="ghost" size="sm" disabled={!filtered} onClick={onClear}>
        {t('common.clearFilters')}
      </Button>
    </div>
  );
}
