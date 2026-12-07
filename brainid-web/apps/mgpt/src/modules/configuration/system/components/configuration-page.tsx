import { Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useInstitutionSettings } from '../hooks/use-institution-settings';
import { ConfigurationPageHeader } from './configuration-page-header';
import { ConfigurationLoadErrorCard, ConfigurationLoadingCard } from './configuration-page-states';
import { InstitutionAddressSection } from './institution-address-section';
import { InstitutionBasicSection } from './institution-basic-section';
import { InstitutionBrandingSection } from './institution-branding-section';
import { InstitutionContactSection } from './institution-contact-section';

export function ConfigurationPage() {
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const institution = useInstitutionSettings();

  return (
    <div ref={scope}>
      <form onSubmit={institution.handleSubmit} className="space-y-6">
        <ConfigurationPageHeader
          loading={institution.loading}
          saving={institution.saving}
          failed={institution.failed}
          canReset={institution.canReset}
          onRefresh={institution.reload}
          onReset={institution.handleReset}
        />

        {institution.loading ? (
          <ConfigurationLoadingCard />
        ) : institution.failed ? (
          <ConfigurationLoadErrorCard onRetry={institution.reload} />
        ) : (
          <Card className="gap-0 overflow-hidden p-0">
            <InstitutionBasicSection form={institution.form} onChange={institution.setField} />
            <InstitutionContactSection form={institution.form} onChange={institution.setField} />
            <InstitutionAddressSection form={institution.form} onChange={institution.setField} />
            <InstitutionBrandingSection form={institution.form} onChange={institution.setField} />
          </Card>
        )}
      </form>
    </div>
  );
}
