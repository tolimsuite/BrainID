import { Tabs, TabsContent, TabsList, TabsTrigger } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useHashTab } from '../../../../hooks/use-hash-tab';
import { useI18n } from '../../../../i18n';
import { AccountingPanel } from './accounting-panel';
import { ClientsPanel } from './clients-panel';

export function RadiusPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [tab, setTab] = useHashTab('clients', ['clients', 'accounting']);

  return (
    <div ref={scope} className="space-y-6">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('radius.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('radius.description')}</p>
      </header>

      <Tabs value={tab} onValueChange={setTab}>
        <TabsList>
          <TabsTrigger value="clients">{t('radius.tabs.clients')}</TabsTrigger>
          <TabsTrigger value="accounting">{t('radius.tabs.accounting')}</TabsTrigger>
        </TabsList>

        <TabsContent value="clients" className="mt-4">
          <ClientsPanel />
        </TabsContent>
        <TabsContent value="accounting" className="mt-4">
          <AccountingPanel />
        </TabsContent>
      </Tabs>
    </div>
  );
}
