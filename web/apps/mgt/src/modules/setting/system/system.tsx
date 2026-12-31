import { CheckOutlined, DeleteOutlined, ReloadOutlined, UploadOutlined } from '@ant-design/icons';
import type { SystemConfigResult, SystemUiConfigResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import {
  Container,
  LOGIN_BACKGROUND_PRESETS,
  PageContainer,
  THEME_COLOR_PRESETS,
  useSystemConfig
} from '@brainid/site-ui';
import type { LoginBackgroundPreset } from '@brainid/site-ui';
import { FooterToolbar, ProCard, ProForm } from '@ant-design/pro-components';
import { App, Button, Form, Input, Radio, Select, Space, Spin, Switch, Upload } from 'antd';
import type { UploadProps } from 'antd';
import { createStyles } from 'antd-style';
import { useCallback, useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import {
  getSystemConfig,
  getSystemUiConfig,
  refreshSystemConfigCache,
  restoreSystemDefaults,
  restoreSystemUiDefaults,
  saveSystemConfig,
  saveSystemUiConfig
} from './service';

const MAX_ICON_BYTES = 2 * 1024 * 1024;
const DEFAULT_ICON_URL = '/ui-assets/BrainID.svg';
const DEFAULT_THEME_COLOR = '#ff7f16';
const layout = {
  labelCol: { span: 4 },
  wrapperCol: { span: 20 }
};

const BACKGROUND_LABEL_KEYS: Record<LoginBackgroundPreset, string> = {
  default: 'pages.setting.system.ui.login_background.default',
  warm: 'pages.setting.system.ui.login_background.warm',
  ocean: 'pages.setting.system.ui.login_background.ocean',
  forest: 'pages.setting.system.ui.login_background.forest',
  night: 'pages.setting.system.ui.login_background.night'
};

const THEME_COLOR_LABEL_KEYS: Record<string, string> = {
  '#ff7f16': 'pages.setting.system.ui.primary_color.orange',
  '#1677ff': 'pages.setting.system.ui.primary_color.blue',
  '#2f9e77': 'pages.setting.system.ui.primary_color.green',
  '#8c6ab2': 'pages.setting.system.ui.primary_color.purple',
  '#e5484d': 'pages.setting.system.ui.primary_color.red'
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
  }),
  backgroundOptions: css({
    display: 'grid',
    gridTemplateColumns: 'repeat(auto-fill, minmax(136px, 1fr))',
    gap: token.marginSM,
    width: '100%',
    '& .ant-radio-wrapper': {
      position: 'relative',
      display: 'block',
      margin: 0,
      padding: token.paddingXS,
      border: `1px solid ${token.colorBorderSecondary}`,
      borderRadius: token.borderRadiusLG,
      backgroundColor: token.colorBgContainer,
      cursor: 'pointer',
      transition: `border-color ${token.motionDurationMid}, box-shadow ${token.motionDurationMid}, background-color ${token.motionDurationMid}`,
      '&:hover': {
        borderColor: token.colorPrimaryBorder
      },
      '&:focus-within': {
        borderColor: token.colorPrimary,
        boxShadow: `0 0 0 2px ${token.controlOutline}`
      },
      '& .ant-radio': {
        position: 'absolute',
        width: 0,
        height: 0,
        margin: 0,
        opacity: 0,
        pointerEvents: 'none'
      },
      '& > span:last-child': {
        display: 'block',
        width: '100%',
        paddingInlineStart: 0
      }
    },
    '& .ant-radio-wrapper-checked': {
      borderColor: token.colorPrimary,
      backgroundColor: token.colorPrimaryBg,
      boxShadow: `0 0 0 2px ${token.controlOutline}`
    }
  }),
  backgroundThumb: css({
    display: 'block',
    width: '100%',
    height: 64,
    borderRadius: token.borderRadius,
    border: `1px solid ${token.colorBorderSecondary}`,
    backgroundSize: 'cover',
    backgroundPosition: 'center'
  }),
  optionLabel: css({
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    marginTop: token.marginXXS,
    color: token.colorText,
    fontSize: token.fontSize,
    fontWeight: 500
  }),
  selectedBadge: css({
    position: 'absolute',
    top: token.marginXS,
    right: token.marginXS,
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    width: 18,
    height: 18,
    borderRadius: '50%',
    backgroundColor: token.colorPrimary,
    color: token.colorWhite,
    fontSize: 10
  }),
  colorOptions: css({
    display: 'flex',
    flexWrap: 'wrap',
    gap: token.marginSM,
    '& .ant-radio-wrapper': {
      display: 'inline-flex',
      alignItems: 'center',
      margin: 0,
      padding: `${token.paddingXXS}px ${token.paddingSM}px`,
      border: `1px solid ${token.colorBorderSecondary}`,
      borderRadius: 'var(--brainid-radius-pill)',
      backgroundColor: token.colorBgContainer,
      cursor: 'pointer',
      transition: `border-color ${token.motionDurationMid}, box-shadow ${token.motionDurationMid}, background-color ${token.motionDurationMid}`,
      '&:hover': {
        borderColor: token.colorPrimaryBorder
      },
      '&:focus-within': {
        borderColor: token.colorPrimary,
        boxShadow: `0 0 0 2px ${token.controlOutline}`
      },
      '& .ant-radio': {
        position: 'absolute',
        width: 0,
        height: 0,
        margin: 0,
        opacity: 0,
        pointerEvents: 'none'
      },
      '& > span:last-child': {
        display: 'inline-flex',
        alignItems: 'center',
        paddingInlineStart: 0
      }
    },
    '& .ant-radio-wrapper-checked': {
      borderColor: token.colorPrimary,
      backgroundColor: token.colorPrimaryBg,
      boxShadow: `0 0 0 2px ${token.controlOutline}`
    }
  }),
  colorOptionContent: css({
    display: 'inline-flex',
    alignItems: 'center',
    gap: token.marginXS
  }),
  backgroundDefault: css({
    background:
      'linear-gradient(135deg, color-mix(in srgb, var(--brainid-accent) 32%, var(--brainid-surface-sunken)) 0%, var(--brainid-surface-sunken) 100%)'
  }),
  backgroundWarm: css({
    background: 'linear-gradient(135deg, #ff7f16 0%, #ffd6ad 100%)'
  }),
  backgroundOcean: css({
    background: 'linear-gradient(135deg, #1677ff 0%, #a9d4ff 100%)'
  }),
  backgroundForest: css({
    background: 'linear-gradient(135deg, #2f9e77 0%, #b8ebd3 100%)'
  }),
  backgroundNight: css({
    background: 'linear-gradient(135deg, #1f2937 0%, #64748b 100%)'
  }),
  colorSwatch: css({
    display: 'inline-block',
    flexShrink: 0,
    width: 16,
    height: 16,
    borderRadius: '50%',
    border: `1px solid ${token.colorBorderSecondary}`
  }),
  checkIcon: css({
    color: token.colorPrimary,
    fontSize: 12
  })
}));

