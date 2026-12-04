import type { LucideIcon } from 'lucide-react';

import { Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { useI18n } from '../../i18n';

type ModulePlaceholderProps = {
  titleKey: string;
  descriptionKey?: string;
  icon: LucideIcon;
};

export function ModulePlaceholder({
  titleKey,
  descriptionKey = 'placeholder.description',
  icon: Icon
}: ModulePlaceholderProps) {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  return (
    <div ref={scope} className="space-y-6">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t(titleKey)}</h1>
        <p className="text-sm text-muted-foreground">{t('placeholder.badge')}</p>
      </header>

      <Card className="flex min-h-[24rem] items-center justify-center border border-dashed border-border bg-muted/20 shadow-none">
        <div className="flex max-w-sm flex-col items-center gap-3 px-6 text-center">
          <span className="grid size-14 place-items-center rounded-2xl bg-brand-soft text-brand">
            <Icon className="size-6" />
          </span>
          <p className="text-sm font-medium">{t('placeholder.title')}</p>
          <p className="text-xs text-muted-foreground">{t(descriptionKey)}</p>
        </div>
      </Card>
    </div>
  );
}
