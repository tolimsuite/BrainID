import { useTranslation } from '@brainid/site-i18n/react';
import { ICON_LIST } from '@brainid/site-ui';
import {
  ModalForm,
  ProFormDependency,
  ProFormSelect,
  ProFormText,
  ProFormTextArea
} from '@ant-design/pro-components';
import { Avatar, Space, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';
import { useForm } from 'antd/es/form/Form';

import {
  DRAWER_FORM_ITEM_LAYOUT,
  IdentityProviderCategory,
  IdentityProviderType
} from '../../constant';
import Config from '../config';

export interface IdentityProviderFormValues {
  id?: string;
  category?: string;
  type?: string;
  name?: string;
  remark?: string;
  displayed?: boolean;
  redirectUri?: string;
  config?: Record<string, string>;
}

export interface CreateModalProps {
  visible: boolean;
  category: IdentityProviderCategory;
  onCancel: () => void;
  onFinish: (values: IdentityProviderFormValues) => Promise<boolean | void>;
}

export const CreateModal = ({
  visible,
  category,
  onCancel,
  onFinish
}: CreateModalProps): ReactElement => {
  const t = useTranslation();
  const [form] = useForm<IdentityProviderFormValues>();
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (visible) {
      form?.setFieldsValue({
        displayed: true,
        type: IdentityProviderType.dingtalk_oauth
      });
    }
  }, [visible, category, form]);

  return (
    <ModalForm<IdentityProviderFormValues>
      title={t('pages.authn.identity_provider.create_modal_title')}
      width={580}
      modalProps={{
        forceRender: true,
        onCancel: () => {
          onCancel();
          form?.resetFields();
        },
        destroyOnHidden: true
      }}
      open={visible}
      form={form}
      scrollToFirstError
      layout="horizontal"
      {...DRAWER_FORM_ITEM_LAYOUT}
      onFinish={async (values) => {
        setLoading(true);
        try {
          return await onFinish(values);
        } finally {
          setLoading(false);
        }
      }}
    >
      <Spin spinning={loading}>
        <ProFormText hidden name="category" initialValue={category} />
        <ProFormSelect
          label={t('pages.authn.identity_provider.create_modal.form.type')}
          name="type"
          placeholder={t('pages.authn.identity_provider.create_modal.form.type.placeholder')}
          rules={[
            {
              message: t(
                'pages.authn.identity_provider.create_modal.form.type.rule.0.message'
              ),
              required: true
            }
          ]}
          fieldProps={{
            optionRender: ({ data }) => (
              <Space>
                <Avatar shape="square" src={data?.icon} />
                {data.label}
              </Space>
            )
          }}
          options={[
            {
              value: IdentityProviderType.dingtalk_oauth,
              label: t(
                'pages.authn.identity_provider.create_modal.form.type.dingtalk_oauth'
              ),
              icon: ICON_LIST[IdentityProviderType.dingtalk_oauth]
            },
            {
              value: IdentityProviderType.feishu_oauth,
              label: t('pages.authn.identity_provider.create_modal.form.type.feishu_oauth'),
              icon: ICON_LIST[IdentityProviderType.feishu_oauth]
            }
          ]}
        />
        <ProFormText
          label={t('pages.authn.identity_provider.create_modal.form.name')}
          name="name"
          placeholder={t('pages.authn.identity_provider.create_modal.form.name.placeholder')}
          rules={[
            {
              message: t(
                'pages.authn.identity_provider.create_modal.form.name.rule.0.message'
              ),
              required: true
            }
          ]}
          fieldProps={{ autoComplete: 'off' }}
        />
        <ProFormDependency name={['type']}>
          {({ type }) => <Config type={type} isCreate />}
        </ProFormDependency>
        <ProFormTextArea
          name="remark"
          fieldProps={{ rows: 2, maxLength: 20, showCount: false }}
          placeholder={t('pages.authn.identity_provider.create_modal.form.remark.placeholder')}
          label={t('pages.authn.identity_provider.create_modal.form.remark')}
        />
      </Spin>
    </ModalForm>
  );
};

export default CreateModal;
