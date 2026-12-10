import { LockTwoTone, UserOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { ProForm, ProFormField, ProFormText } from '@ant-design/pro-components';
import { Input } from 'antd';
import type { ReactElement } from 'react';

export interface BindIdpFormProps {
  submitting: boolean;
  onSubmit: (values: { username: string; password: string }) => Promise<void>;
}

export const BindIdpForm = ({ submitting, onSubmit }: BindIdpFormProps): ReactElement => {
  const t = useTranslation();

  return (
    <ProForm
      autoComplete="off"
      submitter={{
        searchConfig: { submitText: t('pages.login.submit') },
        resetButtonProps: { style: { display: 'none' } },
        submitButtonProps: {
          loading: submitting,
          size: 'large',
          htmlType: 'submit',
          style: { width: '100%' }
        }
      }}
      onFinish={onSubmit}
    >
      <ProFormText
        name="username"
        fieldProps={{
          size: 'large',
          prefix: <UserOutlined className="icon" />,
          autoComplete: 'off'
        }}
        placeholder={t('pages.login.username.placeholder')}
        rules={[{ required: true, message: t('pages.login.username.required') }]}
      />
      <ProFormField
        name="password"
        rules={[{ required: true, message: t('pages.login.password.required') }]}
      >
        <Input.Password
          size="large"
          autoComplete="off"
          prefix={<LockTwoTone className="icon" />}
          placeholder={t('pages.login.password.placeholder')}
        />
      </ProFormField>
    </ProForm>
  );
};
