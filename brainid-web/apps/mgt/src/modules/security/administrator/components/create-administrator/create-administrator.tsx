import { useTranslation } from '@brainid/site-i18n/react';
import { FormPhoneAreaCodeSelect } from '@brainid/site-ui';
import {
  ModalForm,
  ProFormDependency,
  ProFormText,
  ProFormTextArea
} from '@ant-design/pro-components';
import { Form, Spin } from 'antd';
import { useState } from 'react';
import type { ReactElement } from 'react';

import { ParamCheckType } from '@/constant';
import { phoneIsValidNumber } from '@/utils/validators';

import type { AdministratorCreateValues } from '../../data';
import { administratorParamCheck } from '../../service';
import { useStyles } from '../../style';

interface CreateAdministratorFormValues {
  username?: string;
  password?: string;
  phoneAreaCode?: string;
  phone?: string;
  email?: string;
  remark?: string;
}

export interface CreateAdministratorProps {
  open: boolean;
  onCancel: () => void;
  onFinish: (values: AdministratorCreateValues) => Promise<boolean | void>;
}

export const CreateAdministrator = ({
  open,
  onCancel,
  onFinish
}: CreateAdministratorProps): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm<CreateAdministratorFormValues>();
  const [submitLoading, setSubmitLoading] = useState(false);
  const { styles } = useStyles();

  const validatePhoneOrEmail = (): Promise<void> => {
    if (form.getFieldValue('phone') || form.getFieldValue('email')) {
      return Promise.resolve();
    }
    return Promise.reject(
      new Error(t('pages.setting.administrator.modal.from.phone_email.required.message'))
    );
  };

  return (
    <ModalForm<CreateAdministratorFormValues>
      open={open}
      title={t('pages.setting.administrator.add_administrator')}
      width="500px"
      layout="horizontal"
      labelAlign="right"
      labelCol={{ span: 4 }}
      wrapperCol={{ span: 20 }}
      className={styles.main}
      form={form}
      autoFocusFirstInput
      modalProps={{
        maskClosable: true,
        destroyOnHidden: true,
        onCancel: () => {
          setSubmitLoading(false);
          onCancel();
        }
      }}
      onFinish={async (values) => {
        setSubmitLoading(true);
        try {
          const params: AdministratorCreateValues = {
            username: values.username as string,
            password: values.password as string,
            phone: values.phone ? `${values.phoneAreaCode ?? '+86'}${values.phone}` : undefined,
            email: values.email,
            remark: values.remark
          };
          const result = await onFinish(params);
          return Boolean(result);
        } finally {
          setSubmitLoading(false);
        }
      }}
    >
      <Spin spinning={submitLoading}>
        <ProFormText
          name="username"
          label={t('pages.setting.administrator.modal.from.username')}
          placeholder={t('pages.setting.administrator.modal.from.username.placeholder')}
          rules={[
            {
              required: true,
              message: t('pages.setting.administrator.modal.from.username.rule.0.message')
            },
            {
              pattern: /^[a-zA-Z0-9\-_]{4,}$/,
              message: t('pages.setting.administrator.modal.from.username.rule.1.message')
            },
            {
              validator: async (_rule, value: string) => {
                if (!value) {
                  return;
                }
                setSubmitLoading(true);
                const { success, result } = await administratorParamCheck(
                  ParamCheckType.USERNAME,
                  value
                ).finally(() => {
                  setSubmitLoading(false);
                });
                if (!success) {
                  throw new Error();
                }
                if (!result) {
                  throw new Error(
                    t('pages.setting.administrator.modal.from.username.rule.2.message')
                  );
                }
              },
              validateTrigger: ['onBlur']
            }
          ]}
          extra={t('pages.setting.administrator.modal.from.username.extra')}
        />
        <ProFormText.Password
          name="password"
          label={t('pages.setting.administrator.modal.from.password')}
          placeholder={t('pages.setting.administrator.modal.from.password.placeholder')}
          fieldProps={{ autoComplete: 'new-password' }}
          rules={[
            {
              required: true,
              message: t('pages.setting.administrator.modal.from.password.rule.0.message')
            }
          ]}
        />
        <ProFormDependency name={['phoneAreaCode']}>
          {({ phoneAreaCode }) => (
            <ProFormText
              name="phone"
              label={t('pages.setting.administrator.modal.from.phone')}
              placeholder={t('pages.setting.administrator.modal.from.phone.placeholder')}
              validateFirst
              rules={[
                {
                  pattern: /^[0-9]*$/,
                  message: t('pages.setting.administrator.modal.from.phone.rule.0.message')
                },
                {
                  validator: validatePhoneOrEmail,
                  validateTrigger: ['onBlur']
                },
                {
                  validator: async (_rule, value: string) => {
                    if (!value) {
                      return;
                    }
                    setSubmitLoading(true);
                    const isValidNumber = phoneIsValidNumber(
                      value,
                      (phoneAreaCode as string | undefined) ?? '+86'
                    );
                    if (!isValidNumber) {
                      setSubmitLoading(false);
                      throw new Error(
                        t('pages.setting.administrator.modal.from.phone.rule.0.message')
                      );
                    }
                    const { success, result } = await administratorParamCheck(
                      ParamCheckType.PHONE,
                      `${phoneAreaCode}${value}`
                    ).finally(() => {
                      setSubmitLoading(false);
                    });
                    if (!success) {
                      throw new Error();
                    }
                    if (!result) {
                      throw new Error(
                        t('pages.setting.administrator.modal.from.phone.rule.1.message')
                      );
                    }
                  },
                  validateTrigger: ['onBlur']
                }
              ]}
              addonWarpStyle={{ flexWrap: 'nowrap' }}
              addonBefore={
                <FormPhoneAreaCodeSelect
                  name="phoneAreaCode"
                  showSearch
                  noStyle
                  allowClear={false}
                  style={{ maxWidth: '200px' }}
                  fieldProps={{ placement: 'bottomLeft' }}
                />
              }
              fieldProps={{ autoComplete: 'off' }}
              extra={t('pages.setting.administrator.modal.from.phone.extra')}
            />
          )}
        </ProFormDependency>
        <ProFormText
          name="email"
          label={t('pages.setting.administrator.modal.from.email')}
          placeholder={t('pages.setting.administrator.modal.from.email.placeholder')}
          validateFirst
          rules={[
            {
              validator: validatePhoneOrEmail,
              validateTrigger: ['onBlur']
            },
            {
              type: 'email',
              message: t('pages.setting.administrator.modal.from.email.rule.0.message')
            },
            {
              validator: async (_rule, value: string) => {
                if (!value) {
                  return;
                }
                setSubmitLoading(true);
                const { success, result } = await administratorParamCheck(
                  ParamCheckType.EMAIL,
                  value
                ).finally(() => {
                  setSubmitLoading(false);
                });
                if (!success) {
                  throw new Error();
                }
                if (!result) {
                  throw new Error(
                    t('pages.setting.administrator.modal.from.email.rule.1.message')
                  );
                }
              },
              validateTrigger: ['onBlur']
            }
          ]}
          extra={t('pages.setting.administrator.modal.from.email.extra')}
        />
        <ProFormTextArea
          name="remark"
          fieldProps={{ rows: 2 }}
          placeholder={t('pages.setting.administrator.modal.from.remark.placeholder')}
          label={t('pages.setting.administrator.modal.from.remark')}
        />
      </Spin>
    </ModalForm>
  );
};

export default CreateAdministrator;
