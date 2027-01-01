import { useTranslation } from '@brainid/site-i18n/react';
import { FormPhoneAreaCodeSelect } from '@brainid/site-ui';
import type { UserCreateParam } from '@brainid/api-client';
import {
  ProFormCheckbox,
  ProFormDatePicker,
  ProFormDependency,
  ProFormSwitch,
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
import { createUser, passwordGenerate, userParamCheck } from '../../requests';
import {
  CustomFieldFormItems,
  normalizeCustomFieldsForSubmit,
  useCustomFieldDefinitions
} from '@/components/custom-fields';
import { phoneIsValidNumber } from '@/utils/validators';
import type { CreateUserProps } from './data';

interface CreateUserFormValues {
  organizationId?: string;
  organizationName?: string;
  username?: string;
  fullName?: string;
  nickName?: string;
  password?: string;
  phoneAreaCode?: string;
  phone?: string;
  email?: string;
  expireDate?: Dayjs;
  remark?: string;
  customFields?: Record<string, unknown>;
  passwordInitializeConfig?: {
    enableNotice?: boolean;
    noticeChannels?: ('mail' | 'sms')[];
  };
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

export const CreateUser = ({
  visible,
  onCancel,
  organization,
  onFinish
}: CreateUserProps): ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();
  const [form] = Form.useForm<CreateUserFormValues>();
  const [submitLoading, setSubmitLoading] = useState(false);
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
    return Promise.reject(
      new Error(t('pages.account.user_list.user.from.phone_email.required.message'))
    );
  };

  useEffect(() => {
    if (visible) {
      form.setFieldsValue({
        organizationName: organization?.name,
        organizationId: organization?.id
      });
    }
  }, [visible, organization, form]);

  const submit = async (continued: boolean): Promise<void> => {
    setSubmitLoading(true);
    try {
      await form.validateFields();
    } catch {
      setSubmitLoading(false);
      return;
    }
    const values = form.getFieldsValue();
    const params: UserCreateParam = {
      organizationId: values.organizationId as string,
      username: values.username as string,
      fullName: values.fullName as string,
      nickName: values.nickName,
      password: values.password as string,
      phone: values.phone ? `${values.phoneAreaCode ?? '+86'}${values.phone}` : undefined,
      email: values.email,
      expireDate: values.expireDate ? values.expireDate.format('YYYY-MM-DD') : undefined,
      remark: values.remark,
      customFields: normalizeCustomFieldsForSubmit(values.customFields, customFieldDefinitions),
      passwordInitializeConfig: values.passwordInitializeConfig
    };
    try {
      const { success } = await createUser(params);
      if (success) {
        message.success(t('app.operation_success'));
        form.resetFields();
        form.setFieldsValue({
          organizationName: organization?.name,
          organizationId: organization?.id
        });
        onFinish(success, continued);
      } else {
        message.error(t('app.operation_failed'));
      }
    } catch {
      message.error(t('app.operation_failed'));
    } finally {
      setSubmitLoading(false);
    }
  };

  const cancel = (): void => {
    if (onCancel) {
      onCancel();
    }
    setSubmitLoading(false);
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
          <Button loading={submitLoading} onClick={() => void submit(true)}>
            {t('app.save_continue')}
          </Button>
          <Button loading={submitLoading} type="primary" onClick={() => void submit(false)}>
            {t('pages.account.user_list.common.save')}
          </Button>
        </Space>
      }
      destroyOnHidden
    >
      <Spin spinning={submitLoading || customFieldsLoading}>
        <Form
          labelAlign="right"
          layout="horizontal"
          {...USER_DRAWER_FORM_ITEM_LAYOUT}
          form={form}
          className={styles.main}
        >
          <ProFormText name="organizationId" hidden />
          <ProFormText
            label={t('pages.account.user_list.user.form.organization_name')}
            name="organizationName"
            readonly
          />
          <ProFormText
            name="username"
            label={t('pages.account.user_list.user.form.username')}
            placeholder={t('pages.account.user_list.user.form.username.placeholder')}
            rules={[
              {
                required: true,
                message: t('pages.account.user_list.user.form.username.rule.0.message')
              },
              {
                pattern: /^[a-zA-Z0-9\-_]{4,}$/,
                message: t('pages.account.user_list.user.form.username.rule.1.message')
              },
              {
                validator: async (_rule, value: string) => {
                  if (!value) {
                    return Promise.resolve();
                  }
                  const { success, result } = await userParamCheck('USERNAME', value);
                  if (!success) {
                    return Promise.reject(new Error(t('app.operation_failed')));
                  }
                  if (!result) {
                    return Promise.reject(
                      new Error(t('pages.account.user_list.user.form.username.rule.2.message'))
                    );
                  }
                  return Promise.resolve();
                },
                validateTrigger: ['onBlur']
              }
            ]}
            fieldProps={{ autoComplete: 'off' }}
            extra={t('pages.account.user_list.user.form.username.extra')}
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
          <ProFormText.Password
            name="password"
            label={t('pages.account.user_list.user.form.password')}
            placeholder={t('pages.account.user_list.user.form.password.placeholder')}
            fieldProps={{ autoComplete: 'new-password' }}
            rules={[
              {
                required: true,
                message: t('pages.account.user_list.user.form.password.rule.0.message')
              }
            ]}
            addonWarpStyle={{ flexWrap: 'nowrap' }}
            addonAfter={
              <Button
                onClick={async () => {
                  const { success, result } = await passwordGenerate();
                  if (success) {
                    form.setFieldValue('password', result);
                  }
                }}
              >
                {t('pages.account.user_list.user.form.password.addon_after.button')}
              </Button>
            }
          />
          <ProFormSwitch
            name={['passwordInitializeConfig', 'enableNotice']}
            label={t('pages.account.user_list.user.common.form.enable_notice')}
            extra={t('pages.account.user_list.user.common.form.enable_notice.extra')}
          />
          <ProFormDependency name={['passwordInitializeConfig', 'enableNotice']}>
            {({ passwordInitializeConfig }) =>
              passwordInitializeConfig?.enableNotice ? (
                <ProFormCheckbox.Group
                  labelCol={{ offset: 4 }}
                  initialValue={['mail']}
                  name={['passwordInitializeConfig', 'noticeChannels']}
                  label={t('pages.account.user_list.user.common.form.notice_channels')}
                  fieldProps={{
                    onChange: (checkedValue: unknown) => {
                      if (
                        Array.isArray(checkedValue) &&
                        checkedValue.length === 0
                      ) {
                        form.setFieldValue(['passwordInitializeConfig', 'enableNotice'], false);
                        return;
                      }
                      form.setFieldValue(['passwordInitializeConfig', 'enableNotice'], true);
                    }
                  }}
                  options={[
                    {
                      label: t('pages.account.user_list.user.common.form.notice_channels.options.0'),
                      value: 'mail'
                    },
                    {
                      label: t('pages.account.user_list.user.common.form.notice_channels.options.1'),
                      value: 'sms'
                    }
                  ]}
                />
              ) : null
            }
          </ProFormDependency>
          <ProFormDependency name={['phoneAreaCode', 'id']}>
            {({ phoneAreaCode }) => (
              <ProFormText
                name="phone"
                label={t('pages.account.user_list.user.form.phone')}
                extra={t('pages.account.user_list.user.form.phone.extra')}
                placeholder={t('pages.account.user_list.user.form.phone.placeholder')}
                fieldProps={{ autoComplete: 'off' }}
                validateFirst
                rules={[
                  {
                    pattern: /^[0-9]*$/,
                    message: t('pages.account.user_list.user.form.phone.rule.0.message')
                  },
                  {
                    validator: async (_rule, value: string) => {
                      if (!value) {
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
                          `${phoneAreaCode ?? '+86'}${value}`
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
              />
            )}
          </ProFormDependency>
          <ProFormText
            name="email"
            label={t('pages.account.user_list.user.form.email')}
            placeholder={t('pages.account.user_list.user.form.email.placeholder')}
            validateFirst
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
                    const { success, result } = await userParamCheck('EMAIL', value);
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
                validateTrigger: ['onBlur'],
                validator: validatePhoneOrEmail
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

export default CreateUser;
