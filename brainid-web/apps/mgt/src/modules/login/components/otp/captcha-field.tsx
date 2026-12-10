import { LockOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { ProFormCaptcha } from '@ant-design/pro-components';
import { message } from 'antd';
import type { ReactElement } from 'react';

import { emailValidator } from '../../../../utils';
import { sendLoginOtp } from '../../requests';

export const CaptchaField = (): ReactElement => {
  const t = useTranslation();

  const sendCaptcha = async (recipient?: string): Promise<void> => {
    if (!recipient) {
      return;
    }
    const result = await sendLoginOtp(emailValidator(recipient), recipient);
    if (!result.success) {
      message.error(result.message ?? t('pages.login.captcha.mistake'));
      throw new Error(result.message ?? 'failed to send the verification code');
    }
    message.success(t('pages.login.phone.get-opt-code.success'));
  };

  return (
    <ProFormCaptcha
      name="code"
      phoneName="recipient"
      captchaProps={{ size: 'large' }}
      fieldProps={{
        size: 'large',
        prefix: <LockOutlined className="icon" />,
        autoComplete: 'off'
      }}
      placeholder={t('pages.login.captcha.placeholder')}
      captchaTextRender={(timing, count) =>
        timing
          ? `${count} ${t('pages.login.phone.captcha-second-text')}`
          : t('pages.login.phone.get-opt-code')
      }
      rules={[{ required: true, message: t('pages.login.captcha.required') }]}
      onGetCaptcha={sendCaptcha}
    />
  );
};
