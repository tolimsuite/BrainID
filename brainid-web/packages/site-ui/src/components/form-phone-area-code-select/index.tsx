import { useTranslation } from '@brainid/site-i18n/react';
import { ProFormSelect } from '@ant-design/pro-components';
import type { ProFormSelectProps } from '@ant-design/pro-components';
import type { ReactElement } from 'react';

export type FormPhoneAreaCodeSelectProps = Omit<ProFormSelectProps, 'request'>;

export const FormPhoneAreaCodeSelect = (props: FormPhoneAreaCodeSelectProps): ReactElement => {
  const { initialValue = '+86' } = props;
  const t = useTranslation();

  return (
    <ProFormSelect
      {...props}
      initialValue={initialValue}
      request={async () => [{ value: '+86', label: `+86 ${t('component.phone_area_code.china')}` }]}
    />
  );
};

export default FormPhoneAreaCodeSelect;
