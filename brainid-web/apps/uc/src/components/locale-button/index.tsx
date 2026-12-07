import { GlobeIcon } from 'lucide-react';

import { Button } from '@brainid/share-ui';

import { useI18n } from '../../i18n';

export function LocaleButton() {
  const { t, locale, setLocale } = useI18n();

  return (
    <Button
      type="button"
      variant="ghost"
      size="sm"
      className="px-2 text-muted-foreground"
      aria-label={t('common.switchLanguage')}
      onClick={() => setLocale(locale === 'zh-CN' ? 'en' : 'zh-CN')}
    >
      <GlobeIcon className="size-4" aria-hidden />
      <span className="hidden sm:inline">{locale === 'zh-CN' ? '简体中文' : 'English'}</span>
    </Button>
  );
}
