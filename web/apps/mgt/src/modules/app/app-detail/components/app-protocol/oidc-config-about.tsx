import { useTranslation } from '@brainid/site-i18n/react';
import { ProForm, ProFormText } from '@ant-design/pro-components';
import { Form, Typography } from 'antd';
import { useEffect } from 'react';
import type { ReactElement } from 'react';
import { createStyles } from 'antd-style';

const useStyles = createStyles({
  config: {
    backgroundColor: '#f1f1f2'
  }
});

export interface OidcConfigAboutProps {
  appId: string;
  protocolEndpoint: Record<string, string>;
  labelCol?: { span: number };
  wrapperCol?: { span: number };
}

const ENDPOINTS: Array<{ name: string; key: string; label?: string; extra?: string }> = [
  { name: 'issuer', key: 'issuer' },
  { name: 'discovery', key: 'discoveryEndpoint' },
  { name: 'authorization', key: 'authorizationEndpoint' },
  { name: 'token', key: 'tokenEndpoint' },
  { name: 'revoke', key: 'revokeEndpoint' },
  { name: 'jwks', key: 'jwksEndpoint' },
  { name: 'userinfo', key: 'userinfoEndpoint' },
  { name: 'endSession', key: 'endSessionEndpoint' }
];

export const OidcConfigAbout = ({
  protocolEndpoint,
  labelCol = { span: 6 },
  wrapperCol = { span: 14 }
}: OidcConfigAboutProps): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const [configForm] = Form.useForm();

  useEffect(() => {
    configForm.setFieldsValue(protocolEndpoint);
  }, [protocolEndpoint, configForm]);

  const labels: Record<string, string> = {
    issuer: 'Issuer',
    discoveryEndpoint: t('pages.app.config.detail.protocol_config.oidc.discovery_endpoint'),
    authorizationEndpoint: t(
      'pages.app.config.detail.protocol_config.oidc.authorization_endpoint'
    ),
    tokenEndpoint: t('pages.app.config.detail.protocol_config.oidc.token_endpoint'),
    revokeEndpoint: t('pages.app.config.detail.protocol_config.oidc.revoke_endpoint'),
    jwksEndpoint: t('pages.app.config.detail.protocol_config.oidc.jwks_endpoint'),
    userinfoEndpoint: t('pages.app.config.detail.protocol_config.oidc.userinfo_endpoint'),
    endSessionEndpoint: t('pages.app.config.detail.protocol_config.oidc.end_session_endpoint')
  };
  const extras: Record<string, string> = {
    issuer: t('pages.app.config.detail.protocol_config.oidc.config_about.issuer.extra'),
    discoveryEndpoint: t(
      'pages.app.config.detail.protocol_config.oidc.discovery_endpoint.extra'
    ),
    authorizationEndpoint: t(
      'pages.app.config.detail.protocol_config.oidc.authorization_endpoint.extra'
    ),
    tokenEndpoint: t('pages.app.config.detail.protocol_config.oidc.token_endpoint.extra'),
    jwksEndpoint: t('pages.app.config.detail.protocol_config.oidc.jwks_endpoint.extra'),
    userinfoEndpoint: t('pages.app.config.detail.protocol_config.oidc.userinfo_endpoint.extra'),
    endSessionEndpoint: t(
      'pages.app.config.detail.protocol_config.oidc.end_session_endpoint.extra'
    )
  };

  return (
    <ProForm
      layout="horizontal"
      labelCol={labelCol}
      wrapperCol={wrapperCol}
      labelAlign="right"
      submitter={false}
      labelWrap
      form={configForm}
      className={styles.config}
    >
      {ENDPOINTS.map((endpoint) => (
        <ProFormText
          key={endpoint.key}
          label={labels[endpoint.key]}
          name={endpoint.key}
          extra={extras[endpoint.key]}
          proFieldProps={{
            render: (value: string) =>
              value ? <Typography.Text copyable>{value}</Typography.Text> : null
          }}
          readonly
          fieldProps={{ autoComplete: 'off' }}
        />
      ))}
    </ProForm>
  );
};

export default OidcConfigAbout;
