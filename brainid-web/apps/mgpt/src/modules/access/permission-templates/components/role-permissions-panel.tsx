import {
  Button,
  Field,
  FieldGroup,
  FieldLabel,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
  Textarea
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { SubjectOption } from '../model';

interface RolePermissionsPanelProps {
  roles: SubjectOption[];
  roleId: string;
  resources: string;
  saving: boolean;
  loading: boolean;
  onRoleChange: (value: string) => void;
  onResourcesChange: (value: string) => void;
  onLoad: () => void;
  onSave: () => void;
}

export function RolePermissionsPanel({
  roles,
  roleId,
  resources,
  saving,
  loading,
  onRoleChange,
  onResourcesChange,
  onLoad,
  onSave
}: RolePermissionsPanelProps) {
  const { t } = useI18n();

  return (
    <div className="space-y-4">
      <FieldGroup className="max-w-xl">
        <Field>
          <FieldLabel>{t('permissionTemplates.roleLabel')}</FieldLabel>
          <div className="flex gap-2">
            <Select
              value={roleId}
              onValueChange={(value) => onRoleChange(String(value ?? ''))}
              items={roles.map((role) => ({ value: role.id, label: role.name }))}
            >
              <SelectTrigger className="w-full">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {roles.map((role) => (
                  <SelectItem key={role.id} value={role.id}>
                    {role.name}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
            <Button type="button" variant="outline" onClick={onLoad}>
              {t('common.search')}
            </Button>
          </div>
        </Field>
        <Field>
          <FieldLabel htmlFor="role-resources">{t('permissionTemplates.resourceIds')}</FieldLabel>
          <Textarea
            id="role-resources"
            value={resources}
            onChange={(event) => onResourcesChange(event.target.value)}
            rows={6}
            className="font-mono text-xs"
          />
        </Field>
      </FieldGroup>
      <Button type="button" onClick={onSave} disabled={saving || loading}>
        {saving ? t('common.saving') : t('common.save')}
      </Button>
    </div>
  );
}
