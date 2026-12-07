import { Skeleton, Tabs, TabsContent, TabsList, TabsTrigger } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useHashTab } from '../../../../hooks/use-hash-tab';
import { useI18n } from '../../../../i18n';
import { useApplications } from '../hooks/use-applications';
import { APP_ADMIN_TABS } from '../model';

import { ActionsPanel } from './actions-panel';
import { AdaptersPanel } from './adapters-panel';
import { BrandingPanel } from './branding-panel';
import { ClientKeysPanel } from './client-keys-panel';
import { ExtendPanel } from './extend-panel';
import { ProtocolPanel } from './protocol-panel';

export function AppAdminPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [tab, setTab] = useHashTab('protocols', APP_ADMIN_TABS);
  const { apps, loading } = useApplications();

  if (loading) {
    return <Skeleton className="h-96 w-full" />;
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('appAdmin.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('appAdmin.description')}</p>
      </header>

      <Tabs value={tab} onValueChange={setTab}>
        <TabsList className="flex flex-wrap">
          <TabsTrigger value="protocols">{t('appAdmin.tabs.protocols')}</TabsTrigger>
          <TabsTrigger value="keys">{t('appAdmin.tabs.keys')}</TabsTrigger>
          <TabsTrigger value="branding">{t('appAdmin.tabs.branding')}</TabsTrigger>
          <TabsTrigger value="extend">{t('appAdmin.tabs.extend')}</TabsTrigger>
          <TabsTrigger value="actions">{t('appAdmin.tabs.actions')}</TabsTrigger>
          <TabsTrigger value="adapters">{t('appAdmin.tabs.adapters')}</TabsTrigger>
        </TabsList>

        <TabsContent value="protocols" className="mt-4">
          <ProtocolPanel apps={apps} />
        </TabsContent>
        <TabsContent value="keys" className="mt-4">
          <ClientKeysPanel apps={apps} />
        </TabsContent>
        <TabsContent value="branding" className="mt-4">
          <BrandingPanel apps={apps} />
        </TabsContent>
        <TabsContent value="extend" className="mt-4">
          <ExtendPanel apps={apps} />
        </TabsContent>
        <TabsContent value="actions" className="mt-4">
          <ActionsPanel />
        </TabsContent>
        <TabsContent value="adapters" className="mt-4">
          <AdaptersPanel />
        </TabsContent>
      </Tabs>
    </div>
  );
}
