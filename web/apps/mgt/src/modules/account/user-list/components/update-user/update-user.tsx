import { useTranslation } from '@brainid/site-i18n/react';
import { FormPhoneAreaCodeSelect } from '@brainid/site-ui';
import type { UserResult, UserUpdateParam } from '@brainid/api-client';
import {
  ProFormDatePicker,
  ProFormDependency,
  ProFormText,
  ProFormTextArea
} from '@ant-design/pro-components';
import { App, Button, Drawer, Form, Space, Spin } from 'antd';
import type { RangePickerProps } from 'antd/es/date-picker';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';
import { createStyles } from 'antd-style';
import type { Dayjs } from 'dayjs';
import dayjs from 'dayjs';

import { useAdministratorPermission } from '@/components/administrator-permission';

import { USER_DRAWER_FORM_ITEM_LAYOUT } from '../../constant';
import { getUser, updateUser, userParamCheck } from '../../requests';
import {
  CustomFieldFormItems,
  customFieldsToFormValues,
  normalizeCustomFieldsForUpdate,
  useCustomFieldDefinitions
} from '@/components/custom-fields';
import { phoneIsValidNumber, phoneParseNumber } from '@/utils/validators';
import type { UpdateUserProps } from './data';

interface UpdateUserFormValues {
  id?: string;
  username?: string;
  fullName?: string;
  nickName?: string;
  phoneAreaCode?: string;
  phone?: string;
  email?: string;
  expireDate?: Dayjs;
  remark?: string;
  customFields?: Record<string, unknown>;
}

const useStyle = createStyles(({ css, prefixCls }) => {
  return {
    main: css({
      [`.${prefixCls}-form-item-control-input`]: {
        width: '100%'
      }
    })
  };
});

