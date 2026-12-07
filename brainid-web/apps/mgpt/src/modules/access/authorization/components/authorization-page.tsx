import { useState } from 'react';

import { Tabs, TabsContent, TabsList, TabsTrigger } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useHashTab } from '../../../../hooks/use-hash-tab';
import { useI18n } from '../../../../i18n';
import { AUTHORIZATION_TABS } from '../model';
import { AdaptersPanel } from './adapters-panel';
import { ConsoleMembersPanel } from './console-members-panel';
import { DomainsPanel } from './domains-panel';
import { EnforceDialog } from './enforce-dialog';
import { ModelsPanel } from './models-panel';
import { PoliciesPanel } from './policies-panel';
import { PolicyInspectorDialog } from './policy-inspector-dialog';
import { ProjectGrantsPanel } from './project-grants-panel';
import { ScopesPanel } from './scopes-panel';
import { UserGrantsPanel } from './user-grants-panel';

export function AuthorizationPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [tab, setTab] = useHashTab('policies', AUTHORIZATION_TABS);
  const [enforceOpen, setEnforceOpen] = useState(false);
  const [inspectOpen, setInspectOpen] = useState(false);

  return (
    <div ref={scope} className="space-y-6">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('authorization.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('authorization.description')}</p>
      </header>

      <Tabs value={tab} onValueChange={setTab}>
        <TabsList className="flex flex-wrap">
          <TabsTrigger value="policies">{t('authorization.tabs.policies')}</TabsTrigger>
          <TabsTrigger value="models">{t('authorization.tabs.models')}</TabsTrigger>
          <TabsTrigger value="adapters">{t('authorization.tabs.adapters')}</TabsTrigger>
          <TabsTrigger value="user-grants">{t('authorization.tabs.userGrants')}</TabsTrigger>
          <TabsTrigger value="project-grants">{t('authorization.tabs.projectGrants')}</TabsTrigger>
          <TabsTrigger value="domains">{t('authorization.tabs.domains')}</TabsTrigger>
          <TabsTrigger value="scopes">{t('authorization.tabs.scopes')}</TabsTrigger>
          <TabsTrigger value="console-members">
            {t('authorization.tabs.consoleMembers')}
          </TabsTrigger>
        </TabsList>

        <TabsContent value="policies" className="mt-4">
          <PoliciesPanel
            onOpenInspect={() => setInspectOpen(true)}
            onOpenEnforce={() => setEnforceOpen(true)}
          />
        </TabsContent>

        <TabsContent value="models" className="mt-4">
          <ModelsPanel />
        </TabsContent>

        <TabsContent value="adapters" className="mt-4">
          <AdaptersPanel />
        </TabsContent>

        <TabsContent value="user-grants" className="mt-4">
          <UserGrantsPanel />
        </TabsContent>

        <TabsContent value="project-grants" className="mt-4">
          <ProjectGrantsPanel />
        </TabsContent>

        <TabsContent value="domains" className="mt-4">
          <DomainsPanel />
        </TabsContent>

        <TabsContent value="scopes" className="mt-4">
          <ScopesPanel />
        </TabsContent>

        <TabsContent value="console-members" className="mt-4">
          <ConsoleMembersPanel />
        </TabsContent>
      </Tabs>

      <EnforceDialog open={enforceOpen} onOpenChange={setEnforceOpen} />
      <PolicyInspectorDialog open={inspectOpen} onOpenChange={setInspectOpen} />
    </div>
  );
}
