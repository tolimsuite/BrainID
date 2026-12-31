import { useTranslation } from '@brainid/site-i18n/react';
import { Container } from '@brainid/site-ui';
import { FooterToolbar, ProCard, ProForm } from '@ant-design/pro-components';
import { App, Form, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import PasswordPolicyFields from './password-policy-fields';
import { getPasswordPolicyConfig, savePasswordPolicyConfig } from '../service';

const layout = {
  labelCol: { span: 4 },
  wrapperCol: { span: 20 }
};

export const GlobalPolicyForm = (): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm();
  const { message } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('security:password_policy:manage');
  const [spinning, setSpinning] = useState(true);

  useEffect(() => {
    let active = true;
    setSpinning(true);
    void getPasswordPolicyConfig()
      .then((result) => {
        if (active && result) {
          form.setFieldsValue({ ...result });
        }
      })
      .finally(() => {
        if (active) {
          setSpinning(false);
        }
      });
    return () => {
      active = false;
    };
  }, [form]);

  return (
    <ProCard>
      <Container>
        <ProForm
          form={form}
          scrollToFirstError
          {...layout}
          layout="horizontal"
          labelAlign="left"
          readonly={!canManage}
          onFinish={async (values) => {
            setSpinning(true);
            const { success } = await savePasswordPolicyConfig(
              values as Parameters<typeof savePasswordPolicyConfig>[0]
            ).finally(() => {
              setSpinning(false);
            });
            if (success) {
              message.success(t('app.save_success'));
            }
          }}
          submitter={
            canManage
              ? {
                  render: (_, dom) => <FooterToolbar>{dom.map((item) => item)}</FooterToolbar>,
                  resetButtonProps: { style: { display: 'none' } }
                }
              : false
          }
        >
          <Spin spinning={spinning}>
            <PasswordPolicyFields />
          </Spin>
        </ProForm>
      </Container>
    </ProCard>
  );
};

export default GlobalPolicyForm;
