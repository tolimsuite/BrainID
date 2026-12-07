import { SearchIcon } from 'lucide-react';

import { Card, Input, Skeleton } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../../i18n';
import { useAppList } from '../hooks/use-app-list';
import { AppCard } from './app-card';

export function AppListPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const { filtered, loading, keyword, setKeyword } = useAppList();

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-end justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('appList.title')}</h1>
        <div className="relative w-full max-w-xs">
          <SearchIcon className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted-foreground" />
          <Input
            className="pl-9"
            value={keyword}
            onChange={(event) => setKeyword(event.target.value)}
            placeholder={t('appList.searchPlaceholder')}
          />
        </div>
      </header>

      {loading ? (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {Array.from({ length: 6 }).map((_, index) => (
            <Skeleton key={index} className="h-32 rounded-xl" />
          ))}
        </div>
      ) : filtered.length === 0 ? (
        <Card className="flex min-h-48 items-center justify-center text-sm text-muted-foreground">
          {t('common.empty')}
        </Card>
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {filtered.map((app) => (
            <AppCard key={app.id} app={app} />
          ))}
        </div>
      )}
    </div>
  );
}
