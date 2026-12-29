import { DeleteOutlined, ReloadOutlined, UploadOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Container, PageContainer, useSystemConfig } from '@brainid/site-ui';
import { FooterToolbar, ProCard, ProForm } from '@ant-design/pro-components';
import { App, Button, Form, Input, Space, Spin, Upload } from 'antd';
import type { UploadProps } from 'antd';
import { createStyles } from 'antd-style';
import { useCallback, useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import type { SystemConfigResult } from '@brainid/api-client';

import {
  getSystemConfig,
  refreshSystemConfigCache,
  restoreSystemDefaults,
  saveSystemConfig
} from './service';

const MAX_ICON_BYTES = 2 * 1024 * 1024;
const DEFAULT_ICON_URL = '/ui-assets/BrainID.svg';
const layout = {
  labelCol: { span: 4 },
  wrapperCol: { span: 20 }
};

const useStyles = createStyles(({ token, css }) => ({
  iconRow: css({
    display: 'flex',
    flexWrap: 'wrap',
    alignItems: 'center',
    gap: token.marginSM
  }),
  iconPreview: css({
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    width: 96,
    height: 96,
    overflow: 'hidden',
    border: `1px solid ${token.colorBorderSecondary}`,
    borderRadius: token.borderRadiusLG,
    backgroundColor: token.colorBgContainer,
    '& img': {
      width: '100%',
      height: '100%',
      objectFit: 'contain'
    }
  }),
  hint: css({
    color: token.colorTextTertiary,
    fontSize: token.fontSizeSM
  }),
  fileName: css({
    color: token.colorTextSecondary,
    fontSize: token.fontSizeSM
  })
}));

interface SystemConfigFormValues {
  name: string;
}

function validateName(value: unknown, t: (key: string) => string): string | undefined {
  const raw = typeof value === 'string' ? value : '';
  const trimmed = raw.trim();
  if (!trimmed) {
    return t('pages.setting.system.name.required');
  }
  if ([...trimmed].length > 50) {
    return t('pages.setting.system.name.too_long');
  }
  if (/[<>]/.test(trimmed) || /[\u0000-\u001f\u007f]/.test(trimmed)) {
    return t('pages.setting.system.name.invalid');
  }
  return undefined;
}

export const System = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const { message, modal } = App.useApp();
  const { reload: reloadSystemConfig } = useSystemConfig();
  const [form] = Form.useForm<SystemConfigFormValues>();
  const [config, setConfig] = useState<SystemConfigResult>();
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [restoring, setRestoring] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const [selectedFile, setSelectedFile] = useState<File>();
  const [previewUrl, setPreviewUrl] = useState<string>();
  const [removeIcon, setRemoveIcon] = useState(false);

  const loadConfig = useCallback(async (): Promise<void> => {
    const result = await getSystemConfig();
    if (result) {
      setConfig(result);
      form.setFieldsValue({ name: result.name ?? 'BrainID' });
    }
    setSelectedFile(undefined);
    setPreviewUrl(undefined);
    setRemoveIcon(false);
  }, [form]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    void getSystemConfig()
      .then((result) => {
        if (!active || !result) {
          return;
        }
        setConfig(result);
        form.setFieldsValue({ name: result.name ?? 'BrainID' });
      })
      .catch(() => undefined)
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [form]);

  const refreshBranding = useCallback(async (): Promise<void> => {
    await reloadSystemConfig().catch(() => undefined);
  }, [reloadSystemConfig]);

  const defaultIconUrl = config?.defaultIconUrl || DEFAULT_ICON_URL;
  const displayedIconUrl =
    previewUrl || (removeIcon ? defaultIconUrl : config?.iconUrl || DEFAULT_ICON_URL);
  const canRemoveIcon = Boolean(selectedFile || removeIcon || (config && !config.usingDefaultIcon));

  const handleBeforeUpload: UploadProps['beforeUpload'] = (file) => {
    const typeAllowed = [
      'image/png',
      'image/jpeg',
      'image/svg+xml',
      'image/x-icon',
      'image/vnd.microsoft.icon'
    ].includes(file.type);
    const extensionAllowed = /\.(png|jpe?g|svg|ico)$/i.test(file.name);
    if (!typeAllowed && !extensionAllowed) {
      message.error(t('pages.setting.system.icon.invalid_type'));
      return false;
    }
    if (file.size > MAX_ICON_BYTES) {
      message.error(t('pages.setting.system.icon.too_large'));
      return false;
    }
    setSelectedFile(file);
    setRemoveIcon(false);
    const reader = new FileReader();
    reader.onload = () => {
      setPreviewUrl(typeof reader.result === 'string' ? reader.result : undefined);
    };
    reader.readAsDataURL(file);
    return false;
  };

  const handleRemoveIcon = (): void => {
    setSelectedFile(undefined);
    setPreviewUrl(undefined);
    setRemoveIcon(true);
  };

  const handleReset = (): void => {
    if (config) {
      form.setFieldsValue({ name: config.name ?? 'BrainID' });
    }
    setSelectedFile(undefined);
    setPreviewUrl(undefined);
    setRemoveIcon(false);
  };

  const handleSave = async (values: SystemConfigFormValues): Promise<void> => {
    const name = values.name.trim();
    setSaving(true);
    try {
      const result = await saveSystemConfig({
        name,
        icon: selectedFile,
        removeIcon: selectedFile ? undefined : removeIcon || undefined
      });
      if (result.success) {
        message.success(t('pages.setting.system.saved'));
        await loadConfig();
        await refreshBranding();
      } else {
        message.error(result.message || t('app.save_fail'));
      }
    } catch {
      message.error(t('app.save_fail'));
    } finally {
      setSaving(false);
    }
  };

  const handleRestore = (): void => {
    modal.confirm({
      title: t('pages.setting.system.restore.confirm_title'),
      content: t('pages.setting.system.restore.confirm_content'),
      okText: t('app.confirm'),
      cancelText: t('app.cancel'),
      onOk: async () => {
        setRestoring(true);
        try {
          const result = await restoreSystemDefaults();
          if (result.success) {
            message.success(t('pages.setting.system.restore.success'));
            await loadConfig();
            await refreshBranding();
          } else {
            message.error(result.message || t('app.operation_failed'));
          }
        } catch {
          message.error(t('app.operation_failed'));
        } finally {
          setRestoring(false);
        }
      }
    });
  };

  const handleRefreshCache = async (): Promise<void> => {
    setRefreshing(true);
    try {
      const result = await refreshSystemConfigCache();
      if (result.success) {
        message.success(t('pages.setting.system.refresh_cache.success'));
        await refreshBranding();
      } else {
        message.error(result.message || t('app.operation_failed'));
      }
    } catch {
      message.error(t('app.operation_failed'));
    } finally {
      setRefreshing(false);
    }
  };

  return (
    <PageContainer
      content={t('pages.setting.system.desc')}
      extra={[
        <Button
          key="refresh"
          icon={<ReloadOutlined />}
          loading={refreshing}
          onClick={() => void handleRefreshCache()}
        >
          {t('pages.setting.system.refresh_cache')}
        </Button>,
        <Button
          key="restore"
          danger
          loading={restoring}
          onClick={handleRestore}
        >
          {t('pages.setting.system.restore')}
        </Button>
      ]}
    >
      <ProCard>
        <Container>
          <ProForm<SystemConfigFormValues>
            form={form}
            scrollToFirstError
            {...layout}
            layout="horizontal"
            labelAlign="left"
            onFinish={(values) => void handleSave(values)}
            submitter={{
              searchConfig: { submitText: t('app.save') },
              submitButtonProps: { loading: saving },
              resetButtonProps: { style: { display: 'none' } },
              render: (_, dom) => (
                <FooterToolbar
                  extra={
                    <Button onClick={handleReset} disabled={saving}>
                      {t('pages.setting.system.reset')}
                    </Button>
                  }
                >
                  {dom.map((item) => item)}
                </FooterToolbar>
              )
            }}
          >
            <Spin spinning={loading}>
              <Form.Item
                name="name"
                label={t('pages.setting.system.name')}
                rules={[
                  {
                    validator: async (_rule, value) => {
                      const error = validateName(value, t);
                      if (error) {
                        throw new Error(error);
                      }
                    }
                  }
                ]}
              >
                <Input
                  maxLength={50}
                  showCount
                  placeholder={t('pages.setting.system.name.placeholder')}
                />
              </Form.Item>
              <Form.Item
                label={t('pages.setting.system.icon')}
                extra={t('pages.setting.system.icon.desc')}
              >
                <Space direction="vertical" size="middle" style={{ width: '100%' }}>
                  <div className={styles.iconRow}>
                    <div className={styles.iconPreview}>
                      <img src={displayedIconUrl} alt={t('pages.setting.system.icon')} />
                    </div>
                    <Space wrap>
                      <Upload
                        accept="image/png,image/jpeg,image/svg+xml,image/x-icon,.png,.jpg,.jpeg,.svg,.ico"
                        maxCount={1}
                        showUploadList={false}
                        beforeUpload={handleBeforeUpload}
                      >
                        <Button icon={<UploadOutlined />}>
                          {t(
                            selectedFile
                              ? 'pages.setting.system.icon.replace'
                              : 'pages.setting.system.icon.upload'
                          )}
                        </Button>
                      </Upload>
                      {canRemoveIcon && (
                        <Button
                          danger
                          icon={<DeleteOutlined />}
                          disabled={removeIcon}
                          onClick={handleRemoveIcon}
                        >
                          {t('pages.setting.system.icon.remove')}
                        </Button>
                      )}
                    </Space>
                    <div>
                      {selectedFile ? (
                        <div className={styles.fileName}>{selectedFile.name}</div>
                      ) : (
                        <div className={styles.hint}>
                          {removeIcon || config?.usingDefaultIcon
                            ? t('pages.setting.system.icon.default')
                            : t('pages.setting.system.icon.current')}
                        </div>
                      )}
                    </div>
                  </div>
                </Space>
              </Form.Item>
            </Spin>
          </ProForm>
        </Container>
      </ProCard>
    </PageContainer>
  );
};

export default System;
