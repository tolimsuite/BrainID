import { Tabs, TabsContent, TabsList, TabsTrigger } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useHashTab } from '../../../../hooks/use-hash-tab';
import { useI18n } from '../../../../i18n';
import { DashboardOverview } from './dashboard-overview';
import { SecurityOverview } from './security-overview';

export function DashboardPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [tab, setTab] = useHashTab('overview', ['overview', 'security']);

  return (
    <div ref={scope} className="space-y-6">
      <Tabs value={tab} onValueChange={setTab}>
        <TabsList>
          <TabsTrigger value="overview">{t('dashboard.tabs.overview')}</TabsTrigger>
          <TabsTrigger value="security">{t('dashboard.tabs.security')}</TabsTrigger>
        </TabsList>

        <TabsContent value="overview" className="mt-4">
          <DashboardOverview />
        </TabsContent>
        <TabsContent value="security" className="mt-4">
          <SecurityOverview />
        </TabsContent>
      </Tabs>
    </div>
  );
}
