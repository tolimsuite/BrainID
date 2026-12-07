import { Tabs, TabsContent, TabsList, TabsTrigger } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useHashTab } from '../../../../hooks/use-hash-tab';
import { useI18n } from '../../../../i18n';
import { IpRulesPanel } from './ip-rules-panel';
import { QuotasPanel } from './quotas-panel';
import { RateLimitsPanel } from './rate-limits-panel';
import { RiskSummaryPanel } from './risk-summary-panel';

export function RiskPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [tab, setTab] = useHashTab('ip-rules', ['ip-rules', 'rate-limits', 'quotas', 'summary']);

  return (
    <div ref={scope} className="space-y-6">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('risk.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('risk.description')}</p>
      </header>

      <Tabs value={tab} onValueChange={setTab}>
        <TabsList>
          <TabsTrigger value="ip-rules">{t('risk.tabs.ipRules')}</TabsTrigger>
          <TabsTrigger value="rate-limits">{t('risk.tabs.rateLimits')}</TabsTrigger>
          <TabsTrigger value="quotas">{t('risk.tabs.quotas')}</TabsTrigger>
          <TabsTrigger value="summary">{t('risk.tabs.summary')}</TabsTrigger>
        </TabsList>

        <TabsContent value="ip-rules" className="mt-4">
          <IpRulesPanel />
        </TabsContent>

        <TabsContent value="rate-limits" className="mt-4">
          <RateLimitsPanel />
        </TabsContent>

        <TabsContent value="quotas" className="mt-4">
          <QuotasPanel />
        </TabsContent>

        <TabsContent value="summary" className="mt-4">
          <RiskSummaryPanel />
        </TabsContent>
      </Tabs>
    </div>
  );
}
