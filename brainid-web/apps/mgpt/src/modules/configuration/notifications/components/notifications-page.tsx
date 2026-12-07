import { Tabs, TabsContent, TabsList, TabsTrigger } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useHashTab } from '../../../../hooks/use-hash-tab';
import { useI18n } from '../../../../i18n';
import { useNotificationTest } from '../hooks/use-notification-test';
import { NOTIFICATION_TABS } from '../model';
import { NotificationLogsTab } from './notification-logs-tab';
import { NotificationTemplatesTab } from './notification-templates-tab';
import { NotificationTestDialog } from './notification-test-dialog';

export function NotificationsPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [tab, setTab] = useHashTab('templates', NOTIFICATION_TABS);
  const test = useNotificationTest();

  return (
    <div ref={scope} className="space-y-6">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('notifications.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('notifications.description')}</p>
      </header>

      <Tabs value={tab} onValueChange={setTab}>
        <TabsList>
          <TabsTrigger value="templates">{t('notifications.tabs.templates')}</TabsTrigger>
          <TabsTrigger value="logs">{t('notifications.tabs.logs')}</TabsTrigger>
        </TabsList>

        <TabsContent value="templates" className="mt-4">
          <NotificationTemplatesTab onTest={test.openTest} />
        </TabsContent>

        <TabsContent value="logs" className="mt-4">
          <NotificationLogsTab />
        </TabsContent>
      </Tabs>

      <NotificationTestDialog
        target={test.testTarget}
        recipient={test.recipient}
        variables={test.variables}
        testing={test.testing}
        onRecipientChange={test.setRecipient}
        onVariablesChange={test.setVariables}
        onSubmit={test.submitTest}
        onClose={test.closeTest}
      />
    </div>
  );
}
