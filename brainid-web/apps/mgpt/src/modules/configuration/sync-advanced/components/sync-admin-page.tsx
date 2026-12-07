import {
  Field,
  FieldLabel,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger
} from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useHashTab } from '../../../../hooks/use-hash-tab';
import { useI18n } from '../../../../i18n';
import { useSyncAdmin } from '../hooks/use-sync-admin';
import { CdcTab } from './cdc-tab';
import { CheckpointsTab } from './checkpoints-tab';
import { MappingDialog } from './mapping-dialog';
import { MappingsTab } from './mappings-tab';
import { WebhookTokenTab } from './webhook-token-tab';

export function SyncAdminPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [tab, setTab] = useHashTab('mappings', ['mappings', 'checkpoints', 'webhook', 'cdc']);
  const sync = useSyncAdmin();

  return (
    <div ref={scope} className="space-y-6">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('syncAdmin.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('syncAdmin.description')}</p>
      </header>

      <Field className="max-w-sm">
        <FieldLabel>{t('syncAdmin.synchronizer')}</FieldLabel>
        <Select
          value={sync.syncId}
          onValueChange={(value) => sync.setSyncId(String(value ?? ''))}
          items={sync.synchronizers.map((synchronizer) => ({
            value: synchronizer.id,
            label: synchronizer.name || synchronizer.id
          }))}
        >
          <SelectTrigger className="w-full">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            {sync.synchronizers.map((synchronizer) => (
              <SelectItem key={synchronizer.id} value={synchronizer.id}>
                {synchronizer.name || synchronizer.id}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </Field>

      <Tabs value={tab} onValueChange={setTab}>
        <TabsList className="flex flex-wrap">
          <TabsTrigger value="mappings">{t('syncAdmin.tabs.mappings')}</TabsTrigger>
          <TabsTrigger value="checkpoints">{t('syncAdmin.tabs.checkpoints')}</TabsTrigger>
          <TabsTrigger value="webhook">{t('syncAdmin.tabs.webhook')}</TabsTrigger>
          <TabsTrigger value="cdc">{t('syncAdmin.tabs.cdc')}</TabsTrigger>
        </TabsList>

        <TabsContent value="mappings" className="mt-4 space-y-3">
          <MappingsTab
            mappings={sync.mappings}
            loading={sync.mappingsLoading}
            onCreate={sync.openCreateMapping}
            onEdit={sync.editMapping}
            onDelete={sync.removeMapping}
          />
        </TabsContent>

        <TabsContent value="checkpoints" className="mt-4">
          <CheckpointsTab
            checkpoints={sync.checkpoints}
            loading={sync.checkpointsLoading}
            onDelete={sync.removeCheckpoint}
          />
        </TabsContent>

        <TabsContent value="webhook" className="mt-4 space-y-3">
          <WebhookTokenTab
            state={sync.tokenState}
            rotatedToken={sync.rotatedToken}
            onRotate={sync.rotateToken}
          />
        </TabsContent>

        <TabsContent value="cdc" className="mt-4">
          <CdcTab status={sync.cdc} />
        </TabsContent>
      </Tabs>

      <MappingDialog
        draft={sync.mappingDraft}
        saving={sync.savingMapping}
        onSubmit={sync.submitMapping}
        onChange={sync.updateMappingDraft}
        onClose={sync.closeMapping}
      />
    </div>
  );
}
