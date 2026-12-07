import { Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../../i18n';
import { useLdapSettings } from '../hooks/use-ldap-settings';
import { LdapBasicSection } from './ldap-basic-section';
import { LdapMappingSection } from './ldap-mapping-section';
import { LdapPageHeader } from './ldap-page-header';
import { LdapLoadErrorCard, LdapLoadingCard } from './ldap-page-states';

export function LdapPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const ldap = useLdapSettings();

  return (
    <div ref={scope}>
      <form onSubmit={ldap.handleSubmit} className="space-y-6">
        <LdapPageHeader
          loading={ldap.loading}
          saving={ldap.saving}
          testing={ldap.testing}
          failed={ldap.failed}
          onRefresh={ldap.reload}
          onTest={() => void ldap.handleTest()}
        />

        {ldap.loading ? (
          <LdapLoadingCard />
        ) : ldap.failed ? (
          <LdapLoadErrorCard onRetry={ldap.reload} />
        ) : (
          <Card className="gap-0 overflow-hidden p-0">
            <LdapBasicSection form={ldap.form} onChange={ldap.setField} />
            <LdapMappingSection form={ldap.form} onChange={ldap.setField} />
            <p className="bg-muted/20 px-5 py-3 text-xs text-muted-foreground">
              {t('ldap.testHint')}
            </p>
          </Card>
        )}
      </form>
    </div>
  );
}
