import { useTranslation } from '@brainid/site-i18n/react';
import {
  ModalForm,
  ProFormCaptcha,
  ProFormField,
  ProFormText
} from '@ant-design/pro-components';
import type { CaptFieldRef, ProFormInstance } from '@ant-design/pro-components';
import { Input, message } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { changeEmail, prepareChangeEmail } from '../requests';
import { FormLayout } from './constant';

export interface ModifyEmailProps {
  visible: boolean;
  setVisible: (visible: boolean) => void;
  onSaved: () => Promise<unknown>;
}

export const ModifyEmail = ({ visible, setVisible, onSaved }: ModifyEmailProps): ReactElement => {
  const t = useTranslation();
  const formRef = useRef<ProFormInstance>(undefined);
  const captchaRef = useRef<CaptFieldRef>(undefined);
  const [hasSendCaptcha, setHasSendCaptcha] = useState(false);

  return (
    <ModalForm
      title={t('page.account.modify_email.form')}
      width="560px"
      formRef={formRef}
      labelAlign="left"
      preserve={false}
      layout="horizontal"
      {...FormLayout}
      autoFocusFirstInput
      open={visible}
      modalProps={{
        destroyOnHidden: true,
        maskClosable: false,
        onCancel: () => {
          setVisible(false);
          setHasSendCaptcha(false);
        }
      }}
      onFinish={async (formData) => {
        if (!hasSendCaptcha) {
          message.error(t('page.account.please_send_code.message'));
          return false;
        }
        const values = formData as Record<string, string>;
        try {
          const result = await changeEmail({ email: values.email, otp: values.otp });
          if (result.success) {
            message.success(t('app.update_success'));
            setVisible(false);
            setHasSendCaptcha(false);
            await onSaved();
            return true;
          }
          message.error(result.message ?? t('app.update_failed'));
        } catch {
          message.error(t('app.update_failed'));
        }
        return false;
      }}
    >
      <ProFormField
        name="password"
        label={t('page.account.common.form.password')}
        rules={[
          {
            required: true,
            message: t('page.account.common.form.password.rule.0')
          }
        ]}
      >
        <Input.Password
          autoComplete="off"
          placeholder={t('page.account.common.form.password.placeholder')}
        />
      </ProFormField>
      <ProFormCaptcha
        name="email"
        label={t('page.account.modify_email.form.email')}
        fieldRef={captchaRef}
        phoneName="email"
        placeholder={t('page.account.modify_email.form.email.placeholder')}
        fieldProps={{ autoComplete: 'off' }}
        rules={[
          {
            required: true,
            message: t('page.account.modify_email.form.email.rule.0')
          },
          {
            type: 'email',
            message: t('page.account.modify_email.form.email.rule.1')
          }
        ]}
        onGetCaptcha={async (email) => {
          try {
            await formRef.current?.validateFields(['password']);
          } catch {
            throw new Error(t('page.account.common.form.password.rule.0'));
          }
          try {
            const result = await prepareChangeEmail({
              email,
              password: formRef.current?.getFieldValue('password') as string
            });
            if (result.success) {
              setHasSendCaptcha(true);
              message.success(t('app.send_successfully'));
              return;
            }
            message.error(result.message ?? t('app.send_failed'));
          } catch {
            message.error(t('app.send_failed'));
          }
          captchaRef.current?.endTiming();
          throw new Error(t('app.send_failed'));
        }}
      />
      <ProFormText
        label={t('page.account.common.form.code')}
        placeholder={t('page.account.common.form.code.placeholder')}
        name="otp"
        fieldProps={{ autoComplete: 'off' }}
        rules={[
          {
            required: true,
            message: t('page.account.common.form.code.rule.0')
          }
        ]}
      />
    </ModalForm>
  );
};

export default ModifyEmail;
