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

interface GroupPermissionsPanelProps {
  groups: SubjectOption[];
  groupId: string;
  resources: string;
  saving: boolean;
  loading: boolean;
  onGroupChange: (value: string) => void;
  onResourcesChange: (value: string) => void;
  onLoad: () => void;
  onSave: () => void;
}

export function GroupPermissionsPanel({
  groups,
  groupId,
  resources,
  saving,
  loading,
  onGroupChange,
  onResourcesChange,
  onLoad,
  onSave
}: GroupPermissionsPanelProps) {
  const { t } = useI18n();

  return (
    <div className="space-y-4">
      <FieldGroup className="max-w-xl">
        <Field>
          <FieldLabel>{t('permissionTemplates.groupLabel')}</FieldLabel>
          <div className="flex gap-2">
            <Select
              value={groupId}
              onValueChange={(value) => onGroupChange(String(value ?? ''))}
              items={groups.map((group) => ({ value: group.id, label: group.name }))}
            >
              <SelectTrigger className="w-full">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {groups.map((group) => (
                  <SelectItem key={group.id} value={group.id}>
                    {group.name}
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
          <FieldLabel htmlFor="group-resources">{t('permissionTemplates.resourceIds')}</FieldLabel>
          <Textarea
            id="group-resources"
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
