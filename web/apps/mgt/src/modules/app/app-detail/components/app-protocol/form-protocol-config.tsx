import { useTranslation } from '@brainid/site-i18n/react';
import { Alert } from '@brainid/site-ui';
import { generateUuid, omit } from '@brainid/site-utils';
import {
  EditableProTable,
  FooterToolbar,
  ProCard,
  ProForm,
  ProFormDependency,
  ProFormRadio,
  ProFormSelect,
  ProFormText
} from '@ant-design/pro-components';
import type { ProColumns } from '@ant-design/pro-components';
import { App, Form, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { FormEncryptType } from '../../constant';
import { useAdministratorPermission } from '@/components/administrator-permission';

import type { GetApp } from '../../data';
import { getAppConfig, saveAppConfig } from '../../service';
import FormConfigAbout from './form-config-about';

const layout = {
  labelCol: { span: 6 },
  wrapperCol: { span: 14 }
};

interface OtherFieldRow {
  key: string;
  fieldName?: string;
  fieldValue?: string;
}

export interface FormProtocolConfigProps {
  app: GetApp;
}

export const FormProtocolConfig = ({ app }: FormProtocolConfigProps): ReactElement => {
  const t = useTranslation();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('app:manage');
  const { message } = App.useApp();
  const { id, template } = app;
  const [form] = Form.useForm();
  const [otherFieldTableForm] = Form.useForm();
  const [loading, setLoading] = useState(true);
  const [otherFieldEditableKeys, setOtherFieldEditableKeys] = useState<React.Key[]>([]);
  const [protocolEndpoint, setProtocolEndpoint] = useState<Record<string, string>>({});

  const getConfig = async (): Promise<void> => {
    setLoading(true);
    try {
      const result = await getAppConfig(id);
      if (!result) {
        return;
      }
      form.setFieldsValue({ ...omit(result, 'protocolEndpoint', 'otherField'), appId: id });
      setProtocolEndpoint((result.protocolEndpoint ?? {}) as Record<string, string>);
      const otherField = result.otherField as OtherFieldRow[] | undefined;
      if (otherField) {
        const rows = otherField.map((item) => ({
          key: generateUuid(),
          fieldValue: item.fieldValue,
          fieldName: item.fieldName
        }));
        form.setFieldsValue({ otherField: rows });
        setOtherFieldEditableKeys(rows.map((item) => item.key));
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void getConfig();

  }, []);

  return (
    <Spin spinning={loading}>
      <ProForm
        readonly={!canManage}
        form={form}
        requiredMark
        layout="horizontal"
        labelAlign="right"
        {...layout}
        scrollToFirstError
        onFinish={async (values) => {
          await otherFieldTableForm.validateFields();
          setLoading(true);
          const { success } = await saveAppConfig({
            id,
            template: template ?? '',
            config: omit(values, 'id', 'template')
          }).finally(() => {
            setLoading(false);
          });
          if (success) {
            message.success(t('app.save_success'));
            await getConfig();
            return true;
          }
          message.error(t('app.save_fail'));
          return false;
        }}
        submitter={
          canManage
            ? {
                render: (_, dom) => <FooterToolbar>{dom.map((item) => item)}</FooterToolbar>
              }
            : false
        }
      >
        <ProCard>
          <Alert
            banner
            type="grey"
            showIcon
            message={
              <span>
                {t('app.issue')}
                {t('app.disposition')} {t('pages.app.config.detail.protocol_config.form')}。
              </span>
            }
          />
          <br />
          <ProFormText name="appId" hidden />
          <ProFormText
            name="loginUrl"
            label={t('pages.app.config.detail.protocol_config.form.login_url')}
            placeholder={t(
              'pages.app.config.detail.protocol_config.form.login_url.placeholder'
            )}
            extra={t('pages.app.config.detail.protocol_config.form.login_url.extra')}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.form.login_url.rule.0.message'
                )
              },
              {
                type: 'url',
                message: t(
                  'pages.app.config.detail.protocol_config.form.login_url.rule.1.message'
                )
              }
            ]}
          />
          <ProFormRadio.Group
            name="submitType"
            label={t('pages.app.config.detail.protocol_config.form.submit_type')}
            initialValue="post"
            options={[{ value: 'post', label: 'POST' }]}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.form.submit_type.rule.0.message'
                )
              }
            ]}
          />
          <ProFormText
            name="usernameField"
            label={t('pages.app.config.detail.protocol_config.form.username_field')}
            placeholder={t(
              'pages.app.config.detail.protocol_config.form.username_field.placeholder'
            )}
            extra={t('pages.app.config.detail.protocol_config.form.username_field.extra')}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.form.username_field.rule.0.message'
                )
              }
            ]}
          />
          <ProFormText
            name="passwordField"
            label={t('pages.app.config.detail.protocol_config.form.password_field')}
            placeholder={t(
              'pages.app.config.detail.protocol_config.form.password_field.placeholder'
            )}
            extra={t('pages.app.config.detail.protocol_config.form.password_field.extra')}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.form.password_field.rule.0.message'
                )
              }
            ]}
          />
          <ProFormSelect
            label={t(
              'pages.app.config.detail.protocol_config.form.password_encrypt_type'
            )}
            name="passwordEncryptType"
            options={[
              { value: FormEncryptType.aes, label: 'AES' },
              { value: FormEncryptType.base64, label: 'BASE64' },
              { value: FormEncryptType.md5, label: 'MD5' }
            ]}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.form.password_encrypt_type.rule.0.message'
                )
              }
            ]}
            extra={t(
              'pages.app.config.detail.protocol_config.form.password_encrypt_type.extra'
            )}
          />
          <ProFormDependency name={['passwordEncryptType']}>
            {({ passwordEncryptType }: { passwordEncryptType?: string }) =>
              passwordEncryptType === FormEncryptType.aes ? (
                <ProFormText
                  label={t(
                    'pages.app.config.detail.protocol_config.form.password_encrypt_key'
                  )}
                  name="passwordEncryptKey"
                  extra={t(
                    'pages.app.config.detail.protocol_config.form.password_encrypt_key.extra'
                  )}
                  rules={[
                    {
                      required: true,
                      message: t(
                        'pages.app.config.detail.protocol_config.form.password_encrypt_key.rule.0.message'
                      )
                    }
                  ]}
                />
              ) : (
                <></>
              )
            }
          </ProFormDependency>
          <ProFormSelect
            label={t(
              'pages.app.config.detail.protocol_config.form.username_encrypt_type'
            )}
            name="usernameEncryptType"
            options={[
              { value: FormEncryptType.aes, label: 'AES' },
              { value: FormEncryptType.base64, label: 'BASE64' }
            ]}
            fieldProps={{ allowClear: true }}
            extra={t(
              'pages.app.config.detail.protocol_config.form.username_encrypt_type.extra'
            )}
          />
          <ProFormDependency name={['usernameEncryptType']}>
            {({ usernameEncryptType }: { usernameEncryptType?: string }) =>
              usernameEncryptType === FormEncryptType.aes ? (
                <ProFormText
                  label={t(
                    'pages.app.config.detail.protocol_config.form.username_encrypt_key'
                  )}
                  name="usernameEncryptKey"
                  extra={t(
                    'pages.app.config.detail.protocol_config.form.username_encrypt_key.extra'
                  )}
                  rules={[
                    {
                      required: true,
                      message: t(
                        'pages.app.config.detail.protocol_config.form.username_encrypt_key.rule.0.message'
                      )
                    }
                  ]}
                />
              ) : (
                <></>
              )
            }
          </ProFormDependency>
          <ProForm.Item
            label={t('pages.app.config.detail.protocol_config.form.other_field')}
            name="otherField"
            trigger="onValuesChange"
          >
            <EditableProTable<OtherFieldRow>
              rowKey="key"
              toolBarRender={false}
              scroll={{ x: 500 }}
              columns={
                [
                  {
                    title: t(
                      'pages.app.config.detail.protocol_config.form.other_field.columns.field_name'
                    ),
                    dataIndex: 'fieldName',
                    fieldProps: { allowClear: false },
                    formItemProps: {
                      rules: [
                        {
                          required: true,
                          message: t(
                            'pages.app.config.detail.protocol_config.form.other_field.columns.field_name.rule.0'
                          )
                        }
                      ]
                    }
                  },
                  {
                    title: t(
                      'pages.app.config.detail.protocol_config.form.other_field.columns.field_value'
                    ),
                    key: 'fieldValue',
                    dataIndex: 'fieldValue',
                    ellipsis: true,
                    formItemProps: {
                      rules: [
                        {
                          required: true,
                          message: t(
                            'pages.app.config.detail.protocol_config.form.other_field.columns.field_value.rule.0'
                          )
                        }
                      ]
                    }
                  },
                  {
                    title: t(
                      'pages.app.config.detail.protocol_config.form.other_field.columns.option'
                    ),
                    valueType: 'option',
                    align: 'center',
                    fixed: 'right',
                    width: 50
                  }
                ] as ProColumns<OtherFieldRow>[]
              }
              recordCreatorProps={{
                creatorButtonText: t(
                  'pages.app.config.detail.protocol_config.form.other_field.record_creator_props'
                ),
                newRecordType: 'dataSource',
                position: 'bottom',
                record: () => ({ key: generateUuid() })
              }}
              editable={{
                form: otherFieldTableForm,
                type: 'multiple',
                editableKeys: otherFieldEditableKeys,
                onChange: setOtherFieldEditableKeys,
                deletePopconfirmMessage: t(
                  'pages.app.config.detail.protocol_config.form.other_field.editable'
                ),
                actionRender: (_row, _config, dom) => [dom.delete]
              }}
            />
          </ProForm.Item>
        </ProCard>
      </ProForm>
      <br />
      <ProCard
        title={t('pages.app.config.detail.protocol_config.form.config_about')}
        collapsible
        headerBordered
      >
        <FormConfigAbout appId={id} protocolEndpoint={protocolEndpoint} {...layout} />
      </ProCard>
    </Spin>
  );
};

export default FormProtocolConfig;
