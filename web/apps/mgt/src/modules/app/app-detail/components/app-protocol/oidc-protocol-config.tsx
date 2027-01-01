import { DeleteOutlined, PlusOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Alert } from '@brainid/site-ui';
import { omit } from '@brainid/site-utils';
import {
  FooterToolbar,
  ProCard,
  ProForm,
  ProFormCheckbox,
  ProFormDependency,
  ProFormDigit,
  ProFormItem,
  ProFormSelect,
  ProFormSwitch,
  ProFormText
} from '@ant-design/pro-components';
import { App, Button, Form, Input, Spin, theme } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import type { GetApp } from '../../data';
import { getAppConfig, saveAppConfig } from '../../service';
import OidcConfigAbout from './oidc-config-about';

const layout = {
  labelCol: { span: 6 },
  wrapperCol: { span: 14 }
};
const formItemLayoutWithOutLabel = {
  wrapperCol: { span: 14, offset: 6 }
};

export interface OidcProtocolConfigProps {
  app: GetApp;
}

export const OidcProtocolConfig = ({ app }: OidcProtocolConfigProps): ReactElement => {
  const t = useTranslation();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('app:manage');
  const { token } = theme.useToken();
  const { message } = App.useApp();
  const { id, template } = app;
  const [form] = Form.useForm();
  const [protocolEndpoint, setProtocolEndpoint] = useState<Record<string, string>>({});
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    setLoading(true);
    void getAppConfig(id)
      .then((result) => {
        if (!active || !result) {
          return;
        }
        form.setFieldsValue({
          ...omit(result, 'protocolEndpoint'),
          appId: id
        });
        setProtocolEndpoint((result.protocolEndpoint ?? {}) as Record<string, string>);
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };

  }, [id, form]);

  return (
    <Spin spinning={loading}>
      <ProCard>
        <Alert
          showIcon
          banner
          type="grey"
          message={
            <span>
              {t('app.issue')}
              {t('app.disposition')} {t('pages.app.config.detail.protocol_config.oidc')}。
            </span>
          }
        />
      </ProCard>
      <br />
      <ProForm
        readonly={!canManage}
        requiredMark
        layout="horizontal"
        labelAlign="right"
        {...layout}
        form={form}
        scrollToFirstError
        onFinish={async (values) => {
          setLoading(true);
          const { success } = await saveAppConfig({
            id,
            template: template ?? '',
            config: omit(values, 'id', 'template')
          }).finally(() => {
            setLoading(false);
          });
          if (success) {
            message.success(t('app.operation_success'));
            return true;
          }
          message.error(t('app.operation_fail'));
          return false;
        }}
        submitter={
          canManage
            ? {
                render: (_, dom) => <FooterToolbar>{dom.map((item) => item)}</FooterToolbar>
              }
            : false
        }
      >
        <ProCard
          title={t('pages.app.config.detail.protocol_config.oidc.basic_config')}
          collapsible
          headerBordered
        >
          <ProFormText name="appId" hidden />
          <ProFormCheckbox.Group
            label={t('pages.app.config.detail.protocol_config.oidc.auth_grant_types')}
            layout="horizontal"
            name="authGrantTypes"
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.oidc.auth_grant_types.rule.0.message'
                )
              }
            ]}
            options={[
              {
                value: 'authorization_code',
                label: t(
                  'pages.app.config.detail.protocol_config.oidc.auth_grant_types.option.authorization_code.label.0'
                )
              },
              {
                value: 'refresh_token',
                label: t(
                  'pages.app.config.detail.protocol_config.oidc.auth_grant_types.option.refresh_token.label.0'
                )
              },
              {
                value: 'implicit',
                label: t(
                  'pages.app.config.detail.protocol_config.oidc.auth_grant_types.option.implicit.label.0'
                )
              },
              {
                value: 'password',
                label: t(
                  'pages.app.config.detail.protocol_config.oidc.auth_grant_types.option.password.label.0'
                )
              }
            ]}
          />
          <ProFormDependency name={['authGrantTypes']}>
            {({ authGrantTypes }: { authGrantTypes?: string[] }) =>
              authGrantTypes?.includes('authorization_code') && (
                <ProFormItem {...formItemLayoutWithOutLabel}>
                  <div style={{ padding: 15, backgroundColor: token.colorFillAlter }}>
                    <p style={{ fontWeight: token.fontWeightStrong, marginBottom: 10 }}>
                      {t('pages.app.config.detail.protocol_config.oidc.authorization_code_params')}
                    </p>
                    <ProFormSwitch
                      label={t(
                        'pages.app.config.detail.protocol_config.oidc.require_proof_key'
                      )}
                      name="requireProofKey"
                      initialValue={true}
                      extra={t(
                        'pages.app.config.detail.protocol_config.oidc.require_proof_key.extra'
                      )}
                      formItemProps={{ style: { marginBottom: 0 } }}
                    />
                  </div>
                </ProFormItem>
              )
            }
          </ProFormDependency>
          <ProFormDependency name={['authGrantTypes']}>
            {({ authGrantTypes }: { authGrantTypes?: string[] }) =>
              authGrantTypes?.includes('implicit') && (
                <ProFormItem {...formItemLayoutWithOutLabel}>
                  <Alert
                    message={t('pages.app.config.detail.protocol_config.oidc.implicit_warning')}
                    type="warning"
                    banner
                    showIcon
                  />
                </ProFormItem>
              )
            }
          </ProFormDependency>
          <ProFormDependency name={['authGrantTypes']}>
            {({ authGrantTypes }: { authGrantTypes?: string[] }) =>
              authGrantTypes?.includes('password') && (
                <ProFormItem {...formItemLayoutWithOutLabel}>
                  <Alert
                    message={t('pages.app.config.detail.protocol_config.oidc.password_warning')}
                    type="warning"
                    banner
                    showIcon
                  />
                </ProFormItem>
              )
            }
          </ProFormDependency>
          <ProFormDependency name={['authGrantTypes']}>
            {({ authGrantTypes }: { authGrantTypes?: string[] }) => {
              const required =
                authGrantTypes?.includes('implicit') ||
                authGrantTypes?.includes('authorization_code');
              return (
                <Form.List
                  name="redirectUris"
                  rules={
                    required
                      ? [
                          {
                            validator: async (_, value) => {
                              if (value && value.length > 0) {
                                return null;
                              }
                              return Promise.reject(
                                new Error(
                                  t(
                                    'pages.app.config.detail.protocol_config.oidc.redirect_uris.rule.0.message'
                                  )
                                )
                              );
                            }
                          }
                        ]
                      : []
                  }
                >
                  {(fields, { add, remove }, { errors }) => (
                    <>
                      {fields.map(({ key, name, ...restField }, index) => (
                        <Form.Item
                          {...(index === 0 ? layout : formItemLayoutWithOutLabel)}
                          key={key}
                          label={
                            index === 0
                              ? t(
                                  'pages.app.config.detail.protocol_config.oidc.redirect_uris'
                                )
                              : ''
                          }
                        >
                          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                            <Form.Item
                              {...restField}
                              name={[name]}
                              validateTrigger={['onChange', 'onBlur']}
                              rules={
                                required
                                  ? [
                                      {
                                        required: true,
                                        message: t(
                                          'pages.app.config.detail.protocol_config.oidc.redirect_uris.rule.0.message'
                                        )
                                      },
                                      {
                                        type: 'url',
                                        message: t(
                                          'pages.app.config.detail.protocol_config.oidc.redirect_uris.rule.1.message'
                                        )
                                      }
                                    ]
                                  : [
                                      {
                                        type: 'url',
                                        message: t(
                                          'pages.app.config.detail.protocol_config.oidc.redirect_uris.rule.1.message'
                                        )
                                      }
                                    ]
                              }
                              noStyle
                            >
                              <Input
                                placeholder={t(
                                  'pages.app.config.detail.protocol_config.oidc.redirect_uris.placeholder'
                                )}
                              />
                            </Form.Item>
                            <DeleteOutlined onClick={() => remove(name)} />
                          </div>
                        </Form.Item>
                      ))}
                      <Form.Item
                        {...(fields.length === 0 ? layout : formItemLayoutWithOutLabel)}
                        required={required}
                        label={
                          fields.length === 0
                            ? t('pages.app.config.detail.protocol_config.oidc.redirect_uris')
                            : ''
                        }
                        extra={t(
                          'pages.app.config.detail.protocol_config.oidc.redirect_uris.extra'
                        )}
                      >
                        <Button
                          type="dashed"
                          onClick={() => add()}
                          icon={<PlusOutlined />}
                          style={{ width: '100%' }}
                        >
                          {t('app.add')}
                        </Button>
                        <Form.ErrorList errors={errors} />
                      </Form.Item>
                    </>
                  )}
                </Form.List>
              );
            }}
          </ProFormDependency>
          <Form.List name="postLogoutRedirectUris">
            {(fields, { add, remove }) => (
              <>
                {fields.map(({ key, name, ...restField }, index) => (
                  <Form.Item
                    {...(index === 0 ? layout : formItemLayoutWithOutLabel)}
                    key={key}
                    label={
                      index === 0
                        ? t(
                            'pages.app.config.detail.protocol_config.oidc.post_logout_redirect_uris'
                          )
                        : ''
                    }
                  >
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                      <Form.Item
                        {...restField}
                        name={[name]}
                        validateTrigger={['onChange', 'onBlur']}
                        rules={[
                          {
                            required: true,
                            message: t(
                              'pages.app.config.detail.protocol_config.oidc.post_logout_redirect_uris'
                            )
                          },
                          {
                            type: 'url',
                            message: t(
                              'pages.app.config.detail.protocol_config.oidc.post_logout_redirect_uris.rule.1.message'
                            )
                          }
                        ]}
                        noStyle
                      >
                        <Input
                          placeholder={t(
                            'pages.app.config.detail.protocol_config.oidc.post_logout_redirect_uris.placeholder'
                          )}
                        />
                      </Form.Item>
                      <DeleteOutlined onClick={() => remove(name)} />
                    </div>
                  </Form.Item>
                ))}
                <Form.Item
                  {...(fields.length === 0 ? layout : formItemLayoutWithOutLabel)}
                  label={
                    fields.length === 0
                      ? t(
                          'pages.app.config.detail.protocol_config.oidc.post_logout_redirect_uris'
                        )
                      : ''
                  }
                  extra={t(
                    'pages.app.config.detail.protocol_config.oidc.post_logout_redirect_uris.extra'
                  )}
                >
                  <Button
                    type="dashed"
                    onClick={() => add()}
                    icon={<PlusOutlined />}
                    style={{ width: '100%' }}
                  >
                    {t('app.add')}
                  </Button>
                </Form.Item>
              </>
            )}
          </Form.List>
          <ProFormText
            label={t('pages.app.config.detail.protocol_config.oidc.init_login_url')}
            name="initLoginUrl"
            fieldProps={{
              placeholder: t(
                'pages.app.config.detail.protocol_config.oidc.init_login_url.field_props'
              )
            }}
            extra={t('pages.app.config.detail.protocol_config.oidc.init_login_url.extra')}
          />
        </ProCard>
        <br />
        <ProCard
          title={t('pages.app.config.detail.protocol_config.oidc.advanced')}
          collapsible
          headerBordered
        >
          <ProFormCheckbox.Group
            label={t('pages.app.config.detail.protocol_config.oidc.grant_scopes')}
            layout="horizontal"
            name="grantScopes"
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.oidc.grant_scopes.rule.0.message'
                )
              }
            ]}
            extra={t('pages.app.config.detail.protocol_config.oidc.grant_scopes.extra')}
            options={[
              { value: 'openid', label: 'openid', disabled: true },
              { value: 'email', label: 'email' },
              { value: 'phone', label: 'phone' },
              { value: 'profile', label: 'profile' }
            ]}
          />
          <ProFormDigit
            label={t(
              'pages.app.config.detail.protocol_config.oidc.access_token_time_to_live'
            )}
            name="accessTokenTimeToLive"
            addonAfter={t('app.minute')}
            extra={t(
              'pages.app.config.detail.protocol_config.oidc.access_token_time_to_live.extra'
            )}
          />
          <ProFormDigit
            label={t(
              'pages.app.config.detail.protocol_config.oidc.authorization_code_time_to_live'
            )}
            name="authorizationCodeTimeToLive"
            addonAfter={t('app.minute')}
            extra={t(
              'pages.app.config.detail.protocol_config.oidc.authorization_code_time_to_live.extra'
            )}
          />
          <ProFormDigit
            label={t(
              'pages.app.config.detail.protocol_config.oidc.refresh_token_time_to_live'
            )}
            name="refreshTokenTimeToLive"
            addonAfter={t('app.minute')}
            extra={t(
              'pages.app.config.detail.protocol_config.oidc.refresh_token_time_to_live.extra'
            )}
          />
          <ProFormDigit
            label={t('pages.app.config.detail.protocol_config.oidc.id_token_time_to_live')}
            readonly
            name="idTokenTimeToLive"
            addonAfter={t('app.minute.not_update')}
            extra={t(
              'pages.app.config.detail.protocol_config.oidc.id_token_time_to_live.extra'
            )}
          />
          <ProFormSwitch
            label={t('pages.app.config.detail.protocol_config.oidc.reuse_refresh_token')}
            name="reuseRefreshToken"
            extra={t(
              'pages.app.config.detail.protocol_config.oidc.reuse_refresh_token.extra'
            )}
          />
          <ProFormSelect
            options={[
              { value: 'ES256', label: 'ES256' },
              { value: 'RS256', label: 'RS256' }
            ]}
            label={t(
              'pages.app.config.detail.protocol_config.oidc.id_token_signature_algorithm'
            )}
            name="idTokenSignatureAlgorithm"
            allowClear={false}
            extra={t(
              'pages.app.config.detail.protocol_config.oidc.id_token_signature_algorithm.extra'
            )}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.oidc.id_token_signature_algorithm.rule.0.message'
                )
              }
            ]}
          />
        </ProCard>
      </ProForm>
      <br />
      <ProCard
        title={t('pages.app.config.detail.protocol_config.oidc.config_about')}
        headerBordered
        collapsible
      >
        <OidcConfigAbout appId={id} protocolEndpoint={protocolEndpoint} {...layout} />
      </ProCard>
    </Spin>
  );
};

export default OidcProtocolConfig;
