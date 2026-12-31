import { DeleteOutlined, PlusOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Alert } from '@brainid/site-ui';
import { omit } from '@brainid/site-utils';
import {
  FooterToolbar,
  ProCard,
  ProForm,
  ProFormDigit,
  ProFormText
} from '@ant-design/pro-components';
import { App, Button, Form, Input, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import type { GetApp } from '../../data';
import { getAppConfig, saveAppConfig } from '../../service';
import CasConfigAbout from './cas-config-about';

const layout = {
  labelCol: { span: 6 },
  wrapperCol: { span: 14 }
};

const formItemLayoutWithOutLabel = {
  wrapperCol: { span: 14, offset: 6 }
};

export interface CasProtocolConfigProps {
  app: GetApp;
}

export const CasProtocolConfig = ({ app }: CasProtocolConfigProps): ReactElement => {
  const t = useTranslation();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('app:manage');
  const { message } = App.useApp();
  const { id, template } = app;
  const [form] = Form.useForm();
  const [loading, setLoading] = useState(true);
  const [protocolEndpoint, setProtocolEndpoint] = useState<Record<string, string>>({});

  useEffect(() => {
    let active = true;
    setLoading(true);
    void getAppConfig(id)
      .then((result) => {
        if (!active || !result) {
          return;
        }
        form.setFieldsValue({ ...omit(result, 'protocolEndpoint'), appId: id });
        setProtocolEndpoint((result.protocolEndpoint ?? {}) as Record<string, string>);
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [id, form]);

  return (
    <Spin spinning={loading}>
      <ProCard>
        <Alert
          showIcon
          banner
          type="grey"
          message={
            <span>
              {t('app.issue')}
              {t('app.disposition')}{' '}
              {t('pages.app.config.detail.protocol_config.cas')}。
            </span>
          }
        />
      </ProCard>
      <br />
      <ProForm
        readonly={!canManage}
        requiredMark
        layout="horizontal"
        labelAlign="right"
        {...layout}
        form={form}
        scrollToFirstError
        onFinish={async (values) => {
          setLoading(true);
          const { success } = await saveAppConfig({
            id,
            template: template ?? '',
            config: omit(values, 'id', 'template')
          }).finally(() => {
            setLoading(false);
          });
          if (success) {
            message.success(t('app.operation_success'));
            return true;
          }
          message.error(t('app.operation_fail'));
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
        <ProCard
          title={t('pages.app.config.detail.protocol_config.cas.basic_config')}
          collapsible
          headerBordered
        >
          <ProFormText name="appId" hidden />
          <Form.List
            name="serviceUrls"
            rules={[
              {
                validator: async (_, value) => {
                  if (value && value.length > 0) {
                    return null;
                  }
                  return Promise.reject(
                    new Error(
                      t('pages.app.config.detail.protocol_config.cas.service_urls.rule.0.message')
                    )
                  );
                }
              }
            ]}
          >
            {(fields, { add, remove }, { errors }) => (
              <>
                {fields.map(({ key, name, ...restField }, index) => (
                  <Form.Item
                    {...(index === 0 ? layout : formItemLayoutWithOutLabel)}
                    key={key}
                    label={
                      index === 0
                        ? t('pages.app.config.detail.protocol_config.cas.service_urls')
                        : ''
                    }
                  >
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                      <Form.Item
                        {...restField}
                        name={[name]}
                        validateTrigger={['onChange', 'onBlur']}
                        rules={[
                          {
                            required: true,
                            message: t(
                              'pages.app.config.detail.protocol_config.cas.service_urls.rule.0.message'
                            )
                          },
                          {
                            type: 'url',
                            message: t(
                              'pages.app.config.detail.protocol_config.cas.service_urls.rule.1.message'
                            )
                          }
                        ]}
                        noStyle
                      >
                        <Input
                          placeholder={t(
                            'pages.app.config.detail.protocol_config.cas.service_urls.placeholder'
                          )}
                        />
                      </Form.Item>
                      <DeleteOutlined onClick={() => remove(name)} />
                    </div>
                  </Form.Item>
                ))}
                <Form.Item
                  {...(fields.length === 0 ? layout : formItemLayoutWithOutLabel)}
                  required
                  label={
                    fields.length === 0
                      ? t('pages.app.config.detail.protocol_config.cas.service_urls')
                      : ''
                  }
                  extra={t('pages.app.config.detail.protocol_config.cas.service_urls.extra')}
                >
                  <Button
                    type="dashed"
                    onClick={() => add()}
                    icon={<PlusOutlined />}
                    style={{ width: '100%' }}
                  >
                    {t('app.add')}
                  </Button>
                  <Form.ErrorList errors={errors} />
                </Form.Item>
              </>
            )}
          </Form.List>
          <ProFormDigit
            label={t('pages.app.config.detail.protocol_config.cas.ticket_ttl')}
            name="ticketTimeToLive"
            min={10}
            max={600}
            addonAfter={t('app.second')}
            extra={t('pages.app.config.detail.protocol_config.cas.ticket_ttl.extra')}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.cas.ticket_ttl.rule.0.message'
                )
              }
            ]}
          />
          <ProFormDigit
            label={t('pages.app.config.detail.protocol_config.cas.pgt_ttl')}
            name="pgtTimeToLive"
            min={60}
            max={2592000}
            addonAfter={t('app.second')}
            extra={t('pages.app.config.detail.protocol_config.cas.pgt_ttl.extra')}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.cas.pgt_ttl.rule.0.message'
                )
              }
            ]}
          />
          <ProFormText
            label={t('pages.app.config.detail.protocol_config.cas.init_login_url')}
            name="initLoginUrl"
            fieldProps={{
              placeholder: t(
                'pages.app.config.detail.protocol_config.cas.init_login_url.field_props'
              )
            }}
            extra={t('pages.app.config.detail.protocol_config.cas.init_login_url.extra')}
          />
        </ProCard>
      </ProForm>
      <br />
      <ProCard
        title={t('pages.app.config.detail.protocol_config.cas.config_about')}
        collapsible
        headerBordered
      >
        <CasConfigAbout appId={id} protocolEndpoint={protocolEndpoint} {...layout} />
      </ProCard>
    </Spin>
  );
};

export default CasProtocolConfig;
