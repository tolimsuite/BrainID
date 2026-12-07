import { Tabs, TabsContent, TabsList, TabsTrigger } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useHashTab } from '../../../../hooks/use-hash-tab';
import { useI18n } from '../../../../i18n';
import { FEDERATION_TABS } from '../model';

import { IdentityProviderPanel } from './identity-provider-panel';
import { OidcPanel } from './oidc-panel';
import { SamlPanel } from './saml-panel';
import { ScimPanel } from './scim-panel';

export function FederationPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [tab, setTab] = useHashTab('oidc', FEDERATION_TABS);

  return (
    <div ref={scope} className="space-y-6">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('federation.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('federation.description')}</p>
      </header>

      <Tabs value={tab} onValueChange={setTab}>
        <TabsList className="flex flex-wrap">
          <TabsTrigger value="oidc">{t('federation.tabs.oidc')}</TabsTrigger>
          <TabsTrigger value="saml">{t('federation.tabs.saml')}</TabsTrigger>
          <TabsTrigger value="scim">{t('federation.tabs.scim')}</TabsTrigger>
          <TabsTrigger value="identity-providers">
            {t('federation.tabs.identityProviders')}
          </TabsTrigger>
        </TabsList>

        <TabsContent value="oidc" className="mt-4">
          <OidcPanel />
        </TabsContent>
        <TabsContent value="saml" className="mt-4">
          <SamlPanel />
        </TabsContent>
        <TabsContent value="scim" className="mt-4">
          <ScimPanel />
        </TabsContent>
        <TabsContent value="identity-providers" className="mt-4">
          <IdentityProviderPanel />
        </TabsContent>
      </Tabs>
    </div>
  );
}
