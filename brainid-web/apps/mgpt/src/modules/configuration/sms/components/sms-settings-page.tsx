import { Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useSmsSettings } from '../hooks/use-sms-settings';
import { SmsCredentialSection } from './sms-credential-section';
import { SmsMessageSection } from './sms-message-section';
import { SmsProviderSection } from './sms-provider-section';
import { SmsSettingsToolbar } from './sms-settings-toolbar';
import { SettingsLoadFailedCard, SettingsLoadingCard } from './settings-state-cards';

export function SmsSettingsPage() {
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const settings = useSmsSettings();

  return (
    <div ref={scope}>
      <form onSubmit={settings.handleSubmit} className="space-y-6">
        <SmsSettingsToolbar
          loading={settings.loading}
          saving={settings.saving}
          failed={settings.failed}
          onRefresh={settings.reload}
        />

        {settings.loading ? (
          <SettingsLoadingCard />
        ) : settings.failed ? (
          <SettingsLoadFailedCard onRetry={settings.reload} />
        ) : (
          <Card className="gap-0 overflow-hidden p-0">
            <SmsProviderSection
              form={settings.form}
              providerItems={settings.providerItems}
              statusItems={settings.statusItems}
              onProviderChange={settings.handleProviderChange}
              onProviderNameChange={(value) => settings.setField('providerName', value)}
              onStatusChange={(value) => settings.setField('status', value)}
            />
            <SmsCredentialSection
              form={settings.form}
              isEmailProvider={settings.isEmailProvider}
              needsSignName={settings.needsSignName}
              needsSdkAppId={settings.needsSdkAppId}
              onAppKeyChange={(value) => settings.setField('appKey', value)}
              onAppSecretChange={(value) => settings.setField('appSecret', value)}
              onTemplateIdChange={(value) => settings.setField('templateId', value)}
              onSignNameChange={(value) => settings.setField('signName', value)}
              onSmsSdkAppIdChange={(value) => settings.setField('smsSdkAppId', value)}
            />
            <SmsMessageSection
              form={settings.form}
              onMessageChange={(value) => settings.setField('message', value)}
              onDescriptionChange={(value) => settings.setField('description', value)}
            />
          </Card>
        )}
      </form>
    </div>
  );
}
