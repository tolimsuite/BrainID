import { Tabs, TabsContent, TabsList, TabsTrigger } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useHashTab } from '../../../../hooks/use-hash-tab';
import { useI18n } from '../../../../i18n';
import { useBulkMembership } from '../hooks/use-bulk-membership';
import { useLifecycleOptions } from '../hooks/use-lifecycle-options';
import { useLookup } from '../hooks/use-lookup';
import { useOrganizationImport } from '../hooks/use-organization-import';
import { useUserTools } from '../hooks/use-user-tools';
import { AccountsPanel } from './accounts-panel';
import { LookupPanel } from './lookup-panel';
import { MembershipPanel } from './membership-panel';
import { OrganizationImportPanel } from './organization-import-panel';
import { UserToolsPanel } from './user-tools-panel';

export function IdentityToolsPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [tab, setTab] = useHashTab('user-tools', [
    'user-tools',
    'import',
    'membership',
    'lookup',
    'accounts'
  ]);
  const userTools = useUserTools();
  const organizationImport = useOrganizationImport();
  const membership = useBulkMembership();
  const lookup = useLookup();
  const options = useLifecycleOptions();

  return (
    <div ref={scope} className="space-y-6">
      <header>
        <h1 className="font-heading text-2xl font-semibold">{t('identityTools.title')}</h1>
      </header>

      <Tabs value={tab} onValueChange={setTab}>
        <div className="border-b">
          <TabsList
            variant="line"
            className="justify-start overflow-x-auto [&>button]:flex-none [&>button]:px-3"
          >
            <TabsTrigger value="user-tools">{t('identityTools.tabs.userTools')}</TabsTrigger>
            <TabsTrigger value="import">{t('identityTools.tabs.import')}</TabsTrigger>
            <TabsTrigger value="membership">{t('identityTools.tabs.membership')}</TabsTrigger>
            <TabsTrigger value="lookup">{t('identityTools.tabs.lookup')}</TabsTrigger>
            <TabsTrigger value="accounts">{t('lifecycle.tabs.accounts')}</TabsTrigger>
          </TabsList>
        </div>

        <TabsContent value="user-tools" className="mt-4 grid gap-4 lg:grid-cols-2">
          <UserToolsPanel tools={userTools} options={options} />
        </TabsContent>

        <TabsContent value="import" className="mt-4">
          <OrganizationImportPanel tools={organizationImport} />
        </TabsContent>

        <TabsContent value="membership" className="mt-4 grid gap-4 lg:grid-cols-2">
          <MembershipPanel tools={membership} options={options} />
        </TabsContent>

        <TabsContent value="lookup" className="mt-4 space-y-4">
          <LookupPanel tools={lookup} />
        </TabsContent>

        <TabsContent value="accounts" className="mt-4">
          <AccountsPanel />
        </TabsContent>
      </Tabs>
    </div>
  );
}
