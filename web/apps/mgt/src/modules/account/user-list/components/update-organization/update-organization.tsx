import type { OrganizationResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { omit } from '@brainid/site-utils';
import { ProForm, ProFormSelect, ProFormText } from '@ant-design/pro-components';
import { Button, Drawer, Form, Input, InputNumber, Space, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';
import { createStyles } from 'antd-style';

import { useAdministratorPermission } from '@/components/administrator-permission';

import { getOrganization } from '../../requests';
import {
  CustomFieldFormItems,
  customFieldsToFormValues,
  normalizeCustomFieldsForUpdate,
  useCustomFieldDefinitions
} from '@/components/custom-fields';
import type { OrganizationFormValues } from '../create-organization/data';
import type { UpdateOrganizationFormProps } from './data';

const useStyle = createStyles(({ css, prefixCls }) => {
  return {
    main: css({
      [`.${prefixCls}-form-item-control-input`]: {
        width: '100%'
      }
    })
  };
});

export const UpdateOrganization = ({
  visible,
  onCancel,
  onFinish,
  currentNode
}: UpdateOrganizationFormProps): ReactElement => {
  const t = useTranslation();
  const [submitLoading, setSubmitLoading] = useState(false);
  const [getOrganizationLoading, setGetOrganizationLoading] = useState(false);
  const [loadedOrganization, setLoadedOrganization] = useState<OrganizationResult>();
  const [form] = Form.useForm<OrganizationFormValues>();
  const { hasPermission } = useAdministratorPermission();
  const { definitions: customFieldDefinitions, loading: customFieldsLoading } =
    useCustomFieldDefinitions('ORGANIZATION', true, hasPermission('account:custom_field:view'));
  const { styles } = useStyle();

  useEffect(() => {
    if (visible && currentNode) {
      setGetOrganizationLoading(true);
      setLoadedOrganization(undefined);
      void getOrganization(currentNode)
        .then((result) => {
          if (result) {
            setLoadedOrganization(result);
            form.setFieldsValue(
              omit(
                result,
                'displayPath',
                'remark',
                'customFields'
              ) as unknown as OrganizationFormValues
            );
          }
        })
        .catch(() => undefined)
        .finally(() => {
          setGetOrganizationLoading(false);
        });
    }
  }, [currentNode, visible, form]);

  useEffect(() => {
    if (!visible || !loadedOrganization) {
      return;
    }
    form.setFieldsValue({
      customFields: customFieldsToFormValues(
        loadedOrganization.customFields,
        customFieldDefinitions
      )
    });
  }, [visible, loadedOrganization, customFieldDefinitions, form]);

  const cancel = (): void => {
    if (onCancel) {
      onCancel();
    }
    setLoadedOrganization(undefined);
    form.resetFields();
  };

  return (
    <Drawer
      title={t('pages.account.user_list.organization.edit_organization')}
      open={visible}
      width={530}
      destroyOnHidden
      onClose={cancel}
      footer={
        <Space style={{ float: 'right' }}>
          <Button type="default" onClick={cancel}>
            {t('pages.account.user_list.common.cancel')}
          </Button>
          <Button
            loading={submitLoading}
            type="primary"
            onClick={async () => {
              setSubmitLoading(true);
              try {
                await form.validateFields();
              } catch {
                setSubmitLoading(false);
                return;
              }
              const values = form.getFieldsValue();
              await onFinish({
                id: values.id ?? currentNode ?? '',
                name: values.name,
                type: values.type,
                order: values.order,
                desc: values.desc,
                customFields: normalizeCustomFieldsForUpdate(
                  values.customFields,
                  loadedOrganization?.customFields,
                  customFieldDefinitions
                )
              });
              setSubmitLoading(false);
            }}
          >
            {t('pages.account.user_list.common.save')}
          </Button>
        </Space>
      }
    >
      <Spin spinning={submitLoading || getOrganizationLoading || customFieldsLoading}>
        <Form
          labelAlign="right"
          layout="horizontal"
          labelCol={{ span: 4 }}
          wrapperCol={{ span: 20 }}
          form={form}
          className={styles.main}
          requiredMark
        >
          <ProForm.Item name="id" hidden>
            <Input />
          </ProForm.Item>
          <ProFormSelect
            name="type"
            label={t('pages.account.user_list.organization.form.type')}
            rules={[
              {
                required: true,
                message: t('pages.account.user_list.organization.form.type.rule.0.message')
              }
            ]}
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
          <ProFormText
            readonly
            name="code"
            disabled
            label={t('pages.account.user_list.organization.form.code')}
          />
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

export default UpdateOrganization;
