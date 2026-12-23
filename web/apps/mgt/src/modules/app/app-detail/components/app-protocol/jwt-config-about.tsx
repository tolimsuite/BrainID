import { VerticalAlignBottomOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { copyText, downloadBlob } from '@brainid/site-utils';
import { ProForm, ProFormText, ProFormTextArea } from '@ant-design/pro-components';
import { App, Form, Typography } from 'antd';
import { useEffect } from 'react';
import type { ReactElement } from 'react';
import { createStyles } from 'antd-style';

import { CertUsingType } from '../../constant';
import { getCertList } from '../../service';

const IDP_ENCRYPT_CERT = 'idpEncryptCert';

const useStyles = createStyles({
  config: {
    backgroundColor: '#f1f1f2'
  }
});

export interface JwtConfigAboutProps {
  appId: string;
  protocolEndpoint: Record<string, string>;
  labelCol?: { span: number };
  wrapperCol?: { span: number };
}

export const JwtConfigAbout = ({
  appId,
  protocolEndpoint,
  labelCol = { span: 6 },
  wrapperCol = { span: 14 }
}: JwtConfigAboutProps): ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();
  const { styles } = useStyles();
  const [configForm] = Form.useForm();

  useEffect(() => {
    configForm.setFieldsValue(protocolEndpoint);
  }, [protocolEndpoint, configForm]);

  useEffect(() => {
    let active = true;
    void getCertList(appId, CertUsingType.JWT_ENCRYPT).then((certs) => {
      if (!active) {
        return;
      }
      certs.forEach((value) => {
        if (value.usingType === CertUsingType.JWT_ENCRYPT) {
          configForm.setFieldsValue({ [IDP_ENCRYPT_CERT]: value.cert });
        }
      });
    });
    return () => {
      active = false;
    };
  }, [appId, configForm]);

  const copyCert = async (): Promise<void> => {
    const value = configForm.getFieldValue(IDP_ENCRYPT_CERT) as string | undefined;
    if (!value) {
      return;
    }
    const success = await copyText(value);
    if (success) {
      message.success(t('custom.copy_success'));
    }
  };

  const downloadCert = (): void => {
    const value = configForm.getFieldValue(IDP_ENCRYPT_CERT) as string | undefined;
    if (!value) {
      return;
    }
    downloadBlob(new Blob([value], { type: 'application/x-x509-ca-cert' }), `${appId}sign.cer`);
  };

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
          'pages.app.config.detail.protocol_config.jwt.config_about.idp_sso_endpoint'
        )}
        name="idpSsoEndpoint"
        extra={t(
          'pages.app.config.detail.protocol_config.jwt.config_about.idp_sso_endpoint.extra'
        )}
        readonly
        proFieldProps={{
          render: (value: string) => value && <Typography.Text copyable>{value}</Typography.Text>
        }}
        fieldProps={{ autoComplete: 'off' }}
      />
      <ProFormTextArea
        label={t(
          'pages.app.config.detail.protocol_config.jwt.config_about.idp_encrypt_cert'
        )}
        name={IDP_ENCRYPT_CERT}
        disabled
        fieldProps={{ autoComplete: 'off', rows: 3 }}
        extra={
          <div style={{ display: 'inline-block' }}>
            <div style={{ display: 'inline-block' }}>
              {t(
                'pages.app.config.detail.protocol_config.jwt.config_about.idp_encrypt_cert.extra.0'
              )}
            </div>
            <div style={{ display: 'flex', justifyContent: 'space-between' }}>
              <Typography.Paragraph style={{ display: 'inline-block' }}>
                <a href="#" onClickCapture={(event) => event.preventDefault()} onClick={() => void copyCert()}>
                  {t(
                    'pages.app.config.detail.protocol_config.jwt.config_about.idp_encrypt_cert.extra.1'
                  )}
                </a>
              </Typography.Paragraph>
              <a href="#" onClickCapture={(event) => event.preventDefault()} onClick={downloadCert}>
                {t(
                  'pages.app.config.detail.protocol_config.jwt.config_about.idp_encrypt_cert.extra.2'
                )}
                <VerticalAlignBottomOutlined />
              </a>
            </div>
          </div>
        }
      />
    </ProForm>
  );
};

export default JwtConfigAbout;
