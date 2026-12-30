import type { CustomFieldResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { Descriptions } from 'antd';
import type { ReactElement } from 'react';

import type { CustomFieldScope } from './types';

export interface CustomFieldsViewProps {
  definitions: CustomFieldResult[];
  values?: Record<string, unknown>;
  scope?: CustomFieldScope;
}

export const CustomFieldsView = ({
  definitions,
  values,
  scope
}: CustomFieldsViewProps): ReactElement => {
  const t = useTranslation();
  const visibleDefinitions = definitions.filter(
    (definition) => definition.key && (!scope || definition.scope === scope)
  );

  if (visibleDefinitions.length === 0) {
    return <span>{t('components.custom_fields.empty')}</span>;
  }

  const items = visibleDefinitions.map((definition) => {
    const key = definition.key ?? '';
    const rawValue = values?.[key];
    let displayValue = '-';
    if (rawValue !== undefined && rawValue !== null && rawValue !== '') {
      if (definition.fieldType === 'BOOLEAN') {
        displayValue =
          rawValue === true
            ? t('components.custom_fields.yes')
            : rawValue === false
              ? t('components.custom_fields.no')
              : String(rawValue);
      } else if (Array.isArray(rawValue)) {
        displayValue = rawValue.map(String).join(', ');
      } else {
        displayValue = String(rawValue);
      }
    }
    return {
      key,
      label: definition.label ?? key,
      children: displayValue
    };
  });

  return <Descriptions size="small" column={2} items={items} />;
};

export default CustomFieldsView;
