import {
  Checkbox,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue
} from '@brainid/share-ui';

import type { AccessSubjectType } from '../../../../services/access-control';
import { useI18n } from '../../../../i18n';
import {
  SUBJECT_EMPTY_KEYS,
  SUBJECT_LABEL_KEYS,
  SUBJECT_PLACEHOLDER_KEYS,
  SUBJECT_TYPES,
  type SubjectOption
} from '../model';

type AccessSubjectSelectorProps = {
  subjectType: AccessSubjectType;
  subjectId: string;
  includeDescendants: boolean;
  options: Record<AccessSubjectType, SubjectOption[]>;
  onSubjectTypeChange(value: string): void;
  onSubjectIdChange(value: string | null): void;
  onIncludeDescendantsChange(checked: boolean): void;
};

export function AccessSubjectSelector({
  subjectType,
  subjectId,
  includeDescendants,
  options,
  onSubjectTypeChange,
  onSubjectIdChange,
  onIncludeDescendantsChange
}: AccessSubjectSelectorProps) {
  const { t } = useI18n();

  return (
    <>
      <div className="flex min-w-40 flex-col gap-1">
        <label className="text-xs text-muted-foreground" htmlFor="access-subject-type">
          {t('accessControl.subject.type')}
        </label>
        <Select
          value={subjectType}
          onValueChange={(value) => {
            if (!value) {
              return;
            }
            onSubjectTypeChange(value);
          }}
        >
          <SelectTrigger id="access-subject-type" className="w-40">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            {SUBJECT_TYPES.map((type) => (
              <SelectItem key={type} value={type}>
                {t(SUBJECT_LABEL_KEYS[type])}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>
      <div className="flex min-w-56 flex-col gap-1">
        <label className="text-xs text-muted-foreground" htmlFor="access-subject">
          {t(SUBJECT_LABEL_KEYS[subjectType])}
        </label>
        <Select value={subjectId} onValueChange={onSubjectIdChange}>
          <SelectTrigger id="access-subject" className="w-64">
            <SelectValue placeholder={t(SUBJECT_PLACEHOLDER_KEYS[subjectType])} />
          </SelectTrigger>
          <SelectContent>
            {options[subjectType].length === 0 ? (
              <SelectItem value="__none" disabled>
                {t(SUBJECT_EMPTY_KEYS[subjectType])}
              </SelectItem>
            ) : (
              options[subjectType].map((option) => (
                <SelectItem key={option.value} value={option.value}>
                  {option.label}
                </SelectItem>
              ))
            )}
          </SelectContent>
        </Select>
      </div>
      {subjectType === 'ORG' ? (
        <label className="flex items-center gap-2 pb-1.5 text-sm">
          <Checkbox
            checked={includeDescendants}
            onCheckedChange={(checked) => onIncludeDescendantsChange(checked === true)}
          />
          {t('accessControl.subject.includeDescendants')}
        </label>
      ) : null}
    </>
  );
}
