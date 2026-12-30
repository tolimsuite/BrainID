import { DeleteOutlined, PlusOutlined } from '@ant-design/icons';
import type {
  CustomFieldCreateParam,
  CustomFieldResult,
  CustomFieldUpdateParam
} from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { App, Button, Drawer, Form, Input, InputNumber, Select, Space, Switch } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import type { CustomFieldScope, CustomFieldType } from '@/components/custom-fields';
import type { CustomFieldFormValues } from '../data';
import { CUSTOM_FIELD_SCOPES, CUSTOM_FIELD_TYPES, toCustomFieldFormValues } from '../data';
import { createCustomField, updateCustomField } from '../service';

export interface CustomFieldFormProps {
  open: boolean;
  record?: CustomFieldResult;
  onCancel: () => void;
  onSaved: () => void;
}

const FIELD_TYPE_LABEL_KEYS: Record<CustomFieldType, string> = {
  TEXT: 'pages.account.custom_field.field_type.text',
  NUMBER: 'pages.account.custom_field.field_type.number',
  DATE: 'pages.account.custom_field.field_type.date',
  BOOLEAN: 'pages.account.custom_field.field_type.boolean',
  SELECT: 'pages.account.custom_field.field_type.select'
};

const SCOPE_LABEL_KEYS: Record<CustomFieldScope, string> = {
  USER: 'pages.account.custom_field.scope.user',
  ORGANIZATION: 'pages.account.custom_field.scope.organization'
};

