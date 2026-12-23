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

export interface FormConfigAboutProps {
  appId: string;
  protocolEndpoint: Record<string, string>;
  labelCol?: { span: number };
  wrapperCol?: { span: number };
}

export const FormConfigAbout = ({
  protocolEndpoint,
  labelCol = { span: 6 },
  wrapperCol = { span: 14 }
}: FormConfigAboutProps): ReactElement => {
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
      labelWrap
      submitter={false}
      form={configForm}
      className={styles.config}
    >
      <ProFormText
        label={t(
          'pages.app.config.detail.protocol_config.form.config_about.idp_sso_endpoint'
        )}
        name="idpSsoEndpoint"
        extra={t(
          'pages.app.config.detail.protocol_config.form.config_about.idp_sso_endpoint.extra'
        )}
        readonly
        proFieldProps={{
          render: (value: string) => value && <Typography.Text copyable>{value}</Typography.Text>
        }}
        fieldProps={{ autoComplete: 'off' }}
      />
    </ProForm>
  );
};

export default FormConfigAbout;
