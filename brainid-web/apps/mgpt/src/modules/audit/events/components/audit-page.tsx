import { Tabs, TabsContent, TabsList, TabsTrigger } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useHashTab } from '../../../../hooks/use-hash-tab';
import { useI18n } from '../../../../i18n';
import { useEventsPanel } from '../hooks/use-events-panel';
import { useEventsourcingPanel } from '../hooks/use-eventsourcing-panel';
import { AUDIT_TABS } from '../model';
import { EventsPanel } from './events-panel';
import { EventsourcingPanel } from './eventsourcing-panel';
import { WebhooksPanel } from './webhooks-panel';

export function AuditPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [tab, setTab] = useHashTab('events', AUDIT_TABS);
  const events = useEventsPanel();
  const eventsourcing = useEventsourcingPanel();

  return (
    <div ref={scope} className="space-y-6">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('audit.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('audit.description')}</p>
      </header>

      <Tabs value={tab} onValueChange={setTab}>
        <TabsList>
          <TabsTrigger value="events">{t('audit.tabs.events')}</TabsTrigger>
          <TabsTrigger value="webhooks">{t('audit.tabs.webhooks')}</TabsTrigger>
          <TabsTrigger value="eventsourcing">{t('audit.tabs.eventsourcing')}</TabsTrigger>
        </TabsList>

        <TabsContent value="events" className="mt-4">
          <EventsPanel {...events} />
        </TabsContent>

        <TabsContent value="webhooks" className="mt-4">
          <WebhooksPanel />
        </TabsContent>

        <TabsContent value="eventsourcing" className="mt-4">
          <EventsourcingPanel {...eventsourcing} />
        </TabsContent>
      </Tabs>
    </div>
  );
}
