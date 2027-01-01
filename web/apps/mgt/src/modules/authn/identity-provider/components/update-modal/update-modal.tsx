import { useTranslation } from '@brainid/site-i18n/react';
import { ModalForm, ProFormDependency, ProFormText, ProFormTextArea } from '@ant-design/pro-components';
import { Skeleton, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';
import { useForm } from 'antd/es/form/Form';

import { clearLoadedSecrets } from '@/utils/secret';

import { DRAWER_FORM_ITEM_LAYOUT } from '../../constant';
import { getIdentityProvider } from '../../service';
import Config from '../config';
import type { IdentityProviderFormValues } from '../create-modal/create-modal';

export interface UpdateModalProps {
  visible: boolean;
  id: string;
  onCancel: () => void;
  afterClose: () => void;
  onFinish: (values: IdentityProviderFormValues) => Promise<void>;
}

export const UpdateModal = ({
  visible,
  id,
  onCancel,
  onFinish,
  afterClose
}: UpdateModalProps): ReactElement => {
  const t = useTranslation();
  const [form] = useForm<IdentityProviderFormValues>();
  const [loading, setLoading] = useState(false);
  const [updateLoading, setUpdateLoading] = useState(false);

  useEffect(() => {
    if (visible) {
      setLoading(true);
      void getIdentityProvider(id)
        .then(({ success, result }) => {
          if (success && result) {
            form?.setFieldsValue({
              id: result.id,
              name: result.name,
              type: result.type,
              remark: result.remark,
              displayed: result.displayed,
              redirectUri: result.redirectUri,
              config: clearLoadedSecrets(
                (result.config ?? {}) as Record<string, unknown>,
                ['appSecret']
              ) as IdentityProviderFormValues['config']
            });
          }
        })
        .catch(() => undefined)
        .finally(() => {
          setLoading(false);
        });
    }
  }, [visible, id, form]);

  return (
    <ModalForm<IdentityProviderFormValues>
      title={t('pages.authn.identity_provider.update_modal_title')}
      width={580}
      layout="horizontal"
      {...DRAWER_FORM_ITEM_LAYOUT}
      modalProps={{
        forceRender: true,
        onCancel: () => {
          onCancel();
          form?.resetFields();
        },
        destroyOnHidden: true,
        afterClose
      }}
      form={form}
      scrollToFirstError
      onFinish={async (values) => {
        setUpdateLoading(true);
        try {
          await onFinish(values);
        } finally {
          setUpdateLoading(false);
        }
      }}
      open={visible}
    >
      <Skeleton loading={loading} active>
        <Spin spinning={updateLoading}>
          <ProFormText name="id" hidden />
          <ProFormText name="type" hidden />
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
            {({ type }) => <Config type={type} isCreate={false} />}
          </ProFormDependency>
          <ProFormTextArea
            name="remark"
            fieldProps={{ rows: 2, maxLength: 20, showCount: false }}
            placeholder={t('pages.authn.identity_provider.create_modal.form.remark.placeholder')}
            label={t('pages.authn.identity_provider.create_modal.form.remark')}
          />
        </Spin>
      </Skeleton>
    </ModalForm>
  );
};

export default UpdateModal;
