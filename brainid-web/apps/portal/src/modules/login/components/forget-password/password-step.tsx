import { LockTwoTone } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { ProForm, ProFormField } from '@ant-design/pro-components';
import { Input, Typography } from 'antd';
import type { ReactElement } from 'react';

const { Paragraph } = Typography;

export interface PasswordStepProps {
  recipient: string;
  submitting: boolean;
  onSubmit: (values: { newPassword: string }) => Promise<void>;
}

export const PasswordStep = ({
  recipient,
  submitting,
  onSubmit
}: PasswordStepProps): ReactElement => {
  const t = useTranslation();

  return (
    <>
      <Paragraph>{t('pages.login.forget-password.password.desc', { recipient })}</Paragraph>
      <ProForm
        autoComplete="off"
        submitter={{
          searchConfig: { submitText: t('pages.login.forget-password.next-step') },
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
        <ProFormField
          name="newPassword"
          rules={[{ required: true, message: t('pages.login.password.required') }]}
        >
          <Input.Password
            size="large"
            autoComplete="off"
            prefix={<LockTwoTone className="icon" />}
            placeholder={t('pages.login.forget-password.password.new')}
          />
        </ProFormField>
        <ProFormField
          name="passwordAgain"
          dependencies={['newPassword']}
          rules={[
            { required: true, message: t('pages.login.password.required') },
            ({ getFieldValue }) => ({
              validator: async (_rule, value?: string) => {
                if (value && value !== getFieldValue('newPassword')) {
                  throw new Error(t('pages.login.forget-password.inconsistency'));
                }
              }
            })
          ]}
        >
          <Input.Password
            size="large"
            autoComplete="off"
            prefix={<LockTwoTone className="icon" />}
            placeholder={t('pages.login.forget-password.password.confirm')}
          />
        </ProFormField>
      </ProForm>
    </>
  );
};
