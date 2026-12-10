import { useTranslation } from '@brainid/site-i18n/react';
import {
  ModalForm,
  ProFormCaptcha,
  ProFormDependency,
  ProFormField,
  ProFormRadio,
  ProFormText
} from '@ant-design/pro-components';
import type { ProFormInstance } from '@ant-design/pro-components';
import type { ChangePasswordRequest, CurrentUserResult } from '@brainid/api-client';
import { Input, message } from 'antd';
import { useRef } from 'react';
import type { ReactElement } from 'react';

import { changePassword, prepareChangePassword } from '../requests';
import { FormLayout } from './constant';

export interface ModifyPasswordProps {
  visible: boolean;
  user?: CurrentUserResult;
  setVisible: (visible: boolean) => void;
}

export const ModifyPassword = ({
  visible,
  user,
  setVisible
}: ModifyPasswordProps): ReactElement => {
  const t = useTranslation();
  const formRef = useRef<ProFormInstance>(undefined);

  return (
    <ModalForm
      title={t('page.account.modify_password.form')}
      initialValues={{ channel: 'sms' }}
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
        }
      }}
      onFinish={async (formData) => {
        const values = formData as Record<string, string>;
        try {
          const result = await changePassword({
            newPassword: values.newPassword,
            channel: values.channel as ChangePasswordRequest['channel'],
            verifyCode: values.verifyCode
          });
          if (result.success) {
            setVisible(false);
            message.success(t('page.account.modify_password.success'));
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
        name="newPassword"
        label={t('page.account.modify_password.form.new_password')}
        rules={[
          {
            required: true,
            message: t('page.account.modify_password.form.new_password.rule.0')
          }
        ]}
      >
        <Input.Password
          autoComplete="off"
          placeholder={t('page.account.modify_password.form.new_password.placeholder')}
        />
      </ProFormField>
      <ProFormRadio.Group
        name="channel"
        label={t('page.account.modify_password.form.verify-code-type.label')}
        options={[
          {
            label: t('page.account.modify_password.form.phone.label'),
            value: 'sms'
          },
          {
            label: t('page.account.modify_password.form.mail.label'),
            value: 'mail'
          }
        ]}
        rules={[
          {
            required: true,
            message: t('page.account.modify_password.form.verify-code-type.rule.0')
          }
        ]}
      />
      <ProFormDependency name={['channel']}>
        {({ channel }) => {
          if (channel === 'sms') {
            return (
              <ProFormText
                key="sms"
                label={t('page.account.modify_password.form.phone')}
                name="show"
                initialValue={user?.phone}
                fieldProps={{ readOnly: true, variant: 'filled' }}
              />
            );
          }
          return (
            <ProFormText
              key="mail"
              label={t('page.account.modify_password.form.mail')}
              name="show"
              initialValue={user?.email}
              fieldProps={{ readOnly: true, variant: 'filled' }}
            />
          );
        }}
      </ProFormDependency>
      <ProFormCaptcha
        label={t('page.account.modify_password.form.verify-code')}
        name="verifyCode"
        fieldProps={{ maxLength: 6 }}
        phoneName="show"
        placeholder={t('pages.login.captcha.placeholder')}
        captchaTextRender={(timing, count) => {
          if (timing) {
            return `${count} ${t('pages.login.phone.captcha-second-text')}`;
          }
          return t('pages.login.phone.get-opt-code');
        }}
        rules={[{ required: true, message: t('pages.login.captcha.required') }]}
        onGetCaptcha={async () => {
          const channel = formRef.current?.getFieldValue('channel') as
            | ChangePasswordRequest['channel']
            | undefined;
          try {
            const result = await prepareChangePassword(channel ?? 'sms');
            if (result.success) {
              message.success(t('pages.login.phone.get-opt-code.success'));
              return;
            }
            message.error(result.message ?? t('app.send_failed'));
          } catch {
            message.error(t('app.send_failed'));
          }
          throw new Error('failed to send the verification code');
        }}
      />
    </ModalForm>
  );
};

export default ModifyPassword;
