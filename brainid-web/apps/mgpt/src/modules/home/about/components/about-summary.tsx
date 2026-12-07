import { CpuIcon, PackageIcon, ServerIcon } from 'lucide-react';

import { Card, StatusBadge } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { AboutInfo } from '../../../../services/about';

export function AboutSummary({ about }: { about: AboutInfo }) {
  const { t } = useI18n();

  return (
    <div className="grid gap-4 lg:grid-cols-2">
      <Card className="space-y-4 p-5">
        <div className="flex items-center gap-3">
          <span className="grid size-12 place-items-center rounded-2xl bg-brand-soft text-brand">
            <PackageIcon className="size-6" />
          </span>
          <div>
            <p className="font-heading text-lg font-semibold">{about.product}</p>
            <p className="text-xs text-muted-foreground">{about.edition}</p>
          </div>
        </div>
        <div className="flex flex-wrap gap-2">
          <StatusBadge tone="success">{t('about.version', { version: about.version })}</StatusBadge>
          <StatusBadge tone="info">
            {t('about.apiVersion', { version: about.apiVersion })}
          </StatusBadge>
        </div>
      </Card>

      <Card className="space-y-3 p-5">
        <div className="flex items-center gap-2">
          <ServerIcon className="size-4 text-muted-foreground" />
          <p className="font-medium">{t('about.runtimeTitle')}</p>
        </div>
        <dl className="grid gap-2 text-sm sm:grid-cols-2">
          <div>
            <dt className="text-xs text-muted-foreground">{t('about.javaVersion')}</dt>
            <dd className="font-medium">{about.runtime.javaVersion || '—'}</dd>
          </div>
          <div>
            <dt className="text-xs text-muted-foreground">{t('about.javaVendor')}</dt>
            <dd className="font-medium">{about.runtime.javaVendor || '—'}</dd>
          </div>
          <div>
            <dt className="text-xs text-muted-foreground">{t('about.springBootVersion')}</dt>
            <dd className="font-medium">{about.runtime.springBootVersion || '—'}</dd>
          </div>
          <div>
            <dt className="text-xs text-muted-foreground">{t('about.operatingSystem')}</dt>
            <dd className="font-medium">{about.runtime.operatingSystem || '—'}</dd>
          </div>
        </dl>
        <div className="flex items-center gap-2 rounded-md bg-muted/40 px-3 py-2 text-xs text-muted-foreground">
          <CpuIcon className="size-3.5" />
          {t('about.runtimeHint')}
        </div>
      </Card>
    </div>
  );
}
