import { useTranslation } from '@brainid/site-i18n/react';
import { FormPhoneAreaCodeSelect } from '@brainid/site-ui';
import {
  ModalForm,
  ProFormDependency,
  ProFormText,
  ProFormTextArea
} from '@ant-design/pro-components';
import { Form, Skeleton, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { ParamCheckType } from '@/constant';
import { phoneIsValidNumber, phoneParseNumber } from '@/utils/validators';

import type { AdministratorUpdateValues } from '../../data';
import { administratorParamCheck, getAdministrator } from '../../service';
import { useStyles } from '../../style';

interface UpdateAdministratorFormValues {
  id?: string;
  username?: string;
  fullName?: string;
  phoneAreaCode?: string;
  phone?: string;
  email?: string;
  remark?: string;
}

export interface UpdateAdministratorProps {
  id: string;
  open: boolean;
  onCancel: () => void;
  onFinish: (values: AdministratorUpdateValues) => Promise<boolean | void>;
}

export const UpdateAdministrator = ({
  id,
  open,
  onCancel,
  onFinish
}: UpdateAdministratorProps): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm<UpdateAdministratorFormValues>();
  const [loading, setLoading] = useState(false);
  const [updateLoading, setUpdateLoading] = useState(false);
  const [phoneChanged, setPhoneChanged] = useState(false);
  const { styles } = useStyles();

  const validatePhoneOrEmail = (): Promise<void> => {
    if (form.getFieldValue('phone') || form.getFieldValue('email')) {
      return Promise.resolve();
    }
    return Promise.reject(
      new Error(t('pages.setting.administrator.modal.from.phone_email.required.message'))
    );
  };

  useEffect(() => {
    if (open && id) {
      form.resetFields();
      setPhoneChanged(false);
      setLoading(true);
      void getAdministrator(id)
        .then((result) => {
          if (result) {
            form.setFieldsValue({
              id: result.id,
              username: result.username,
              fullName: result.fullName,
              email: result.email,
              remark: result.remark
            });
            if (result.phone) {
              const phoneNumber = phoneParseNumber(result.phone);
              form.setFieldsValue({
                phoneAreaCode: `+${phoneNumber.getCountryCode()}`,
                phone: String(phoneNumber.getNationalNumber())
              });
            }
          }
        })
        .catch(() => undefined)
        .finally(() => {
          setLoading(false);
        });
    }
  }, [open, id, form]);

  return (
    <ModalForm<UpdateAdministratorFormValues>
      open={open}
      title={t('pages.setting.administrator.edit_administrator')}
      width="500px"
      layout="horizontal"
      labelAlign="right"
      labelCol={{ span: 4 }}
      wrapperCol={{ span: 20 }}
      className={styles.main}
      form={form}
      autoFocusFirstInput
      modalProps={{
        destroyOnHidden: true,
        onCancel: () => {
          setUpdateLoading(false);
          onCancel();
        }
      }}
      onFinish={async (values) => {
        setUpdateLoading(true);
        try {
          const params: AdministratorUpdateValues = {
            id: values.id as string,
            fullName: values.fullName,
            phone: values.phone ? `${values.phoneAreaCode ?? '+86'}${values.phone}` : '',
            email: values.email,
            remark: values.remark
          };
          const result = await onFinish(params);
          return Boolean(result);
        } finally {
          setUpdateLoading(false);
        }
      }}
    >
      <Skeleton loading={loading} active>
        <Spin spinning={updateLoading}>
          <ProFormText name="id" hidden />
          <ProFormText
            name="username"
            label={t('pages.setting.administrator.modal.from.username')}
            placeholder={t('pages.setting.administrator.modal.from.username.placeholder')}
            readonly
          />
          <ProFormText
            name="fullName"
            label={t('pages.setting.administrator.modal.from.full_name')}
            placeholder={t('pages.setting.administrator.modal.from.full_name.placeholder')}
          />
          <ProFormDependency name={['phoneAreaCode', 'id']}>
            {({ phoneAreaCode }) => (
              <ProFormText
                name="phone"
                label={t('pages.setting.administrator.modal.from.phone')}
                placeholder={t('pages.setting.administrator.modal.from.phone.placeholder')}
                validateFirst
                rules={[
                  {
                    pattern: /^[0-9]*$/,
                    message: t('pages.account.user_list.user.form.phone.rule.0.message')
                  },
                  {
                    validator: validatePhoneOrEmail,
                    validateTrigger: ['onBlur']
                  },
                  {
                    validator: async (_rule, value: string) => {
                      if (!value || !phoneChanged) {
                        return;
                      }
                      setUpdateLoading(true);
                      const isValidNumber = phoneIsValidNumber(
                        value,
                        (phoneAreaCode as string | undefined) ?? '+86'
                      );
                      if (!isValidNumber) {
                        setUpdateLoading(false);
                        throw new Error(
                          t('pages.setting.administrator.modal.from.phone.rule.0.message')
                        );
                      }
                      const { success, result } = await administratorParamCheck(
                        ParamCheckType.PHONE,
                        `${phoneAreaCode}${value}`,
                        id
                      ).finally(() => {
                        setUpdateLoading(false);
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
                fieldProps={{
                  autoComplete: 'off',
                  onChange: () => {
                    setPhoneChanged(true);
                  }
                }}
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
                  const { success, result } = await administratorParamCheck(
                    ParamCheckType.EMAIL,
                    value,
                    id
                  );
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
      </Skeleton>
    </ModalForm>
  );
};

export default UpdateAdministrator;
