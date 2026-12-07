import { Button } from '@brainid/share-ui';
import { CircleCheckIcon, CircleXIcon } from 'lucide-react';

import { AuthPageHeader } from '../../../components/auth-page-header';
import { OAuthShell } from '../../../components/oauth-shell';
import { useI18n } from '../../../i18n';
import { resultCopy } from '../model';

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
        <AuthPageHeader
          tone={copy.tone}
          icon={
            copy.tone === 'danger' ? (
              <CircleXIcon className="size-6" />
            ) : (
              <CircleCheckIcon className="size-6" />
            )
          }
          title={copy.title}
          description={copy.hint}
        />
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
