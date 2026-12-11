import { useTranslation } from '@brainid/site-i18n/react';
import {
  ModalForm,
  ProFormCaptcha,
  ProFormField,
  ProFormText
} from '@ant-design/pro-components';
import type { CaptFieldRef, ProFormInstance } from '@ant-design/pro-components';
import { Input, Select, message } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { phoneIsValidNumber } from '../../../utils';
import { changePhone, prepareChangePhone } from '../requests';
import { FormLayout } from './constant';

export interface ModifyPhoneProps {
  visible: boolean;
  setVisible: (visible: boolean) => void;
  onSaved: () => Promise<unknown>;
}

export const ModifyPhone = ({ visible, setVisible, onSaved }: ModifyPhoneProps): ReactElement => {
  const t = useTranslation();
  const formRef = useRef<ProFormInstance>(undefined);
  const captchaRef = useRef<CaptFieldRef>(undefined);
  const [hasSendCaptcha, setHasSendCaptcha] = useState(false);
  const [phoneRegion, setPhoneRegion] = useState('+86');

  return (
    <ModalForm
      title={t('page.account.modify_phone.form')}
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
          const result = await changePhone({
            phone: `${phoneRegion}${values.phone}`,
            otp: values.otp
          });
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
        name="phone"
        label={t('page.account.common.form.phone')}
        fieldRef={captchaRef}
        phoneName="phone"
        placeholder={t('page.account.common.form.phone.placeholder')}
        fieldProps={{
          autoComplete: 'off',
          addonBefore: (
            <Select
              value={phoneRegion}
              style={{ minWidth: 100 }}
              onChange={(value) => setPhoneRegion(value)}
              options={[
                {
                  value: '+86',
                  label: `+86 ${t('component.phone_area_code.china')}`
                }
              ]}
            />
          )
        }}
        rules={[
          {
            required: true,
            message: t('page.account.common.form.phone.rule.0')
          },
          {
            validator: async (_rule, value) => {
              if (!value) {
                return;
              }
              if (!phoneIsValidNumber(value, phoneRegion)) {
                throw new Error(t('page.account.common.form.phone.rule.1'));
              }
            },
            validateTrigger: ['onBlur']
          }
        ]}
        onGetCaptcha={async (mobile) => {
          try {
            await formRef.current?.validateFields(['password']);
          } catch {
            throw new Error(t('page.account.common.form.password.rule.0'));
          }
          try {
            const result = await prepareChangePhone({
              phone: `${phoneRegion}${mobile}`,
              phoneRegion,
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
        placeholder={t('page.account.common.form.code.placeholder')}
        label={t('page.account.common.form.code')}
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

export default ModifyPhone;
