import { history } from '@@/core/history';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import {
  ModalForm,
  ProCard,
  ProFormSelect,
  ProFormText,
  ProFormTextArea,
  ProList,
  QueryFilter
} from '@ant-design/pro-components';
import type { ActionType } from '@ant-design/pro-components';
import { App, Avatar, Card, Spin, Typography } from 'antd';
import { useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';
import { useForm } from 'antd/es/form/Form';

import type { ListTemplate } from './data';
import { createApp, getAppTemplateList } from './service';
import useStyles from './style';
import { getAllAppGroupList } from '../app-detail/service';

const prefixCls = 'brainid-create-app';

const { Paragraph } = Typography;

interface CreateAppFormValues {
  template?: string;
  name?: string;
  groupIds?: string[];
  remark?: string;
}

interface CreateAppProps {
  name: string;
  code: string;
  protocol: string;
  open: boolean;
  onCancel: () => void;
}

const CreateAppModal = ({
  name,
  code,
  protocol,
  open,
  onCancel
}: CreateAppProps): ReactElement => {
  const t = useTranslation();
  const { modal } = App.useApp();
  const [form] = useForm<CreateAppFormValues>();
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (open) {
      form?.setFieldsValue({ name });
    }
  }, [open, name, form]);

  return (
    <ModalForm<CreateAppFormValues>
      title={t('pages.app.create.modal_form.title')}
      open={open}
      width={500}
      form={form}
      scrollToFirstError
      initialValues={{ template: code }}
      autoFocusFirstInput
      layout="horizontal"
      labelAlign="left"
      labelCol={{ span: 4 }}
      wrapperCol={{ span: 20 }}
      requiredMark={false}
      preserve={false}
      modalProps={{
        onCancel: () => {
          form.resetFields();
          onCancel();
        }
      }}
      onFinish={async (values) => {
        setLoading(true);
        const { success, result } = await createApp({
          name: values.name as string,
          template: values.template ?? code,
          groupIds: values.groupIds,
          remark: values.remark
        }).finally(() => {
          setLoading(false);
        });
        if (success && result) {
          onCancel();
          setTimeout(() => {
            const successModal = modal.success({
              title: t('app.add_success'),
              content: t('pages.app.create.modal_form.modal_success.content'),
              okText: t('pages.app.create.modal_form.modal_success.ok_text'),
              onOk: () => {
                successModal.destroy();
                history.push(
                  `/app/list/detail?id=${result.id ?? ''}&name=${values.name ?? ''}&protocol=${protocol}`
                );
              }
            });
          }, 300);
        }
      }}
    >
      <Spin spinning={loading}>
        <ProFormText name="template" hidden />
        <ProFormText
          name="name"
          label={t('pages.app.create.modal_form.name')}
          placeholder={t('pages.app.create.modal_form.name.placeholder')}
          rules={[
            {
              required: true,
              message: t('pages.app.create.modal_form.name.rule.0')
            }
          ]}
        />
        <ProFormSelect
          name="groupIds"
          mode="multiple"
          fieldProps={{ maxTagCount: 'responsive' }}
          label={t('pages.app.create.modal_form.group')}
          request={async () => getAllAppGroupList()}
        />
        <ProFormTextArea
          name="remark"
          fieldProps={{ rows: 2, maxLength: 20, showCount: false }}
          placeholder={t('pages.app.create.modal_form.remark.placeholder')}
          label={t('pages.app.create.modal_form.remark')}
        />
      </Spin>
    </ModalForm>
  );
};

export const AppCreate = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const actionRef = useRef<ActionType>(undefined);
  const [searchParams, setSearchParams] = useState<Record<string, unknown>>();
  const [createAppOpen, setCreateAppOpen] = useState(false);
  const [createAppTemplate, setCreateAppTemplate] = useState<ListTemplate>();

  return (
    <div className={styles.main}>
      <PageContainer
        onBack={() => {
          history.push('/app');
        }}
        className={prefixCls}
        content={
          <>
            <span>{t('pages.app.create.desc.0')}</span>
            <span>{t('pages.app.create.desc.1')}</span>
          </>
        }
      >
        <ProCard styles={{ body: { padding: 0 } }}>
          <QueryFilter
            layout="horizontal"
            onFinish={(values) => {
              setSearchParams({ ...searchParams, ...values });
              actionRef.current?.reset?.();
              return Promise.resolve();
            }}
            onReset={() => {
              setSearchParams({});
              actionRef.current?.reset?.();
            }}
          >
            <ProFormText name="name" label={t('pages.app.create.form_text.name')} />
          </QueryFilter>
        </ProCard>
        <br />
        <ProList<ListTemplate>
          split
          rowKey="code"
          showActions="always"
          headerTitle={t('pages.app.create.header_title')}
          search={false}
          actionRef={actionRef}
          pagination={{ defaultPageSize: 20, size: 'small' }}
          grid={{ xs: 1, sm: 2, md: 2, lg: 3, xl: 4, xxl: 5 }}
          params={{ ...searchParams }}
          request={async (params) => {
            const { list, total } = await getAppTemplateList({
              name: params.name as string | undefined
            });
            return { data: list, success: true, total };
          }}
          itemRender={(row) => (
            <Card
              className={`${prefixCls}-item-card`}
              style={{ margin: 8 }}
              hoverable
              variant="borderless"
            >
              <div
                className={`${prefixCls}-item-content-wrapper`}
                key={row.code}
                onClick={() => {
                  setCreateAppOpen(true);
                  setCreateAppTemplate(row);
                }}
              >
                <div className={`${prefixCls}-item-avatar`}>
                  <Avatar key={row.icon} shape="square" src={row.icon} size={45} />
                </div>
                <div className={`${prefixCls}-item-content`}>
                  <span className={`${prefixCls}-item-content-title`}>{row.name}</span>
                  <Paragraph
                    className={`${prefixCls}-item-content-desc`}
                    ellipsis={{ tooltip: row.desc, rows: 2 }}
                    title={row.desc}
                  >
                    {row.desc ? row.desc : <>&nbsp;</>}
                  </Paragraph>
                </div>
              </div>
            </Card>
          )}
        />
      </PageContainer>
      {createAppTemplate && (
        <CreateAppModal
          code={createAppTemplate.code}
          name={createAppTemplate.name}
          protocol={createAppTemplate.protocol}
          open={createAppOpen}
          onCancel={() => {
            setCreateAppOpen(false);
            setCreateAppTemplate(undefined);
          }}
        />
      )}
    </div>
  );
};

export default AppCreate;
