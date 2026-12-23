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

export interface SamlConfigAboutProps {
  appId: string;
  protocolEndpoint: Record<string, string>;
  labelCol?: { span: number };
  wrapperCol?: { span: number };
}

const ENDPOINTS: Array<{ key: string; labelKey: string }> = [
  { key: 'idpEntityId', labelKey: 'entity_id' },
  { key: 'idpMetadataEndpoint', labelKey: 'metadata_endpoint' },
  { key: 'idpSsoEndpoint', labelKey: 'sso_endpoint' },
  { key: 'idpSloEndpoint', labelKey: 'slo_endpoint' }
];

export const SamlConfigAbout = ({
  protocolEndpoint,
  labelCol = { span: 6 },
  wrapperCol = { span: 14 }
}: SamlConfigAboutProps): ReactElement => {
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
          label={t('pages.app.config.detail.protocol_config.saml.' + endpoint.labelKey)}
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

export default SamlConfigAbout;
