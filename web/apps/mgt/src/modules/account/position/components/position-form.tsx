import type { PositionResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { App, Button, Drawer, Form, Input, InputNumber, Space, Spin, Switch } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { POSITION_DEFAULT_SORT } from '../data';
import type { PositionFormValues } from '../data';
import { readApiErrorMessage } from '../error';
import { createPosition, updatePosition } from '../service';

const POSITION_CODE_PATTERN = /^[A-Za-z][A-Za-z0-9_-]{0,63}$/;

export interface PositionFormProps {
  open: boolean;
  position?: PositionResult;
  onCancel: () => void;
  onSaved: () => void;
}

export const PositionForm = ({
  open,
  position,
  onCancel,
  onSaved
}: PositionFormProps): ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();
  const [form] = Form.useForm<PositionFormValues>();
  const [saving, setSaving] = useState(false);
  const isEdit = Boolean(position?.id);

  useEffect(() => {
    if (!open) {
      return;
    }
    if (position) {
      form.setFieldsValue({
        name: position.name,
        code: position.code,
        sort: position.sort ?? POSITION_DEFAULT_SORT,
        enabled: position.enabled !== false,
        remark: position.remark
      });
      return;
    }
    form.resetFields();
    form.setFieldsValue({ sort: POSITION_DEFAULT_SORT, enabled: true });
  }, [form, open, position]);

  const handleSubmit = async (): Promise<void> => {
    let values: PositionFormValues;
    try {
      values = await form.validateFields();
    } catch {
      return;
    }
    setSaving(true);
    try {
      const payload = {
        name: values.name?.trim(),
        code: values.code?.trim(),
        sort: values.sort ?? POSITION_DEFAULT_SORT,
        enabled: values.enabled !== false,
        remark: isEdit ? (values.remark?.trim() ?? '') : values.remark?.trim() || undefined
      };
      const response =
        isEdit && position?.id
          ? await updatePosition({ id: position.id, ...payload })
          : await createPosition(payload);
      if (!response.success) {
        message.error(
          response.message ??
            t(
              isEdit
                ? 'pages.account.position.form.update_failed'
                : 'pages.account.position.form.create_failed'
            )
        );
        return;
      }
      message.success(
        t(
          isEdit
            ? 'pages.account.position.form.update_success'
            : 'pages.account.position.form.create_success'
        )
      );
      onSaved();
    } catch (reason) {
      message.error(
        readApiErrorMessage(reason) ??
          t(
            isEdit
              ? 'pages.account.position.form.update_failed'
              : 'pages.account.position.form.create_failed'
          )
      );
    } finally {
      setSaving(false);
    }
  };

  return (
    <Drawer
      title={
        isEdit
          ? t('pages.account.position.form.title.edit')
          : t('pages.account.position.form.title.create')
      }
      open={open}
      width={560}
      destroyOnHidden
      onClose={onCancel}
      footer={
        <Space style={{ display: 'flex', justifyContent: 'flex-end' }}>
          <Button onClick={onCancel}>{t('pages.account.position.form.cancel')}</Button>
          <Button type="primary" loading={saving} onClick={() => void handleSubmit()}>
            {t('pages.account.position.form.submit')}
          </Button>
        </Space>
      }
    >
      <Spin spinning={saving}>
        <Form<PositionFormValues>
          form={form}
          layout="horizontal"
          labelAlign="right"
          labelCol={{ span: 6 }}
          wrapperCol={{ span: 18 }}
          initialValues={{ sort: POSITION_DEFAULT_SORT, enabled: true }}
        >
          <Form.Item
            name="name"
            label={t('pages.account.position.form.name')}
            rules={[
              {
                required: true,
                whitespace: true,
                message: t('pages.account.position.form.name.required')
              },
              {
                max: 100,
                message: t('pages.account.position.form.name.too_long')
              }
            ]}
          >
            <Input
              maxLength={100}
              autoComplete="off"
              placeholder={t('pages.account.position.form.name.placeholder')}
            />
          </Form.Item>
          <Form.Item
            name="code"
            label={t('pages.account.position.form.code')}
            rules={[
              {
                required: true,
                whitespace: true,
                message: t('pages.account.position.form.code.required')
              },
              {
                pattern: POSITION_CODE_PATTERN,
                message: t('pages.account.position.form.code.invalid')
              }
            ]}
          >
            <Input
              maxLength={64}
              autoComplete="off"
              placeholder={t('pages.account.position.form.code.placeholder')}
            />
          </Form.Item>
          <Form.Item
            name="sort"
            label={t('pages.account.position.form.sort')}
            rules={[
              {
                required: true,
                message: t('pages.account.position.form.sort.required')
              },
              {
                type: 'number',
                min: 0,
                max: 10000,
                message: t('pages.account.position.form.sort.range')
              }
            ]}
          >
            <InputNumber
              min={0}
              max={10000}
              precision={0}
              style={{ width: '100%' }}
              placeholder={t('pages.account.position.form.sort.placeholder')}
            />
          </Form.Item>
          <Form.Item
            name="enabled"
            label={t('pages.account.position.form.enabled')}
            valuePropName="checked"
          >
            <Switch />
          </Form.Item>
          <Form.Item
            name="remark"
            label={t('pages.account.position.form.remark')}
          >
            <Input.TextArea
              rows={3}
              placeholder={t('pages.account.position.form.remark.placeholder')}
            />
          </Form.Item>
        </Form>
      </Spin>
    </Drawer>
  );
};

export default PositionForm;
