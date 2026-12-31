import { useTranslation } from '@brainid/site-i18n/react';
import { FooterToolbar, ProCard, ProForm, ProFormDigit } from '@ant-design/pro-components';
import { App, Form, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import { FORM_LAYOUT } from '../../constant';
import { getBasicSettingConfig, saveBasicSettingConfig } from '../../service';

export const Basic = (): ReactElement => {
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
    void getBasicSettingConfig()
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
          let data = values;
          setSpinning(true);
          setSubmitLoading(true);

          if (Math.sign((values.sessionMaximum as number) ?? 0) === 0) {
            data = { ...data, sessionMaximum: 1 };
            form.setFieldValue('sessionMaximum', 1);
          }
          const { success } = await saveBasicSettingConfig(
            data as Parameters<typeof saveBasicSettingConfig>[0]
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
            name="sessionMaximum"
            min={-1}
            max={100}
            width={100}
            extra={t('pages.setting.security.basic.session_maximum.extra')}
            label={t('pages.setting.security.basic.session_maximum')}
          />
          <ProFormDigit

            min={300}
            max={604800}
            width={100}
            label={t('pages.setting.security.basic.session_valid_time')}
            name="sessionValidTime"
            extra={t('pages.setting.security.basic.session_valid_time.extra')}
            addonWarpStyle={{ flexWrap: 'nowrap' }}
            addonAfter={t('pages.setting.security.basic.session_valid_time.addon_after')}
          />
          <ProFormDigit
            label={t('pages.setting.security.basic.remember_me_validtime')}
            width={100}
            name="rememberMeValidTime"
            addonWarpStyle={{ flexWrap: 'nowrap' }}
            addonAfter={t('pages.setting.security.basic.remember_me_validtime.addon_after')}
            min={43200}
          />
          <ProFormDigit
            min={1}
            max={30}
            width={100}
            label={t('pages.setting.security.basic.verify_code_valid_time')}
            name="verifyCodeValidTime"
            extra={t('pages.setting.security.basic.verify_code_valid_time.extra')}
            addonWarpStyle={{ flexWrap: 'nowrap' }}
            addonAfter={t('pages.setting.security.basic.verify_code_valid_time.addon_after')}
          />
        </Spin>
      </ProForm>
    </ProCard>
  );
};

export default Basic;
