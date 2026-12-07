import { Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useEmailSettings } from '../hooks/use-email-settings';
import { EmailAccountSection } from './email-account-section';
import { EmailServerSection } from './email-server-section';
import { EmailSettingsToolbar } from './email-settings-toolbar';
import { EmailStatusSection } from './email-status-section';
import { SettingsLoadFailedCard, SettingsLoadingCard } from './settings-state-cards';

export function EmailSettingsPage() {
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const settings = useEmailSettings();

  return (
    <div ref={scope}>
      <form onSubmit={settings.handleSubmit} className="space-y-6">
        <EmailSettingsToolbar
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
            <EmailServerSection
              form={settings.form}
              protocolItems={settings.protocolItems}
              encodingItems={settings.encodingItems}
              onSmtpHostChange={(value) => settings.setField('smtpHost', value)}
              onPortChange={(value) => settings.setField('port', value)}
              onProtocolChange={(value) => settings.setField('protocol', value)}
              onEncodingChange={(value) => settings.setField('encoding', value)}
              onSslSwitchChange={(value) => settings.setField('sslSwitch', value)}
            />
            <EmailAccountSection
              form={settings.form}
              onAccountChange={(value) => settings.setField('account', value)}
              onCredentialsChange={(value) => settings.setField('credentials', value)}
              onSenderChange={(value) => settings.setField('sender', value)}
            />
            <EmailStatusSection
              form={settings.form}
              statusItems={settings.statusItems}
              onStatusChange={(value) => settings.setField('status', value)}
              onDescriptionChange={(value) => settings.setField('description', value)}
            />
          </Card>
        )}
      </form>
    </div>
  );
}