interface InterfaceConfigFormValues {
  name: string;
  loginSubtitle?: string;
  loginBackground?: LoginBackgroundPreset;
  primaryColor?: string;
  footerText?: string;
  copyright?: string;
  themeMode?: 'light' | 'dark' | 'system';
  showFooter?: boolean;
}

const DEFAULT_APPEARANCE_VALUES: Partial<InterfaceConfigFormValues> = {
  loginSubtitle: '',
  loginBackground: 'default',
  primaryColor: DEFAULT_THEME_COLOR,
  footerText: '',
  copyright: '',
  themeMode: 'system',
  showFooter: true
};

function toAppearanceValues(result?: SystemUiConfigResult): Partial<InterfaceConfigFormValues> {
  if (!result) {
    return DEFAULT_APPEARANCE_VALUES;
  }
  return {
    loginSubtitle: result.loginSubtitle ?? '',
    loginBackground: (result.loginBackground ?? 'default') as LoginBackgroundPreset,
    primaryColor: result.primaryColor ?? DEFAULT_THEME_COLOR,
    footerText: result.footerText ?? '',
    copyright: result.copyright ?? '',
    themeMode: result.themeMode ?? 'system',
    showFooter: result.showFooter ?? true
  };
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

function uiTextError(value: unknown, maxLength: number): 'too_long' | 'invalid' | undefined {
  const raw = typeof value === 'string' ? value : '';
  const trimmed = raw.trim();
  if ([...trimmed].length > maxLength) {
    return 'too_long';
  }
  if (/[<>]/.test(trimmed) || /[\u0000-\u001f\u007f]/.test(trimmed)) {
    return 'invalid';
  }
  return undefined;
}

export const System = (): ReactElement => {
  const t = useTranslation();
  const { styles, cx } = useStyles();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('setting:manage');
  const { reload: reloadSystemConfig } = useSystemConfig();
  const [form] = Form.useForm<InterfaceConfigFormValues>();
  const selectedBackground = Form.useWatch('loginBackground', form);
  const selectedColor = Form.useWatch('primaryColor', form);
  const [config, setConfig] = useState<SystemConfigResult>();
  const [uiConfig, setUiConfig] = useState<SystemUiConfigResult>();
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [restoring, setRestoring] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const [selectedFile, setSelectedFile] = useState<File>();
  const [previewUrl, setPreviewUrl] = useState<string>();
  const [removeIcon, setRemoveIcon] = useState(false);

  const applyValues = useCallback(
    (nextConfig?: SystemConfigResult, nextUiConfig?: SystemUiConfigResult): void => {
      form.setFieldsValue({
        name: nextConfig?.name ?? 'BrainID',
        ...toAppearanceValues(nextUiConfig)
      });
    },
    [form]
  );

  const loadConfig = useCallback(async (): Promise<void> => {
    const [systemResult, uiResult] = await Promise.all([
      getSystemConfig(),
      getSystemUiConfig()
    ]);
    setConfig(systemResult);
    setUiConfig(uiResult);
    applyValues(systemResult, uiResult);
    setSelectedFile(undefined);
    setPreviewUrl(undefined);
    setRemoveIcon(false);
  }, [applyValues]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    void Promise.all([getSystemConfig(), getSystemUiConfig()])
      .then(([systemResult, uiResult]) => {
        if (!active) {
          return;
        }
        setConfig(systemResult);
        setUiConfig(uiResult);
        applyValues(systemResult, uiResult);
      })
      .catch(() => {
        if (active) {
          message.error(t('pages.setting.system.load_failed'));
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [applyValues, message, t]);

  const refreshBranding = useCallback(async (): Promise<void> => {
    await reloadSystemConfig().catch(() => undefined);
  }, [reloadSystemConfig]);

  const defaultIconUrl = config?.defaultIconUrl || DEFAULT_ICON_URL;
  const displayedIconUrl =
    previewUrl || (removeIcon ? defaultIconUrl : config?.iconUrl || DEFAULT_ICON_URL);
  const canRemoveIcon = Boolean(selectedFile || removeIcon || (config && !config.usingDefaultIcon));
  const backgroundThumbClasses: Record<LoginBackgroundPreset, string> = {
    default: styles.backgroundDefault,
    warm: styles.backgroundWarm,
    ocean: styles.backgroundOcean,
    forest: styles.backgroundForest,
    night: styles.backgroundNight
  };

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

  const handleSave = async (values: InterfaceConfigFormValues): Promise<void> => {
    const name = values.name.trim();
    setSaving(true);
    try {
      const systemResult = await saveSystemConfig({
        name,
        icon: selectedFile,
        removeIcon: selectedFile ? undefined : removeIcon || undefined
      });
      if (!systemResult.success) {
        message.error(systemResult.message || t('app.save_fail'));
        return;
      }
      const uiResult = await saveSystemUiConfig({
        loginSubtitle: values.loginSubtitle ?? '',
        loginBackground: values.loginBackground ?? 'default',
        primaryColor: values.primaryColor ?? DEFAULT_THEME_COLOR,
        footerText: values.footerText ?? '',
        copyright: values.copyright ?? '',
        themeMode: values.themeMode ?? 'system',
        showFooter: Boolean(values.showFooter)
      });
      if (!uiResult.success) {
        message.error(uiResult.message || t('app.save_fail'));
        await loadConfig();
        await refreshBranding();
        return;
      }
      message.success(t('pages.setting.system.saved'));
      await loadConfig();
      await refreshBranding();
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
          const systemResult = await restoreSystemDefaults();
          if (!systemResult.success) {
            message.error(systemResult.message || t('app.operation_failed'));
            return;
          }
          const uiResult = await restoreSystemUiDefaults();
          if (!uiResult.success) {
            message.error(uiResult.message || t('app.operation_failed'));
            await loadConfig();
            await refreshBranding();
            return;
          }
          message.success(t('pages.setting.system.restore.success'));
          await loadConfig();
          await refreshBranding();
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

  const textRule = (maxLength: number) => ({
    validator: async (_rule: unknown, value: unknown) => {
      const error = uiTextError(value, maxLength);
      if (error === 'too_long') {
        throw new Error(t('pages.setting.system.ui.text_too_long', { max: maxLength }));
      }
      if (error === 'invalid') {
        throw new Error(t('pages.setting.system.ui.text_invalid'));
      }
    }
  });

  const backgroundRule = {
    validator: async (_rule: unknown, value: unknown) => {
      if (
        typeof value !== 'string' ||
        !(LOGIN_BACKGROUND_PRESETS as readonly string[]).includes(value)
      ) {
        throw new Error(t('pages.setting.system.ui.background_invalid'));
      }
    }
  };

  const colorRule = {
    validator: async (_rule: unknown, value: unknown) => {
      if (
        typeof value !== 'string' ||
        !(THEME_COLOR_PRESETS as readonly string[]).includes(value)
      ) {
        throw new Error(t('pages.setting.system.ui.color_invalid'));
      }
    }
  };

  return (
    <PageContainer
      content={t('pages.setting.system.desc')}
      extra={
        canManage
          ? [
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
            ]
          : []
      }
    >
      <ProCard>
        <Container>
          <ProForm<InterfaceConfigFormValues>
            form={form}
            scrollToFirstError
            {...layout}
            layout="horizontal"
            labelAlign="left"
            readonly={!canManage}
            initialValues={{ name: 'BrainID', ...DEFAULT_APPEARANCE_VALUES }}
            onFinish={(values) => void handleSave(values)}
            submitter={
              canManage
                ? {
                    searchConfig: { submitText: t('app.save') },
                    submitButtonProps: { loading: saving },
                    resetButtonProps: { style: { display: 'none' } },
                    render: (_, dom) => (
                      <FooterToolbar>{dom.map((item) => item)}</FooterToolbar>
                    )
                  }
                : false
            }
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
                      {canManage && (
                        <>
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
                        </>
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
              <Form.Item
                name="loginSubtitle"
                label={t('pages.setting.system.ui.login_subtitle')}
                rules={[textRule(120)]}
              >
                <Input
                  placeholder={t('pages.setting.system.ui.login_subtitle.placeholder')}
                />
              </Form.Item>
              <Form.Item
                name="loginBackground"
                label={t('pages.setting.system.ui.login_background')}
                extra={t('pages.setting.system.ui.login_background.extra')}
                rules={[backgroundRule]}
              >
                <Radio.Group className={styles.backgroundOptions}>
                  {LOGIN_BACKGROUND_PRESETS.map((preset) => (
                    <Radio key={preset} value={preset}>
                      <span
                        aria-hidden="true"
                        className={cx(styles.backgroundThumb, backgroundThumbClasses[preset])}
                      />
                      <span className={styles.optionLabel}>
                        {t(BACKGROUND_LABEL_KEYS[preset])}
                      </span>
                      {selectedBackground === preset && (
                        <span aria-hidden="true" className={styles.selectedBadge}>
                          <CheckOutlined />
                        </span>
                      )}
                    </Radio>
                  ))}
                </Radio.Group>
              </Form.Item>
              <Form.Item
                name="primaryColor"
                label={t('pages.setting.system.ui.primary_color')}
                extra={t('pages.setting.system.ui.primary_color.extra')}
                rules={[colorRule]}
              >
                <Radio.Group className={styles.colorOptions}>
                  {THEME_COLOR_PRESETS.map((color) => (
                    <Radio key={color} value={color}>
                      <span className={styles.colorOptionContent}>
                        <span
                          aria-hidden="true"
                          className={styles.colorSwatch}
                          style={{ backgroundColor: color }}
                        />
                        <span>{t(THEME_COLOR_LABEL_KEYS[color])}</span>
                        {selectedColor === color && (
                          <CheckOutlined aria-hidden="true" className={styles.checkIcon} />
                        )}
                      </span>
                    </Radio>
                  ))}
                </Radio.Group>
              </Form.Item>
              <Form.Item
                name="footerText"
                label={t('pages.setting.system.ui.footer_text')}
                rules={[textRule(300)]}
              >
                <Input placeholder={t('pages.setting.system.ui.footer_text.placeholder')} />
              </Form.Item>
              <Form.Item
                name="copyright"
                label={t('pages.setting.system.ui.copyright')}
                rules={[textRule(300)]}
              >
                <Input placeholder={t('pages.setting.system.ui.copyright.placeholder')} />
              </Form.Item>
              <Form.Item
                name="themeMode"
                label={t('pages.setting.system.ui.theme_mode')}
              >
                <Select
                  options={[
                    {
                      value: 'light',
                      label: t('pages.setting.system.ui.theme_mode.light')
                    },
                    {
                      value: 'dark',
                      label: t('pages.setting.system.ui.theme_mode.dark')
                    },
                    {
                      value: 'system',
                      label: t('pages.setting.system.ui.theme_mode.system')
                    }
                  ]}
                />
              </Form.Item>
              <Form.Item
                name="showFooter"
                label={t('pages.setting.system.ui.show_footer')}
                valuePropName="checked"
              >
                <Switch />
              </Form.Item>
            </Spin>
          </ProForm>
        </Container>
      </ProCard>
    </PageContainer>
  );
};

export default System;
