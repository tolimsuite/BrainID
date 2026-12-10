import { useTranslation } from '@brainid/site-i18n/react';
import { ICON_LIST } from '@brainid/site-ui';
import { ModalForm, ProFormSelect, ProFormText, ProFormTextArea } from '@ant-design/pro-components';
import { Avatar, Space, Spin } from 'antd';
import { useState } from 'react';
import type { ReactElement } from 'react';

import { IdentitySourceProvider } from '../../constant';

export interface CreateModalFormValues {
  provider?: string;
  name: string;
  remark?: string;
}

export interface CreateModalProps {
  visible: boolean;
  onClose: () => void;
  onFinish: (formData: CreateModalFormValues) => Promise<boolean | void>;
}

export const CreateModal = ({ visible, onClose, onFinish }: CreateModalProps): ReactElement => {
  const t = useTranslation();
  const [loading, setLoading] = useState(false);

  return (
    <ModalForm<CreateModalFormValues>
      title={t('pages.account.identity_source_list.create_modal')}
      width="500px"
      layout="horizontal"
      labelCol={{ span: 4 }}
      wrapperCol={{ span: 20 }}
      onFinish={async (values) => {
        setLoading(true);
        try {
          return await onFinish(values);
        } finally {
          setLoading(false);
        }
      }}
      modalProps={{
        destroyOnHidden: true,
        onCancel: onClose
      }}
      open={visible}
    >
      <Spin spinning={loading}>
        <ProFormSelect
          name="provider"
          label={t('pages.account.identity_source_list.create_modal.provider')}
          fieldProps={{
            placeholder: t(
              'pages.account.identity_source_list.create_modal.provider.placeholder'
            ),
            optionRender: ({ data }) => (
              <Space>
                <Avatar shape="square" src={data?.icon} />
                {data.label}
              </Space>
            )
          }}
          options={[
            {
              value: IdentitySourceProvider.dingtalk,
              label: t(
                'pages.account.identity_source_list.create_modal.provider.placeholder.options.dingtalk'
              ),
              icon: ICON_LIST[IdentitySourceProvider.dingtalk]
            },
            {
              value: IdentitySourceProvider.feishu,
              label: t(
                'pages.account.identity_source_list.create_modal.provider.placeholder.options.feishu'
              ),
              icon: ICON_LIST[IdentitySourceProvider.feishu]
            }
          ]}
          rules={[
            {
              required: true,
              message: t(
                'pages.account.identity_source_list.create_modal.provider.placeholder.rule.0.message'
              )
            }
          ]}
        />
        <ProFormText
          name="name"
          label={t('pages.account.identity_source_list.create_modal.name')}
          placeholder={t('pages.account.identity_source_list.create_modal.name.placeholder')}
          rules={[
            {
              required: true,
              message: t('pages.account.identity_source_list.create_modal.name.rule.0.message')
            }
          ]}
        />
        <ProFormTextArea
          name="remark"
          label={t('pages.account.identity_source_list.create_modal.remark')}
          placeholder={t('pages.account.identity_source_list.create_modal.remark.placeholder')}
          fieldProps={{ rows: 2, maxLength: 20 }}
        />
      </Spin>
    </ModalForm>
  );
};

export default CreateModal;
