import { DownloadIcon } from 'lucide-react';

import { Button, Card, CardContent, CardDescription, CardHeader } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import type { PrivacyRequestType } from '../../../utils/uc-api';

type PrivacyActionsCardProps = {
  exporting: boolean;
  creating: PrivacyRequestType | null;
  onExport: () => void;
  onRequestExport: () => void;
  onRequestDelete: () => void;
};

export function PrivacyActionsCard({
  exporting,
  creating,
  onExport,
  onRequestExport,
  onRequestDelete
}: PrivacyActionsCardProps) {
  const { t } = useI18n();

  return (
    <Card>
      <CardHeader>
        <h1 className="font-heading text-2xl font-semibold">{t('privacy.title')}</h1>
        <CardDescription>{t('privacy.description')}</CardDescription>
      </CardHeader>
      <CardContent className="space-y-4">
        <p className="text-sm text-muted-foreground">{t('privacy.exportDescription')}</p>
        <div className="flex flex-wrap gap-2">
          <Button type="button" variant="brand" disabled={exporting} onClick={onExport}>
            <DownloadIcon className="size-4" aria-hidden />
            {exporting ? t('privacy.exporting') : t('privacy.export')}
          </Button>
          <Button
            type="button"
            variant="outline"
            disabled={creating !== null}
            onClick={onRequestExport}
          >
            {t('privacy.requestExport')}
          </Button>
          <Button
            type="button"
            variant="destructive-solid"
            disabled={creating !== null}
            onClick={onRequestDelete}
          >
            {t('privacy.requestDelete')}
          </Button>
        </div>
      </CardContent>
    </Card>
  );
}
