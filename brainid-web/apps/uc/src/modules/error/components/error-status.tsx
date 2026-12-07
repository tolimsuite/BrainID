import { CircleAlertIcon } from 'lucide-react';

import { Button } from '@brainid/share-ui';

import { StatusIcon } from '../../../components/status-icon';
import { useGsapReveal } from '../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../i18n';

type ErrorStatusProps = {
  code: string;
  description: string;
  onBack: () => void;
};

export function ErrorStatus({ code, description, onBack }: ErrorStatusProps) {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.985 });

  return (
    <div ref={scope} className="flex w-full max-w-sm flex-col items-center gap-3 text-center">
      <StatusIcon tone="danger">
        <CircleAlertIcon className="size-6" />
      </StatusIcon>
      <p className="font-mono text-xs font-medium text-muted-foreground">{code}</p>
      <div className="space-y-1">
        <h1 className="font-heading text-xl font-semibold">{t('error.title')}</h1>
        <p className="text-sm text-muted-foreground">{description}</p>
      </div>
      <Button type="button" variant="brand" className="mt-2 px-8" onClick={onBack}>
        {t('error.back')}
      </Button>
    </div>
  );
}
