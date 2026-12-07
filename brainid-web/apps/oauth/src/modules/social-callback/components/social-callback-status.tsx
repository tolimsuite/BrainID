import { Button, Skeleton } from '@brainid/share-ui';

import { LoginLayout } from '../../../components/login-layout';
import { useI18n } from '../../../i18n';

type SocialCallbackStatusProps = {
  failed: boolean;
  retrySearch: string;
};

export function SocialCallbackStatus({ failed, retrySearch }: SocialCallbackStatusProps) {
  const { t } = useI18n();

  return (
    <LoginLayout size="compact">
      <div className="space-y-4 p-8 text-center">
        <h1 className="text-xl font-semibold">
          {failed ? t('error.title') : t('login.socialProcessing')}
        </h1>
        {failed ? (
          <>
            <p className="text-sm text-muted-foreground">{t('login.socialFailed')}</p>
            <Button
              type="button"
              variant="brand"
              className="w-full"
              onClick={() => window.location.assign(`/login${retrySearch}`)}
            >
              {t('error.back')}
            </Button>
          </>
        ) : (
          <>
            <Skeleton className="h-9 w-full" />
            <Skeleton className="h-9 w-full" />
          </>
        )}
      </div>
    </LoginLayout>
  );
}