export const UpdateUser = ({
  visible,
  onCancel,
  onFinish,
  id,
  afterClose
}: UpdateUserProps): ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();
  const [form] = Form.useForm<UpdateUserFormValues>();
  const [submitLoading, setSubmitLoading] = useState(false);
  const [getUserLoading, setGetUserLoading] = useState(false);
  const [phoneChanged, setPhoneChanged] = useState(false);
  const [loadedUser, setLoadedUser] = useState<UserResult>();
  const { hasPermission } = useAdministratorPermission();
  const { definitions: customFieldDefinitions, loading: customFieldsLoading } =
    useCustomFieldDefinitions('USER', true, hasPermission('account:custom_field:view'));
  const { styles } = useStyle();

  const disabledDate: RangePickerProps['disabledDate'] = (current) =>
    Boolean(current && current < dayjs().endOf('day'));

  const validatePhoneOrEmail = (): Promise<void> => {
    if (form.getFieldValue('phone') || form.getFieldValue('email')) {
      return Promise.resolve();
    }
    return Promise.reject(new Error(t('pages.account.user_list.user.form.email.extra')));
  };

  useEffect(() => {
    if (visible && id) {
      setGetUserLoading(true);
      setLoadedUser(undefined);
      void getUser(id)
        .then((result) => {
          if (result) {
            setLoadedUser(result);
            form.setFieldsValue({
              id: result.id,
              username: result.username,
              fullName: result.fullName,
              nickName: result.nickName,
              email: result.email,
              remark: result.remark,
              expireDate: result.expireDate ? dayjs(result.expireDate) : undefined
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
          setGetUserLoading(false);
        });
    }
  }, [visible, id, form]);

  useEffect(() => {
    if (!visible || !loadedUser) {
      return;
    }
    form.setFieldsValue({
      customFields: customFieldsToFormValues(loadedUser.customFields, customFieldDefinitions)
    });
  }, [visible, loadedUser, customFieldDefinitions, form]);

  const cancel = (): void => {
    if (onCancel) {
      onCancel();
    }
    setSubmitLoading(false);
    setLoadedUser(undefined);
    form.resetFields();
  };

  return (
    <Drawer
      width={530}
      open={visible}
      onClose={cancel}
      footer={
        <Space style={{ float: 'right' }}>
          <Button type="default" onClick={cancel}>
            {t('pages.account.user_list.common.cancel')}
          </Button>
          <Button
            loading={submitLoading}
            type="primary"
            onClick={async () => {
              setSubmitLoading(true);
              try {
                await form.validateFields();
              } catch {
                setSubmitLoading(false);
                return;
              }
              const values = form.getFieldsValue();
              const params: UserUpdateParam = {
                id: values.id as string,
                fullName: values.fullName as string,
                nickName: values.nickName,
                phone: values.phone
                  ? `${values.phoneAreaCode ?? '+86'}${values.phone}`
                  : undefined,
                email: values.email,
                expireDate: values.expireDate
                  ? values.expireDate.format('YYYY-MM-DD')
                  : undefined,
                remark: values.remark,
                customFields: normalizeCustomFieldsForUpdate(
                  values.customFields,
                  loadedUser?.customFields,
                  customFieldDefinitions
                )
              };
              try {
                const { success } = await updateUser(params);
                if (success) {
                  message.success(t('app.operation_success'));
                  onFinish(success);
                } else {
                  message.error(t('app.operation_failed'));
                }
              } catch {
                message.error(t('app.operation_failed'));
              } finally {
                setSubmitLoading(false);
              }
            }}
          >
            {t('pages.account.user_list.common.save')}
          </Button>
        </Space>
      }
      destroyOnHidden
      afterOpenChange={(open) => {
        if (!open) {
          afterClose();
        }
      }}
    >
      <Spin spinning={submitLoading || getUserLoading || customFieldsLoading}>
        <Form
          labelAlign="right"
          layout="horizontal"
          {...USER_DRAWER_FORM_ITEM_LAYOUT}
          form={form}
          className={styles.main}
          preserve={false}
        >
          <ProFormText name="id" hidden />
          <ProFormText
            label={t('pages.account.user_list.user.form.username')}
            name="username"
            readonly
          />
          <ProFormText
            name="fullName"
            label={t('pages.account.user_list.user.form.full_name')}
            placeholder={t('pages.account.user_list.user.form.full_name.placeholder')}
            rules={[
              {
                required: true,
                message: t('pages.account.user_list.user.form.full_name.rule.0.message')
              }
            ]}
            fieldProps={{ autoComplete: 'off' }}
          />
          <ProFormText
            name="nickName"
            label={t('pages.account.user_list.user.form.nick_name')}
            placeholder={t('pages.account.user_list.user.form.nick_name.placeholder')}
            fieldProps={{ autoComplete: 'off' }}
          />
          <ProFormDependency name={['phoneAreaCode', 'id']}>
            {({ phoneAreaCode, id: userId }) => (
              <ProFormText
                name="phone"
                placeholder={t('pages.account.user_list.user.form.phone.placeholder')}
                label={t('pages.account.user_list.user.form.phone')}
                extra={t('pages.account.user_list.user.form.phone.extra')}
                validateFirst
                rules={[
                  {
                    pattern: /^[0-9]*$/,
                    message: t('pages.account.user_list.user.form.phone.rule.0.message')
                  },
                  {
                    validator: async (_rule, value: string) => {
                      if (!value || !phoneChanged) {
                        return Promise.resolve();
                      }
                      setSubmitLoading(true);
                      try {
                        const isValidNumber = phoneIsValidNumber(
                          value,
                          phoneAreaCode ?? '+86'
                        );
                        if (!isValidNumber) {
                          return Promise.reject(
                            new Error(t('pages.account.user_list.user.form.phone.rule.0.message'))
                          );
                        }
                        const { success, result } = await userParamCheck(
                          'PHONE',
                          `${phoneAreaCode ?? '+86'}${value}`,
                          userId as string | undefined
                        );
                        if (!success) {
                          return Promise.reject(new Error(t('app.operation_failed')));
                        }
                        if (!result) {
                          return Promise.reject(
                            new Error(t('pages.account.user_list.user.form.phone.rule.1.message'))
                          );
                        }
                        return Promise.resolve();
                      } finally {
                        setSubmitLoading(false);
                      }
                    },
                    validateTrigger: ['onBlur']
                  },
                  {
                    validateTrigger: ['onBlur'],
                    validator: validatePhoneOrEmail
                  }
                ]}
                addonWarpStyle={{ flexWrap: 'nowrap' }}
                addonBefore={<FormPhoneAreaCodeSelect name="phoneAreaCode" showSearch noStyle />}
                fieldProps={{
                  autoComplete: 'off',
                  onChange: () => {
                    setPhoneChanged(true);
                  }
                }}
              />
            )}
          </ProFormDependency>
          <ProFormText
            name="email"
            label={t('pages.account.user_list.user.form.email')}
            placeholder={t('pages.account.user_list.user.form.email.placeholder')}
            rules={[
              {
                type: 'email',
                message: t('pages.account.user_list.user.form.email.rule.1.message')
              },
              {
                validator: async (_rule, value: string) => {
                  if (!value) {
                    return Promise.resolve();
                  }
                  setSubmitLoading(true);
                  try {
                    const { success, result } = await userParamCheck(
                      'EMAIL',
                      value,
                      form.getFieldValue('id') as string | undefined
                    );
                    if (success && !result) {
                      return Promise.reject(
                        new Error(t('pages.account.user_list.user.form.email.rule.2.message'))
                      );
                    }
                    return Promise.resolve();
                  } finally {
                    setSubmitLoading(false);
                  }
                },
                validateTrigger: ['onBlur']
              },
              {
                validator: validatePhoneOrEmail,
                validateTrigger: ['onBlur']
              }
            ]}
            fieldProps={{ autoComplete: 'off' }}
            extra={t('pages.account.user_list.user.form.email.extra')}
          />
          <ProFormDatePicker
            name="expireDate"
            label={t('pages.account.user_list.user.form.expire_time')}
            placeholder={t('pages.account.user_list.user.form.expire_time')}
            fieldProps={{ disabledDate }}
            extra={t('pages.account.user_list.user.form.expire_time.extra')}
          />
          <ProFormTextArea
            name="remark"
            label={t('pages.account.user_list.user.form.remark')}
            extra={t('pages.account.user_list.user.form.remark.extra')}
            fieldProps={{
              placeholder: t('pages.account.user_list.user.form.remark'),
              rows: 2,
              maxLength: 20,
              autoComplete: 'off',
              showCount: true
            }}
          />
          <CustomFieldFormItems definitions={customFieldDefinitions} scope="USER" />
        </Form>
      </Spin>
    </Drawer>
  );
};

export default UpdateUser;
