import type { CustomFieldResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { DatePicker, Form, Input, InputNumber, Select, Switch } from 'antd';
import type { ReactElement } from 'react';

import type { CustomFieldScope } from './types';

export interface CustomFieldFormItemsProps {
  definitions: CustomFieldResult[];
  scope?: CustomFieldScope;
}

export const CustomFieldFormItems = ({
  definitions,
  scope
}: CustomFieldFormItemsProps): ReactElement => {
  const t = useTranslation();
  const visibleDefinitions = scope
    ? definitions.filter((definition) => definition.scope === scope)
    : definitions;

  return (
    <>
      {visibleDefinitions.map((definition) => {
        const key = definition.key;
        if (!key) {
          return null;
        }
        const label = definition.label ?? key;
        const name = ['customFields', key];
        const requiredMessage = t('components.custom_fields.required', { label });
        const requiredRule =
          definition.required && definition.fieldType !== 'BOOLEAN'
            ? [
                {
                  required: true,
                  whitespace: definition.fieldType === 'TEXT',
                  message: requiredMessage
                }
              ]
            : undefined;

        switch (definition.fieldType) {
          case 'NUMBER':
            return (
              <Form.Item key={key} name={name} label={label} rules={requiredRule}>
                <InputNumber
                  style={{ width: '100%' }}
                  placeholder={t('components.custom_fields.placeholder.number', { label })}
                />
              </Form.Item>
            );
          case 'DATE':
            return (
              <Form.Item key={key} name={name} label={label} rules={requiredRule}>
                <DatePicker
                  style={{ width: '100%' }}
                  format="YYYY-MM-DD"
                  placeholder={t('components.custom_fields.placeholder.date', { label })}
                />
              </Form.Item>
            );
          case 'BOOLEAN':
            return (
              <Form.Item
                key={key}
                name={name}
                label={label}
                valuePropName="checked"
                initialValue={definition.required ? false : undefined}
              >
                <Switch />
              </Form.Item>
            );
          case 'SELECT':
            return (
              <Form.Item key={key} name={name} label={label} rules={requiredRule}>
                <Select
                  allowClear
                  placeholder={t('components.custom_fields.placeholder.select', { label })}
                  options={(definition.options ?? []).map((option) => ({
                    label: option,
                    value: option
                  }))}
                />
              </Form.Item>
            );
          case 'TEXT':
          default:
            return (
              <Form.Item key={key} name={name} label={label} rules={requiredRule}>
                <Input
                  allowClear
                  autoComplete="off"
                  placeholder={t('components.custom_fields.placeholder.input', { label })}
                />
              </Form.Item>
            );
        }
      })}
    </>
  );
};

export default CustomFieldFormItems;
