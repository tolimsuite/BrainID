import { CopyOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Alert } from '@brainid/site-ui';
import { copyText } from '@brainid/site-utils';
import {
  ModalForm,
  ProFormCheckbox,
  ProFormDependency,
  ProFormSwitch,
  ProFormText
} from '@ant-design/pro-components';
import { App, Button, Form, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';
import { createStyles } from 'antd-style';

import { passwordGenerate, userResetPassword } from '../../requests';
import type { PasswordResetConfig } from '../../requests';

interface ResetPasswordFormValues {
  id?: string;
  password?: string;
  passwordResetConfig?: PasswordResetConfig;
}

const useStyles = createStyles(({ css, prefixCls }) => {
  return css`
    .${prefixCls}-form-item-control-input {
      width: 100%;
    }

    .notice-channel {
      .${prefixCls}-form-item {
        margin-bottom: 0;
      }

      & + a {
        display: block;
        margin-top: 24px;
      }

      &-alert {
        .${prefixCls}-alert-content .${prefixCls}-alert-message .${prefixCls}-form-item {
          margin-bottom: 0;
        }
      }
    }
  `;
});

export interface ResetPasswordModelProps {
  id: string;
  visible: boolean;
  afterClose: () => void;
  onCancel?: () => void;
}

export const ResetPasswordModel = ({
  visible,
  onCancel,
  id,
  afterClose
}: ResetPasswordModelProps): ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();
  const [form] = Form.useForm<ResetPasswordFormValues>();
  const [loading, setLoading] = useState(false);
  const { styles } = useStyles();

  useEffect(() => {
    if (visible) {
      form.setFieldValue('id', id);
    }
  }, [visible, id, form]);

  return (
    <ModalForm<ResetPasswordFormValues>
      title={t('pages.account.user_list.user.form.reset_password_model')}
      width={460}
      form={form}
      labelAlign="right"
      preserve={false}
      layout="vertical"
      autoFocusFirstInput
      className={styles}
      open={visible}
      modalProps={{
        destroyOnHidden: true,
        onCancel,
        afterClose: () => {
          if (afterClose) {
            afterClose();
          }
        }
      }}
      onFinish={async (formData) => {
        if (!formData.password) {
          return false;
        }
        setLoading(true);
        try {
          const { success } = await userResetPassword({
            id: formData.id ?? id,
            password: formData.password,
            passwordResetConfig: formData.passwordResetConfig
          });
          if (success) {
            message.success(t('app.operation_success'));
            onCancel?.();
          } else {
            message.error(t('app.operation_failed'));
          }
        } catch {
          message.error(t('app.operation_failed'));
        } finally {
          setLoading(false);
        }
        return false;
      }}
    >
      <Spin spinning={loading}>
        <ProFormText name="id" hidden />
        <ProFormText.Password
          name="password"
          label={t('pages.account.user_list.user.form.reset_password_model.password')}
          placeholder={t(
            'pages.account.user_list.user.form.reset_password_model.password.placeholder'
          )}
          fieldProps={{ autoComplete: 'off' }}
          rules={[
            {
              required: true,
              message: t('pages.account.user_list.user.form.reset_password_model.password.rules.0')
            }
          ]}
          addonWarpStyle={{ flexWrap: 'nowrap' }}
          addonAfter={
            <Button
              onClick={async () => {
                setLoading(true);
                const { success, result } = await passwordGenerate();
                setLoading(false);
                if (success) {
                  form.setFieldValue('password', result);
                }
              }}
            >
              {t(
                'pages.account.user_list.user.form.reset_password_model.password.addon_after.button'
              )}
            </Button>
          }
        />
        <div className="notice-channel">
          <ProFormSwitch
            name={['passwordResetConfig', 'enableNotice']}
            label={t('pages.account.user_list.user.common.form.enable_notice')}
            extra={t('pages.account.user_list.user.common.form.enable_notice.extra')}
          />
        </div>
        <ProFormDependency name={['passwordResetConfig', 'enableNotice']}>
          {({ passwordResetConfig }) =>
            passwordResetConfig?.enableNotice ? (
              <>
                <Alert
                  className="notice-channel-alert"
                  type="grey"
                  message={
                    <ProFormCheckbox.Group
                      labelCol={{ offset: 4 }}
                      initialValue={['mail']}
                      name={['passwordResetConfig', 'noticeChannels']}
                      label={t('pages.account.user_list.user.common.form.notice_channels')}
                      fieldProps={{
                        onChange: (checkedValue: unknown) => {
                          if (Array.isArray(checkedValue) && checkedValue.length === 0) {
                            form.setFieldValue(
                              ['passwordResetConfig', 'enableNotice'],
                              false
                            );
                            return;
                          }
                          form.setFieldValue(['passwordResetConfig', 'enableNotice'], true);
                        }
                      }}
                      options={[
                        {
                          label: t(
                            'pages.account.user_list.user.common.form.notice_channels.options.0'
                          ),
                          value: 'mail'
                        },
                        {
                          label: t(
                            'pages.account.user_list.user.common.form.notice_channels.options.1'
                          ),
                          value: 'sms'
                        }
                      ]}
                    />
                  }
                />
                <br />
              </>
            ) : null
          }
        </ProFormDependency>
        <a
          onClick={async () => {
            const password = form.getFieldValue('password');
            const success = await copyText(
              t('pages.account.user_list.user.form.reset_password_model.copy_content', {
                password: password || ''
              })
            );
            if (success) {
              message.success(t('app.operation_success'));
            }
          }}
         href="#" onClickCapture={(event) => event.preventDefault()}>
          <CopyOutlined />
          {t('pages.account.user_list.user.form.reset_password_model.copy_outlined')}
        </a>
      </Spin>
    </ModalForm>
  );
};

export default ResetPasswordModel;
