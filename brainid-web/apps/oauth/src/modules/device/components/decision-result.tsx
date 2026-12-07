import { Button } from '@brainid/share-ui';
import { CircleCheckIcon, CircleXIcon } from 'lucide-react';

import { OAuthShell } from '../../../components/oauth-shell';
import { useI18n } from '../../../i18n';
import { TONE_CLASS, resultCopy } from '../model';

type DecisionResultProps = {
  status: string;
  onBackToSignIn: () => void;
  onUseAnotherCode: () => void;
};

export function DecisionResult({ status, onBackToSignIn, onUseAnotherCode }: DecisionResultProps) {
  const { t } = useI18n();
  const copy = resultCopy(status, t);

  return (
    <OAuthShell>
      <div className="space-y-6">
        <div className="flex flex-col items-center gap-3 text-center">
          <span className={`grid size-12 place-items-center rounded-full ${TONE_CLASS[copy.tone]}`}>
            {copy.tone === 'danger' ? (
              <CircleXIcon className="size-6" />
            ) : (
              <CircleCheckIcon className="size-6" />
            )}
          </span>
          <div className="space-y-1">
            <h1 className="text-xl font-semibold">{copy.title}</h1>
            <p className="text-sm text-muted-foreground">{copy.hint}</p>
          </div>
        </div>
        <div className="space-y-2">
          <Button type="button" variant="brand" className="w-full" onClick={onBackToSignIn}>
            {t('device.backToSignIn')}
          </Button>
          <Button type="button" variant="outline" className="w-full" onClick={onUseAnotherCode}>
            {t('device.useAnotherCode')}
          </Button>
        </div>
      </div>
    </OAuthShell>
  );
}
