import { useTranslation } from '@brainid/site-i18n/react';
import { ModalForm, ProFormSelect, ProFormText } from '@ant-design/pro-components';
import type { ProFormInstance } from '@ant-design/pro-components';
import { message } from 'antd';
import { useEffect, useRef } from 'react';
import type { ReactElement } from 'react';

import { getOrganization, updateOrganization } from '../../requests';

export interface UpdateModelProps {
  visible: boolean;
  currentNode?: string;
  onCancel?: () => void;
  onFinish?: (success: boolean) => void;
}

const ORG_TYPES = ['group', 'company', 'department', 'unit'] as const;

export const UpdateModel = ({
  visible,
  currentNode,
  onCancel,
  onFinish
}: UpdateModelProps): ReactElement => {
  const t = useTranslation();
  const formRef = useRef<ProFormInstance>(undefined);

  useEffect(() => {
    if (!visible || !currentNode) {
      return;
    }
    void getOrganization(currentNode)
      .then((organization) => {
        if (organization) {
          formRef.current?.setFieldsValue(organization);
        }
      })
      .catch(() => undefined);
  }, [visible, currentNode]);

  return (
    <ModalForm
      title={t('pages.account.user_list.organization.edit_organization')}
      width={500}
      formRef={formRef}
      labelCol={{ span: 4 }}
      wrapperCol={{ span: 20 }}
      layout="horizontal"
      open={visible}
      preserve={false}
      modalProps={{ maskClosable: false, destroyOnHidden: true, onCancel }}
      onFinish={async (values) => {
        if (!currentNode) {
          return false;
        }
        const formValues = values as Record<string, string>;
        try {
          const result = await updateOrganization({
            id: currentNode,
            name: formValues.name,
            type: formValues.type as 'group' | 'company' | 'department' | 'unit',
            order: formValues.order,
            desc: formValues.desc
          });
          if (result.success) {
            message.success(t('app.operation_success'));
            onFinish?.(true);
            return true;
          }
          message.error(result.message ?? t('app.operation_failed'));
        } catch {
          message.error(t('app.operation_failed'));
        }
        return false;
      }}
    >
      <ProFormSelect
        name="type"
        label={t('pages.account.user_list.organization.form.type')}
        placeholder={t('pages.account.user_list.organization.form.type.placeholder')}
        options={ORG_TYPES.map((type, index) => ({
          value: type,
          label: t(`pages.account.user_list.organization.form.type.options.${index}`)
        }))}
        rules={[
          {
            required: true,
            message: t('pages.account.user_list.organization.form.type.rule.0.message')
          }
        ]}
      />
      <ProFormText
        name="name"
        label={t('pages.account.user_list.organization.form.name')}
        placeholder={t('pages.account.user_list.organization.form.name.placeholder')}
        rules={[
          {
            required: true,
            message: t('pages.account.user_list.organization.form.name.rule.0.message')
          }
        ]}
      />
      <ProFormText name="order" label={t('pages.account.user_list.organization.form.order')} />
      <ProFormText name="desc" label={t('pages.account.user_list.organization.form.desc')} />
    </ModalForm>
  );
};

export default UpdateModel;
