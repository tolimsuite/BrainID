import { Card, CardContent, CardDescription, CardHeader } from '@brainid/share-ui';

import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { ProfileContactCard } from './components/profile-contact-card';
import { ProfileForm } from './components/profile-form';
import { ProfileLoadError } from './components/profile-load-error';
import { ProfileSkeleton } from './components/profile-skeleton';
import { useProfile } from './hooks/use-profile';

export function ProfilePage() {
  const { t } = useI18n();
  const state = useProfile();

  return (
    <UcShell>
      <div className="space-y-6">
        <Card>
          <CardHeader>
            <h1 className="font-heading text-2xl font-semibold">{t('profile.title')}</h1>
            <CardDescription>{t('profile.description')}</CardDescription>
          </CardHeader>
          <CardContent>
            {state.loadFailed ? (
              <ProfileLoadError message={t('profile.loadFailed')} onRetry={state.retry} />
            ) : state.loading || !state.profile ? (
              <ProfileSkeleton />
            ) : (
              <ProfileForm
                profile={state.profile}
                form={state.form}
                picture={state.picture}
                dirty={state.dirty}
                saving={state.saving}
                uploading={state.uploading}
                removingAvatar={state.removingAvatar}
                onChange={state.update}
                onUpload={state.uploadAvatar}
                onRemoveAvatar={state.removeAvatar}
                onReset={state.reset}
                onSubmit={state.submit}
              />
            )}
          </CardContent>
        </Card>
        {!state.loadFailed && state.profile ? (
          <ProfileContactCard profile={state.profile} onProfileChange={state.applyProfile} />
        ) : null}
      </div>
    </UcShell>
  );
}
