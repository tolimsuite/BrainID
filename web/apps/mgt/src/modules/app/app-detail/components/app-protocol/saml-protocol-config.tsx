import { useTranslation } from '@brainid/site-i18n/react';
import { Alert } from '@brainid/site-ui';
import { omit } from '@brainid/site-utils';
import {
  FooterToolbar,
  ProCard,
  ProForm,
  ProFormDigit,
  ProFormSelect,
  ProFormSwitch,
  ProFormText,
  ProFormTextArea
} from '@ant-design/pro-components';
import { App, Form, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import type { GetApp } from '../../data';
import { getAppConfig, saveAppConfig } from '../../service';
import SamlConfigAbout from './saml-config-about';

const layout = {
  labelCol: { span: 6 },
  wrapperCol: { span: 14 }
};

export interface SamlProtocolConfigProps {
  app: GetApp;
}

export const SamlProtocolConfig = ({ app }: SamlProtocolConfigProps): ReactElement => {
  const t = useTranslation();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('app:manage');
  const { message } = App.useApp();
  const { id, template } = app;
  const [form] = Form.useForm();
  const [loading, setLoading] = useState(true);
  const [protocolEndpoint, setProtocolEndpoint] = useState<Record<string, string>>({});

  useEffect(() => {
    let active = true;
    setLoading(true);
    void getAppConfig(id)
      .then((result) => {
        if (!active || !result) {
          return;
        }
        form.setFieldsValue({ ...omit(result, 'protocolEndpoint'), appId: id });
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
              {t('app.disposition')}{' '}
              {t('pages.app.config.detail.protocol_config.saml')}。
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
          title={t('pages.app.config.detail.protocol_config.saml.basic_config')}
          collapsible
          headerBordered
        >
          <ProFormText name="appId" hidden />
          <ProFormText
            label={t('pages.app.config.detail.protocol_config.saml.sp_entity_id')}
            name="spEntityId"
            extra={t('pages.app.config.detail.protocol_config.saml.sp_entity_id.extra')}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.saml.sp_entity_id.rule.0.message'
                )
              }
            ]}
          />
          <ProFormText
            label={t('pages.app.config.detail.protocol_config.saml.acs_url')}
            name="acsUrl"
            extra={t('pages.app.config.detail.protocol_config.saml.acs_url.extra')}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.saml.acs_url.rule.0.message'
                )
              },
              {
                type: 'url',
                message: t(
                  'pages.app.config.detail.protocol_config.saml.acs_url.rule.1.message'
                )
              }
            ]}
          />
          <ProFormSelect
            label={t('pages.app.config.detail.protocol_config.saml.name_id_format')}
            name="nameIdFormat"
            options={[
              { value: 'unspecified', label: 'Unspecified' },
              { value: 'email', label: 'Email' },
              { value: 'persistent', label: 'Persistent' }
            ]}
            fieldProps={{ allowClear: false }}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.saml.name_id_format.rule.0.message'
                )
              }
            ]}
          />
          <ProFormSelect
            label={t('pages.app.config.detail.protocol_config.saml.name_id_value_type')}
            name="nameIdValueType"
            options={[
              {
                value: 'username',
                label: t(
                  'pages.app.config.detail.protocol_config.saml.name_id_value_type.option.username'
                )
              },
              {
                value: 'email',
                label: t(
                  'pages.app.config.detail.protocol_config.saml.name_id_value_type.option.email'
                )
              },
              {
                value: 'user_id',
                label: t(
                  'pages.app.config.detail.protocol_config.saml.name_id_value_type.option.user_id'
                )
              }
            ]}
            fieldProps={{ allowClear: false }}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.saml.name_id_value_type.rule.0.message'
                )
              }
            ]}
          />
          <ProFormDigit
            label={t('pages.app.config.detail.protocol_config.saml.assertion_ttl')}
            name="assertionTimeToLive"
            min={60}
            max={3600}
            addonAfter={t('app.second')}
            extra={t('pages.app.config.detail.protocol_config.saml.assertion_ttl.extra')}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.saml.assertion_ttl.rule.0.message'
                )
              }
            ]}
          />
          <ProFormSwitch
            label={t('pages.app.config.detail.protocol_config.saml.sign_assertion')}
            name="signAssertion"
            extra={t('pages.app.config.detail.protocol_config.saml.sign_assertion.extra')}
          />
          <ProFormText
            label={t('pages.app.config.detail.protocol_config.saml.slo_url')}
            name="sloUrl"
            extra={t('pages.app.config.detail.protocol_config.saml.slo_url.extra')}
            rules={[
              {
                type: 'url',
                message: t(
                  'pages.app.config.detail.protocol_config.saml.slo_url.rule.0.message'
                )
              }
            ]}
          />
          <ProFormSwitch
            label={t('pages.app.config.detail.protocol_config.saml.require_signed_requests')}
            name="requireSignedRequests"
            extra={t(
              'pages.app.config.detail.protocol_config.saml.require_signed_requests.extra'
            )}
          />
          <ProFormTextArea
            label={t('pages.app.config.detail.protocol_config.saml.sp_signing_certificate')}
            name="spSigningCertificate"
            fieldProps={{ rows: 4, autoComplete: 'off' }}
            extra={t(
              'pages.app.config.detail.protocol_config.saml.sp_signing_certificate.extra'
            )}
          />
          <ProFormSwitch
            label={t('pages.app.config.detail.protocol_config.saml.encrypt_assertion')}
            name="encryptAssertion"
            extra={t('pages.app.config.detail.protocol_config.saml.encrypt_assertion.extra')}
          />
          <ProFormTextArea
            label={t('pages.app.config.detail.protocol_config.saml.sp_encryption_certificate')}
            name="spEncryptionCertificate"
            fieldProps={{ rows: 4, autoComplete: 'off' }}
            extra={t(
              'pages.app.config.detail.protocol_config.saml.sp_encryption_certificate.extra'
            )}
          />
          <ProFormText
            label={t('pages.app.config.detail.protocol_config.saml.init_login_url')}
            name="initLoginUrl"
            fieldProps={{
              placeholder: t(
                'pages.app.config.detail.protocol_config.saml.init_login_url.field_props'
              )
            }}
            extra={t('pages.app.config.detail.protocol_config.saml.init_login_url.extra')}
          />
        </ProCard>
      </ProForm>
      <br />
      <ProCard
        title={t('pages.app.config.detail.protocol_config.saml.config_about')}
        collapsible
        headerBordered
      >
        <SamlConfigAbout appId={id} protocolEndpoint={protocolEndpoint} {...layout} />
      </ProCard>
    </Spin>
  );
};

export default SamlProtocolConfig;
