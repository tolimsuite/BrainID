import { LockTwoTone, MobileOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { ProForm, ProFormCaptcha, ProFormText } from '@ant-design/pro-components';
import type { SubmitterProps } from '@ant-design/pro-components';
import { message, Typography } from 'antd';
import type { ReactElement } from 'react';

import { emailValidator } from '../../../../utils';
import { isEmailOrValidPhone } from '../../model';
import { sendForgetPasswordCode } from '../../requests';

const { Paragraph } = Typography;

const submitter: SubmitterProps = {
  searchConfig: { submitText: '' },
  resetButtonProps: { style: { display: 'none' } },
  submitButtonProps: { size: 'large', htmlType: 'submit', style: { width: '100%' } }
};

export interface CodeStepProps {
  submitting: boolean;
  onSubmit: (values: { recipient: string; code: string }) => Promise<void>;
}

export const CodeStep = ({ submitting, onSubmit }: CodeStepProps): ReactElement => {
  const t = useTranslation();

  const sendCode = async (value?: string): Promise<void> => {
    if (!value) {
      return;
    }
    const result = await sendForgetPasswordCode(value);
    if (!result.success) {
      message.error(result.message ?? t('pages.login.captcha.mistake'));
      throw new Error(result.message ?? 'failed to send the verification code');
    }
    message.success(t('pages.login.phone.get-opt-code.success'));
  };

  return (
    <>
      <Paragraph>{t('pages.login.forget-password.desc')}</Paragraph>
      <ProForm
        autoComplete="off"
        submitter={{
          ...submitter,
          searchConfig: { submitText: t('pages.login.forget-password.next-step') },
          submitButtonProps: { ...submitter.submitButtonProps, loading: submitting }
        }}
        onFinish={onSubmit}
      >
        <ProFormText
          name="recipient"
          fieldProps={{
            size: 'large',
            prefix: <MobileOutlined className="icon" />,
            autoComplete: 'off'
          }}
          placeholder={t('pages.login.forget-password.phone.placeholder')}
          rules={[
            { required: true, message: t('pages.login.forget-password.phone.required') },
            {
              validateTrigger: 'onBlur',
              validator: async (_rule, value?: string) => {
                if (!value) {
                  return;
                }
                if (!isEmailOrValidPhone(value)) {
                  throw new Error(t('pages.login.recipient.invalid'));
                }
              }
            }
          ]}
        />
        <ProFormCaptcha
          name="code"
          phoneName="recipient"
          captchaProps={{ size: 'large' }}
          fieldProps={{
            size: 'large',
            prefix: <LockTwoTone className="icon" />,
            autoComplete: 'off'
          }}
          placeholder={t('pages.login.captcha.placeholder')}
          captchaTextRender={(timing, count) =>
            timing
              ? `${count} ${t('pages.login.phone.captcha-second-text')}`
              : t('pages.login.phone.get-opt-code')
          }
          rules={[{ required: true, message: t('pages.login.captcha.required') }]}
          onGetCaptcha={sendCode}
        />
      </ProForm>
    </>
  );
};
