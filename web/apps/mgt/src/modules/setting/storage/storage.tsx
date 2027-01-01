import { WarningOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import { ProCard, ProForm, ProFormSegmented, ProFormSwitch } from '@ant-design/pro-components';
import { App, Form, Space, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import type { StorageConfigSaveParam, StorageProviderConfigResult } from '@brainid/api-client';

import { useAdministratorPermission } from '@/components/administrator-permission';
import {
  STORAGE_SECRET_FIELDS,
  clearLoadedSecrets,
  omitUnchangedSecrets
} from '@/utils/secret';

import AliCloud from './components/ali-cloud';
import MinIo from './components/minio';
import QiNiu from './components/qiniu-kodo';
import S3 from './components/s3';
import TencentCos from './components/tencent-cos';
import { OssProvider } from './constant';
import { disableStorage, getStorageConfig, saveStorageConfig } from './service';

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

const defaultProvider = OssProvider.ALIYUN_OSS;

interface StorageFormValues {
  provider?: string;
  config?: Record<string, unknown>;
}

function toFormValues(result: StorageProviderConfigResult): StorageFormValues {
  return {
    provider: result.provider,
    config: clearLoadedSecrets(
      result.config as Record<string, unknown> | undefined,
      STORAGE_SECRET_FIELDS
    ) as StorageFormValues['config']
  };
}

export const Storage = (): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm<StorageFormValues>();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('setting:manage');
  const [loading, setLoading] = useState(false);
  const [enabled, setEnabled] = useState(false);
  const [provider, setProvider] = useState<string>(defaultProvider);

  useEffect(() => {
    form.resetFields();
    setLoading(true);
    void getStorageConfig()
      .then((result) => {
        if (result?.enabled) {
          setEnabled(true);
          setProvider(result.provider ?? defaultProvider);
          form.setFieldsValue(toFormValues(result));
          return;
        }
        form.setFieldsValue({ provider });
      })
      .catch(() => undefined)
      .finally(() => setLoading(false));

    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [form]);

  const onProviderChange = async (value: string): Promise<void> => {
    setLoading(true);
    try {
      setProvider(value);
      form.resetFields();
      form.setFieldsValue({ provider: value });
      const result = await getStorageConfig();
      if (result?.enabled && value === result.provider) {
        setEnabled(true);
        form.setFieldsValue(toFormValues(result));
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <PageContainer content={t('pages.setting.storage.des')}>
      <Spin spinning={loading}>
        <ProCard
          title={t('pages.setting.storage_provider')}
          headerBordered
          variant="borderless"
          collapsed={!enabled}
          style={{ marginBottom: 24 }}
          extra={
            <ProFormSwitch
              noStyle
              labelAlign="right"
              fieldProps={{
                checked: enabled,
                disabled: !canManage,
                onChange: async (checked: boolean) => {
                  if (!canManage) {
                    return;
                  }
                  if (!checked) {
                    modal.confirm({
                      title: t('app.warn'),
                      icon: <WarningOutlined />,
                      content: t('pages.setting.storage_provider.switch.content'),
                      okText: t('app.confirm'),
                      okType: 'danger',
                      cancelText: t('app.cancel'),
                      centered: true,
                      onOk: async () => {
                        setLoading(true);
                        const { success } = await disableStorage().finally(() => {
                          setLoading(false);
                        });
                        if (success) {
                          setEnabled(false);
                          message.success(t('app.operation_success'));
                          setProvider(defaultProvider);
                          form.resetFields();
                          form.setFieldsValue({ provider: defaultProvider });
                        }
                      }
                    });
                    return;
                  }
                  setEnabled(checked);
                }
              }}
            />
          }
        >
          <div style={{ maxWidth: 1000, margin: '0 auto' }}>
            <ProForm<StorageFormValues>
              form={form}
              scrollToFirstError
              layout="horizontal"
              labelAlign="right"
              {...layout}
              readonly={!canManage}
              initialValues={{ provider: defaultProvider }}
              onReset={() => {
                form.resetFields();
                form.setFieldsValue({ provider });
              }}
              onValuesChange={(changed: Partial<StorageFormValues>) => {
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
                      ),
                      submitButtonProps: {
                        style: { display: enabled ? '' : 'none' }
                      },
                      resetButtonProps: {
                        style: { display: enabled ? '' : 'none' }
                      }
                    }
                  : false
              }
              onFinish={async (values) => {
                setLoading(true);
                try {
                  const { success } = await saveStorageConfig({
                    provider: values.provider as StorageConfigSaveParam['provider'],
                    config: omitUnchangedSecrets(
                      (values.config ?? {}) as Record<string, unknown>,
                      STORAGE_SECRET_FIELDS
                    ) as StorageConfigSaveParam['config']
                  });
                  if (success) {
                    message.success(t('app.save_success'));
                    return true;
                  }
                  return false;
                } finally {
                  setLoading(false);
                }
              }}
            >
              {enabled && (
                <>
                  <ProFormSegmented
                    name="provider"
                    label={t('pages.setting.storage_provider.provider')}
                    rules={[{ required: true }]}
                    request={async () => [
                      {
                        value: OssProvider.ALIYUN_OSS,
                        label: t('pages.setting.storage_provider.provider.aliyun_oss')
                      },
                      {
                        value: OssProvider.TENCENT_COS,
                        label: t('pages.setting.storage_provider.provider.tencent_cos')
                      },
                      {
                        value: OssProvider.QINIU_KODO,
                        label: t('pages.setting.storage_provider.provider.qiniu_kodo')
                      },
                      {
                        value: OssProvider.MINIO,
                        label: t('pages.setting.storage_provider.provider.minio')
                      },
                      {
                        value: OssProvider.S3,
                        label: t('pages.setting.storage_provider.provider.s3')
                      }
                    ]}
                  />
                  {provider === OssProvider.ALIYUN_OSS && <AliCloud />}
                  {provider === OssProvider.TENCENT_COS && <TencentCos />}
                  {provider === OssProvider.QINIU_KODO && <QiNiu />}
                  {provider === OssProvider.MINIO && <MinIo />}
                  {provider === OssProvider.S3 && <S3 />}
                </>
              )}
            </ProForm>
          </div>
        </ProCard>
      </Spin>
    </PageContainer>
  );
};

export default Storage;
