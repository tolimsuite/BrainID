import { Button, Card, Skeleton } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../../i18n';
import { useAbout } from '../hooks/use-about';
import { AboutSummary } from './about-summary';
import { FeatureCatalog } from './feature-catalog';

export function AboutPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const { about, loading, failed, reload } = useAbout();

  return (
    <div ref={scope} className="space-y-6">
      <h1 className="font-heading text-2xl font-semibold">{t('about.title')}</h1>

      {loading ? (
        <div className="space-y-4">
          <div className="grid gap-4 lg:grid-cols-2">
            <Skeleton className="h-40 rounded-xl" />
            <Skeleton className="h-40 rounded-xl" />
          </div>
          <Skeleton className="h-64 w-full" />
        </div>
      ) : failed || !about ? (
        <Card className="flex min-h-48 flex-col items-center justify-center gap-3 text-sm text-muted-foreground">
          <p>{t('about.loadFailed')}</p>
          <Button type="button" variant="outline" size="sm" onClick={reload}>
            {t('common.retry')}
          </Button>
        </Card>
      ) : (
        <>
          <AboutSummary about={about} />
          <FeatureCatalog features={about.features} />
        </>
      )}
    </div>
  );
}
