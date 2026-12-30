import { DeleteOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Button, Form, Select } from 'antd';
import type { FormInstance } from 'antd';
import type { ReactElement } from 'react';

import type { PasswordPolicyFormValues, PasswordPolicySubjectType } from '../data';
import SubjectIdsSelect from './subject-ids-select';
import useStyles from '../style';

interface SubjectRowProps {
  form: FormInstance<PasswordPolicyFormValues>;
  index: number;
  onRemove: () => void;
}

const SUBJECT_TYPES: PasswordPolicySubjectType[] = [
  'USER',
  'USER_GROUP',
  'ORGANIZATION',
  'POSITION'
];

export const SubjectRow = ({ form, index, onRemove }: SubjectRowProps): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const subjectType = Form.useWatch(['subjects', index, 'subjectType'], form) as
    | PasswordPolicySubjectType
    | undefined;

  return (
    <div className={styles.subjectRow}>
      <Form.Item
        name={[index, 'subjectType']}
        className={styles.subjectType}
        rules={[
          {
            required: true,
            message: t('pages.setting.security.password_policy.form.subject_type.required')
          }
        ]}
      >
        <Select
          options={SUBJECT_TYPES.map((type) => ({
            value: type,
            label: t(`pages.setting.security.password_policy.form.subject_type.${type.toLowerCase()}`)
          }))}
          onChange={() => {
            form.setFieldValue(['subjects', index, 'subjectIds'], []);
          }}
        />
      </Form.Item>
      <Form.Item
        name={[index, 'subjectIds']}
        className={styles.subjectIds}
        rules={[
          {
            required: true,
            type: 'array',
            min: 1,
            message: t('pages.setting.security.password_policy.form.subject_ids.required')
          }
        ]}
      >
        <SubjectIdsSelect subjectType={subjectType} />
      </Form.Item>
      <Button
        className={styles.removeSubject}
        danger
        type="text"
        aria-label={t('pages.setting.security.password_policy.form.remove_subject')}
        icon={<DeleteOutlined />}
        onClick={onRemove}
      />
    </div>
  );
};

export default SubjectRow;
