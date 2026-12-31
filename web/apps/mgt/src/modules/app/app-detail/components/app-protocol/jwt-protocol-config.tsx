import { useTranslation } from '@brainid/site-i18n/react';
import { Alert } from '@brainid/site-ui';
import { omit } from '@brainid/site-utils';
import {
  FooterToolbar,
  ProCard,
  ProForm,
  ProFormDigit,
  ProFormRadio,
  ProFormSelect,
  ProFormText
} from '@ant-design/pro-components';
import { App, Form, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import type { GetApp } from '../../data';
import { getAppConfig, saveAppConfig } from '../../service';
import JwtConfigAbout from './jwt-config-about';

const layout = {
  labelCol: { span: 6 },
  wrapperCol: { span: 14 }
};

export interface JwtProtocolConfigProps {
  app: GetApp;
}

export const JwtProtocolConfig = ({ app }: JwtProtocolConfigProps): ReactElement => {
  const t = useTranslation();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('app:manage');
  const { id, template } = app;
  const [form] = Form.useForm();
  const [loading, setLoading] = useState(true);
  const [protocolEndpoint, setProtocolEndpoint] = useState<Record<string, string>>({});
  const { message } = App.useApp();

  const getConfig = async (): Promise<void> => {
    setLoading(true);
    try {
      const result = await getAppConfig(id);
      if (result) {
        form.setFieldsValue({ ...omit(result, 'protocolEndpoint'), appId: id });
        setProtocolEndpoint((result.protocolEndpoint ?? {}) as Record<string, string>);
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void getConfig();

  }, []);

  return (
    <Spin spinning={loading}>
      <ProForm
        readonly={!canManage}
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
            message.success(t('app.save_success'));
            await getConfig();
            return true;
          }
          message.error(t('app.save_fail'));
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
        <ProCard>
          <Alert
            showIcon
            banner
            type="grey"
            message={
              <span>
                {t('app.issue')}
                {t('app.disposition')} {t('pages.app.config.detail.protocol_config.jwt')}。
              </span>
            }
          />
          <br />
          <ProFormText
            label={t('pages.app.config.detail.protocol_config.jwt.redirect_url')}
            name="redirectUrl"
            fieldProps={{ allowClear: false }}
            extra={t('pages.app.config.detail.protocol_config.jwt.redirect_url.extra')}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.jwt.redirect_url.rule.0.message'
                )
              },
              {
                type: 'url',
                message: t(
                  'pages.app.config.detail.protocol_config.jwt.redirect_url.rule.1.message'
                )
              }
            ]}
          />
          <ProFormText
            label={t(
              'pages.app.config.detail.protocol_config.jwt.post_logout_redirect_uri'
            )}
            name="postLogoutRedirectUri"
            fieldProps={{ allowClear: true }}
            extra={t(
              'pages.app.config.detail.protocol_config.jwt.post_logout_redirect_uri.extra'
            )}
            rules={[
              {
                type: 'url',
                message: t(
                  'pages.app.config.detail.protocol_config.jwt.post_logout_redirect_uri.rule.0.message'
                )
              }
            ]}
          />
          <ProFormText
            label={t('pages.app.config.detail.protocol_config.jwt.target_link_url')}
            name="targetLinkUrl"
            fieldProps={{ allowClear: false }}
            extra={t(
              'pages.app.config.detail.protocol_config.jwt.target_link_url.extra'
            )}
            rules={[
              {
                type: 'url',
                message: t(
                  'pages.app.config.detail.protocol_config.jwt.target_link_url.rule.0.message'
                )
              }
            ]}
          />
          <ProFormRadio.Group
            name="bindingType"
            label={t('pages.app.config.detail.protocol_config.jwt.binding_type')}
            initialValue="post"
            extra={t('pages.app.config.detail.protocol_config.jwt.binding_type.extra')}
            options={[
              { value: 'post', label: 'POST' },
              { value: 'get', label: 'GET' }
            ]}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.jwt.binding_type.rule.0.message'
                )
              }
            ]}
          />
          <ProFormSelect
            label={t(
              'pages.app.config.detail.protocol_config.jwt.idtoken_subject_type'
            )}
            name="idTokenSubjectType"
            options={[
              {
                value: 'user_id',
                label: t(
                  'pages.app.config.detail.protocol_config.jwt.idtoken_subject_type.option.0'
                )
              },
              {
                value: 'app_user',
                label: t(
                  'pages.app.config.detail.protocol_config.jwt.idtoken_subject_type.option.1'
                )
              }
            ]}
            fieldProps={{ allowClear: false }}
            extra={t(
              'pages.app.config.detail.protocol_config.jwt.idtoken_subject_type.extra'
            )}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.jwt.idtoken_subject_type.rule.0.message'
                )
              }
            ]}
          />
          <ProFormDigit
            name="idTokenTimeToLive"
            label={t(
              'pages.app.config.detail.protocol_config.jwt.idtoken_time_to_live'
            )}
            addonAfter={t('app.second')}
            max={84600}
            min={1}
            extra={t(
              'pages.app.config.detail.protocol_config.jwt.idtoken_time_to_live.extra'
            )}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.jwt.idtoken_time_to_live.rule.0.message'
                )
              }
            ]}
          />
        </ProCard>
      </ProForm>
      <br />
      <ProCard
        title={t('pages.app.config.detail.protocol_config.jwt.config_about')}
        collapsible
        headerBordered
      >
        <JwtConfigAbout appId={id} protocolEndpoint={protocolEndpoint} {...layout} />
      </ProCard>
    </Spin>
  );
};

export default JwtProtocolConfig;
