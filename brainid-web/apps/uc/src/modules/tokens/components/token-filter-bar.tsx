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
import type { TokenStatusFilter } from '../model';

type TokenFilterBarProps = {
  query: string;
  status: TokenStatusFilter;
  onQueryChange: (value: string) => void;
  onStatusChange: (status: TokenStatusFilter) => void;
  onClear: () => void;
};

export function TokenFilterBar({
  query,
  status,
  onQueryChange,
  onStatusChange,
  onClear
}: TokenFilterBarProps) {
  const { t } = useI18n();
  const filtered = query.trim() !== '' || status !== 'ALL';

  return (
    <div
      role="search"
      aria-label={t('common.search')}
      className="flex flex-col gap-3 sm:flex-row sm:items-end"
    >
      <Field className="sm:flex-1">
        <FieldLabel htmlFor="tokens-search">{t('common.search')}</FieldLabel>
        <div className="relative">
          <SearchIcon
            className="pointer-events-none absolute top-1/2 left-2.5 size-4 -translate-y-1/2 text-muted-foreground"
            aria-hidden
          />
          <Input
            id="tokens-search"
            type="search"
            className={`pl-8 ${brandInputClass}`}
            placeholder={t('tokens.searchPlaceholder')}
            value={query}
            onChange={(event) => onQueryChange(event.target.value)}
          />
        </div>
      </Field>
      <Field className="sm:w-44">
        <FieldLabel htmlFor="tokens-status-filter">{t('tokens.filterStatus')}</FieldLabel>
        <Select
          value={status}
          onValueChange={(value) => value && onStatusChange(value as TokenStatusFilter)}
        >
          <SelectTrigger id="tokens-status-filter" className="w-full">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">{t('tokens.statusAll')}</SelectItem>
            <SelectItem value="ACTIVE">{t('tokens.statusActive')}</SelectItem>
            <SelectItem value="REVOKED">{t('tokens.statusRevoked')}</SelectItem>
          </SelectContent>
        </Select>
      </Field>
      <Button type="button" variant="ghost" size="sm" disabled={!filtered} onClick={onClear}>
        {t('common.clearFilters')}
      </Button>
    </div>
  );
}