export const CustomFieldForm = ({
  open,
  record,
  onCancel,
  onSaved
}: CustomFieldFormProps): ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();
  const [form] = Form.useForm<CustomFieldFormValues>();
  const [saving, setSaving] = useState(false);
  const fieldType = Form.useWatch('fieldType', form);
  const isEdit = Boolean(record?.id);

  useEffect(() => {
    if (!open) {
      return;
    }
    form.resetFields();
    form.setFieldsValue(
      record
        ? toCustomFieldFormValues(record)
        : {
            scope: 'USER',
            fieldType: 'TEXT',
            required: false,
            options: [],
            enabled: true,
            sort: 100
          }
    );
  }, [open, record, form]);

  const handleFinish = async (values: CustomFieldFormValues): Promise<void> => {
    const fieldTypeValue = values.fieldType as CustomFieldType;
    const label = (values.label ?? '').trim();
    const options =
      fieldTypeValue === 'SELECT' ? (values.options ?? []).map((option) => option.trim()) : [];
    const common = {
      label,
      fieldType: fieldTypeValue,
      required: values.required ?? false,
      options,
      enabled: values.enabled ?? true,
      sort: values.sort ?? 100,
      remark: values.remark?.trim() || undefined
    };
    setSaving(true);
    try {
      if (record?.id) {
        const param: CustomFieldUpdateParam = {
          id: record.id,
          ...common
        };
        const { success } = await updateCustomField(param);
        if (!success) {
          message.error(t('pages.account.custom_field.form.save_failed'));
          return;
        }
      } else {
        const param: CustomFieldCreateParam = {
          scope: values.scope as CustomFieldScope,
          key: (values.key ?? '').trim(),
          ...common
        };
        const { success } = await createCustomField(param);
        if (!success) {
          message.error(t('pages.account.custom_field.form.save_failed'));
          return;
        }
      }
      message.success(t('pages.account.custom_field.form.save_success'));
      onSaved();
    } catch {
      message.error(t('pages.account.custom_field.form.save_failed'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Drawer
      title={
        isEdit
          ? t('pages.account.custom_field.title.edit')
          : t('pages.account.custom_field.title.create')
      }
      width={530}
      open={open}
      onClose={onCancel}
      destroyOnHidden
      footer={
        <Space style={{ float: 'right' }}>
          <Button onClick={onCancel}>{t('pages.account.custom_field.form.cancel')}</Button>
          <Button type="primary" loading={saving} onClick={() => form.submit()}>
            {t('pages.account.custom_field.form.submit')}
          </Button>
        </Space>
      }
    >
      <Form<CustomFieldFormValues>
        form={form}
        labelAlign="right"
        labelCol={{ span: 4 }}
        wrapperCol={{ span: 20 }}
        layout="horizontal"
        onFinish={(values) => void handleFinish(values)}
      >
        <Form.Item
          name="scope"
          label={t('pages.account.custom_field.form.scope')}
          rules={[
            {
              required: true,
              message: t('pages.account.custom_field.form.scope.required')
            }
          ]}
        >
          <Select
            disabled={isEdit}
            placeholder={t('pages.account.custom_field.form.scope.placeholder')}
            options={CUSTOM_FIELD_SCOPES.map((scope) => ({
              label: t(SCOPE_LABEL_KEYS[scope]),
              value: scope
            }))}
          />
        </Form.Item>
        <Form.Item
          name="key"
          label={t('pages.account.custom_field.form.key')}
          extra={t('pages.account.custom_field.form.key.extra')}
          rules={[
            {
              required: true,
              whitespace: true,
              message: t('pages.account.custom_field.form.key.required')
            },
            {
              max: 64,
              message: t('pages.account.custom_field.form.key.too_long')
            },
            {
              pattern: /^[A-Za-z][A-Za-z0-9_]*$/,
              message: t('pages.account.custom_field.form.key.invalid')
            }
          ]}
        >
          <Input
            disabled={isEdit}
            autoComplete="off"
            placeholder={t('pages.account.custom_field.form.key.placeholder')}
          />
        </Form.Item>
        <Form.Item
          name="label"
          label={t('pages.account.custom_field.form.label')}
          rules={[
            {
              required: true,
              whitespace: true,
              message: t('pages.account.custom_field.form.label.required')
            },
            {
              max: 128,
              message: t('pages.account.custom_field.form.label.too_long')
            }
          ]}
        >
          <Input
            autoComplete="off"
            placeholder={t('pages.account.custom_field.form.label.placeholder')}
          />
        </Form.Item>
        <Form.Item
          name="fieldType"
          label={t('pages.account.custom_field.form.field_type')}
          rules={[
            {
              required: true,
              message: t('pages.account.custom_field.form.field_type.required')
            }
          ]}
        >
          <Select
            placeholder={t('pages.account.custom_field.form.field_type.placeholder')}
            options={CUSTOM_FIELD_TYPES.map((type) => ({
              label: t(FIELD_TYPE_LABEL_KEYS[type]),
              value: type
            }))}
            onChange={(value: CustomFieldType) => {
              if (value === 'SELECT') {
                const options = form.getFieldValue('options') as string[] | undefined;
                if (!options || options.length === 0) {
                  form.setFieldValue('options', ['']);
                }
                return;
              }
              form.setFieldValue('options', []);
            }}
          />
        </Form.Item>
        <Form.Item
          name="required"
          label={t('pages.account.custom_field.form.required')}
          valuePropName="checked"
        >
          <Switch />
        </Form.Item>
        {fieldType === 'SELECT' && (
          <Form.Item label={t('pages.account.custom_field.form.options')} required>
            <Form.List
              name="options"
              rules={[
                {
                  validator: async (_rule, options: string[] | undefined) => {
                    if (!options || options.length === 0) {
                      return Promise.reject(
                        new Error(t('pages.account.custom_field.form.options.required'))
                      );
                    }
                    const normalized = options.map((option) => (option ?? '').trim());
                    if (normalized.some((option) => option === '')) {
                      return Promise.reject(
                        new Error(t('pages.account.custom_field.form.options.empty'))
                      );
                    }
                    if (new Set(normalized).size !== normalized.length) {
                      return Promise.reject(
                        new Error(t('pages.account.custom_field.form.options.duplicate'))
                      );
                    }
                    return Promise.resolve();
                  }
                }
              ]}
            >
              {(fields, { add, remove }, { errors }) => (
                <>
                  {fields.map(({ key, name, ...restField }) => (
                    <div
                      key={key}
                      style={{ display: 'flex', alignItems: 'flex-start', gap: 8, marginBottom: 8 }}
                    >
                      <Form.Item
                        {...restField}
                        name={name}
                        style={{ flex: 1, marginBottom: 0 }}
                      >
                        <Input
                          autoComplete="off"
                          placeholder={t('pages.account.custom_field.form.options.placeholder')}
                        />
                      </Form.Item>
                      <Button
                        type="text"
                        danger
                        icon={<DeleteOutlined />}
                        aria-label={t('pages.account.custom_field.form.options.remove')}
                        onClick={() => remove(name)}
                      />
                    </div>
                  ))}
                  <Button
                    type="dashed"
                    icon={<PlusOutlined />}
                    style={{ width: '100%' }}
                    onClick={() => add('')}
                  >
                    {t('pages.account.custom_field.form.options.add')}
                  </Button>
                  <Form.ErrorList errors={errors} />
                </>
              )}
            </Form.List>
          </Form.Item>
        )}
        <Form.Item
          name="sort"
          label={t('pages.account.custom_field.form.sort')}
          initialValue={100}
        >
          <InputNumber style={{ width: '100%' }} min={0} max={10000} precision={0} />
        </Form.Item>
        <Form.Item
          name="enabled"
          label={t('pages.account.custom_field.form.enabled')}
          valuePropName="checked"
          initialValue
        >
          <Switch />
        </Form.Item>
        <Form.Item name="remark" label={t('pages.account.custom_field.form.remark')}>
          <Input.TextArea
            rows={3}
            maxLength={500}
            autoComplete="off"
            placeholder={t('pages.account.custom_field.form.remark.placeholder')}
          />
        </Form.Item>
      </Form>
    </Drawer>
  );
};

export default CustomFieldForm;
