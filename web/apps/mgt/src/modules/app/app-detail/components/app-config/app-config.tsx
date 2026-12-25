import { LoadingOutlined, PlusOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Container } from '@brainid/site-ui';
import {
  ProCard,
  ProForm,
  ProFormItem,
  ProFormSelect,
  ProFormText,
  ProFormTextArea
} from '@ant-design/pro-components';
import { App, Col, Row, Space, Spin, TreeSelect, Upload } from 'antd';
import type { UploadProps } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { getChildOrganization, getRootOrganization } from '@/modules/account/user-list/requests';

import { SsoScope } from '../../constant';
import type { GetApp } from '../../data';
import { getAllAppGroupList, updateApp } from '../../service';

interface OrganizationTreeOption {
  value: string;
  title: string;
  children?: OrganizationTreeOption[];
}

const formItemLayout = {
  labelCol: { span: 6 },
  wrapperCol: { span: 12 }
};

export interface AppConfigProps {
  app: GetApp;
  onUpdate: (app: GetApp) => void;
}

export const AppConfig = ({ app, onUpdate }: AppConfigProps): ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();
  const [form] = ProForm.useForm();
  const [loading, setLoading] = useState(true);
  const [iconUploadLoading, setIconUploadLoading] = useState(false);
  const [icon, setIcon] = useState<string>();
  const [iconModified, setIconModified] = useState(false);
  const [appGroupOptions, setAppGroupOptions] = useState<
    Array<{ label: string; value: string }>
  >([]);
  const [orgTreeData, setOrgTreeData] = useState<OrganizationTreeOption[]>([]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setIcon(app.icon);
    void getAllAppGroupList().then((options) => {
      if (active) {
        setAppGroupOptions(options);
      }
    });
    form?.setFieldsValue({ ...app });
    setLoading(false);
    return () => {
      active = false;
    };
  }, [app, form]);

  useEffect(() => {
    let active = true;
    const buildNode = async (id: string, name: string): Promise<OrganizationTreeOption> => {
      const children = await getChildOrganization(id);
      const childNodes: OrganizationTreeOption[] = [];
      for (const child of children) {
        if (child.id) {
          childNodes.push(await buildNode(child.id, child.name ?? child.id));
        }
      }
      return { value: id, title: name, children: childNodes.length > 0 ? childNodes : undefined };
    };
    void getRootOrganization()
      .then(async (root) => {
        if (!root?.id) {
          return;
        }
        const tree = [await buildNode(root.id, root.name ?? root.id)];
        if (active) {
          setOrgTreeData(tree);
        }
      })
      .catch(() => {
        if (active) {
          message.error(t('app.operation_failed'));
        }
      });
    return () => {
      active = false;
    };
  }, []);

  const readIcon: UploadProps['customRequest'] = ({ file, onSuccess, onError }) => {
    setIconUploadLoading(true);
    const reader = new FileReader();
    reader.onload = () => {
      setIconUploadLoading(false);
      setIconModified(true);
      const url = String(reader.result ?? '');
      setIcon(url);
      onSuccess?.(url);
    };
    reader.onerror = () => {
      setIconUploadLoading(false);
      onError?.(new Error(t('pages.app.config.detail.config.icon.rule.1.message')));
    };
    reader.readAsDataURL(file as Blob);
  };

  const uploadButton = (
    <div>
      {iconUploadLoading ? <LoadingOutlined /> : <PlusOutlined />}
      <div style={{ marginTop: 8 }}>{t('custom.upload')}</div>
    </div>
  );

  return (
    <Spin spinning={loading}>
      <ProCard>
        <Container maxWidth={1024}>
          <ProForm
            layout="horizontal"
            form={form}
            {...formItemLayout}
            submitter={{
              render: (_props, doms) => (
                <Row>
                  <Col span={12} offset={6}>
                    <Space>{doms}</Space>
                  </Col>
                </Row>
              )
            }}
            onFinish={async (params) => {
              const { success } = await updateApp({
                id: app.id,
                name: params.name as string,
                groupIds: params.groupIds as string[] | undefined,
                authorizationType: params.authorizationType as never,
                openApiScopes: (params.openApiScopes as string[] | undefined) ?? [],
                openApiOrganizationIds:
                  (params.openApiOrganizationIds as string[] | undefined) ?? [],
                logoutNotificationUrl: params.logoutNotificationUrl as string | undefined,
                remark: params.remark as string | undefined,
                ...(iconModified ? { icon } : {})
              });
              if (success) {
                message.success(t('app.operation_success'));
                onUpdate({ ...app, ...params, ...(iconModified ? { icon } : {}) } as GetApp);
                return true;
              }
              return true;
            }}
          >
            <ProFormItem name="id" hidden>
              <input type="hidden" />
            </ProFormItem>
            <ProFormText
              label={t('pages.app.config.detail.config.name')}
              name="name"
              rules={[
                {
                  required: true,
                  message: t('pages.app.config.detail.config.name.rule.0.message')
                }
              ]}
            />
            <ProFormItem
              label={t('pages.app.config.detail.config.icon')}
              extra={
                <div style={{ color: 'rgba(0, 0, 0, 0.45)' }}>
                  <span>{t('pages.app.config.detail.config.icon.desc.1')}</span>
                  <br />
                  <span>{t('pages.app.config.detail.config.icon.desc.2')}</span>
                </div>
              }
            >
              <Upload
                listType="picture-card"
                multiple={false}
                accept="image/png, image/jpeg"
                showUploadList={false}
                customRequest={readIcon}
              >
                {icon ? <img src={icon} alt="avatar" style={{ width: '100%' }} /> : uploadButton}
              </Upload>
            </ProFormItem>
            <ProFormSelect
              name="groupIds"
              mode="multiple"
              fieldProps={{ maxTagCount: 'responsive' }}
              label={t('pages.app.config.detail.config.group')}
              options={appGroupOptions}
            />
            <ProFormSelect
              label={t('pages.app.config.detail.protocol_config.common.authorization_type')}
              name="authorizationType"
              allowClear={false}
              extra={t(
                'pages.app.config.detail.protocol_config.common.authorization_type.extra'
              )}
              rules={[
                {
                  required: true,
                  message: t(
                    'pages.app.config.detail.protocol_config.common.authorization_type.rule.0.message'
                  )
                }
              ]}
              options={[
                {
                  value: SsoScope.AUTHORIZATION,
                  label: t(
                    'pages.app.config.detail.protocol_config.common.authorization_type.option.0'
                  )
                },
                {
                  value: SsoScope.ALL_ACCESS,
                  label: t(
                    'pages.app.config.detail.protocol_config.common.authorization_type.option.1'
                  )
                }
              ]}
            />
            <ProFormSelect
              name="openApiScopes"
              mode="multiple"
              label={t('pages.app.config.detail.config.open_api_scopes')}
              extra={t('pages.app.config.detail.config.open_api_scopes.extra')}
              fieldProps={{ allowClear: true }}
              options={[
                {
                  value: 'user:read',
                  label: t('pages.app.config.detail.config.open_api_scopes.user_read')
                },
                {
                  value: 'user:write',
                  label: t('pages.app.config.detail.config.open_api_scopes.user_write')
                },
                {
                  value: 'organization:read',
                  label: t(
                    'pages.app.config.detail.config.open_api_scopes.organization_read'
                  )
                },
                {
                  value: 'organization:write',
                  label: t(
                    'pages.app.config.detail.config.open_api_scopes.organization_write'
                  )
                },
                {
                  value: 'app_account:read',
                  label: t('pages.app.config.detail.config.open_api_scopes.app_account_read')
                },
                {
                  value: 'app_account:write',
                  label: t('pages.app.config.detail.config.open_api_scopes.app_account_write')
                }
              ]}
            />
            <ProFormItem
              name="openApiOrganizationIds"
              label={t('pages.app.config.detail.config.open_api_organization_ids')}
              extra={t('pages.app.config.detail.config.open_api_organization_ids.extra')}
            >
              <TreeSelect
                treeData={orgTreeData}
                treeCheckable
                showCheckedStrategy={TreeSelect.SHOW_PARENT}
                treeDefaultExpandAll
                allowClear
                placeholder={t(
                  'pages.app.config.detail.config.open_api_organization_ids.placeholder'
                )}
                style={{ width: '100%' }}
              />
            </ProFormItem>
            <ProFormText
              label={t('pages.app.config.detail.config.logout_notification_url')}
              name="logoutNotificationUrl"
              extra={t('pages.app.config.detail.config.logout_notification_url.extra')}
              fieldProps={{ maxLength: 500 }}
            />
            <ProFormTextArea
              label={t('pages.app.config.detail.config.remark')}
              name="remark"
              fieldProps={{ rows: 2, maxLength: 200, showCount: false }}
            />
          </ProForm>
        </Container>
      </ProCard>
    </Spin>
  );
};

export default AppConfig;
