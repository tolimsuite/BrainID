import { useLocale, useLocaleSwitcher, useTranslation } from '@brainid/site-i18n/react';
import { Button, Tooltip } from 'antd';
import { Globe } from 'lucide-react';
import type { ReactElement } from 'react';

export const LocaleSwitch = (): ReactElement => {
  const t = useTranslation();
  const locale = useLocale();
  const switchLocale = useLocaleSwitcher();

  const nextLocale = locale === 'zh-CN' ? 'en-US' : 'zh-CN';

  return (
    <Tooltip title={t('app.language.switch')}>
      <Button
        type="text"
        shape="circle"
        icon={<Globe aria-hidden="true" size={18} strokeWidth={1.8} />}
        aria-label={t('app.language.switch')}
        onClick={() => {
          void switchLocale(nextLocale);
        }}
      />
    </Tooltip>
  );
};
