import type { ReactNode } from 'react';

import { Button, Skeleton } from '@brainid/share-ui';

import { GsapReveal } from '../../../components/gsap-reveal';
import { useI18n } from '../../../i18n';
import { qrStatusText } from '../model';

type QrPanelProps = {
  image: string;
  state: string;
  message: string;
  failed: boolean;
  onRefresh: () => void;
  children?: ReactNode;
};

export function QrPanel({ image, state, message, failed, onRefresh, children }: QrPanelProps) {
  const { t } = useI18n();

  return (
    <div className="flex flex-col items-center gap-2 text-center">
      <h2 className="text-sm font-semibold">{t('login.qrTitle')}</h2>
      <p className="text-xs text-muted-foreground">{t('login.qrHint')}</p>

      <div className="relative rounded-xl bg-muted p-2">
        {image ? (
          <GsapReveal from={{ opacity: 0 }}>
            <img src={image} alt={t('login.qrTitle')} className="size-[8.5rem]" />
          </GsapReveal>
        ) : (
          <Skeleton className="size-[8.5rem] rounded-lg" />
        )}
        {failed ? (
          <GsapReveal
            className="absolute inset-0 flex flex-col items-center justify-center gap-2 rounded-xl bg-background/80 px-3 backdrop-blur-[1px]"
            from={{ opacity: 0, scale: 0.96 }}
          >
            <p role="alert" className="text-xs text-muted-foreground">
              {qrStatusText(state, message, t)}
            </p>
            <Button type="button" size="sm" variant="brand" onClick={onRefresh}>
              {t('login.qrRefresh')}
            </Button>
          </GsapReveal>
        ) : null}
      </div>

      {!failed ? (
        <p role="status" aria-live="polite" className="text-xs text-muted-foreground">
          {qrStatusText(state, message, t)}
        </p>
      ) : null}

      {children}
    </div>
  );
}
