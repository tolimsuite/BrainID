import { WarningOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import {
  EditableProTable,
  FooterToolbar,
  ModalForm,
  ProCard,
  ProForm,
  ProFormSegmented,
  ProFormSwitch,
  ProFormText
} from '@ant-design/pro-components';
import type { ActionType, EditableFormInstance, ProColumns } from '@ant-design/pro-components';
import { App, Form, Segmented, Space, Spin } from 'antd';
import { useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import type { SmsProviderSaveParam, TemplateConfig } from '@brainid/api-client';

import { useAdministratorPermission } from '@/components/administrator-permission';
import { SMS_SECRET_FIELDS, clearLoadedSecrets, omitUnchangedSecrets } from '@/utils/secret';

import { Language, SmsProvider as SmsProviderEnum } from '../../constant';
import type { SmsTemplateRow } from '../../data';
import {
  disableSmsProvider,
  getSmsProviderConfig,
  getSmsTemplateList,
  saveSmsProviderConfig,
  smsTest
} from '../../service';
import AliCloud from './ali-cloud';
import QiNiu from './qi-niu';
import Tencent from './tencent';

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

const defaultProvider = SmsProviderEnum.ALIYUN;

interface SmsTestModalData {
  type: string;
  name: string;
  content: string;
}

interface TestModalProps {
  data: SmsTestModalData;
  visible: boolean;
  onCancel: () => void;
}

const TestModal = ({ data, visible, onCancel }: TestModalProps): ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();
  return (
    <ModalForm<{ phone?: string }>
      width={600}
      open={visible}
      layout="horizontal"
      modalProps={{ onCancel, destroyOnHidden: true }}
      labelAlign="left"
      labelCol={{ span: 4 }}
      wrapperCol={{ span: 20 }}
      key={data.type}
      title={t('pages.setting.message.sms_provider.send_scene.modal.from')}
      initialValues={{ type: data.type, name: data.name, content: data.content }}
      onFinish={async (values) => {
        const { success, message: errorMessage } = await smsTest(
          values.phone ?? '',
          data.type
        );
        if (success) {
          message.success(
            t('pages.setting.message.sms_provider.send_scene.modal.test.message')
          );
          onCancel();
          return;
        }
        message.error(errorMessage ?? t('app.operation_failed'));
      }}
    >
      <ProFormText name="type" hidden />
      <ProFormText
        label={t('pages.setting.message.sms_provider.send_scene.modal.from.phone')}
        name="phone"
        rules={[{ required: true }]}
      />
      <ProFormText
        label={t('pages.setting.message.sms_provider.send_scene.modal.from.name')}
        name="name"
        readonly
      />
      <ProFormText
        label={t('pages.setting.message.sms_provider.send_scene.modal.from.content')}
        name="content"
        readonly
      />
    </ModalForm>
  );
};

export interface SmsProviderProps {
  visible: boolean;
}

export const SmsProvider = ({ visible }: SmsProviderProps): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm();
  const editorFormRef = useRef<EditableFormInstance<SmsTemplateRow>>(undefined);
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('setting:manage');
  const actionRef = useRef<ActionType>(undefined);
  const [provider, setProvider] = useState<string>(defaultProvider);
  const [smsTestModalVisible, setSmsTestModalVisible] = useState(false);
  const [smsTestModalData, setSmsTestModalData] = useState<SmsTestModalData>({
    type: '',
    name: '',
    content: ''
  });
  const [loading, setLoading] = useState(false);
  const [enabled, setEnabled] = useState(false);
  const [language, setLanguage] = useState<string>(Language.ZH);
  const [editableKeys, setEditableKeys] = useState<React.Key[]>();
  const [smsTemplateList, setSmsTemplateList] = useState<SmsTemplateRow[]>();

  const columns: ProColumns<SmsTemplateRow>[] = [
    {
      dataIndex: 'name',
      title: t('pages.setting.message.sms_provider.send_scene.columns.name'),
      fixed: 'left',
      width: 150,
      editable: false
    },
    {
      dataIndex: 'content',
      title: t('pages.setting.message.sms_provider.send_scene.columns.content'),
      copyable: true,
      editable: false
    },
    {
      dataIndex: 'code',
      title: t('pages.setting.message.sms_provider.send_scene.columns.code'),
      width: 130,
      fixed: 'right'
    },
    {
      title: t('pages.setting.message.sms_provider.send_scene.columns.center'),
      fixed: 'right',
      align: 'center',
      width: 90,
      editable: false,
      render: (_dom, row) =>
        canManage ? [
        <a
          key={row.type}
          onClick={async () => {
            try {
              await form.validateFields();
            } catch {
              return;
            }
            const fieldValue = row.type
              ? editorFormRef.current?.getFieldValue(row.type as never)
              : undefined;
            if (!fieldValue?.code) {
              message.warning(
                t('pages.setting.message.sms_provider.send_scene.columns.center.warning')
              );
              return;
            }
            setSmsTestModalVisible(true);
            setSmsTestModalData({
              type: row.type ?? '',
              name: row.name ?? '',
              content: row.content ?? ''
            });
          }}
         href="#" onClickCapture={(event) => event.preventDefault()}>
          {t('app.test')}
        </a>
      ] : ['-']
    }
  ];

  const fetchSmsTemplateList = async (local: string, selectedProvider: string): Promise<void> => {
    const result = await getSmsTemplateList(local);
    let list = result;
    if (selectedProvider === SmsProviderEnum.TENCENT) {
      list = result.map((item) => {
        let index = 0;
        return {
          ...item,
          content: (item.content ?? '').replace(/\$\{(.*?)}/g, () => {
            index += 1;
            return `{${index}}`;
          })
        };
      });
    }
    setSmsTemplateList(list);
    setEditableKeys(list.map((item) => item.type ?? ''));
  };

  const fillCodes = (templates?: TemplateConfig[]): void => {
    templates?.forEach((item) => {
      editorFormRef.current?.setFieldsValue({ [item.type ?? '']: { code: item.code } } as never);
    });
  };

  useEffect(() => {
    if (visible) {
      setLoading(true);
      void getSmsProviderConfig()
        .then(async (result) => {
          setEnabled(Boolean(result?.enabled));
          if (result?.enabled) {
            form.setFieldsValue({
              ...clearLoadedSecrets(
                result.config as unknown as Record<string, unknown>,
                SMS_SECRET_FIELDS
              ),
              provider: result.provider
            });
            setProvider(result.provider ?? defaultProvider);
            setLanguage(result.language ?? Language.ZH);
            await fetchSmsTemplateList(result.language ?? Language.ZH, result.provider ?? '');
            fillCodes(result.templates);
            return;
          }
          await fetchSmsTemplateList(language, provider);
          form.setFieldsValue({ provider });
        })
        .catch(() => undefined)
        .finally(() => setLoading(false));
    }

    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [visible]);

  return (
    <Spin spinning={loading}>
      {canManage && (
        <TestModal
          data={smsTestModalData}
          visible={smsTestModalVisible}
          onCancel={() => {
            setSmsTestModalVisible(false);
          }}
        />
      )}
      <ProCard
        title={t('pages.setting.message.sms_provider')}
        headerBordered
        variant="borderless"
        collapsed={!enabled}
        style={{ marginBottom: 24 }}
        extra={
          <ProFormSwitch
            noStyle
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
                    content: t('pages.setting.message.sms_provider.form.switch.content'),
                    okText: t('app.confirm'),
                    okType: 'danger',
                    cancelText: t('app.cancel'),
                    centered: true,
                    onOk: async () => {
                      setLoading(true);
                      const { success } = await disableSmsProvider().finally(() => {
                        setLoading(false);
                      });
                      if (success) {
                        setEnabled(checked);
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
          <ProForm
            form={form}
            scrollToFirstError
            layout="horizontal"
            {...layout}
            labelAlign="right"
            readonly={!canManage}
            onReset={() => {
              form.resetFields();
              form.setFieldsValue({ provider });
              editorFormRef.current?.resetFields();
            }}
            onValuesChange={(changed: { provider?: string }) => {
              if (changed.provider) {
                void (async () => {
                  setLoading(true);
                  try {
                    setProvider(changed.provider as string);
                    form.resetFields();
                    form.setFieldsValue({ provider: changed.provider });
                    editorFormRef.current?.resetFields();
                    const result = await getSmsProviderConfig();
                    if (result?.enabled && result.provider === changed.provider) {
                      form.setFieldsValue({
                        ...clearLoadedSecrets(
                          result.config as unknown as Record<string, unknown>,
                          SMS_SECRET_FIELDS
                        ),
                        provider: result.provider
                      });
                      setLanguage(result.language ?? Language.ZH);
                      await fetchSmsTemplateList(
                        result.language ?? Language.ZH,
                        changed.provider as string
                      );
                      fillCodes(result.templates);
                    }
                    if (result?.provider !== changed.provider) {
                      setLanguage(Language.ZH);
                      await fetchSmsTemplateList(Language.ZH, changed.provider as string);
                    }
                  } finally {
                    setLoading(false);
                  }
                })();
              }
            }}
            submitter={
              canManage
                ? {
                    render: (_props, dom) => (
                      <FooterToolbar>{dom.map((item) => item)}</FooterToolbar>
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
            onFinish={async (values: Record<string, unknown>) => {
              const templates: TemplateConfig[] = [];
              editableKeys?.forEach((key) => {
                const fieldValue = editorFormRef.current?.getFieldValue(key as never);
                if (fieldValue !== undefined) {
                  templates.push({
                    type: String(key) as TemplateConfig['type'],
                    code: fieldValue?.code
                  });
                }
              });
              setLoading(true);
              try {
                const { success } = await saveSmsProviderConfig({
                  provider: values.provider as SmsProviderSaveParam['provider'],
                  config: omitUnchangedSecrets(
                    values,
                    SMS_SECRET_FIELDS
                  ) as unknown as SmsProviderSaveParam['config'],
                  templates,
                  language: language as SmsProviderSaveParam['language']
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
            <ProFormSegmented
              name="provider"
              label={t('pages.setting.message.sms_provider.provider')}
              rules={[{ required: true }]}
              request={async () => [
                {
                  value: SmsProviderEnum.ALIYUN,
                  label: t('pages.setting.message.sms_provider.provider.aliyun')
                },
                {
                  value: SmsProviderEnum.TENCENT,
                  label: t('pages.setting.message.sms_provider.provider.tencent')
                },
                {
                  value: SmsProviderEnum.QI_NIU,
                  label: t('pages.setting.message.sms_provider.provider.qi_niu')
                }
              ]}
            />
            {provider === SmsProviderEnum.ALIYUN && <AliCloud />}
            {provider === SmsProviderEnum.TENCENT && <Tencent />}
            {provider === SmsProviderEnum.QI_NIU && <QiNiu />}
          </ProForm>
          <br />
          <ProCard
            title={t('pages.setting.message.sms_provider.send_scene')}
            extra={
              <Space>
                <span>{t('pages.setting.message.send_language')}</span>
                <Segmented
                  key="radio"
                  value={language}
                  onChange={(value) => {
                    setLanguage(value as string);
                    setLoading(true);
                    editorFormRef.current?.resetFields();
                    void fetchSmsTemplateList(value as string, provider).then(() => {
                      void getSmsProviderConfig().then((result) => {
                        if (result?.enabled && result.provider === provider) {
                          if (result.language === value) {
                            fillCodes(result.templates);
                          }
                        }
                        setLoading(false);
                      });
                    });
                  }}
                  options={[
                    { value: Language.ZH, label: t('pages.setting.message.language.zh') },
                    { value: Language.EN, label: t('pages.setting.message.language.en') }
                  ]}
                />
              </Space>
            }
          >
            <EditableProTable<SmsTemplateRow>
              actionRef={actionRef}
              columns={columns}
              editableFormRef={editorFormRef}
              scroll={{ x: 1200 }}
              cardProps={{ styles: { body: { padding: 0 } } }}
              value={smsTemplateList}
              onChange={(value) => {
                setSmsTemplateList([...(value as readonly SmsTemplateRow[])]);
              }}
              rowKey="type"
              pagination={false}
              options={false}
              editable={
                canManage
                  ? {
                      type: 'multiple',
                      editableKeys
                    }
                  : undefined
              }
              recordCreatorProps={false}
              search={false}
            />
          </ProCard>
        </div>
      </ProCard>
    </Spin>
  );
};

export default SmsProvider;
