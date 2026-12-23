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

export interface CasConfigAboutProps {
  appId: string;
  protocolEndpoint: Record<string, string>;
  labelCol?: { span: number };
  wrapperCol?: { span: number };
}

const ENDPOINTS: Array<{ key: string; labelKey: string }> = [
  { key: 'idpLoginEndpoint', labelKey: 'login_endpoint' },
  { key: 'idpLogoutEndpoint', labelKey: 'logout_endpoint' },
  { key: 'idpServiceValidateEndpoint', labelKey: 'service_validate_endpoint' },
  { key: 'idpP3ServiceValidateEndpoint', labelKey: 'p3_service_validate_endpoint' },
  { key: 'idpValidateEndpoint', labelKey: 'validate_endpoint' },
  { key: 'idpProxyEndpoint', labelKey: 'proxy_endpoint' },
  { key: 'idpProxyValidateEndpoint', labelKey: 'proxy_validate_endpoint' },
  { key: 'idpP3ProxyValidateEndpoint', labelKey: 'p3_proxy_validate_endpoint' }
];

export const CasConfigAbout = ({
  protocolEndpoint,
  labelCol = { span: 6 },
  wrapperCol = { span: 14 }
}: CasConfigAboutProps): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const [configForm] = Form.useForm();

  useEffect(() => {
    configForm.setFieldsValue(protocolEndpoint);
  }, [protocolEndpoint, configForm]);

  return (
    <ProForm
      layout="horizontal"
      labelCol={labelCol}
      wrapperCol={wrapperCol}
      labelAlign="right"
      submitter={false}
      form={configForm}
      className={styles.config}
    >
      {ENDPOINTS.map((endpoint) => (
        <ProFormText
          key={endpoint.key}
          label={t('pages.app.config.detail.protocol_config.cas.' + endpoint.labelKey)}
          name={endpoint.key}
          readonly
          proFieldProps={{
            render: (value: string) =>
              value ? <Typography.Text copyable>{value}</Typography.Text> : null
          }}
          fieldProps={{ autoComplete: 'off' }}
        />
      ))}
    </ProForm>
  );
};

export default CasConfigAbout;
