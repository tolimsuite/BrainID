import { useTranslation } from '@brainid/site-i18n/react';
import { ModalForm, ProFormText } from '@ant-design/pro-components';
import { Form, Spin } from 'antd';
import { useState } from 'react';
import type { ReactElement } from 'react';

interface ResetAdministratorPasswordFormValues {
  password?: string;
  confirmPassword?: string;
}

export interface ResetAdministratorPasswordProps {
  id: string;
  open: boolean;
  onCancel?: () => void;
  onFinish: (values: { id: string; password: string }) => Promise<boolean | void>;
}

export const ResetAdministratorPassword = ({
  id,
  open,
  onCancel,
  onFinish
}: ResetAdministratorPasswordProps): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm<ResetAdministratorPasswordFormValues>();
  const [loading, setLoading] = useState(false);

  return (
    <ModalForm<ResetAdministratorPasswordFormValues>
      open={open}
      title={t('pages.setting.administrator.reset_password_modal')}
      width="460px"
      layout="vertical"
      labelAlign="right"
      form={form}
      autoFocusFirstInput
      modalProps={{
        destroyOnHidden: true,
        onCancel
      }}
      onFinish={async (values) => {
        setLoading(true);
        try {
          const result = await onFinish({ id, password: values.password as string });
          return Boolean(result);
        } finally {
          setLoading(false);
        }
      }}
    >
      <Spin spinning={loading}>
        <ProFormText.Password
          name="password"
          label={t('pages.setting.administrator.reset_password_modal.from.password')}
          placeholder={t(
            'pages.setting.administrator.reset_password_modal.from.password.placeholder'
          )}
          fieldProps={{ autoComplete: 'off' }}
          rules={[
            {
              required: true,
              message: t(
                'pages.setting.administrator.reset_password_modal.from.password.rule.0.message'
              )
            }
          ]}
        />
        <ProFormText.Password
          name="confirmPassword"
          label={t('pages.setting.administrator.reset_password_modal.from.confirm_password')}
          placeholder={t(
            'pages.setting.administrator.reset_password_modal.from.confirm_password.placeholder'
          )}
          fieldProps={{ autoComplete: 'off' }}
          rules={[
            {
              required: true,
              message: t(
                'pages.setting.administrator.reset_password_modal.from.confirm_password.rule.0.message'
              )
            },
            ({ getFieldValue }) => ({
              validator(_, value: string) {
                if (!value || getFieldValue('password') === value) {
                  return Promise.resolve();
                }
                return Promise.reject(new Error(t('app.password.not_match')));
              }
            })
          ]}
        />
      </Spin>
    </ModalForm>
  );
};

export default ResetAdministratorPassword;
