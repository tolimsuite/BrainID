import { useTranslation } from '@brainid/site-i18n/react';
import {
  FooterToolbar,
  ProCard,
  ProForm,
  ProFormDigit,
  ProFormTextArea
} from '@ant-design/pro-components';
import { App, Form, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import { FORM_LAYOUT } from '../../constant';
import {
  getSecurityDefensePolicyConfig,
  saveSecurityDefensePolicyConfig
} from '../../service';

export const DefensePolicy = (): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm();
  const { message } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('security:setting:manage');
  const [spinning, setSpinning] = useState(true);
  const [submitLoading, setSubmitLoading] = useState(false);

  useEffect(() => {
    let active = true;
    setSpinning(true);
    void getSecurityDefensePolicyConfig()
      .then((result) => {
        if (active && result) {
          form.setFieldsValue(result);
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
      <ProForm
        form={form}
        scrollToFirstError
        layout="horizontal"
        requiredMark={false}
        labelAlign="left"
        readonly={!canManage}
        {...FORM_LAYOUT}
        onFinish={async (values) => {
          setSpinning(true);
          setSubmitLoading(true);
          const { success } = await saveSecurityDefensePolicyConfig(
            values as Parameters<typeof saveSecurityDefensePolicyConfig>[0]
          ).finally(() => {
            setSpinning(false);
            setSubmitLoading(false);
          });
          if (success) {
            message.success(t('app.operation_success'));
          }
        }}
        submitter={
          canManage
            ? {
                render: (_, dom) => <FooterToolbar>{dom.map((item) => item)}</FooterToolbar>,
                submitButtonProps: { loading: submitLoading },
                resetButtonProps: { style: { display: 'none' } }
              }
            : false
        }
      >
        <Spin spinning={spinning}>
          <ProFormDigit
            width={100}
            label={t('pages.setting.security.basic.login_failure_duration')}
            name="loginFailureDuration"
            addonWarpStyle={{ flexWrap: 'nowrap' }}
            addonAfter={t(
              'pages.setting.security.basic.login_failure_duration.addon_after'
            )}
          />
          <ProFormDigit
            width={100}
            label={t('pages.setting.security.basic.login_failure.count')}
            name="loginFailureCount"
            extra={t('pages.setting.security.basic.login_failure_count.extra')}
            addonWarpStyle={{ flexWrap: 'nowrap' }}
            addonAfter={t(
              'pages.setting.security.basic.login_failure_count.addon_after'
            )}
          />
          <ProFormDigit
            label={t('pages.setting.security.basic.auto_unlock_time')}
            width={100}
            name="autoUnlockTime"
            extra={t('pages.setting.security.basic.auto_unlock_time.extra')}
            addonWarpStyle={{ flexWrap: 'nowrap' }}
            addonAfter={t('pages.setting.security.basic.auto_unlock_time.addon_after')}
            min={0}
          />
          <ProFormTextArea
            label={t('pages.setting.security.defense_policy.form.content_security_policy')}
            extra={t(
              'pages.setting.security.defense_policy.form.content_security_policy.extra'
            )}
            fieldProps={{ rows: 5 }}
            rules={[
              {
                required: true,
                message: t(
                  'pages.setting.security.defense_policy.form.content_security_policy.required'
                )
              }
            ]}
            placeholder={t(
              'pages.setting.security.defense_policy.form.content_security_policy.placeholder'
            )}
            name="contentSecurityPolicy"
            tooltip="Content-Security-Policy"
          />
        </Spin>
      </ProForm>
    </ProCard>
  );
};

export default DefensePolicy;
