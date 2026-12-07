import { GlobeIcon } from 'lucide-react';

import { Button } from '@brainid/share-ui';

import { useI18n } from '../../i18n';

export function LocaleButton() {
  const { locale, setLocale } = useI18n();

  return (
    <Button
      type="button"
      variant="ghost"
      size="sm"
      className="text-muted-foreground"
      onClick={() => setLocale(locale === 'zh-CN' ? 'en' : 'zh-CN')}
    >
      <GlobeIcon className="size-4" aria-hidden />
      {locale === 'zh-CN' ? '简体中文' : 'English'}
    </Button>
  );
}
