import { useTranslation } from '@brainid/site-i18n/react';
import { randomString } from '@brainid/site-utils';
import {
  ProForm,
  ProFormSelect,
  ProFormText
} from '@ant-design/pro-components';
import { Button, Drawer, Form, Input, InputNumber, Space, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';
import { createStyles } from 'antd-style';

import { useAdministratorPermission } from '@/components/administrator-permission';
import {
  CustomFieldFormItems,
  normalizeCustomFieldsForSubmit,
  useCustomFieldDefinitions
} from '@/components/custom-fields';
import type { CreateOrganizationFormProps, OrganizationFormValues } from './data';

const useStyle = createStyles(({ css, prefixCls }) => {
  return {
    main: css({
      [`.${prefixCls}-form-item-control-input`]: {
        width: '100%'
      }
    })
  };
});

export const CreateOrganization = ({
  visible,
  onCancel,
  onFinish,
  currentNode
}: CreateOrganizationFormProps): ReactElement => {
  const t = useTranslation();
  const [submitLoading, setSubmitLoading] = useState(false);
  const [form] = Form.useForm<OrganizationFormValues>();
  const { hasPermission } = useAdministratorPermission();
  const { definitions: customFieldDefinitions, loading: customFieldsLoading } =
    useCustomFieldDefinitions('ORGANIZATION', true, hasPermission('account:custom_field:view'));
  const { styles } = useStyle();

  useEffect(() => {
    if (visible) {
      form.setFieldsValue({
        parentId: currentNode?.id,
        parentName: currentNode?.name,
        code: randomString(7),
        order: 9999
      });
    }
  }, [currentNode, visible, form]);

  const submit = async (): Promise<void> => {
    setSubmitLoading(true);
    try {
      await form.validateFields();
    } catch {
      setSubmitLoading(false);
      return;
    }
    const values = form.getFieldsValue();
    const result = await onFinish({
      ...values,
      customFields: normalizeCustomFieldsForSubmit(values.customFields, customFieldDefinitions)
    });
    if (result) {
      form.resetFields();
    }
    setSubmitLoading(false);
  };

  const cancel = (): void => {
    if (onCancel) {
      onCancel();
    }
    form.resetFields();
  };

  return (
    <Drawer
      title={t('pages.account.user_list.organization.add_organization')}
      open={visible}
      width={530}
      onClose={cancel}
      destroyOnHidden
      footer={
        <Space style={{ float: 'right' }}>
          <Button type="default" onClick={cancel}>
            {t('pages.account.user_list.common.cancel')}
          </Button>
          <Button loading={submitLoading} type="primary" onClick={() => void submit()}>
            {t('pages.account.user_list.common.save')}
          </Button>
        </Space>
      }
    >
      <Spin spinning={submitLoading || customFieldsLoading}>
        <Form
          labelAlign="right"
          layout="horizontal"
          labelCol={{ span: 4 }}
          wrapperCol={{ span: 20 }}
          form={form}
          className={styles.main}
          requiredMark
        >
          <ProForm.Item name="parentId" hidden>
            <Input />
          </ProForm.Item>
          <ProFormText
            name="parentName"
            label={t('pages.account.user_list.organization.form.parent_name')}
            readonly
          />
          <ProFormSelect
            name="type"
            label={t('pages.account.user_list.organization.form.type')}
            fieldProps={{
              placeholder: t('pages.account.user_list.organization.form.type.placeholder')
            }}
            options={[
              { value: 'group', label: t('pages.account.user_list.organization.form.type.options.0') },
              {
                value: 'company',
                label: t('pages.account.user_list.organization.form.type.options.1')
              },
              {
                value: 'department',
                label: t('pages.account.user_list.organization.form.type.options.2')
              },
              { value: 'unit', label: t('pages.account.user_list.organization.form.type.options.3') }
            ]}
            rules={[
              {
                required: true,
                message: t('pages.account.user_list.organization.form.type.rule.0.message')
              }
            ]}
          />
          <ProForm.Item
            name="name"
            label={t('pages.account.user_list.organization.form.name')}
            rules={[
              {
                required: true,
                message: t('pages.account.user_list.organization.form.name.rule.0.message')
              }
            ]}
          >
            <Input
              autoComplete="off"
              placeholder={t('pages.account.user_list.organization.form.name.placeholder')}
            />
          </ProForm.Item>
          <ProForm.Item
            name="code"
            label={t('pages.account.user_list.organization.form.code')}
            extra={t('pages.account.user_list.organization.form.code.extra')}
            rules={[
              {
                required: true,
                message: t('pages.account.user_list.organization.form.code.rule.0.message')
              }
            ]}
          >
            <Input
              autoComplete="off"
              placeholder={t('pages.account.user_list.organization.form.code.placeholder')}
            />
          </ProForm.Item>
          <ProForm.Item
            name="order"
            label={t('pages.account.user_list.organization.form.order')}
          >
            <InputNumber style={{ width: '100%' }} min={0} />
          </ProForm.Item>
          <ProForm.Item
            name="desc"
            label={t('pages.account.user_list.organization.form.desc')}
          >
            <Input.TextArea autoComplete="off" />
          </ProForm.Item>
          <CustomFieldFormItems definitions={customFieldDefinitions} scope="ORGANIZATION" />
        </Form>
      </Spin>
    </Drawer>
  );
};

export default CreateOrganization;
