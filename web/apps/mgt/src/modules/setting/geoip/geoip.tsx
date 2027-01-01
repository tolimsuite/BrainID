import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import {
  ProCard,
  ProForm,
  ProFormDependency,
  ProFormSegmented
} from '@ant-design/pro-components';
import { App, Form, Space, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import type { GeoIpProviderResult, GeoIpProviderSaveParam } from '@brainid/api-client';

import { useAdministratorPermission } from '@/components/administrator-permission';

import MaxMind from './components/maxmind';
import { GeoIpProvider } from './constant';
import { disableGeoIpConfig, getGeoIpConfig, saveGeoIpConfig } from './service';
import { clearLoadedSecrets, omitUnchangedSecrets } from '@/utils/secret';

const GEOIP_SECRET_FIELDS = ['sessionKey'] as const;

const layout = {
  labelCol: {
    xs: { span: 24 },
    sm: { span: 7 },
    md: { span: 6 }
  },
  wrapperCol: {
    xs: { span: 24 },
    sm: { span: 13 },
    md: { span: 14 }
  }
};

const tailFormItemLayout = {
  wrapperCol: {
    xs: { span: 24, offset: 0 },
    sm: { span: 17, offset: 7 },
    md: { span: 18, offset: 6 }
  }
};

interface GeoIpFormValues {
  provider?: string;
  config?: { sessionKey?: string };
}

function toFormValues(result: GeoIpProviderResult): GeoIpFormValues {
  return {
    provider: result.provider,
    config: clearLoadedSecrets(
      result.config as Record<string, unknown> | undefined,
      GEOIP_SECRET_FIELDS
    ) as GeoIpFormValues['config']
  };
}

export const GeoIp = (): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm<GeoIpFormValues>();
  const { message } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('setting:manage');
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    form.resetFields();
    setLoading(true);
    void getGeoIpConfig()
      .then((result) => {
        if (result?.enabled) {
          form.setFieldsValue(toFormValues(result));
        }
      })
      .catch(() => undefined)
      .finally(() => setLoading(false));
  }, [form]);

  const onProviderChange = async (value: string): Promise<void> => {
    setLoading(true);
    try {
      form.resetFields();
      form.setFieldsValue({ provider: value });
      const result = await getGeoIpConfig();
      if (result?.enabled && value === result.provider) {
        form.setFieldsValue(toFormValues(result));
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <PageContainer content={t('pages.setting.geoip.desc')}>
      <Spin spinning={loading}>
        <ProCard
          title={t('pages.setting.geoip')}
          headerBordered
          variant="borderless"
          style={{ marginBottom: 24 }}
        >
          <div style={{ maxWidth: 1000, margin: '0 auto' }}>
            <ProForm<GeoIpFormValues>
              form={form}
              scrollToFirstError
              layout="horizontal"
              labelAlign="right"
              {...layout}
              readonly={!canManage}
              initialValues={{ provider: GeoIpProvider.DEFAULT }}
              onReset={() => {
                form.resetFields();
              }}
              onValuesChange={(changed: Partial<GeoIpFormValues>) => {
                if (changed.provider) {
                  void onProviderChange(changed.provider);
                }
              }}
              submitter={
                canManage
                  ? {
                      render: (_props, dom) => (
                        <Form.Item {...tailFormItemLayout}>
                          <Space>{dom}</Space>
                        </Form.Item>
                      )
                    }
                  : false
              }
              onFinish={async (values) => {
                setLoading(true);
                try {
                  const { success } =
                    values.provider === GeoIpProvider.DEFAULT
                      ? await disableGeoIpConfig()
                      : await saveGeoIpConfig({
                          provider: values.provider as string,
                          config: omitUnchangedSecrets(
                            (values.config ?? {}) as Record<string, unknown>,
                            GEOIP_SECRET_FIELDS
                          ) as GeoIpProviderSaveParam['config']
                        });
                  if (success) {
                    const refreshed = await getGeoIpConfig();
                    form.resetFields();
                    if (refreshed?.enabled) {
                      form.setFieldsValue(toFormValues(refreshed));
                    } else {
                      form.setFieldsValue({ provider: GeoIpProvider.DEFAULT });
                    }
                    message.success(t('app.save_success'));
                    return true;
                  }
                  return false;
                } finally {
                  setLoading(false);
                }
              }}
            >
              <ProFormSegmented
                name="provider"
                label={t('pages.setting.geoip.form_select')}
                rules={[{ required: true }]}
                request={async () => [
                  {
                    value: GeoIpProvider.DEFAULT,
                    label: t('pages.setting.geoip.form_select.option.default')
                  },
                  {
                    value: GeoIpProvider.MAXMIND,
                    label: t('pages.setting.geoip.form_select.option.maxmind')
                  }
                ]}
              />
              <ProFormDependency name={['provider']}>
                {({ provider }) => {
                  return provider === GeoIpProvider.MAXMIND && <MaxMind />;
                }}
              </ProFormDependency>
            </ProForm>
          </div>
        </ProCard>
      </Spin>
    </PageContainer>
  );
};

export default GeoIp;
