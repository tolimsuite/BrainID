import { EyeInvisibleOutlined, EyeTwoTone, WarningOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import {
  ProCard,
  ProForm,
  ProFormDependency,
  ProFormDigit,
  ProFormRadio,
  ProFormSegmented,
  ProFormSwitch,
  ProFormText
} from '@ant-design/pro-components';
import { App, Form, Space, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import type { EmailProviderConfigResult, MailProviderSaveParam } from '@brainid/api-client';

import { useAdministratorPermission } from '@/components/administrator-permission';

import { Language, MailProvider as MailProviderEnum } from '../../constant';
import { disableMailProvider, getMailProviderConfig, saveMailProvider } from '../../service';

const layout = {
  labelCol: {
    xs: { span: 24 },
    sm: { span: 7 },
    md: { span: 6 }
  },
  wrapperCol: {
    xs: { span: 24 },
    sm: { span: 13 },
    md: { span: 14 }
  }
};

const tailFormItemLayout = {
  wrapperCol: {
    xs: { span: 24, offset: 0 },
    sm: { span: 17, offset: 7 },
    md: { span: 18, offset: 6 }
  }
};

interface MailProviderFormValues {
  provider?: string;
  smtpUrl?: string;
  port?: number;
  safetyType?: string;
  username?: string;
  secret?: string;
  language?: string;
}

function toFormValues(result: EmailProviderConfigResult): MailProviderFormValues {
  return {
    provider: result.provider,
    smtpUrl: result.smtpUrl,
    port: result.port,
    safetyType: result.safetyType,
    username: result.username,
    secret: result.secret,
    language: result.language ?? Language.ZH
  };
}

export interface MailProviderProps {
  visible: boolean;
}

export const MailProvider = ({ visible }: MailProviderProps): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm<MailProviderFormValues>();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('setting:manage');
  const [loading, setLoading] = useState(false);
  const [enabled, setEnabled] = useState(false);

  useEffect(() => {
    if (visible) {
      form.resetFields();
      setLoading(true);
      void getMailProviderConfig()
        .then((result) => {
          if (result?.enabled) {
            setEnabled(true);
            form.setFieldsValue(toFormValues(result));
          }
        })
        .catch(() => undefined)
        .finally(() => setLoading(false));
      return;
    }
    setEnabled(false);
  }, [visible, form]);

  const onProviderChange = async (value: string): Promise<void> => {
    setLoading(true);
    try {
      form.resetFields();
      form.setFieldsValue({ provider: value });
      const result = await getMailProviderConfig();
      if (result?.enabled && value === result.provider) {
        setEnabled(result.enabled);
        form.setFieldsValue(toFormValues(result));
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <Spin spinning={loading}>
      <ProCard
        title={t('pages.setting.message.mail_provider')}
        headerBordered
        variant="borderless"
        collapsed={!enabled}
        style={{ marginBottom: 24 }}
        extra={
          <ProFormSwitch
            labelAlign="right"
            noStyle
            fieldProps={{
              checked: enabled,
              disabled: !canManage,
              onChange: async (checked: boolean) => {
                if (!canManage) {
                  return;
                }
                if (!checked) {
                  modal.confirm({
                    title: t('app.warn'),
                    icon: <WarningOutlined />,
                    content: t('pages.setting.message.mail_provider.form.content'),
                    okText: t('app.confirm'),
                    okType: 'danger',
                    centered: true,
                    cancelText: t('app.cancel'),
                    onOk: async () => {
                      setLoading(true);
                      const { success } = await disableMailProvider().finally(() => {
                        setLoading(false);
                      });
                      if (success) {
                        setEnabled(checked);
                        message.success(t('app.operation_success'));
                        form.resetFields();
                      }
                    }
                  });
                  return;
                }
                setEnabled(checked);
              }
            }}
            label={t('pages.setting.message.mail_provider.form.label')}
          />
        }
      >
        <div style={{ maxWidth: 1000, margin: '0 auto' }}>
          <ProForm<MailProviderFormValues>
            form={form}
            scrollToFirstError
            initialValues={{
              safetyType: 'ssl',
              provider: MailProviderEnum.CUSTOMIZE,
              language: Language.ZH
            }}
            onReset={() => {
              form.resetFields();
            }}
            {...layout}
            layout="horizontal"
            labelAlign="right"
            readonly={!canManage}
            onValuesChange={(changed: Partial<MailProviderFormValues>) => {
              if (changed.provider) {
                void onProviderChange(changed.provider);
              }
            }}
            submitter={
              canManage
                ? {
                    render: (_props, dom) => (
                      <Form.Item {...tailFormItemLayout}>
                        <Space>{dom}</Space>
                      </Form.Item>
                    ),
                    submitButtonProps: {
                      style: { display: enabled ? 'inline' : 'none' }
                    },
                    resetButtonProps: {
                      style: { display: enabled ? 'inline' : 'none' }
                    }
                  }
                : false
            }
            onFinish={async (values) => {
              setLoading(true);
              try {
                const { success } = await saveMailProvider({
                  provider: values.provider as MailProviderSaveParam['provider'],
                  smtpUrl: values.smtpUrl,
                  port: values.port,
                  safetyType: values.safetyType as MailProviderSaveParam['safetyType'],
                  username: values.username,
                  secret: values.secret,
                  language: values.language as MailProviderSaveParam['language']
                });
                if (success) {
                  message.success(t('app.save_success'));
                }
              } finally {
                setLoading(false);
              }
              return false;
            }}
          >
            <ProFormSegmented
              name="provider"
              label={t('pages.setting.message.mail_provider.provider')}
              rules={[{ required: true }]}
              request={async () => [
                {
                  value: MailProviderEnum.CUSTOMIZE,
                  label: t('pages.setting.message.mail_provider.provider.customize')
                },
                {
                  value: MailProviderEnum.ALIYUN,
                  label: t('pages.setting.message.mail_provider.provider.aliyun')
                },
                {
                  value: MailProviderEnum.TENCENT,
                  label: t('pages.setting.message.mail_provider.provider.tencent')
                },
                {
                  value: MailProviderEnum.NET_EASE,
                  label: t('pages.setting.message.mail_provider.provider.net_ease')
                }
              ]}
            />
            <ProFormSegmented
              name="language"
              label={t('pages.setting.message.send_language')}
              rules={[{ required: true }]}
              fieldProps={{
                options: [
                  { value: Language.ZH, label: t('pages.setting.message.language.zh') },
                  { value: Language.EN, label: t('pages.setting.message.language.en') }
                ]
              }}
            />
            <ProFormDependency name={['provider']}>
              {({ provider }) => (
                <>
                  {provider === MailProviderEnum.CUSTOMIZE && (
                    <>
                      <ProFormText
                        name="smtpUrl"
                        label={t(
                          'pages.setting.message.mail_provider.provider.customize.smtp_url'
                        )}
                        placeholder={t(
                          'pages.setting.message.mail_provider.provider.customize.smtp_url.placeholder'
                        )}
                        rules={[
                          {
                            required: true,
                            message: t(
                              'pages.setting.message.mail_provider.provider.customize.smtp_url.placeholder'
                            )
                          }
                        ]}
                        fieldProps={{ autoComplete: 'off' }}
                      />
                      <ProFormDigit
                        label={t(
                          'pages.setting.message.mail_provider.provider.customize.port'
                        )}
                        name="port"
                        rules={[
                          {
                            required: true,
                            message: t(
                              'pages.setting.message.mail_provider.provider.customize.port_rule_0.placeholder'
                            )
                          }
                        ]}
                        fieldProps={{ autoComplete: 'off' }}
                        min={0}
                        placeholder={t(
                          'pages.setting.message.mail_provider.provider.customize.port_rule_0.placeholder'
                        )}
                      />
                      <ProFormRadio.Group
                        name="safetyType"
                        label={t(
                          'pages.setting.message.mail_provider.provider.customize.safety_type'
                        )}
                        rules={[{ required: true }]}
                        options={[
                          {
                            label: t(
                              'pages.setting.message.mail_provider.provider.customize.safety_type.none'
                            ),
                            value: 'none'
                          },
                          {
                            label: t(
                              'pages.setting.message.mail_provider.provider.customize.safety_type.ssl'
                            ),
                            value: 'ssl'
                          }
                        ]}
                      />
                    </>
                  )}
                  <ProFormText
                    name="username"
                    label={
                      provider === MailProviderEnum.CUSTOMIZE
                        ? t('pages.setting.message.mail_provider.provider.username')
                        : t('pages.setting.message.mail_provider.provider.sender_mailbox')
                    }
                    placeholder={
                      provider === MailProviderEnum.CUSTOMIZE
                        ? t('pages.setting.message.mail_provider.provider.username.placeholder')
                        : t(
                            'pages.setting.message.mail_provider.provider.sender_mailbox.placeholder'
                          )
                    }
                    rules={
                      provider === MailProviderEnum.CUSTOMIZE
                        ? [
                            {
                              required: true,
                              message: t(
                                'pages.setting.message.mail_provider.provider.username.placeholder'
                              )
                            }
                          ]
                        : [
                            {
                              required: true,
                              message: t(
                                'pages.setting.message.mail_provider.provider.sender_mailbox.placeholder'
                              )
                            },
                            {
                              type: 'email',
                              message: t(
                                'pages.setting.message.mail_provider.provider.sender_mailbox.rule.rule.0.message'
                              )
                            }
                          ]
                    }
                    fieldProps={{ autoComplete: 'off' }}
                  />
                </>
              )}
            </ProFormDependency>
            <ProFormText.Password
              name="secret"
              label={t('pages.setting.message.mail_provider.provider.secret')}
              rules={[
                {
                  required: true,
                  message: t('pages.setting.message.mail_provider.provider.secret.placeholder')
                }
              ]}
              placeholder={t('pages.setting.message.mail_provider.provider.secret.placeholder')}
              fieldProps={{
                autoComplete: 'new-password',
                iconRender: (value) => (value ? <EyeTwoTone /> : <EyeInvisibleOutlined />)
              }}
            />
          </ProForm>
        </div>
      </ProCard>
    </Spin>
  );
};

export default MailProvider;
