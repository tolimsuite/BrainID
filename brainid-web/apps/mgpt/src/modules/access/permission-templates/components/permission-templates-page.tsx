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
import { usePermissionTemplates } from '../hooks/use-permission-templates';
import { PERMISSION_TEMPLATE_TABS } from '../model';
import { GroupPermissionsPanel } from './group-permissions-panel';
import { RolePermissionsPanel } from './role-permissions-panel';

export function PermissionTemplatesPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [tab, setTab] = useHashTab('groups', PERMISSION_TEMPLATE_TABS);
  const permissionTemplates = usePermissionTemplates();

  return (
    <div ref={scope} className="space-y-6">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('permissionTemplates.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('permissionTemplates.description')}</p>
      </header>

      <Field className="max-w-sm">
        <FieldLabel>{t('appAdmin.app')}</FieldLabel>
        <Select
          value={permissionTemplates.appId}
          onValueChange={(value) => permissionTemplates.setAppId(String(value ?? ''))}
          items={permissionTemplates.apps.map((app) => ({
            value: app.id,
            label: app.appName || app.id
          }))}
        >
          <SelectTrigger className="w-full">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            {permissionTemplates.apps.map((app) => (
              <SelectItem key={app.id} value={app.id}>
                {app.appName || app.id}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </Field>

      <Tabs value={tab} onValueChange={setTab}>
        <TabsList>
          <TabsTrigger value="groups">{t('permissionTemplates.tabs.groups')}</TabsTrigger>
          <TabsTrigger value="roles">{t('permissionTemplates.tabs.roles')}</TabsTrigger>
        </TabsList>

        <TabsContent value="groups" className="mt-4">
          <GroupPermissionsPanel
            groups={permissionTemplates.groups}
            groupId={permissionTemplates.groupId}
            resources={permissionTemplates.groupResources}
            saving={permissionTemplates.saving}
            loading={permissionTemplates.loading}
            onGroupChange={permissionTemplates.setGroupId}
            onResourcesChange={permissionTemplates.setGroupResources}
            onLoad={() => void permissionTemplates.loadGroupPermissions()}
            onSave={() => void permissionTemplates.saveGroupPermissions()}
          />
        </TabsContent>

        <TabsContent value="roles" className="mt-4">
          <RolePermissionsPanel
            roles={permissionTemplates.roles}
            roleId={permissionTemplates.roleId}
            resources={permissionTemplates.roleResources}
            saving={permissionTemplates.saving}
            loading={permissionTemplates.loading}
            onRoleChange={permissionTemplates.setRoleId}
            onResourcesChange={permissionTemplates.setRoleResources}
            onLoad={() => void permissionTemplates.loadRolePermissions()}
            onSave={() => void permissionTemplates.saveRolePermissions()}
          />
        </TabsContent>
      </Tabs>
    </div>
  );
}
