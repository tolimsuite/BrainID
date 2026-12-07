import {
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  Skeleton
} from '@brainid/share-ui';

import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { VerificationActions } from './components/verification-actions';
import { VerificationCompleteForm } from './components/verification-complete-form';
import { VerificationSummary } from './components/verification-summary';
import { useIdentityVerification } from './hooks/use-identity-verification';

export function IdentityPage() {
  const { t } = useI18n();
  const {
    verification,
    loading,
    loadFailed,
    starting,
    completing,
    reference,
    retry,
    setReference,
    start,
    complete
  } = useIdentityVerification();

  return (
    <UcShell>
      <Card>
        <CardHeader>
          <h1 className="font-heading text-2xl font-semibold">{t('identity.title')}</h1>
          <CardDescription>{t('identity.description')}</CardDescription>
        </CardHeader>
        <CardContent className="space-y-6">
          {loadFailed ? (
            <div
              role="alert"
              className="flex flex-col items-start gap-3 rounded-lg border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive sm:flex-row sm:items-center sm:justify-between"
            >
              <span>{t('identity.loadFailed')}</span>
              <Button type="button" variant="outline" size="sm" onClick={retry}>
                {t('common.retry')}
              </Button>
            </div>
          ) : loading ? (
            <Skeleton className="h-32 w-full" />
          ) : (
            <>
              {verification ? (
                <VerificationSummary verification={verification} />
              ) : (
                <p className="text-sm text-muted-foreground">{t('identity.empty')}</p>
              )}

              <VerificationActions
                starting={starting}
                onStart={() => void start()}
                onRefresh={retry}
              />

              <VerificationCompleteForm
                reference={reference}
                completing={completing}
                onReferenceChange={setReference}
                onSubmit={(event) => void complete(event)}
              />
            </>
          )}
        </CardContent>
      </Card>
    </UcShell>
  );
}
